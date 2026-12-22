package com.nikopick.zamoled.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nikopick.zamoled.data.Resolution
import com.nikopick.zamoled.data.WallpaperTarget
import com.nikopick.zamoled.gen.DoodleLayout
import com.nikopick.zamoled.gen.Palettes
import com.nikopick.zamoled.gen.Styles
import com.nikopick.zamoled.gen.WallpaperSpec
import com.nikopick.zamoled.gen.Zones
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private const val WORDS_MAX = 80
private val BLACKS = listOf("Off" to 0f, "Soft" to 0.25f, "Deep" to 0.5f, "Pure" to 0.85f)
private val DETAILS = listOf("Minimal" to 0.6f, "Normal" to 1f, "Rich" to 1.4f, "Dense" to 1.8f)
private val IDEAS = listOf("Slow is fine", "Stay curious", "Go outside")

private fun near(options: List<Pair<String, Float>>, value: Float) = options.indexOfFirst { abs(it.second - value) < 0.04f }

/** Everything that can be changed about a wallpaper, in five short tabs. The picture above follows each change at once. */
@Composable
fun ColumnScope.CustomizeTabs(
    spec: WallpaperSpec, onSpec: (WallpaperSpec) -> Unit,
    resolution: Resolution, onResolution: (Resolution) -> Unit,
    preview: Preview, onPreview: (Preview) -> Unit,
    onShare: () -> Unit, onMore: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf("Design") }
    TextTabs(listOf("Design", "Color", "Tune", "Words", "More").map { it to it }, tab, { tab = it }, padding = 20.dp, gap = 22.dp, wide = true)
    Divider()
    Box(Modifier.weight(1f, fill = false).fillMaxWidth().enterPage(tab)) {
        // Each tab starts at its own top.
        val scroll = remember(tab) { androidx.compose.foundation.ScrollState(0) }
        Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(bottom = 20.dp + bottomInset())) {
            when (tab) {
                "Design" -> DesignTab(spec, onSpec)
                "Color" -> ColorTab(spec, onSpec)
                "Tune" -> TuneTab(spec, onSpec)
                "Words" -> WordsTab(spec, onSpec)
                else -> MoreTab(resolution, onResolution, preview, onPreview, onShare, onMore)
            }
        }
    }
}

@Composable
private fun DesignTab(spec: WallpaperSpec, onSpec: (WallpaperSpec) -> Unit) {
    val designs = remember(spec.style.category) { Styles.designsOf(spec.style.category) }
    val first = remember { designs.indexOfFirst { it.id == spec.styleId }.coerceAtLeast(0) }
    LazyRow(
        state = rememberLazyListState(first),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        modifier = Modifier.padding(top = 18.dp).selectableGroup(),
    ) {
        items(designs, key = { it.id }) { style ->
            val on = style.id == spec.styleId
            // Each card shows exactly what a tap on it gives, in the colours you have now.
            val offer = if (on) spec else remember(style.id, spec.paletteId) { WallpaperSpec(style.id, COVER_SEED, spec.paletteId) }
            val bitmap by rememberThumbnail(offer, ThumbCache.MINI)
            val edge by animateFloatAsState(if (on) 1f else 0f, Motion.switch(), label = "design")
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(112.dp, 220.dp)
                    .pressScale(source)
                    .clip(TileShape)
                    .selectable(on, source, androidx.compose.material3.ripple(), role = Role.RadioButton) {
                        if (!on) onSpec(spec.copy(styleId = style.id, seed = offer.seed, layoutId = if (style.arrangements?.any { it.id == spec.layoutId } == true) spec.layoutId else "auto"))
                    }
                    .background(Panel)
                    .semantics { contentDescription = style.name },
            ) {
                ThumbImage(bitmap, null, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = edge }.border(3.dp, Teal, TileShape))
            }
        }
    }
    // Arrangement only changes styles that lay things out across the page: Doodle and Lab, and the Christmas styles.
    val arrangements = spec.style.arrangements ?: return
    Label("Arrangement", Modifier.padding(start = 20.dp, top = 18.dp))
    ChipRow(
        arrangements.map { it.id to spec.style.arrangementLabel(it) }, spec.layoutId, { onSpec(spec.copy(layoutId = it)) }, padding = 20.dp,
        lead = { id, ink -> LayoutGlyph(DoodleLayout.byId(id), ink) },
    )
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = Ink, modifier = modifier.padding(bottom = 10.dp))
}

