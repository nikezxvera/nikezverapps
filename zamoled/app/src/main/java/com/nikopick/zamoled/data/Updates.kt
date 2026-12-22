package com.nikopick.zamoled.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nikopick.zamoled.BuildConfig
import com.nikopick.zamoled.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class UpdateInfo(val version: String, val apkUrl: String, val pageUrl: String, val notes: String = "", val size: Long = 0L, val sha256: String = "")

/** What a check for a new version came back with. */
sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data object Failed : UpdateResult
    data class Available(val info: UpdateInfo) : UpdateResult
}

/**
 * Update checks: look at the newest GitHub release and say when there is a newer version. Nothing is downloaded until the
 * person taps Install; [ApkInstaller] then checks the file and Android asks them to confirm.
 */
object Updates {
    private const val TAG_PREFIX = "zamoled-v"
    private const val WORK = "zamoled-update-check"
    private const val CHANNEL = "updates"

    val installedVersion: String get() = BuildConfig.VERSION_NAME.substringBefore('-')

    private const val assetName = "zamoled-release.apk"

    suspend fun check(): UpdateResult = withContext(Dispatchers.IO) {
        try {
            val json = Releases.newest(TAG_PREFIX) ?: return@withContext UpdateResult.UpToDate
            val version = json.getString("tag_name").removePrefix(TAG_PREFIX)
            if (!isNewer(version, installedVersion)) return@withContext UpdateResult.UpToDate
            val assets = json.getJSONArray("assets")
            var apk: String? = null
            var size = 0L
            var sha = ""
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name") == assetName) {
                    apk = a.getString("browser_download_url")
                    size = a.optLong("size")
                    sha = a.optString("digest").removePrefix("sha256:")
                }
            }
            val page = json.optString("html_url")
            val notes = json.optString("body")
            // older releases list the checksum in their notes instead of on the asset
            if (!Regex("^[0-9a-fA-F]{64}$").matches(sha)) {
                sha = Regex("APK SHA-256: `([0-9a-fA-F]{64})`").find(notes)?.groupValues?.get(1).orEmpty()
            }
            UpdateResult.Available(UpdateInfo(version, apk ?: page, page, notes.trim(), size, sha))
        } catch (e: Exception) {
            Diag.log("update", "check failed: $e")
            UpdateResult.Failed
        }
    }

    fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Checks about twice a day in the background, on any network, and posts a notification when there is something new. */
    fun schedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    internal fun notify(context: Context, info: UpdateInfo) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Zamoled ${info.version} is ready")
            .setContentText("Open the app to download and install it.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(7, n)
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("zamoled", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(Prefs.AUTO_UPDATE, true)) return Result.success()
        val found = Updates.check()
        if (found is UpdateResult.Available) {
            val v = found.info.version
            // Say it once per version.
            if (prefs.getString(Prefs.NOTIFIED, "") != v && prefs.getString(Prefs.SKIPPED, "") != v) {
                Updates.notify(applicationContext, found.info)
                prefs.edit().putString(Prefs.NOTIFIED, v).apply()
            }
        }
        return Result.success()
    }
}
