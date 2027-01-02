package com.nikopick.zamoled.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nikopick.zamoled.R
import com.nikopick.zamoled.data.Diag
import com.nikopick.zamoled.data.HeroSwitch
import com.nikopick.zamoled.data.Prefs
import com.nikopick.zamoled.data.StreakStore
import com.nikopick.zamoled.data.Trio
import com.nikopick.zamoled.data.Updates
import com.nikopick.zamoled.data.WeatherCat
import com.nikopick.zamoled.gen.HeroPhase
import com.nikopick.zamoled.gen.heroEmotion
import com.nikopick.zamoled.gen.heroPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REPO = "https://github.com/nikezxvera/nikezverapps"
private val HERO_MOODS = listOf("smile", "grin", "smirk", "confident", "angry", "shocked", "sad", "scared", "loaf")

private fun mb(bytes: Long): String = if (bytes <= 0L) "" else "%.1f MB".format(bytes / 1_048_576f)

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(context, "No app can open that link", Toast.LENGTH_SHORT).show() }
}

private fun open(context: Context, url: String) = open(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

/** What the Cat Club card shows. Asking the other two apps can be slow, so it is all read in the background, once. */
private class Club(
    val count: Int, val phase: HeroPhase, val mood: String, val allThree: Boolean,
    val shield: String, val rest: String, val weather: String?, val weatherPicture: Bitmap?,
) {
    companion object {
        fun read(context: Context): Club {
            val streak = StreakStore.read(context)
            val kept = context.getSharedPreferences("zamoled", Context.MODE_PRIVATE).getStringSet("favorites", emptySet())?.size ?: 0
            val weather = Trio.react(context)
            return Club(
                streak.count,
                heroPhase(streak.count, streak.ready, streak.charge),
                heroEmotion(Trio.mood(context)?.takeIf { it in HERO_MOODS } ?: "smile", streak.count),
                Trio.allInstalled(context),
                StreakStore.shieldLine(context),
                listOfNotNull(
                    "$kept wallpapers kept",
                    Trio.stat(context, "app.skypix.weather.catclub")?.let { "${it.value} ${it.label}" },
                    Trio.stat(context, "app.mapsandcats.catclub")?.let { "${it.value} ${it.label}" },
                ).joinToString(", "),
                weather?.let { WeatherCat.TEXT[it] },
                weather?.let { picture(context, WeatherCat.file(it)) },
            )
        }
    }
}

private fun picture(context: Context, asset: String): Bitmap? = runCatching { context.assets.open(asset).use { BitmapFactory.decodeStream(it) } }.getOrNull()

/** Updates, the daily wallpaper, storage, the trio and a line about the app. One scrolling list of settings, section by section. */
@Composable
fun SettingsScreen(ota: OtaState, prefs: Prefs, onBack: () -> Unit, onDaily: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var cacheSize by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(Unit) { cacheSize = withContext(Dispatchers.IO) { ThumbCache.diskSize() } }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val latest by produceState(emptyMap<String, String>()) { value = Trio.latestVersions() }
    val club by produceState<Club?>(null) { value = withContext(Dispatchers.IO) { Club.read(app) } }
    var notices by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp, bottom = 32.dp + bottomInset()),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "title") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoundButton(Ic.back, "Back", onBack)
                    PageTitle("Settings")
                }
            }

            section("Updates")
            card("updates") { UpdatesCard(ota) }
            card("auto-update") {
                SwitchRow(
                    "Check automatically",
                    "Looks for a new version on GitHub when the app opens and about twice a day, and sends one notification when there is one. Android always asks you before anything is installed.",
                    prefs.autoUpdate,
                    {
                        prefs.changeAutoUpdate(it)
                        Updates.schedule(app, it)
                        if (it && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                )
            }

            section("Daily wallpaper")
            link("daily", if (prefs.autoEnabled) "On" else "Off", "A new wallpaper about once a day, set in the background. After restarting your phone, open Zamoled once to keep this going.", "Edit", onDaily)

            section("Storage")
            card("storage") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Texts("Preview cache", if (cacheSize > 0) "${mb(cacheSize)} of saved previews. They are drawn again when needed." else if (cacheSize == 0L) "Empty" else "Measuring…", Modifier.weight(1f))
                    QuietButton("Clear", {
                        scope.launch { cacheSize = withContext(Dispatchers.IO) { ThumbCache.clearDisk(); ThumbCache.diskSize() } }
                    }, enabled = cacheSize > 0)
                }
            }

            section("The trio")
            card("club") { club?.let { CatClub(it) } ?: Text("Reading your streak…", style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(vertical = 60.dp)) }
            item(key = "purrcast", contentType = "app") { SiblingApp("Purrcast", "Cat-themed weather and widgets", Trio.PURRCAST, latest["purrcast"], Trio.PURRCAST_APK) }
            item(key = "maps", contentType = "app") { SiblingApp("Maps and Cats", "Maps, navigation and cats to catch", Trio.MAPS, latest["mapsandcats"], "$REPO/releases") }

            section("Progress")
            item(key = "progress") { ProgressBlock() }

            section("About")
            item(key = "about") {
                Text(
                    "Zamoled draws every wallpaper on your phone, so nothing is downloaded and every picture can be saved at your screen size, QHD+ or 4K. Pure black pixels are switched off on an AMOLED screen.",
                    style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 14.dp),
                )
            }
            card("maker") {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.profile), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(CircleShape))
                    Heading("Nikezvera", Modifier.padding(top = 14.dp))
                    Text("Developer of Zamoled", style = MaterialTheme.typography.bodyLarge, color = Muted)
                    Meta("Version ${Updates.installedVersion}", Modifier.padding(top = 10.dp))
                }
            }
            link("telegram", "Telegram", "@xnzvix", "Open") { open(context, "https://t.me/xnzvix") }
            card("log") {
                Texts("Log for bug reports", "Stays on this phone until you share it. No places or searches.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                    QuietButton("Share", {
                        scope.launch {
                            val text = withContext(Dispatchers.IO) { Diag.report(app) }
                            runCatching { Diag.share(context, text) }
                        }
                    })
                    QuietButton("Clear", { Diag.clear(); Toast.makeText(app, "Log cleared", Toast.LENGTH_SHORT).show() })
                }
            }
            link("notices", "Open-source notices", "What Zamoled is built on", "Read") { notices = true }
            link("source", "Source and releases", "GitHub", "Open") { open(context, "$REPO/releases") }
        }
        if (notices) PageSheet("Open-source notices", { notices = false }) { _ ->
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp + bottomInset()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf(
                    "Cat artwork: Noto Emoji, © Google, Apache-2.0 (via svgmoji, MIT).",
                    "AndroidX, Jetpack Compose, WorkManager, Kotlin and coroutines: Apache-2.0.",
                    "Full list: github.com/nikezxvera/nikezverapps, NOTICE.md",
                ).forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = Muted) }
            }
        }
    }
}

