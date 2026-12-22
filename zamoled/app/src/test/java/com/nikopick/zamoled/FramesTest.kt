package com.nikopick.zamoled

import com.nikopick.zamoled.data.Frames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FramesTest {
    @Test
    fun oneShortLinePerScreen() = assertEquals("home 1240, slow 61 (4.9%)", Frames.line("home", 1240, 61))

    @Test
    fun aGlanceSaysNothing() = assertNull(Frames.line("home", 59, 3))
}
