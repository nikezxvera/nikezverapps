package com.nikopick.zamoled.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Work that must finish even when the screen that started it has gone: saving a picture, setting a wallpaper. A screen's
 * own scope stops with the screen, which is how a wallpaper could be left half set.
 */
object AppScope {
    val io: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
