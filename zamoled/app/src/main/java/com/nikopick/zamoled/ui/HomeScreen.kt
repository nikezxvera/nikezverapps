package com.nikopick.zamoled.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.nikopick.zamoled.data.AUTO_SOURCE_ALL
import com.nikopick.zamoled.data.AUTO_SOURCE_FAVORITES
import com.nikopick.zamoled.data.AutoWallpaper
import com.nikopick.zamoled.data.FavoritesStore
import com.nikopick.zamoled.data.Prefs
import com.nikopick.zamoled.data.Screen
import com.nikopick.zamoled.data.ShareLink
import com.nikopick.zamoled.data.UpdateInfo
import com.nikopick.zamoled.data.Updates
import com.nikopick.zamoled.data.WallpaperTarget
import com.nikopick.zamoled.gen.Category
import com.nikopick.zamoled.gen.Style
import com.nikopick.zamoled.gen.Styles
import com.nikopick.zamoled.gen.WallpaperSpec
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.random.Random

private const val FILTER_ALL = "all"
const val COVER_SEED = -7046029254386353131L + 12345L

/** The feed is finite: this many wallpapers per batch, and New batch brings a fresh one. */
private const val FEED_SIZE = 24
private const val PICKS = 5

enum class HomeTab(val label: String, val icon: ImageVector) {
    EXPLORE("Explore", Ic.explore),
    CATEGORIES("Categories", Ic.categories),
    FAVORITES("Favorites", Ic.heart),
}

/** Where a wallpaper was opened from, so its picture can grow out of that card and go back into it. */
@Stable
class Origin(val slot: String, val rect: Rect?, val corner: Float)

/** Opens a wallpaper from a card. */
typealias OpenWallpaper = (WallpaperSpec, Origin) -> Unit

/** Home state lives above the screens, and its choices are kept when the phone turns. */
@Stable
class HomeState(
    val exploreGrid: LazyGridState,
    val categoryList: LazyListState,
    val favoriteGrid: LazyGridState,
    val ota: OtaState,
    private val kept: Kept,
) {
    var showSettings by kept.showSettings
    var tab by kept.tab
    var filter by kept.filter
    var subcategory by kept.subcategory

    /** When set, the feed shows only this style: its own page of variations. */
    var styleId by kept.styleId
    var searching by mutableStateOf(kept.query.value.isNotEmpty())
    var query by kept.query
    var showAuto by mutableStateOf(false)
    var batch by kept.batch

    /** The card whose picture is out on the whole screen; that card is left empty until it comes back. */
    var openSlot by mutableStateOf<String?>(null)

    fun showStyle(id: String) {
        styleId = id
        searching = false
        query = ""
        tab = HomeTab.EXPLORE
        batch = System.currentTimeMillis()
    }

    fun showCategory(category: Category) {
        filter = category.name
        subcategory = null
        styleId = null
        query = ""
        searching = false
        tab = HomeTab.EXPLORE
    }

    class Kept(tab: String = HomeTab.EXPLORE.name, filter: String = FILTER_ALL, sub: String = "", style: String = "", query: String = "", batch: Long = System.currentTimeMillis(), settings: Boolean = false) {
        val tab = mutableStateOf(HomeTab.valueOf(tab))
        val filter = mutableStateOf(filter)
        val subcategory = mutableStateOf<String?>(sub.ifEmpty { null })
        val styleId = mutableStateOf<String?>(style.ifEmpty { null })
        val query = mutableStateOf(query)
        val batch = mutableLongStateOf(batch)
        val showSettings = mutableStateOf(settings)

        companion object {
            val Saver = listSaver<Kept, String>(
                save = { listOf(it.tab.value.name, it.filter.value, it.subcategory.value.orEmpty(), it.styleId.value.orEmpty(), it.query.value, it.batch.longValue.toString(), it.showSettings.value.toString()) },
                restore = { Kept(it[0], it[1], it[2], it[3], it[4], it[5].toLong(), it[6].toBoolean()) },
            )
        }
    }
}

