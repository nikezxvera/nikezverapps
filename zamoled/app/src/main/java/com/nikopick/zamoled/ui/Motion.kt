package com.nikopick.zamoled.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * The trio's movement. Everything settles without a wobble, and only position, size and opacity move. With "Remove
 * animations" on, the system makes all of it instant.
 */
object Motion {
    val Ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    /** A choice moving from one option to another. */
    fun <T> switch(): FiniteAnimationSpec<T> = tween(160, easing = Ease)

    /** A page or a row arriving. */
    fun <T> rise(): FiniteAnimationSpec<T> = tween(200, easing = Ease)

    /** Critically damped, [rate] per second: 24 opens a picture, 26 closes it, 30 closes a sheet. */
    fun settle(rate: Float = 26f): SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = rate * rate, visibilityThreshold = 0.0005f)
}

fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** Whatever is touched gives a little: 90 ms down, 120 ms back. */
@Composable
fun Modifier.pressScale(interaction: InteractionSource, pressed: Float = 0.94f): Modifier {
    val isPressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(if (isPressed) pressed else 1f, tween(if (isPressed) 90 else 120, easing = Motion.Ease), label = "press")
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

private object SeenItems {
    val keys = HashSet<String>()
}

/** Rises and fades in the first time [key] is shown. The first five follow each other by 20 ms; anything further down is just there. */
@Composable
fun Modifier.enterOnce(key: String, index: Int): Modifier {
    val seen = remember(key) { index > 7 || key in SeenItems.keys }
    val progress = remember(key) { Animatable(if (seen) 1f else 0f) }
    LaunchedEffect(key) {
        SeenItems.keys += key
        if (!seen) progress.animateTo(1f, tween(200, delayMillis = minOf(index, 5) * 20, easing = Motion.Ease))
    }
    return riseBy { progress.value }
}

/** A page that comes in as a whole each time [page] changes. */
@Composable
fun Modifier.enterPage(page: Any): Modifier {
    val progress = remember(page) { Animatable(0f) }
    LaunchedEffect(page) { progress.animateTo(1f, Motion.rise()) }
    return riseBy { progress.value }
}

@Composable
private fun Modifier.riseBy(progress: () -> Float): Modifier {
    val rise = with(LocalDensity.current) { 6.dp.toPx() }
    return graphicsLayer {
        val p = progress()
        alpha = p
        translationY = (1f - p) * rise
    }
}

/** One clock for every loading card, and it only ticks while at least one of them is on screen. */
private object ShimmerClock {
    var waiting by mutableIntStateOf(0)
    var x by mutableFloatStateOf(0f)
}

/** Runs the loading clock. One of these at the root of the app is enough. */
@Composable
fun ShimmerDriver() {
    if (ShimmerClock.waiting == 0) return
    LaunchedEffect(Unit) {
        Animatable(-500f).animateTo(1300f, infiniteRepeatable(tween(1400, easing = LinearEasing))) { ShimmerClock.x = value }
    }
}

@Composable
fun Modifier.shimmer(): Modifier {
    androidx.compose.runtime.DisposableEffect(Unit) {
        ShimmerClock.waiting++
        onDispose { ShimmerClock.waiting-- }
    }
    val base = Well
    val highlight = Color(0xFF2A2A32)
    val colors = remember { listOf(base, highlight, base) }
    return drawBehind {
        val x = ShimmerClock.x
        drawRect(Brush.linearGradient(colors, start = Offset(x, 0f), end = Offset(x + 500f, 500f)))
    }
}
