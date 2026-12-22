package com.nikopick.zamoled.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** What one of the three apps reports about itself for the shared Cat Club, e.g. "12" and "cats caught". */
data class CatStat(val value: Int, val label: String)

/**
 * How Zamoled, Purrcast and Maps and Cats know about each other. Every call is safe when the other app is missing:
 * it just returns null, and the screen hides that line.
 */
/** The "Show hero cat" switch and the unlock rule: all three apps installed and the switch on. */
object HeroSwitch {
    fun on(context: Context): Boolean = context.getSharedPreferences("zamoled", Context.MODE_PRIVATE).getBoolean("hero_on", true)

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences("zamoled", Context.MODE_PRIVATE).edit().putBoolean("hero_on", value).apply()
        val app = context.applicationContext
        AppScope.io.launch { refresh(app) }
    }

    /** What was true on the last visit, so the first feed is right before the other two apps have answered. */
    fun recall(context: Context) {
        com.nikopick.zamoled.gen.HeroPack.unlocked = on(context) && context.getSharedPreferences("zamoled", Context.MODE_PRIVATE).getBoolean("hero_open", false)
    }

    fun active(context: Context): Boolean {
        val st = StreakStore.read(context)
        return on(context) && Trio.allInstalled(context) && com.nikopick.zamoled.gen.heroPhase(st.count, st.ready, st.charge) == com.nikopick.zamoled.gen.HeroPhase.HERO
    }

    /** Updates the Hero Club style from the switch, the installed apps and Purrcast's mood. */
    fun refresh(context: Context) {
        val open = active(context)
        com.nikopick.zamoled.gen.HeroPack.unlocked = open
        context.getSharedPreferences("zamoled", Context.MODE_PRIVATE).edit().putBoolean("hero_open", open).apply()
        com.nikopick.zamoled.gen.HeroPack.lead = Trio.mood(context)?.takeIf { it in com.nikopick.zamoled.gen.HeroPack.ALL } ?: "smile"
    }
}

object Trio {
    const val PURRCAST = "app.skypix.weather"
    const val MAPS = "app.mapsandcats"

    private const val PURRCAST_UPDATE = "https://raw.githubusercontent.com/%s/nikezverapps/main/purrcast/dist/update.json"

    /** The file Purrcast's own updater downloads; it never changes address. */
    const val PURRCAST_APK = "https://raw.githubusercontent.com/nikezxvera/nikezverapps/main/purrcast/dist/skypix.apk"

    /** True when Purrcast and Maps and Cats are both installed next to Zamoled. */
    fun allInstalled(context: Context): Boolean = installedVersion(context, PURRCAST) != null && installedVersion(context, MAPS) != null

    fun installedVersion(context: Context, pkg: String): String? =
        runCatching { context.packageManager.getPackageInfo(pkg, 0).versionName }.getOrNull()

    /** Reads another app's public Cat Club numbers. Null when it is not installed or has no provider yet. */
    fun stat(context: Context, authority: String): CatStat? = runCatching {
        context.contentResolver.query(Uri.parse("content://$authority/stats"), null, null, null, null)?.use { c ->
            if (c.moveToFirst()) CatStat(c.getInt(c.getColumnIndexOrThrow("value")), c.getString(c.getColumnIndexOrThrow("label"))) else null
        }
    }.getOrNull()

    /** The hero-cat mood Purrcast chose for the current weather, or null when it is not installed (or is an older version). */
    fun mood(context: Context, authority: String = "app.skypix.weather.catclub"): String? = runCatching {
        context.contentResolver.query(Uri.parse("content://$authority/stats"), null, null, null, null)?.use { c ->
            val i = c.getColumnIndex("mood")
            if (i >= 0 && c.moveToFirst()) c.getString(i) else null
        }
    }.getOrNull()

    /** Purrcast's weather-cat state for the latest weather (e.g. "rainy"), or null when it is not installed or is older than 2.8.0. */
    fun react(context: Context, authority: String = "app.skypix.weather.catclub"): String? = runCatching {
        context.contentResolver.query(Uri.parse("content://$authority/stats"), null, null, null, null)?.use { c ->
            val i = c.getColumnIndex("react")
            if (i >= 0 && c.moveToFirst()) c.getString(i)?.takeIf { it in WeatherCat.TEXT } else null
        }
    }.getOrNull()

    /** Another app's day streak (count, best, last visit day), or null when it is not installed or is an older version without these numbers. */
    fun streakOf(context: Context, authority: String): Triple<Int, Int, Long>? = runCatching {
        context.contentResolver.query(Uri.parse("content://$authority/stats"), null, null, null, null)?.use { c ->
            val b = c.getColumnIndex("best")
            val l = c.getColumnIndex("last")
            if (b >= 0 && l >= 0 && c.moveToFirst()) Triple(c.getInt(c.getColumnIndexOrThrow("value")), c.getInt(b), c.getLong(l)) else null
        }
    }.getOrNull()

    /** Newest published version of each app, keyed "purrcast", "zamoled", "mapsandcats". Empty when offline. */
    suspend fun latestVersions(): Map<String, String> = withContext(Dispatchers.IO) {
        val out = HashMap<String, String>()
        for (app in listOf("zamoled", "mapsandcats")) {
            runCatching { Releases.newest("$app-v")?.let { out[app] = it.getString("tag_name").removePrefix("$app-v") } }
        }
        for (owner in Releases.OWNERS) {
            if ("purrcast" in out) break
            runCatching { out["purrcast"] = JSONObject(Releases.get(PURRCAST_UPDATE.format(owner))).getString("versionName") }
        }
        out
    }

    fun isNewer(candidate: String, current: String): Boolean = Updates.isNewer(candidate, current)
}
