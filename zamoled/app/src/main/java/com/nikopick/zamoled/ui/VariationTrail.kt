package com.nikopick.zamoled.ui

import com.nikopick.zamoled.gen.WallpaperSpec

/** The pictures you have already passed on one wallpaper, so going back shows exactly the same one. */
class VariationTrail(private val max: Int = 30) {
    private val passed = ArrayDeque<WallpaperSpec>()

    val previous: WallpaperSpec? get() = passed.lastOrNull()

    /** Leaves [now] on the trail and returns the same recipe with a new [seed]. */
    fun next(now: WallpaperSpec, seed: Long): WallpaperSpec {
        passed.addLast(now)
        while (passed.size > max) passed.removeFirst()
        return now.copy(seed = seed)
    }

    fun back(): WallpaperSpec? = passed.removeLastOrNull()

    /** Oldest first, for keeping the trail through a rotation. */
    fun keys(): List<String> = passed.map { it.key }

    companion object {
        fun of(keys: List<String>): VariationTrail = VariationTrail().apply {
            keys.mapNotNullTo(passed) { WallpaperSpec.fromKey(it) }
        }
    }
}