private fun LazyListScope.section(title: String) = item(key = "section-$title", contentType = "section") { Heading(title, Modifier.padding(start = 4.dp, top = 26.dp, bottom = 12.dp)) }

private fun LazyListScope.card(key: String, content: @Composable () -> Unit) = item(key = key, contentType = key) { PanelCard(Modifier.padding(bottom = 10.dp)) { content() } }

private fun LazyListScope.link(key: String, title: String, sub: String, action: String, onClick: () -> Unit) = item(key = key, contentType = "link") { LinkCard(title, sub, action, onClick) }

/** A card that is one button: what it is on the left, what a tap does on the right. */
@Composable
fun LinkCard(title: String, sub: String, action: String, onClick: () -> Unit) {
    PanelCard(Modifier.padding(bottom = 10.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Texts(title, sub, Modifier.weight(1f))
            Text(action, style = MaterialTheme.typography.labelLarge, color = Teal)
        }
    }
}

@Composable
private fun Texts(title: String, sub: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

@Composable
private fun UpdatesCard(ota: OtaState) = Column {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Meta("Installed")
            Text(Updates.installedVersion, style = MaterialTheme.typography.displaySmall, color = Ink)
        }
        val i = ota.info
        if (ota.available && i != null) Column(horizontalAlignment = Alignment.End) {
            Meta("New", color = Teal)
            Text(i.version, style = MaterialTheme.typography.displaySmall, color = Teal)
        }
    }
    val status = when (ota.phase) {
        OtaPhase.CHECKING -> "Checking for a new version…"
        OtaPhase.UP_TO_DATE -> "You are on the latest version."
        OtaPhase.AVAILABLE -> "A new version is ready${ota.info?.size?.let { if (it > 0) " (${mb(it)})" else "" }.orEmpty()}. Install updates the app in place and your favorites stay."
        OtaPhase.ERROR -> ota.message ?: "Something went wrong."
        OtaPhase.IDLE -> "Tap check to look for a new version."
    }
    Text(status, style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(top = 8.dp))
    val extra = ota.progress ?: if (ota.phase == OtaPhase.AVAILABLE) ota.message else null
    if (extra != null) Text(extra, style = MaterialTheme.typography.bodyLarge, color = Teal, modifier = Modifier.padding(top = 6.dp))
    if (ota.phase == OtaPhase.CHECKING) LinearProgressIndicator(color = Teal, trackColor = Line, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 14.dp)) {
        if (ota.available) {
            MainButton(if (ota.installing) "Installing…" else "Install", { ota.download() }, enabled = !ota.installing)
            QuietButton("Release page", { ota.openReleasePage() }, height = 52.dp)
        } else {
            QuietButton(if (ota.phase == OtaPhase.ERROR) "Check again" else "Check for updates", { ota.check(manual = true) }, enabled = ota.phase != OtaPhase.CHECKING, height = 52.dp)
        }
    }
    val notes = ota.info?.notes.orEmpty()
    if (ota.available && notes.isNotBlank()) {
        Divider(Modifier.padding(vertical = 16.dp))
        Text("What's new", style = MaterialTheme.typography.titleMedium, color = Ink)
        Text(notes.take(700) + if (notes.length > 700) "…" else "", style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        QuietButton("Skip this version", { ota.skipVersion(); ota.dismissed = true })
    }
}

