package com.nikopick.zamoled

import com.nikopick.zamoled.data.FavoriteOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteOrderTest {
    @Test
    fun oldFavouritesKeepWorking() {
        val saved = setOf("b", "a", "c")
        assertEquals(saved, FavoriteOrder.merge(emptyList(), saved).toSet())
        assertEquals(3, FavoriteOrder.merge(emptyList(), saved).size)
    }

    @Test
    fun newFavouriteComesFirst() {
        assertEquals(listOf("new", "a", "b"), FavoriteOrder.merge(listOf("new"), setOf("a", "b", "new")))
        assertEquals(listOf("y", "x", "a"), FavoriteOrder.merge(listOf("y", "x"), setOf("a", "x", "y")))
    }

    @Test
    fun removedFavouriteDisappears() {
        assertEquals(listOf("a"), FavoriteOrder.merge(listOf("gone", "a"), setOf("a")))
    }

    @Test
    fun repeatedKeyIsListedOnce() {
        assertEquals(listOf("a", "b"), FavoriteOrder.merge(listOf("a", "a", "b"), setOf("a", "b")))
    }
}