@Composable
fun rememberHomeState(prefs: Prefs): HomeState {
    val explore = rememberLazyGridState()
    val categories = rememberLazyListState()
    val favorites = rememberLazyGridState()
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val ota = remember { OtaState(context, scope, prefs) }
    val kept = rememberSaveable(saver = HomeState.Kept.Saver) { HomeState.Kept() }
    val state = remember { HomeState(explore, categories, favorites, ota, kept) }
    LaunchedEffect(Unit) { if (prefs.autoUpdate) ota.check() }
    return state
}

/** Styles whose name, world or sub-category contains [query]. */
private fun searchStyles(query: String): List<Style> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    return Styles.all.filter {
        it.name.lowercase().contains(q) || it.category.label.lowercase().contains(q) || Styles.subcategoryOf(it).lowercase().contains(q)
    }
}

/**
 * One batch of wallpapers. A style page shows only that style; a search shows its matches. With
 * no filter every card is a different style, starting with the worlds picked at first launch;
 * inside a category the styles repeat only as often as they have to to fill the batch.
 */
private fun buildSpecs(filter: String, subcategory: String?, batch: Long, styleId: String?, query: String, likes: Set<String>): List<WallpaperSpec> {
    val rnd = Random(batch xor filter.hashCode().toLong() xor subcategory.hashCode().toLong() xor styleId.hashCode().toLong())
    if (styleId != null) return List(FEED_SIZE) { WallpaperSpec(styleId, rnd.nextLong()) }
    if (query.isNotBlank()) {
        val found = searchStyles(query)
        if (found.isEmpty()) return emptyList()
        val per = if (found.size >= 8) 2 else if (found.size >= 4) 3 else 6
        // Each style keeps its own seeds for this batch, so typing another letter never redraws a picture already on screen.
        return found.take(FEED_SIZE).flatMap { style ->
            val own = Random(batch xor style.id.hashCode().toLong())
            List(per) { WallpaperSpec(style.id, own.nextLong()) }
        }
    }
    val styles = if (filter == FILTER_ALL) Styles.all else Styles.of(Category.valueOf(filter), subcategory)
    if (styles.isEmpty()) return emptyList()
    val shuffled = styles.shuffled(rnd)
    // Liked worlds fill the first two thirds of an unfiltered feed; the rest stays a surprise.
    val order = if (filter == FILTER_ALL && likes.isNotEmpty()) {
        val liked = shuffled.filter { it.category.name in likes }.take(FEED_SIZE * 2 / 3)
        (liked + shuffled.filter { it !in liked }).let { mixed -> mixed.take(FEED_SIZE).shuffled(rnd) + mixed.drop(FEED_SIZE) }
    } else {
        shuffled
    }
    val count = if (filter == FILTER_ALL) minOf(FEED_SIZE, order.size) else minOf(FEED_SIZE, maxOf(order.size * 3, 6))
    return List(count) { i -> WallpaperSpec(order[i % order.size].id, rnd.nextLong()) }
}

private fun featuredSpecs(batch: Long): List<WallpaperSpec> {
    val rnd = Random(batch * 31 + 7)
    return Styles.all.shuffled(rnd).take(PICKS).map { WallpaperSpec(it.id, rnd.nextLong()) }
}

private fun surprise() = WallpaperSpec(Styles.all.random().id, Random.nextLong())

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
private fun topInset() = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

/** Remembers where a card is without redrawing anything when it moves. */
private class Place(var at: LayoutCoordinates? = null) {
    fun rect(): Rect? = at?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }
}

/** The shared behaviour of every wallpaper picture: it knows its place, and it is empty while its picture is out. */
@Composable
private fun Modifier.origin(state: HomeState, slot: String, place: Place): Modifier =
    onGloballyPositioned { place.at = it }.graphicsLayer { alpha = if (state.openSlot == slot) 0f else 1f }

/** The dark foot of a picture that carries its name. */
@Composable
private fun Modifier.foot(share: Float): Modifier = drawWithCache {
    val top = size.height * (1f - share)
    val shade = Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000)), startY = top, endY = size.height)
    onDrawWithContent {
        drawContent()
        drawRect(shade, topLeft = androidx.compose.ui.geometry.Offset(0f, top), size = Size(size.width, size.height - top))
    }
}

