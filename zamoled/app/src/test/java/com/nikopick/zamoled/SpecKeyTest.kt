package com.nikopick.zamoled

import com.nikopick.zamoled.gen.Styles
import com.nikopick.zamoled.gen.WallpaperSpec
import com.nikopick.zamoled.gen.WordsOver
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecKeyTest {
    private val style = Styles.all.first().id

    @Test
    fun specSurvivesItsKey() {
        val spec = WallpaperSpec(
            styleId = style, seed = -7046029254386353131L, paletteId = "ocean", density = 1.35f, layoutId = "grid",
            black = 0.85f, text = "Slow is fine", safe = true, white = true, align = 2, vpos = 0, zone = 2, over = true,
        )
        assertEquals(spec, WallpaperSpec.fromKey(spec.key))
    }

    @Test
    fun plainSpecSurvivesItsKey() {
        val spec = WallpaperSpec(style, 42L)
        assertEquals(spec, WallpaperSpec.fromKey(spec.key))
    }

    @Test
    fun wordsSavedBeforeTheyCouldGoOverAPictureStayHidden() {
        assertEquals(false, WallpaperSpec.fromKey("$style|42|auto|1.0|auto|0.0|left over|sp1")!!.over)
    }

    @Test
    fun wordsWrapAtTheEdge() {
        assertEquals(listOf("slow is", "fine"), WordsOver.wrap("slow is  fine", 7f) { it.length.toFloat() })
        assertEquals(listOf("a", "extraordinary", "b"), WordsOver.wrap("a extraordinary b", 7f) { it.length.toFloat() })
    }
}
