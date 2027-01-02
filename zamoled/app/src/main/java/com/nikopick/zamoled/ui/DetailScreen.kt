package com.nikopick.zamoled.ui

import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nikopick.zamoled.data.AppScope
import com.nikopick.zamoled.data.FavoritesStore
import com.nikopick.zamoled.data.Resolution
import com.nikopick.zamoled.data.Screen
import com.nikopick.zamoled.data.ShareLink
import com.nikopick.zamoled.data.WallpaperActions
import com.nikopick.zamoled.data.WallpaperTarget
import com.nikopick.zamoled.gen.Renderer
import com.nikopick.zamoled.gen.WallpaperSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/** Pulled down further than this, the picture goes back to its card. */
private const val CLOSE_DP = 110f

/** What is drawn over the picture so it can be judged where it will be seen. */
enum class Preview(val label: String) { CLOCK("Clock"), HOME("Home screen"), NOTHING("Nothing") }

private enum class Panel2 { CUSTOMIZE, APPLY }

private val SpecSaver = Saver<androidx.compose.runtime.MutableState<WallpaperSpec>, String>({ it.value.key }, { k -> WallpaperSpec.fromKey(k)?.let { mutableStateOf(it) } })
private val TrailSaver = listSaver<VariationTrail, String>({ it.keys() }, { VariationTrail.of(it) })

private fun sibling(spec: WallpaperSpec) = spec.copy(seed = spec.seed xor 0x5DEECE66DL, paletteId = spec.palette.id)

/** A finished full-size drawing and what it is a drawing of. */
private class Sharp(val key: String, val bitmap: Bitmap)