@Composable
private fun ColorTab(spec: WallpaperSpec, onSpec: (WallpaperSpec) -> Unit) = Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
    if (!spec.style.usesPalette) {
        Text("This design has its own fixed colors", style = MaterialTheme.typography.bodyLarge, color = Muted)
        return@Column
    }
    Text("Every shade moves together, black stays black", style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(bottom = 14.dp))
    val choices = listOf(null) + Palettes.choicesFor(spec.style)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.selectableGroup()) {
        choices.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { p ->
                    val id = p?.id ?: "auto"
                    val on = spec.paletteId == id
                    val dot by animateFloatAsState(if (on) 1f else 0f, Motion.switch(), label = "palette")
                    val shades = remember(p) { p?.colors?.map { Color(it) } ?: listOf(Teal) }
                    val source = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(68.dp)
                            .pressScale(source)
                            .clip(TileShape)
                            .selectable(on, source, androidx.compose.material3.ripple(), role = Role.RadioButton) { onSpec(spec.copy(paletteId = id)) }
                            .semantics { contentDescription = p?.name ?: "As drawn" }
                            .drawBehind {
                                val band = size.width / shades.size
                                shades.forEachIndexed { i, c -> drawRect(c, Offset(band * i, 0f), Size(band + 1f, size.height)) }
                                if (dot > 0f) drawCircle(Color.Black, 8.dp.toPx() * dot)
                            },
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Meta(if (spec.paletteId == "auto") "As drawn: ${spec.palette.name}" else spec.palette.name, Modifier.padding(top = 14.dp))
}

@Composable
private fun TuneTab(spec: WallpaperSpec, onSpec: (WallpaperSpec) -> Unit) = Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
    Label("Black")
    Segments(BLACKS.map { it.first }, near(BLACKS, spec.black), { onSpec(spec.copy(black = BLACKS[it].second)) })
    Divider(Modifier.padding(top = 18.dp))
    val built = spec.style.widgetSafe
    var room by rememberSaveable { mutableIntStateOf(if (spec.zone > 0) spec.zone else 1) }
    SwitchRow("Make room for Purrcast", "Keeps your weather widget easy to read", spec.zone > 0, { on ->
        // Room for the widget means both: the art starts lower, and what is behind the widget is quiet.
        onSpec(spec.copy(zone = if (on) room else 0, safe = on && !built))
    })
    if (spec.zone > 0) {
        Segments(Zones.NAMES.drop(1), spec.zone - 1, { room = it + 1; onSpec(spec.copy(zone = it + 1)) }, Modifier.padding(bottom = 12.dp))
    }
    Divider()
    SwitchRow(
        "Start below the clock", if (built) "This design already keeps clear of the clock" else "Keeps the picture under your clock and weather",
        built || spec.safe, { onSpec(spec.copy(safe = it)) }, enabled = !built,
    )
    Divider()
    Label("Detail", Modifier.padding(top = 18.dp))
    if (spec.style.usesDetail) {
        Segments(DETAILS.map { it.first }, near(DETAILS, spec.density), { onSpec(spec.copy(density = DETAILS[it].second)) })
    } else {
        Text("This design has a fixed amount of detail", style = MaterialTheme.typography.bodyLarge, color = Muted)
    }
    Label("Fine tune", Modifier.padding(top = 22.dp))
    Fine("Black", spec.black, 0f..1f, { if (it < 0.03f) "Off" else "${(it * 100).roundToInt()}%" }) { onSpec(spec.copy(black = (it * 20).roundToInt() / 20f)) }
    if (spec.style.usesDetail) Fine("Detail", spec.density, 0.4f..1.8f, { "%.1f×".format(it) }) { onSpec(spec.copy(density = (it * 10).roundToInt() / 10f)) }
}

