package com.nikopick.zamoled.data

/**
 * The order favourites are shown in, newest first. The saved set stays the truth: a key that is only in the order list is
 * ignored, and a favourite saved before the order was kept goes after the ordered ones.
 */
object FavoriteOrder {
    fun merge(ordered: List<String>, saved: Set<String>): List<String> {
        val known = ordered.distinct().filter { it in saved }
        return known + (saved - known.toSet()).sorted()
    }
}