/** The shared streak: the ring to the next reward, today's cat, the shield, and how it all works. */
@Composable
private fun CatClub(club: Club) = Column {
    val context = LocalContext.current
    var heroOn by remember { mutableStateOf(HeroSwitch.on(context)) }
    val heroOpen = club.allThree && heroOn && club.phase == HeroPhase.HERO
    // the supercat from day 10; before that (or after the shield is spent) the plain Noto cat: sad for 2 days, confident from the 3rd
    val pic = if (!club.allThree || !heroOn) "locked" else when (club.phase) {
        HeroPhase.HERO -> club.mood
        HeroPhase.SAD -> "plain:cry"
        HeroPhase.CONFIDENT -> "plain:smirk"
    }
    val note = when {
        !club.allThree -> "Install all three apps to meet the hero cat"
        !heroOn -> "The hero cat is hidden"
        heroOpen -> "Supercat feeling ${club.mood}. Hero Club wallpapers are unlocked in Doodle."
        club.phase == HeroPhase.SAD -> "The supercat comes back at a 10 day streak. Keep visiting!"
        else -> "Looking confident. The supercat arrives at a 10 day streak."
    }
    Heading("Cat Club")
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StreakRing(club.count)
        HeroCat(pic, if (heroOpen) "The supercat feeling ${club.mood}" else "A cat", burst = heroOpen, step = club.count / 10)
        Text(note, style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.weight(1f))
    }
    if (club.weatherPicture != null) Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(club.weatherPicture.asImageBitmap(), contentDescription = "Purrcast weather cat", modifier = Modifier.size(56.dp))
        Text("${club.weather} (Purrcast)", style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
    // only the number rolls; the words stay one piece of text so they still wrap at large font sizes
    androidx.compose.foundation.layout.Row(Modifier.semantics(mergeDescendants = true) {}) {
        RollingText("${club.count}", style = MaterialTheme.typography.titleMedium, color = Violet)
        Text(" day streak", style = MaterialTheme.typography.titleMedium, color = Violet)
    }
    Text(club.rest, style = MaterialTheme.typography.bodyMedium, color = Muted)
    if (club.shield.isNotEmpty()) Text(club.shield, style = MaterialTheme.typography.bodyMedium, color = Violet)
    if (club.allThree) SwitchRow("Show hero cat", null, heroOn, { heroOn = it; HeroSwitch.set(context, it) }, Modifier.padding(top = 6.dp))
    Divider(Modifier.padding(vertical = 14.dp))
    Text(
        "How it works: every app counts its own day streak, the same way, and each app shows the other two when installed. " +
            "Install all three and a Streak Shield switches on: it saves your streak once if you miss up to 7 days, then recharges after 7 days in a row. " +
            "Nothing is uploaded. Every 10 days of your Purrcast streak earns a special Cat Club wallpaper here: Purrcast tells you when one is ready.",
        style = MaterialTheme.typography.bodyMedium, color = Muted,
    )
}