@Composable
fun HomeScreen(state: HomeState, favorites: FavoritesStore, prefs: Prefs, onOpen: OpenWallpaper) {
    val context = LocalContext.current
    // Back undoes the last narrowing before it leaves the app.
    BackHandler(state.tab != HomeTab.EXPLORE) { state.tab = HomeTab.EXPLORE }
    BackHandler(state.tab == HomeTab.EXPLORE && (state.styleId != null || state.searching)) {
        state.styleId = null
        state.searching = false
        state.query = ""
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Under Settings the pages are still there, but not for a screen reader.
        Column(Modifier.fillMaxSize().then(if (state.showSettings) Modifier.clearAndSetSemantics { } else Modifier)) {
            Box(Modifier.weight(1f).fillMaxWidth().enterPage(state.tab)) {
                when (state.tab) {
                    HomeTab.EXPLORE -> ExploreTab(state, favorites, prefs, onOpen)
                    HomeTab.CATEGORIES -> CategoriesTab(state)
                    HomeTab.FAVORITES -> FavoritesTab(state, favorites, prefs, onOpen)
                }
            }
            NavBar(state.tab, onTab = { state.tab = it })
        }
        AnimatedVisibility(visible = state.showSettings, enter = fadeIn(Motion.rise()), exit = fadeOut(tween(120))) {
            SettingsScreen(state.ota, prefs, onBack = { state.showSettings = false }, onDaily = { state.showAuto = true })
        }
        if (state.showAuto) {
            AutoWallpaperSheet(prefs, favoriteCount = favorites.keys.size, onDismiss = { state.showAuto = false }) { enabled, source, target ->
                prefs.setAuto(enabled, source, target)
                AutoWallpaper.schedule(context, enabled)
            }
        }
    }
}

// ---------- Explore ----------

@Composable
private fun ExploreTab(state: HomeState, favorites: FavoritesStore, prefs: Prefs, onOpen: OpenWallpaper) {
    val scope = rememberCoroutineScope()
    val specs = remember(state.filter, state.subcategory, state.batch, state.styleId, state.query.trim(), prefs.likes) {
        buildSpecs(state.filter, state.subcategory, state.batch, state.styleId, state.query, prefs.likes)
    }
    val focused = state.styleId != null || state.query.isNotBlank()
    val shared = remember(state.query) { ShareLink.parse(state.query) }
    val featured = remember(state.batch) { featuredSpecs(state.batch) }
    val showFeatured = !focused && !state.searching
    val category = if (state.filter == FILTER_ALL) null else Category.valueOf(state.filter)
    val subcategories = remember(state.filter) { category?.let { Styles.subcategories(it) }.orEmpty() }
    val grid = state.exploreGrid
    val top = topInset()
    // Drawing ahead waits for the feed to stop moving, then fills in the rest of the batch quietly.
    LaunchedEffect(grid) { snapshotFlow { grid.isScrollInProgress }.collect { ThumbCache.scrolling = it } }
    LaunchedEffect(specs) {
        delay(700)
        ThumbCache.prefetch(specs)
    }
    // Coming from a category, start at its pictures rather than at the top of the page.
    var shownFilter by remember { mutableStateOf(FILTER_ALL) }
    LaunchedEffect(state.filter) {
        if (state.filter != shownFilter && state.filter != FILTER_ALL && showFeatured) grid.scrollToItem(2)
        shownFilter = state.filter
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(156.dp),
        state = grid,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Column(Modifier.enterOnce("header", 0)) {
                HomeHeader(
                    updateReady = state.ota.showBanner,
                    onBatch = { state.batch = System.currentTimeMillis() },
                    onSearch = {
                        state.searching = !state.searching
                        if (!state.searching) state.query = ""
                    },
                    onSettings = { state.showSettings = true },
                )
                UpdateBanner(state.ota)
                AnimatedVisibility(state.searching, enter = expandVertically(Motion.rise()) + fadeIn(Motion.rise()), exit = shrinkVertically(Motion.switch()) + fadeOut(tween(90))) {
                    SearchPanel(state, prefs, onOpen)
                }
                if (shared != null) MainButton("Open shared wallpaper: ${shared.style.name}", { onOpen(shared, Origin("shared", null, 0f)) }, Modifier.fillMaxWidth().padding(bottom = 16.dp))
                state.styleId?.let { id -> StylePageHeader(Styles.byId(id), onClose = { state.styleId = null }) }
                if (state.query.isNotBlank() && shared == null) {
                    Text(
                        if (specs.isEmpty()) "Nothing matches \"${state.query.trim()}\". Try a world like Space, or a style like Aura." else "${specs.size} wallpapers match",
                        style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }
        }
        if (showFeatured) {
            item(key = "featured", span = { GridItemSpan(maxLineSpan) }, contentType = "featured") {
                Featured(state, featured, onOpen, Modifier.enterOnce("featured", 1))
            }
        }
        if (!focused) item(key = "browse", span = { GridItemSpan(maxLineSpan) }, contentType = "browse") {
            Column(Modifier.bleed(16.dp).enterOnce("browse", 2)) {
                Heading("Browse", Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp))
                TextTabs(listOf(FILTER_ALL to "For you") + Styles.categories.map { it.name to it.label }, state.filter, onSelect = {
                    state.filter = it
                    state.subcategory = null
                    shownFilter = it
                })
                if (subcategories.size > 1 && category != null) {
                    ChipRow(listOf("" to "Everything") + subcategories.map { it to it }, state.subcategory.orEmpty(), { state.subcategory = it.ifEmpty { null } }, Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(14.dp))
            }
        }
        itemsIndexed(specs, key = { _, s -> s.key }, contentType = { _, _ -> "card" }) { i, spec ->
            WallpaperCard(state, spec, i, favorite = spec.key in favorites.keys, onLike = { favorites.toggle(spec) }, onOpen = onOpen)
        }
        if (specs.isNotEmpty()) item(key = "feed-end", span = { GridItemSpan(maxLineSpan) }, contentType = "end") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                QuietButton("New batch", {
                    state.batch = System.currentTimeMillis()
                    scope.launch { grid.scrollToItem(if (showFeatured) 2 else 0) }
                }, Modifier.weight(1f), height = 52.dp)
                QuietButton("Surprise me", { onOpen(surprise(), Origin("surprise", null, 0f)) }, Modifier.weight(1f), height = 52.dp)
            }
        }
    }
}

