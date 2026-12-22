package com.nikopick.zamoled.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.nikopick.zamoled.data.FavoritesStore
import com.nikopick.zamoled.data.Frames
import com.nikopick.zamoled.data.Prefs
import com.nikopick.zamoled.gen.WallpaperSpec

/** Home stays alive under an open wallpaper, so closing it shows the same place with the same pictures. */
@Composable
fun ZamoledApp(linkedKey: String? = null, onLinkShown: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites = remember { FavoritesStore(context.applicationContext) }
    val prefs = remember { Prefs(context.applicationContext) }
    val home = rememberHomeState(prefs)
    // "slot|key" of the open wallpaper: kept through a rotation, when the card it came from may have moved.
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    // One number per opening, so what a wallpaper screen remembers comes back after a rotation and never leaks into the next one.
    var opening by rememberSaveable { mutableIntStateOf(0) }
    var flight by remember { mutableStateOf<Flight?>(null) }

    fun open(spec: WallpaperSpec, origin: Origin) {
        if (openKey != null) return
        prefs.remember(spec)
        home.openSlot = origin.slot
        flight = Flight(scope, origin, shown = false)
        opening++
        openKey = spec.key
    }

    // A shared link opens its wallpaper straight away, whatever screen the app was on.
    LaunchedEffect(linkedKey) {
        if (linkedKey != null) {
            openKey = null
            WallpaperSpec.fromKey(linkedKey)?.let { open(it, Origin("link", null, 0f)) }
            onLinkShown()
        }
    }

    if (!prefs.onboarded && linkedKey == null && openKey == null) {
        OnboardingScreen(onDone = { prefs.finishOnboarding(it) })
        return
    }

    LaunchedEffect(openKey, home.showSettings, home.tab) {
        Frames.screen(if (openKey != null) "wallpaper" else if (home.showSettings) "settings" else home.tab.name.lowercase())
    }

    ShimmerDriver()
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val shown = openKey
        Box(
            Modifier
                .fillMaxSize()
                // nothing under a full-screen picture is drawn, or read out
                .drawWithContent { if (flight?.covers != true || openKey == null) drawContent() }
                .then(if (shown != null) Modifier.clearAndSetSemantics { } else Modifier),
        ) {
            HomeScreen(home, favorites, prefs, ::open)
        }
        val spec = remember(shown) { shown?.let { WallpaperSpec.fromKey(it) } }
        if (shown != null && spec != null) {
            val f = flight ?: Flight(scope, Origin("restored", null, 0f), shown = true).also { flight = it }
            key(opening) {
                DetailScreen(
                    initial = spec,
                    flight = f,
                    favorites = favorites,
                    onClosed = {
                        openKey = null
                        home.openSlot = null
                        flight = null
                    },
                    onMoreLikeThis = { home.showStyle(it) },
                )
            }
        }
    }
}
