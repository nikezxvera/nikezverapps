package com.nikopick.zamoled

import com.nikopick.zamoled.ui.numberIn
import com.nikopick.zamoled.ui.rollsDown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RollingTest {
    @Test
    fun readsTheNumber() {
        assertEquals(97.0, numberIn("97%")!!, 0.0)
        assertEquals(12.0, numberIn("12 day streak")!!, 0.0)
        assertNull(numberIn("…"))
    }

    @Test
    fun growingRollsUpShrinkingRollsDown() {
        assertFalse(rollsDown("96%", "97%"))
        assertTrue(rollsDown("97%", "96%"))
        assertFalse(rollsDown("9", "10"))
        assertTrue(rollsDown("10", "9"))
    }

    @Test
    fun noNumberRollsUp() {
        assertFalse(rollsDown("…", "97%"))
        assertFalse(rollsDown("97%", "…"))
    }
}