/** A sibling app: opens it when installed (and says when a newer version is out), otherwise downloads it. */
@Composable
private fun SiblingApp(name: String, sub: String, pkg: String, latest: String?, url: String) {
    val context = LocalContext.current
    val app = context.applicationContext
    // null while it is being looked up, "" when the app is not there
    val have by produceState<String?>(null) {
        value = withContext(Dispatchers.IO) { if (app.packageManager.getLaunchIntentForPackage(pkg) != null) Trio.installedVersion(app, pkg) ?: "" else "" }
    }
    val version = have
    val outdated = !version.isNullOrEmpty() && latest != null && Trio.isNewer(latest, version)
    val state = if (version.isNullOrEmpty()) "" else if (outdated) "\nv$version, v$latest is out" else "\nv$version, up to date"
    LinkCard(name, sub + state, if (version == null) "" else if (version.isEmpty()) "Get" else if (outdated) "Update" else "Open") {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) open(context, launch) else open(context, url)
    }
}

/** A violet ring toward the next 10-day reward, with the day count inside. */
@Composable
private fun StreakRing(count: Int) {
    val part = if (count > 0 && count % 10 == 0) 1f else (count % 10) / 10f
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(64.dp).semantics(mergeDescendants = true) { contentDescription = "$count day streak, ${10 - count % 10} days to the next reward" },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 7.dp.toPx()
            val arc = Size(size.width - w, size.height - w)
            val at = Offset(w / 2, w / 2)
            val stroke = Stroke(w, cap = StrokeCap.Round)
            drawArc(VioletTrack, 0f, 360f, false, topLeft = at, size = arc, style = stroke)
            if (part > 0f) drawArc(Violet, -90f, 360f * part, false, topLeft = at, size = arc, style = stroke)
        }
        RollingText("$count", style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
    }
}

/** One of the hero cat pictures shipped in assets/hero (the locked silhouette until all three apps are installed). */
@Composable
private fun HeroCat(name: String, description: String, burst: Boolean = false, step: Int = 0) {
    val context = LocalContext.current
    // a different mask look each time the screen is shown
    val look = remember { (0 until 5).random() }
    val file = if (name == "locked") "hero/hero_locked.png" else if (name.startsWith("plain:")) "cats/${name.removePrefix("plain:")}.png" else "hero/hero_${name}_$look.png"
    val bmp by produceState<Bitmap?>(null, file) { value = withContext(Dispatchers.IO) { picture(context, file) } }
    // power-up: the supercat grows in with a ring of light the first time each 10-day step shows (not with animations removed)
    val prefs = remember { context.getSharedPreferences("zamoled", Context.MODE_PRIVATE) }
    val calm = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val play = remember { burst && !calm && prefs.getInt("burst_step", -1) != step }
    val pop = remember { Animatable(if (play) 0.6f else 1f) }
    val ring = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(play, bmp != null) {
        if (play && bmp != null) {
            prefs.edit().putInt("burst_step", step).apply()
            launch { pop.animateTo(1f, Motion.settle(18f)) }
            ring.animateTo(1f, tween(900, easing = Motion.Ease))
        }
    }
    Box(Modifier.size(64.dp)) {
        bmp?.let { cat ->
            Image(
                cat.asImageBitmap(), contentDescription = description,
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (ring.value < 1f) {
                            drawCircle(Violet.copy(alpha = 1f - ring.value), radius = size.minDimension / 2 + ring.value * 40.dp.toPx(), style = Stroke(4.dp.toPx()))
                            drawCircle(Teal.copy(alpha = 1f - ring.value), radius = size.minDimension / 2 + ring.value * 20.dp.toPx(), style = Stroke(3.dp.toPx()))
                        }
                    }
                    .graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            )
        }
    }
}