/** Lets a row inside the padded grid run to both edges of the screen. */
private fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

@Composable
private fun HomeHeader(updateReady: Boolean, onBatch: () -> Unit, onSearch: () -> Unit, onSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val flip = remember { Animatable(0f) }
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Column(Modifier.weight(1f)) {
            Text(greeting(), style = MaterialTheme.typography.bodyMedium, color = Muted, maxLines = 1)
            Wordmark()
        }
        RoundButton(Ic.search, "Search", onSearch, fill = Color.Transparent, tint = Muted, size = 48.dp)
        RoundButton(Ic.tune, if (updateReady) "Settings, an update is ready" else "Settings", onSettings, fill = Color.Transparent, tint = Muted, size = 48.dp, dot = updateReady)
        Spacer(Modifier.width(4.dp))
        RoundButton(
            Ic.shuffle, "New batch",
            onClick = {
                onBatch()
                scope.launch {
                    flip.snapTo(flip.targetValue % 360f)
                    flip.animateTo(flip.value + 180f, tween(300, easing = Motion.Ease))
                }
            },
            fill = Tonal, tint = Teal, iconModifier = Modifier.graphicsLayer { rotationX = flip.value },
        )
    }
}

/** The search box, which also takes a pasted share link. Before anything is typed it offers what you saw lately and a surprise. */
@Composable
private fun SearchPanel(state: HomeState, prefs: Prefs, onOpen: OpenWallpaper) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (state.query.isEmpty()) runCatching { focus.requestFocus() } }
    Column(Modifier.padding(bottom = 16.dp)) {
        Field(
            state.query,
            { state.query = it; state.styleId = null },
            hint = "A style, a world, or a shared link",
            label = "Search styles and worlds, or paste a shared link",
            modifier = Modifier.focusRequester(focus),
            onClear = { state.searching = false; state.query = "" },
        )
        if (state.query.isBlank()) {
            QuietButton("Surprise me", { onOpen(surprise(), Origin("surprise", null, 0f)) }, Modifier.padding(top = 12.dp))
            Recents(state, prefs, onOpen, Modifier.padding(top = 20.dp), "search")
        }
    }
}