@Composable
fun DetailScreen(initial: WallpaperSpec, flight: Flight, favorites: FavoritesStore, onClosed: () -> Unit, onMoreLikeThis: (String) -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val toast = remember { ToastState(scope) }

    // The recipe and the way here are kept through a rotation and through the app being put away.
    var spec by rememberSaveable(saver = SpecSaver) { mutableStateOf(initial) }
    val trail = rememberSaveable(saver = TrailSaver) { VariationTrail() }
    var resolution by rememberSaveable { mutableStateOf(Resolution.SCREEN) }
    var preview by rememberSaveable { mutableStateOf(Preview.CLOCK) }
    var panel by rememberSaveable { mutableStateOf<Panel2?>(null) }
    val sheet = remember { SheetState(scope, open = panel != null) }
    var chrome by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    val art = remember { Art(scope, ThumbCache.peekBest(spec)) }
    var sharp by remember { mutableStateOf<Sharp?>(null) }
    var off by remember { mutableStateOf(PixelsOff.peek(spec.key)) }
    // The next variation follows from this one, so it can be drawn before you ask, and going back and forth shows the same pictures.
    val upcoming = remember(spec) { spec.copy(seed = Random(spec.seed).nextLong()) }
    var nextPicture by remember { mutableStateOf<Bitmap?>(null) }
    var previousPicture by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(Unit) { if (flight.t < 1f) flight.open() }
    LaunchedEffect(spec) {
        flight.changed = spec != initial
        nextPicture = ThumbCache.peek(upcoming, ThumbCache.SMALL)
        previousPicture = trail.previous?.let { ThumbCache.peekBest(it) }
        off = PixelsOff.peek(spec.key)
        // First the small picture, which is nearly always there already; the full drawing waits until nothing moves.
        val quick = ThumbCache.peekBest(spec) ?: ThumbCache.load(spec, ThumbCache.SMALL)
        art.show(quick)
        off = PixelsOff.of(spec.key, quick)
        snapshotFlow { flight.covers && !flight.moving }.first { it }
        if (sharp?.key != spec.key) {
            val full = withContext(renderDispatcher) { Renderer.render(spec, Screen.width, Screen.height).also { it.prepareToDraw() } }
            sharp = Sharp(spec.key, full)
            art.show(full)
        }
        if (nextPicture == null) nextPicture = ThumbCache.load(upcoming, ThumbCache.SMALL)
        if (previousPicture == null) previousPicture = trail.previous?.let { ThumbCache.load(it, ThumbCache.SMALL) }
    }

    fun close(velocity: Float = 0f) {
        sheet.close()
        flight.close(velocity, onClosed)
    }

    fun nextVariation() {
        spec = trail.next(spec, upcoming.seed)
    }

    fun previousVariation() {
        trail.back()?.let { spec = it }
    }

    /** The neighbour has arrived in the middle: it becomes the picture, in the same frame. */
    fun turned(way: Int) {
        val arrived = if (way > 0) nextPicture else previousPicture
        if (arrived != null) art.show(arrived, atOnce = true) else art.clear()
        flight.slide = 0f
        if (way > 0) nextVariation() else previousVariation()
    }

    // ---- Saving and setting go on even if you leave at once ----
    var here by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { here = false } }
    val app = context.applicationContext

    fun work(start: String, block: suspend () -> String) {
        if (busy) return
        busy = true
        toast.say(start, keep = true)
        AppScope.io.launch {
            val done = runCatching { block() }.getOrElse { "That needs more memory than is free. Close some apps and try again." }
            withContext(Dispatchers.Main) {
                busy = false
                if (here) {
                    toast.say(done)
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                } else {
                    Toast.makeText(app, done, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun save() {
        val what = spec
        val size = resolution
        val ready = sharp?.takeIf { it.key == what.key && size == Resolution.SCREEN }?.bitmap
        work("Saving…") {
            val picture = ready ?: withContext(renderDispatcher) { Renderer.render(what, size.width, size.height) }
            if (WallpaperActions.saveToGallery(app, picture, "zamoled_${what.styleId}_${what.seed.toULong().toString(16)}") != null) "Saved to your phone"
            else "Couldn't save. Check storage space and try again."
        }
    }

    fun apply(target: WallpaperTarget, pair: Boolean) {
        val what = spec
        val ready = sharp?.takeIf { it.key == what.key }?.bitmap
        sheet.close(then = { panel = null })
        work("Setting your wallpaper…") {
            val picture = ready ?: withContext(renderDispatcher) { Renderer.render(what, Screen.width, Screen.height) }
            val ok = if (pair) {
                val other = withContext(renderDispatcher) { Renderer.render(sibling(what), Screen.width, Screen.height) }
                WallpaperActions.setWallpaper(app, picture, WallpaperTarget.HOME) && WallpaperActions.setWallpaper(app, other, WallpaperTarget.LOCK)
            } else {
                WallpaperActions.setWallpaper(app, picture, target)
            }
            if (!ok) "Couldn't set the wallpaper on this device." else if (pair) "Matching pair applied" else "Wallpaper applied"
        }
    }

    BackSwipe(
        enabled = true,
        onProgress = { p ->
            if (sheet.visible) { sheet.hold(); sheet.x = 1f - p * 0.3f } else { flight.hold(); flight.t = 1f - p * 0.35f }
        },
        onCancel = { if (sheet.visible) sheet.open() else flight.open() },
        onBack = { if (sheet.visible) sheet.close(then = { panel = null }) else close() },
    )

    val gestures by rememberUpdatedState(object : PictureGestures {
        private val idle get() = sheet.visible || flight.t < 0.5f
        override fun down() { if (!sheet.visible) flight.hold() }
        override fun nothing() { if (!sheet.visible) flight.open() }
        override fun tap() {
            if (sheet.visible) sheet.close(then = { panel = null }) else {
                if (flight.covers && flight.slide == 0f) chrome = !chrome
                flight.open()
            }
        }
        override fun sideways(dx: Float) {
            if (idle) return
            // With nothing to go back to, the picture gives a little and no more.
            flight.slide = if (dx > 0f && trail.previous == null) dx * 0.35f else dx
        }
        override fun sidewaysEnd(dx: Float, velocity: Float) {
            if (idle) return
            val wide = Screen.width.toFloat().coerceAtMost(app.resources.displayMetrics.widthPixels.toFloat())
            val way = settle(dx, velocity, wide, FLICK_DP * density).let { if (it < 0 && trail.previous == null) 0 else it }
            val travel = app.resources.displayMetrics.widthPixels + 12f * density
            if (way == 0) flight.slideTo(0f, 0f) { flight.open() } else flight.slideTo(-way * travel, velocity) { turned(way) }
        }
        override fun pull(dx: Float, dy: Float) {
            if (idle) return
            flight.t = 1f - (dy / (900f * density)).coerceAtMost(0.45f)
            flight.ox = dx * 0.6f
            flight.oy = dy * 0.55f
        }
        override fun pullEnd(dy: Float, velocity: Float) {
            if (sheet.visible) return
            if (velocity > FLICK_DP * density || (dy > CLOSE_DP * density && velocity > -FLICK_DP * density)) close(velocity / (900f * density)) else flight.open()
        }
    })

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sheetTall = if (maxHeight < 640.dp) maxHeight - 48.dp else 404.dp
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = (flight.t * 1.15f).coerceIn(0f, 1f)) })
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { with(flight) { place() } }
                .pointerInput(Unit) { pictureGestures { gestures } }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Next variation") { nextVariation(); true },
                        CustomAccessibilityAction("Previous variation") { previousVariation(); true },
                    )
                },
        ) {
            ArtStrip(flight, art, previousPicture, nextPicture, "${spec.style.name} wallpaper")
        }

        val shown by animateFloatAsState(if (chrome) 1f else 0f, Motion.switch(), label = "chrome")
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((flight.t - 0.72f) / 0.28f).coerceIn(0f, 1f) }) {
            Box(Modifier.fillMaxWidth().height(150.dp).graphicsLayer { alpha = shown }.drawWithCache {
                val shade = Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent))
                onDrawBehind { drawRect(shade) }
            })
            Stage(preview, spec, bare = !chrome)
            if (shown > 0f) {
                Row(Modifier.fillMaxWidth().graphicsLayer { alpha = shown }.statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    RoundButton(Ic.back, "Back", { close() })
                    Heart(favorites.isFavorite(spec), spec.style.name, {
                        favorites.toggle(spec)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }, fill = com.nikopick.zamoled.ui.Panel, size = 52.dp, idle = Ink)
                }
                InfoCard(
                    spec, off, busy,
                    onShuffle = { nextVariation() },
                    onCustomize = { panel = Panel2.CUSTOMIZE; sheet.open() },
                    onSave = { save() },
                    onApply = { panel = Panel2.APPLY; sheet.open() },
                    onExplain = { toast.say(off?.let { "$it% of the pixels are pure black, so an OLED screen keeps them switched off" } ?: "Measuring how much is pure black") },
                    modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer {
                        translationY = sheet.x * 220.dp.toPx() + (1f - shown) * 24.dp.toPx()
                        alpha = (1f - sheet.x) * shown
                    },
                )
            }
        }

        when (panel) {
            Panel2.CUSTOMIZE -> BottomPanel(sheet, "Customize", { panel = null }, Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp), sheetTall) {
                CustomizeTabs(
                    spec, { spec = it }, resolution, { resolution = it }, preview, { preview = it },
                    onShare = { ShareLink.share(context, spec) },
                    onMore = { onMoreLikeThis(spec.styleId); close() },
                )
            }
            Panel2.APPLY -> BottomPanel(sheet, "Set wallpaper on", { panel = null }, Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp), sheetTall) {
                ApplyChoices(spec, sibling(spec), enabled = !busy, onApply = { target, pair -> apply(target, pair) })
            }
            null -> Unit
        }
        ToastPill(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 100.dp))
    }
}

