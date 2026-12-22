package com.nikopick.zamoled

import com.nikopick.zamoled.ui.settle
import org.junit.Assert.assertEquals
import org.junit.Test

class PagerTest {
    @Test
    fun smallDragStays() {
        assertEquals(0, settle(-60f, 0f, 400f))
        assertEquals(0, settle(60f, -20f, 400f))
        assertEquals(0, settle(0f, 0f, 400f))
    }

    @Test
    fun fortyPercentTurnsThePage() {
        assertEquals(1, settle(-160f, 0f, 400f))
        assertEquals(-1, settle(160f, 0f, 400f))
    }

    @Test
    fun shortFastFlickTurnsThePage() {
        assertEquals(1, settle(-20f, -700f, 400f))
        assertEquals(-1, settle(20f, 700f, 400f))
    }

    @Test
    fun flickBackAgainstTheDragStays() {
        assertEquals(0, settle(-200f, 600f, 400f))
        assertEquals(0, settle(200f, -600f, 400f))
    }
}