/** Our text field: black, one line, 52 dp, a thin edge. */
@Composable
fun Field(value: String, onValue: (String) -> Unit, hint: String, label: String, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null, onClear: (() -> Unit)? = null) {
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
        cursorBrush = SolidColor(Teal),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke(); defaultKeyboardAction(androidx.compose.ui.text.input.ImeAction.Done) }),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).border(1.dp, Color(0xFF6B6B76), ButtonShape).background(Color.Black, ButtonShape).padding(start = 16.dp, end = if (onClear != null) 2.dp else 16.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
                if (onClear != null) RoundButton(Ic.close, "Close search", onClear, fill = Color.Transparent, tint = Muted, size = 48.dp)
            }
        },
    )
}

/** The heading of a style's own page. */
@Composable
private fun StylePageHeader(style: Style, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).background(Panel, CardShape).padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Heading(style.name)
            Text("${style.category.label}. Every card is a different variation.", style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        RoundButton(Ic.close, "Leave this style", onClose, fill = Color.Transparent, size = 48.dp)
    }
}

/** Wallpapers opened lately, newest first, so one scrolled past is not lost. */
@Composable
private fun Recents(state: HomeState, prefs: Prefs, onOpen: OpenWallpaper, modifier: Modifier = Modifier, where: String) {
    val specs = remember(prefs.history) { prefs.history.mapNotNull { WallpaperSpec.fromKey(it) } }
    if (specs.isEmpty()) return
    Column(modifier) {
        Heading("Recently viewed", Modifier.padding(bottom = 12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.bleed(16.dp)) {
            items(specs, key = { it.key }) { spec ->
                val bitmap by rememberThumbnail(spec)
                val slot = "recent-$where:${spec.key}"
                val place = remember { Place() }
                val shape = RoundedCornerShape(18.dp)
                Box(
                    Modifier
                        .origin(state, slot, place)
                        .size(84.dp, (84 / Screen.aspect).dp)
                        .tap(shape, "Open") { onOpen(spec, Origin(slot, place.rect(), 18f)) }
                        .background(Panel),
                ) {
                    ThumbImage(bitmap, spec.style.name, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().border(1.dp, Edge, shape))
                }
            }
        }
    }
}

/** Settings for the wallpaper that changes by itself once a day. */
@Composable
private fun AutoWallpaperSheet(prefs: Prefs, favoriteCount: Int, onDismiss: () -> Unit, onChange: (Boolean, String, WallpaperTarget) -> Unit) {
    PageSheet("Daily wallpaper", onDismiss) { _ ->
        LazyColumn(contentPadding = PaddingValues(bottom = 20.dp + bottomInset())) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    SwitchRow("Change it every day", "A new wallpaper about once a day, set in the background.", prefs.autoEnabled, { onChange(it, prefs.autoSource, prefs.autoTarget) })
                    Text("After restarting your phone, open Zamoled once to keep this going.", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    Heading("Pick from", Modifier.padding(top = 20.dp, bottom = 12.dp))
                }
                val sources = listOf(AUTO_SOURCE_ALL to "Everything", AUTO_SOURCE_FAVORITES to "Favorites ($favoriteCount)") + Styles.categories.map { it.name to it.label }
                ChipRow(sources, prefs.autoSource, { onChange(prefs.autoEnabled, it, prefs.autoTarget) }, padding = 20.dp)
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Heading("Set on", Modifier.padding(top = 20.dp, bottom = 12.dp))
                    Segments(listOf("Home", "Lock", "Both"), prefs.autoTarget.ordinal, { onChange(prefs.autoEnabled, prefs.autoSource, WallpaperTarget.entries[it]) })
                    Text(
                        "Android decides the exact time, usually while the phone is idle. Favorites uses everything while you have none saved.",
                        style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateBanner(ota: OtaState) {
    // Keep the last value so the exit animation still has text to show.
    var shown by remember { mutableStateOf<UpdateInfo?>(null) }
    if (ota.info != null) shown = ota.info
    AnimatedVisibility(visible = ota.showBanner, enter = expandVertically(Motion.rise()) + fadeIn(Motion.rise()), exit = shrinkVertically(Motion.switch()) + fadeOut(tween(90))) {
        val info = shown ?: return@AnimatedVisibility
        PanelCard(Modifier.padding(bottom = 20.dp)) {
            Meta("${Updates.installedVersion} to ${info.version}", color = Teal)
            Heading("A new version is ready")
            Text(ota.progress ?: ota.message ?: "Install updates the app in place. Your favorites stay.", style = MaterialTheme.typography.bodyLarge, color = Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 14.dp)) {
                MainButton(if (ota.installing) "Installing…" else "Install" + if (info.size > 0) " %.1f MB".format(info.size / 1_048_576f) else "", { ota.download() }, enabled = !ota.installing)
                QuietButton("Not now", { ota.dismissed = true }, height = 52.dp)
            }
        }
    }
}

@Composable
private fun Featured(state: HomeState, specs: List<WallpaperSpec>, onOpen: OpenWallpaper, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { specs.size }
    val at by remember { derivedStateOf { pager.currentPage + 1 } }
    Column(modifier.bleed(16.dp).padding(bottom = 26.dp)) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            Heading("Today's picks", Modifier.weight(1f))
            Meta("$at of ${specs.size}")
        }
        HorizontalPager(
            state = pager,
            pageSize = PageSize.Fixed(290.dp),
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(horizontal = 16.dp),
            snapPosition = SnapPosition.Center,
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 324f)),
            key = { specs[it].key },
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val spec = specs[page]
            val bitmap by rememberThumbnail(spec, ThumbCache.LARGE)
            val off by pixelsOff(spec, bitmap)
            val slot = "pick:${spec.key}"
            val place = remember { Place() }
            Box(
                Modifier
                    .origin(state, slot, place)
                    .fillMaxWidth()
                    .height(420.dp)
                    .tap(CardShape, "Open", pressed = 0.97f) { onOpen(spec, Origin(slot, place.rect(), 28f)) }
                    .background(Panel),
                contentAlignment = Alignment.BottomStart,
            ) {
                ThumbImage(bitmap, null, Modifier.fillMaxSize().foot(0.34f))
                Box(Modifier.fillMaxSize().border(1.dp, Edge, CardShape))
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Text(spec.style.name, style = MaterialTheme.typography.headlineLarge, color = Ink)
                    Meta(off?.let { "$it% pixels off" } ?: spec.style.category.label, color = Color(0xFFD6D6DC))
                }
            }
        }
    }
}