/** A slider with its name and its value. The picture is drawn again when you let go. */
@Composable
private fun Fine(name: String, value: Float, range: ClosedFloatingPointRange<Float>, text: (Float) -> String, onDone: (Float) -> Unit) {
    var now by remember(value) { mutableFloatStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.heightIn(min = 52.dp)) {
        Text(name, style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.width(56.dp))
        Slider(
            now, { now = it }, valueRange = range, onValueChangeFinished = { onDone(now) },
            colors = SliderDefaults.colors(thumbColor = Teal, activeTrackColor = Teal, inactiveTrackColor = Color(0xFF33333B)),
            modifier = Modifier.weight(1f).semantics { contentDescription = "$name, fine"; stateDescription = text(now) },
        )
        Meta(text(now), Modifier.width(52.dp), color = Ink, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordsTab(spec: WallpaperSpec, onSpec: (WallpaperSpec) -> Unit) = Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
    val own = spec.style.usesText
    var words by rememberSaveable(spec.styleId) { mutableStateOf(if (own || spec.over) spec.text else "") }
    val current by rememberUpdatedState(spec)
    // The picture follows a short pause, not every letter.
    LaunchedEffect(words) {
        val typed = words.trim()
        val shown = if (own || current.over) current.text else ""
        if (typed == shown) return@LaunchedEffect
        delay(350)
        onSpec(current.copy(text = typed, over = !own && typed.isNotEmpty()))
    }
    Text("Words on your wallpaper", style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(bottom = 6.dp))
    Field(words, { words = it.take(WORDS_MAX).replace('|', ' ').replace('\n', ' ') }, hint = if (own) "Empty lets the design choose" else "Type anything", label = "Words on your wallpaper")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 14.dp)) {
        IDEAS.forEach { QuietButton(it, { words = it }) }
        if (words.isNotEmpty()) QuietButton("Clear", { words = "" })
    }
    if (!own && words.isEmpty()) return@Column
    Label("Place", Modifier.padding(top = 20.dp))
    Segments(listOf("Left", "Center", "Right"), spec.align, { onSpec(spec.copy(align = it)) })
    Segments(listOf("Top", "Middle", "Bottom"), spec.vpos, { onSpec(spec.copy(vpos = it)) }, Modifier.padding(top = 10.dp))
    if (own) {
        Label("Key word", Modifier.padding(top = 20.dp))
        Segments(listOf("Red", "White"), if (spec.white) 1 else 0, { onSpec(spec.copy(white = it == 1)) })
    }
}

@Composable
private fun MoreTab(resolution: Resolution, onResolution: (Resolution) -> Unit, preview: Preview, onPreview: (Preview) -> Unit, onShare: () -> Unit, onMore: () -> Unit) =
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
        Label("Size when you save")
        Segments(Resolution.entries.map { it.label }, resolution.ordinal, { onResolution(Resolution.entries[it]) })
        Label("Preview with", Modifier.padding(top = 20.dp))
        Segments(Preview.entries.map { it.label }, preview.ordinal, { onPreview(Preview.entries[it]) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 20.dp)) {
            QuietButton("Share", onShare, Modifier.weight(1f), height = 52.dp)
            QuietButton("More like this", onMore, Modifier.weight(1f), height = 52.dp)
        }
    }

/** Home, lock or both, each shown as the little screens you would get. */
@Composable
fun ColumnScope.ApplyChoices(spec: WallpaperSpec, sibling: WallpaperSpec, enabled: Boolean, onApply: (WallpaperTarget, Boolean) -> Unit) {
    var where by rememberSaveable { mutableIntStateOf(2) }
    var same by rememberSaveable { mutableStateOf(false) }
    val mine by rememberThumbnail(spec)
    val other by rememberThumbnail(sibling, ThumbCache.MINI)
    val pair = where == 2 && !same
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 16.dp + bottomInset())) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.selectableGroup()) {
            listOf("Home", "Lock", "Both").forEachIndexed { i, name ->
                val on = where == i
                val source = remember { MutableInteractionSource() }
                val fill by androidx.compose.animation.animateColorAsState(if (on) Tonal else Well, Motion.switch(), label = "where")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 190.dp)
                        .pressScale(source)
                        .clip(TileShape)
                        .selectable(on, source, androidx.compose.material3.ripple(), role = Role.RadioButton) { where = i }
                        .background(fill)
                        .padding(vertical = 12.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val shape = RoundedCornerShape(12.dp)
                        if (i < 2) Picture(mine, null, Modifier.size(54.dp, 116.dp).clip(shape)) else {
                            Picture(mine, null, Modifier.size(46.dp, 116.dp).clip(shape))
                            Picture(if (same) mine else other, null, Modifier.size(46.dp, 116.dp).clip(shape))
                        }
                    }
                    Text(name, style = MaterialTheme.typography.titleMedium, color = if (on) Teal else Ink, textAlign = TextAlign.Center)
                }
            }
        }
        if (where == 2) SwitchRow("Same picture on both", null, same, { same = it }, Modifier.padding(top = 4.dp)) else Spacer(Modifier.height(16.dp))
        MainButton(if (pair) "Set a matching pair" else "Set wallpaper", { onApply(WallpaperTarget.entries[where], pair) }, Modifier.fillMaxWidth(), enabled = enabled, height = 56.dp)
    }
}

