package com.nikopick.zamoled

import com.nikopick.zamoled.gen.Styles
import com.nikopick.zamoled.gen.WallpaperSpec
import com.nikopick.zamoled.ui.VariationTrail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VariationTrailTest {
    private val first = WallpaperSpec(Styles.all.first().id, 1L, paletteId = "ocean", black = 0.5f, text = "hello")

    @Test
    fun shuffleThenBackReturnsTheSamePicture() {
        val trail = VariationTrail()
        val second = trail.next(first, 99L)
        assertEquals(first.copy(seed = 99L), second)
        assertNotEquals(first, second)
        assertEquals(first, trail.back())
        assertNull(trail.back())
    }

    @Test
    fun trailKeepsThirty() {
        val trail = VariationTrail()
        var now = first
        for (i in 2L..41L) now = trail.next(now, i)
        assertEquals(30, trail.keys().size)
        assertEquals(40L, trail.back()!!.seed)
    }

    @Test
    fun trailComesBackFromItsKeys() {
        val trail = VariationTrail()
        trail.next(first, 2L)
        val again = VariationTrail.of(trail.keys())
        assertEquals(first, again.back())
    }
}