/** The share of pixels an OLED panel switches off, worked out once per wallpaper in the background. */
@Composable
private fun pixelsOff(spec: WallpaperSpec, bitmap: android.graphics.Bitmap?) =
    produceState<Int?>(PixelsOff.peek(spec.key), bitmap, spec.key) { if (value == null && bitmap != null) value = PixelsOff.of(spec.key, bitmap) }

@Composable
private fun WallpaperCard(state: HomeState, spec: WallpaperSpec, index: Int, favorite: Boolean, onLike: () -> Unit, onOpen: OpenWallpaper) {
    val bitmap by rememberThumbnail(spec)
    val off by pixelsOff(spec, bitmap)
    val slot = "feed:${spec.key}"
    val place = remember { Place() }
    Column(Modifier.enterOnce(spec.key, index).padding(bottom = 18.dp)) {
        Box(
            Modifier
                .origin(state, slot, place)
                .fillMaxWidth()
                .height(252.dp)
                .tap(TileShape, "Open", pressed = 0.97f) { onOpen(spec, Origin(slot, place.rect(), 24f)) }
                .background(Panel),
        ) {
            ThumbImage(bitmap, "${spec.style.name} wallpaper", Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().border(1.dp, Edge, TileShape))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, top = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(spec.style.name, style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Meta(off?.let { "$it% off" } ?: " ", maxLines = 1)
            }
            Heart(favorite, spec.style.name, onLike)
        }
    }
}

/** The heart. It fills in teal; nothing bounces. */
@Composable
fun Heart(on: Boolean, name: String, onChange: () -> Unit, modifier: Modifier = Modifier, fill: Color = Color.Transparent, size: Dp = 48.dp, idle: Color = Muted) {
    val source = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .pressScale(source, 0.86f)
            .clip(CircleShape)
            .toggleable(on, source, androidx.compose.material3.ripple(), role = Role.Switch) { onChange() }
            .background(fill)
            .semantics { contentDescription = "Favorite $name" },
    ) {
        Icon(if (on) Ic.heartFull else Ic.heart, contentDescription = null, tint = if (on) Teal else idle, modifier = Modifier.size(24.dp))
    }
}