/** Dot diagram of an arrangement, used on the picker chips. */
@Composable
private fun LayoutGlyph(layout: DoodleLayout, color: Color) {
    val dots = remember(layout) { layoutDots(layout) }
    Canvas(Modifier.size(18.dp)) { dots.forEach { (dx, dy) -> drawCircle(color, radius = size.minDimension * 0.075f, center = Offset(dx * size.width, dy * size.height)) } }
}
/** Dot positions in 0..1 space for each arrangement's chip glyph. */
private fun layoutDots(layout: DoodleLayout): List<Pair<Float, Float>> = when (layout) {
    DoodleLayout.GRID -> listOf(0.25f, 0.5f, 0.75f).flatMap { y -> listOf(0.25f, 0.5f, 0.75f).map { it to y } }
    DoodleLayout.RINGS -> buildList {
        add(0.5f to 0.5f)
        repeat(8) { add((0.5f + 0.33f * kotlin.math.cos(it * 0.785f)) to (0.5f + 0.33f * kotlin.math.sin(it * 0.785f))) }
    }
    DoodleLayout.SPIRAL -> (0..9).map {
        val a = it * 0.9f
        val rr = 0.045f * it
        (0.5f + rr * kotlin.math.cos(a)) to (0.5f + rr * kotlin.math.sin(a))
    }
    DoodleLayout.WAVE -> (0..4).flatMap { c ->
        val x = 0.16f + c * 0.17f
        listOf(0.3f, 0.65f).map { base -> x to (base + 0.12f * kotlin.math.sin(c * 1.4f)) }
    }
    DoodleLayout.MOSAIC -> listOf(0.3f to 0.3f, 0.72f to 0.22f, 0.76f to 0.52f, 0.26f to 0.68f, 0.56f to 0.74f, 0.84f to 0.8f)
    DoodleLayout.BURST -> buildList {
        add(0.5f to 0.5f)
        repeat(6) {
            val a = it * 1.047f
            add((0.5f + 0.2f * kotlin.math.cos(a)) to (0.5f + 0.2f * kotlin.math.sin(a)))
            add((0.5f + 0.4f * kotlin.math.cos(a)) to (0.5f + 0.4f * kotlin.math.sin(a)))
        }
    }
    DoodleLayout.DIAGONAL -> (0..3).flatMap { k -> (0..2).map { i -> (0.18f + i * 0.28f + k * 0.07f).coerceAtMost(0.92f) to (0.8f - i * 0.28f + k * 0.03f) } }
    DoodleLayout.FRAME -> buildList {
        for (i in 0..3) {
            add((0.16f + i * 0.23f) to 0.16f); add((0.16f + i * 0.23f) to 0.84f)
            add(0.16f to (0.16f + i * 0.23f)); add(0.84f to (0.16f + i * 0.23f))
        }
    }
    DoodleLayout.SHAPE -> listOf(
        0.32f to 0.3f, 0.5f to 0.24f, 0.68f to 0.3f, 0.26f to 0.45f, 0.5f to 0.45f, 0.74f to 0.45f,
        0.36f to 0.62f, 0.5f to 0.68f, 0.64f to 0.62f, 0.5f to 0.82f,
    )
    else -> listOf(0.22f to 0.3f, 0.52f to 0.2f, 0.78f to 0.38f, 0.3f to 0.62f, 0.62f to 0.56f, 0.8f to 0.78f, 0.42f to 0.84f)
}
