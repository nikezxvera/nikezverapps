package com.nikopick.zamoled.ui

import kotlin.math.abs

/** Past this share of the width, letting go turns the page. */
private const val TURN_AT = 0.32f

/** Faster than this, in dp per second, a short flick turns the page. */
const val FLICK_DP = 450f

/**
 * Where a sideways drag ends: 1 for the next picture (dragged left), -1 for the previous one, 0 to stay. All three values are
 * in the same unit. A flick back against the drag means "never mind".
 */
fun settle(offset: Float, velocity: Float, width: Float, flick: Float = FLICK_DP): Int {
    if (offset == 0f || width <= 0f) return 0
    val way = if (offset < 0f) 1 else -1
    val along = if (offset < 0f) -velocity else velocity
    return when {
        along <= -flick -> 0
        along >= flick -> way
        abs(offset) > width * TURN_AT -> way
        else -> 0
    }
}