// ---------- Categories ----------

@Composable
private fun CategoriesTab(state: HomeState) {
    LazyColumn(
        state = state.categoryList,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset() + 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "title") { PageTitle("Categories", Modifier.padding(bottom = 4.dp)) }
        itemsIndexed(Styles.categories, key = { _, c -> c.name }) { i, category ->
            CategoryRow(category, i) { state.showCategory(category) }
        }
    }
}

@Composable
private fun CategoryRow(category: Category, index: Int, onClick: () -> Unit) {
    val styles = remember(category) { Styles.of(category) }
    // A fixed seed that was checked on every world's first style, so no card comes up nearly empty.
    val sample = remember(category) { WallpaperSpec(styles[0].id, COVER_SEED) }
    val bitmap by rememberThumbnail(sample)
    Box(
        Modifier
            .enterOnce("cat-${category.name}", index)
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .tap(CardShape, "Browse", pressed = 0.97f, onClick = onClick)
            .background(Panel)
            .semantics(mergeDescendants = true) { contentDescription = "${category.label}, ${styles.size} styles" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.matchParentSize().drawWithCache {
                val fade = Brush.horizontalGradient(0.42f to Panel, 0.78f to Color.Transparent)
                onDrawWithContent {
                    drawContent()
                    drawRect(fade)
                }
            },
            contentAlignment = Alignment.CenterEnd,
        ) {
            ThumbImage(bitmap, null, Modifier.fillMaxWidth(0.6f).fillMaxHeight())
        }
        Text(category.label, style = MaterialTheme.typography.headlineSmall, color = Ink, modifier = Modifier.fillMaxWidth(0.62f).padding(start = 20.dp, top = 12.dp, bottom = 12.dp))
    }
}

// ---------- Favorites ----------

@Composable
private fun FavoritesTab(state: HomeState, favorites: FavoritesStore, prefs: Prefs, onOpen: OpenWallpaper) {
    val specs = remember(favorites.keys) { favorites.specs }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(156.dp),
        state = state.favoriteGrid,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset() + 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) { PageTitle("Favorites", Modifier.padding(bottom = 4.dp)) }
        if (specs.isEmpty()) item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
            PanelCard(padding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
                Heading("No favorites yet")
                Text("Tap the heart on any wallpaper and it stays here.", style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
                MainButton("Find one to keep", { state.tab = HomeTab.EXPLORE })
            }
        }
        itemsIndexed(specs, key = { _, s -> s.key }) { i, spec ->
            val bitmap by rememberThumbnail(spec)
            val slot = "fav:${spec.key}"
            val place = remember { Place() }
            Box(
                Modifier
                    .animateItem(fadeInSpec = null, placementSpec = Motion.switch(), fadeOutSpec = tween(90))
                    .enterOnce("fav-${spec.key}", i)
                    .origin(state, slot, place)
                    .fillMaxWidth()
                    .height(300.dp)
                    .tap(TileShape, "Open", pressed = 0.97f) { onOpen(spec, Origin(slot, place.rect(), 24f)) }
                    .background(Panel),
                contentAlignment = Alignment.BottomStart,
            ) {
                ThumbImage(bitmap, null, Modifier.fillMaxSize().foot(0.28f))
                Text(spec.style.name, style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
            }
        }
        if (prefs.history.isNotEmpty()) item(key = "recent", span = { GridItemSpan(maxLineSpan) }) { Recents(state, prefs, onOpen, Modifier.padding(top = 14.dp), "fav") }
    }
}

/** Share of pixels that are pure black per wallpaper, cached so scrolling back is free. */
object PixelsOff {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun peek(key: String): Int? = cache[key]

    suspend fun of(key: String, bmp: android.graphics.Bitmap): Int = cache[key] ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        (com.nikopick.zamoled.gen.Renderer.blackRatio(bmp) * 100).toInt().coerceIn(0, 100)
    }.also { cache[key] = it }
}
