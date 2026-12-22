package com.nikopick.zamoled.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nikopick.zamoled.gen.WallpaperSpec

class FavoritesStore(context: Context) {
    private val prefs = context.getSharedPreferences("zamoled", Context.MODE_PRIVATE)

    var keys: Set<String> by mutableStateOf(prefs.getStringSet(KEY, emptySet())?.toSet() ?: emptySet())
        private set

    /** Newest first. [keys] stays the truth; this only says in which order they are shown. */
    private var order: List<String> = FavoriteOrder.merge(prefs.getString(ORDER, "").orEmpty().split('\n').filter { it.isNotBlank() }, keys)

    val specs: List<WallpaperSpec> get() = FavoriteOrder.merge(order, keys).mapNotNull { WallpaperSpec.fromKey(it) }

    fun isFavorite(spec: WallpaperSpec): Boolean = spec.key in keys

    fun toggle(spec: WallpaperSpec) {
        val key = spec.key
        val adding = key !in keys
        keys = if (adding) keys + key else keys - key
        order = if (adding) listOf(key) + order.filter { it != key } else order.filter { it != key }
        prefs.edit().putStringSet(KEY, keys).putString(ORDER, order.joinToString("\n")).apply()
    }

    private companion object {
        const val KEY = "favorites"
        const val ORDER = "favorites_order"
    }
}
