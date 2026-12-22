package com.nikopick.zamoled.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * A wallpaper on its way between a card and the whole screen. [t] is 0 in the card and 1 on the screen; a finger, the back
 * gesture and the springs all move the same few numbers, so any of them can take over from another half way.
 */
@Stable
class Flight(private val scope: CoroutineScope, val origin: Origin, shown: Boolean) {
    var t by mutableFloatStateOf(if (shown) 1f else 0f)
    var ox by mutableFloatStateOf(0f)
    var oy by mutableFloatStateOf(0f)

    /** How far the picture is pushed sideways toward the next or the previous one. */
    var slide by mutableFloatStateOf(0f)
    var moving by mutableStateOf(false)
        private set

    /** The picture is no longer the one in the card, so it fades as it lands. */
    var changed by mutableStateOf(false)
    private var job: Job? = null

    /** True while the picture hides everything under it. */
    val covers: Boolean get() = t >= 1f && ox == 0f && oy == 0f

    /** A finger is down: whatever was moving stops under it. */
    fun hold() {
        job?.cancel()
        moving = false
    }

    fun open() = glide(1f, 0f, 24f, null)

    fun close(velocity: Float = 0f, then: () -> Unit) = glide(0f, velocity, 26f, then)

    private fun glide(to: Float, velocity: Float, rate: Float, then: (() -> Unit)?) {
        val t0 = t
        val x0 = ox
        val y0 = oy
        val s0 = slide
        run {
            animate(0f, 1f, velocity.coerceIn(0f, 8f), Motion.settle(rate)) { p, _ ->
                t = lerpF(t0, to, p).coerceIn(0f, 1f)
                ox = x0 * (1f - p)
                oy = y0 * (1f - p)
                slide = s0 * (1f - p)
            }
            t = to
            ox = 0f
            oy = 0f
            slide = 0f
            then?.invoke()
        }
    }

    /** Finishes a sideways drag at [to]. */
    fun slideTo(to: Float, velocity: Float, then: () -> Unit) = run {
        animate(slide, to, velocity, Motion.settle(24f)) { v, _ -> slide = v }
        then()
    }

    private fun run(block: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch {
            moving = true
            try {
                block()
            } finally {
                moving = false
            }
        }
    }

    /** Places the full-screen picture for this moment. Read while drawing, so a moving picture never recomposes anything. */
    fun GraphicsLayerScope.place() {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return
        val from = origin.rect ?: Rect(w * 0.08f, h * 0.08f, w * 0.92f, h * 0.92f)
        val s0 = from.width / w
        val s = lerpF(s0, 1f, t)
        val cut = ((h - lerpF(from.height / s0, h, t)) / 2f).coerceAtLeast(0f)
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = s
        scaleY = s
        translationX = lerpF(from.left, 0f, t) + ox
        translationY = lerpF(from.top - (h - from.height / s0) / 2f * s0, 0f, t) + oy
        clip = true
        shape = Window(cut, if (covers) 0f else lerpF(origin.corner * density / s0, 36f * density, t))
        alpha = if (origin.rect == null) (t * 1.6f).coerceIn(0f, 1f) else if (changed) (t / 0.22f).coerceIn(0f, 1f) else 1f
    }

    private class Window(private val cut: Float, private val round: Float) : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
            Outline.Rounded(RoundRect(0f, cut, size.width, size.height - cut, CornerRadius(round)))
    }
}

/** The picture on show and the one it is replacing. A new one fades in over the old in 160 ms. */
@Stable
class Art(private val scope: CoroutineScope, first: Bitmap?) {
    var above by mutableStateOf(first)
        private set
    var below by mutableStateOf<Bitmap?>(null)
        private set
    var fade by mutableFloatStateOf(1f)
        private set
    private var job: Job? = null

    fun show(next: Bitmap, atOnce: Boolean = false) {
        if (next === above) return
        job?.cancel()
        if (atOnce || above == null) {
            below = null
            above = next
            fade = 1f
            return
        }
        below = above
        above = next
        fade = 0f
        job = scope.launch {
            animate(0f, 1f, animationSpec = tween(160, easing = Motion.Ease)) { v, _ -> fade = v }
            below = null
        }
    }

    fun clear() {
        job?.cancel()
        above = null
        below = null
    }
}

@Composable
fun Picture(bitmap: Bitmap?, description: String?, modifier: Modifier = Modifier) {
    if (bitmap == null) Box(modifier.background(Panel)) else {
        val image = remember(bitmap) { bitmap.asImageBitmap() }
        Image(image, contentDescription = description, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

/** The picture and its two neighbours, side by side with a small gap. */
@Composable
fun ArtStrip(flight: Flight, art: Art, previous: Bitmap?, next: Bitmap?, description: String) {
    val gap = 12f
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = flight.slide }) {
            art.below?.let { Picture(it, null, Modifier.fillMaxSize()) }
            Picture(art.above, description, Modifier.fillMaxSize().graphicsLayer { alpha = art.fade })
        }
        // Only drawn while they are in view.
        Picture(next, null, Modifier.fillMaxSize().graphicsLayer { translationX = flight.slide + size.width + gap * density; alpha = if (flight.slide < 0f) 1f else 0f })
        Picture(previous, null, Modifier.fillMaxSize().graphicsLayer { translationX = flight.slide - size.width - gap * density; alpha = if (flight.slide > 0f) 1f else 0f })
    }
}

/** What a finger did on the picture. Positions are pixels, speeds pixels per second. */
interface PictureGestures {
    fun down()
    fun tap()
    fun sideways(dx: Float)
    fun sidewaysEnd(dx: Float, velocity: Float)
    fun pull(dx: Float, dy: Float)
    fun pullEnd(dy: Float, velocity: Float)
    fun nothing()
}

/** One finger, one direction: the first clear movement decides whether it turns the page or pulls the picture down. */
suspend fun PointerInputScope.pictureGestures(on: () -> PictureGestures) = awaitEachGesture {
    val first = awaitFirstDown()
    on().down()
    val speed = VelocityTracker().apply { addPosition(first.uptimeMillis, first.position) }
    var axis = 0
    var start = first.position
    var last = first.position
    var ended = false
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
        last = change.position
        speed.addPosition(change.uptimeMillis, change.position)
        if (!change.pressed) {
            ended = true
            break
        }
        val d = last - start
        if (axis == 0 && maxOf(abs(d.x), abs(d.y)) > viewConfiguration.touchSlop) {
            axis = if (abs(d.x) > abs(d.y)) 1 else 2
            start = last
        }
        if (axis == 1) on().sideways(last.x - start.x) else if (axis == 2) on().pull(last.x - start.x, (last.y - start.y).coerceAtLeast(0f))
        if (axis != 0) change.consume()
    }
    val v = speed.calculateVelocity()
    when {
        axis == 1 -> on().sidewaysEnd(last.x - start.x, if (ended) v.x else 0f)
        axis == 2 -> on().pullEnd((last.y - start.y).coerceAtLeast(0f), if (ended) v.y else 0f)
        ended -> on().tap()
        else -> on().nothing()
    }
}