/** The card at the bottom: what this is, how much of it is switched off, and the four things you can do. */
@Composable
private fun InfoCard(
    spec: WallpaperSpec, off: Int?, busy: Boolean,
    onShuffle: () -> Unit, onCustomize: () -> Unit, onSave: () -> Unit, onApply: () -> Unit, onExplain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bar by animateFloatAsState((off ?: 0) / 100f, androidx.compose.animation.core.tween(240, easing = Motion.Ease), label = "off")
    Column(
        modifier
            .navigationBarsPadding()
            .padding(12.dp)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .background(com.nikopick.zamoled.ui.Panel, CardShape)
            // a touch on the card is not a touch on the picture
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
    ) {
        val name = @Composable { modifier: Modifier ->
            Column(modifier) {
                Text(spec.style.name, style = MaterialTheme.typography.headlineMedium, color = Ink)
                Meta(spec.style.category.label)
            }
        }
        val share = if (off != null) "$off%" else "…"
        val explain = Modifier.tap(RoundedCornerShape(8.dp), "What pixels off means", pressed = 0.98f, onClick = onExplain)
        // Very large text gets the full width for the name instead of breaking it in the middle.
        if (LocalDensity.current.fontScale > 1.4f) Column(explain.fillMaxWidth()) {
            name(Modifier)
            Text("$share pixels off", style = MaterialTheme.typography.titleMedium, color = Teal)
        } else Row(explain, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            name(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                RollingText(share, style = MaterialTheme.typography.headlineMedium, color = Teal)
                Meta("pixels off")
            }
        }
        Box(
            Modifier.padding(top = 14.dp, bottom = 16.dp).fillMaxWidth().height(6.dp).drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Color(0xFF26262C), cornerRadius = r)
                if (bar > 0f) drawRoundRect(Teal, size = Size(size.width * bar, size.height), cornerRadius = r)
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tool(Ic.shuffle, "Shuffle", onShuffle)
            Tool(Ic.tune, "Customize", onCustomize)
            Tool(Ic.save, "Save to phone", onSave, !busy)
            MainButton("Apply", onApply, Modifier.weight(1f), enabled = !busy)
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(52.dp).tap(ButtonShape, enabled = enabled, onClick = onClick).background(Raised)) {
        Icon(icon, contentDescription = label, tint = if (enabled) Ink else Muted, modifier = Modifier.size(24.dp))
    }
}

/**
 * What will sit on top of the wallpaper: the clock, and Purrcast's card when there is room made for it. [bare] is after a tap
 * on the picture, when our own buttons are gone and the rest of the phone's screen is filled in.
 */
@Composable
private fun BoxScope.Stage(preview: Preview, spec: WallpaperSpec, bare: Boolean) {
    if (preview == Preview.NOTHING) return
    val context = LocalContext.current
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = System.currentTimeMillis()
        }
    }
    val time = remember(now) { SimpleDateFormat(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm", Locale.getDefault()).format(Date(now)) }
    val day = remember(now) { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now)) }
    Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(time, style = MaterialTheme.typography.displayLarge, color = Ink, maxLines = 1, softWrap = false)
        Text(day, style = MaterialTheme.typography.titleMedium, color = Ink, textAlign = TextAlign.Center)
        if (spec.zone > 0) PurrcastCard(context, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
    }
    if (preview == Preview.HOME) {
        Column(
            verticalArrangement = Arrangement.spacedBy(26.dp),
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(top = 190.dp, start = 28.dp, end = 28.dp),
        ) {
            repeat(2) { Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) { repeat(4) { Box(Modifier.size(54.dp).background(Color(0x38FFFFFF), CircleShape)) } } }
        }
    } else if (bare) {
        // two notifications and the two round shortcuts of a lock screen
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 150.dp)) {
            repeat(2) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().background(Color(0x24FFFFFF), TileShape).padding(14.dp)) {
                    Box(Modifier.size(30.dp).background(Color(0x4DFFFFFF), CircleShape))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.width(120.dp).height(9.dp).background(Color(0x8CFFFFFF), CircleShape))
                        Box(Modifier.width(190.dp).height(8.dp).background(Color(0x47FFFFFF), CircleShape))
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 34.dp, end = 34.dp, bottom = 70.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(2) { Box(Modifier.size(52.dp).background(Color(0x2EFFFFFF), CircleShape)) }
        }
    }
}

/** A stand-in for Purrcast's weather widget, where the real one would be. */
@Composable
private fun PurrcastCard(context: Context, modifier: Modifier = Modifier) {
    val cat by produceState<Bitmap?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { context.assets.open("reactions/rx_sunny_n.png").use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull() }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.widthIn(max = 480.dp).fillMaxWidth().enterPage("purrcast").heightIn(min = 96.dp).background(Color(0xFF114DA8), CardShape).padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("31°", style = MaterialTheme.typography.displaySmall, color = Ink)
            Text("Your weather", style = MaterialTheme.typography.bodyMedium, color = Ink)
        }
        if (cat != null) Picture(cat, null, Modifier.size(72.dp))
    }
}
