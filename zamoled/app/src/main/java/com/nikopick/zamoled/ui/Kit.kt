package com.nikopick.zamoled.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The trio's colours. Teal is for actions, violet for streaks, everything else is black and grey. */
val Panel = Color(0xFF0D0D10)
val Raised = Color(0xFF1F1F25)
val Well = Color(0xFF1B1B20)
val Line = Color(0xFF232329)
val Muted = Color(0xFFAEAEB8)
val Ink = Color(0xFFF4F4F6)
val Teal = Color(0xFF3DF5D0)
val OnTeal = Color(0xFF00110D)
val Tonal = Color(0xFF16312C)
val Violet = Color(0xFFB388FF)
val VioletTrack = Color(0xFF2A2438)
val Edge = Color(0x1FFFFFFF)

val CardShape = RoundedCornerShape(28.dp)
val TileShape = RoundedCornerShape(24.dp)
val ButtonShape = RoundedCornerShape(20.dp)

/** Room taken by the system's own buttons or gesture line at the bottom. */
@Composable
fun bottomInset(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** A small monospaced line of facts. */
@Composable
fun Meta(text: String, modifier: Modifier = Modifier, color: Color = Muted, maxLines: Int = Int.MAX_VALUE) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/** A section heading, 23 bold condensed. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier, color: Color = Ink) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = color, modifier = modifier.semantics { heading() })
}

/** The name at the top of a page, 36 bold condensed. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.displaySmall, color = Ink, modifier = modifier.semantics { heading() })
}

/** The name of the app, with a single accent dot. */
@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.Bottom, modifier = modifier.semantics(mergeDescendants = true) { heading() }) {
        Text("zamoled", style = MaterialTheme.typography.displayMedium, color = Ink, maxLines = 1, softWrap = false)
        Box(Modifier.padding(start = 3.dp, bottom = 8.dp).size(10.dp).background(Teal, CircleShape))
    }
}

/** Anything that is pressed: the trio's press movement and a ripple that stays inside [shape]. */
@Composable
fun Modifier.tap(
    shape: androidx.compose.ui.graphics.Shape,
    label: String? = null,
    role: Role? = Role.Button,
    enabled: Boolean = true,
    pressed: Float = 0.94f,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return pressScale(source, pressed).clip(shape).clickable(source, ripple(), enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

/** A round 52 dp button with one of our icons. */
@Composable
fun RoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Panel,
    tint: Color = Ink,
    size: Dp = 52.dp,
    iconModifier: Modifier = Modifier,
    dot: Boolean = false,
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size).tap(CircleShape, onClick = onClick).background(fill)) {
        Icon(icon, contentDescription = label, tint = tint, modifier = iconModifier.size(24.dp))
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(9.dp).background(Teal, CircleShape))
    }
}

/** The one main action of a screen. */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 52.dp) {
    TextButtonBase(text, onClick, modifier, enabled, height, Teal, OnTeal, FontWeight.Bold)
}

/** Every other action. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 48.dp, selected: Boolean = false) {
    TextButtonBase(text, onClick, modifier, enabled, height, if (selected) Tonal else Raised, if (selected) Teal else Ink, FontWeight.Medium)
}

@Composable
private fun TextButtonBase(text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, height: Dp, fill: Color, ink: Color, weight: FontWeight) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = height)
            .tap(ButtonShape, enabled = enabled, onClick = onClick)
            .background(if (enabled) fill else Raised)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = weight, color = if (enabled) ink else Muted, textAlign = TextAlign.Center)
    }
}

/** A plain panel: the trio's card. */
@Composable
fun PanelCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 16.dp), content: @Composable ColumnScope.() -> Unit) {
    val base = modifier.fillMaxWidth()
    Column((if (onClick != null) base.tap(CardShape, pressed = 0.98f, onClick = onClick) else base.clip(CardShape)).background(Panel).padding(padding), content = content)
}

/** Keeps the picked choice on screen: it starts there, and a pick near an edge slides toward the middle. */
@Composable
private fun rememberPickedInView(picked: Int): LazyListState {
    val state = rememberLazyListState((picked - 1).coerceAtLeast(0))
    LaunchedEffect(picked) {
        if (picked < 0) return@LaunchedEffect
        val info = state.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == picked }
        if (item == null) state.scrollToItem((picked - 1).coerceAtLeast(0))
        else state.animateScrollBy(item.offset + item.size / 2f - (info.viewportStartOffset + info.viewportEndOffset) / 2f, Motion.rise())
    }
    return state
}

/** Text tabs in a row, with a short teal line that grows under the one picked. */
@Composable
fun TextTabs(items: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, padding: Dp = 16.dp, gap: Dp = 20.dp, wide: Boolean = false) {
    LazyRow(state = rememberPickedInView(items.indexOfFirst { it.first == selected }), horizontalArrangement = Arrangement.spacedBy(gap), contentPadding = PaddingValues(horizontal = padding), modifier = modifier.fillMaxWidth().selectableGroup()) {
        items(items, key = { it.first }) { (id, label) ->
            val on = id == selected
            val line by animateFloatAsState(if (on) 1f else 0f, Motion.switch(), label = "tab")
            val ink by animateColorAsState(if (on) Ink else Muted, Motion.switch(), label = "tabInk")
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = if (wide) 50.dp else 48.dp)
                    .selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(id) }
                    .drawBehind {
                        val w = if (wide) size.width else 24.dp.toPx()
                        val h = 3.dp.toPx()
                        val y = size.height - h - if (wide) 0f else 6.dp.toPx()
                        if (line > 0f) {
                            val left = if (wide) w * (1f - line) / 2f else 0f
                            drawRoundRect(Teal, Offset(left, y), androidx.compose.ui.geometry.Size(w * line, h), androidx.compose.ui.geometry.CornerRadius(h / 2))
                        }
                    },
            ) {
                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = ink, maxLines = 1)
            }
        }
    }
}

/** Small choices in a scrolling row, 48 dp high. */
@Composable
fun ChipRow(items: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, padding: Dp = 16.dp, lead: (@Composable (String, Color) -> Unit)? = null) {
    LazyRow(state = rememberPickedInView(items.indexOfFirst { it.first == selected }), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = padding), modifier = modifier.fillMaxWidth().selectableGroup()) {
        items(items, key = { it.first }) { (id, label) -> Chip(label, id == selected, { onSelect(id) }, lead = lead?.let { l -> { c -> l(id, c) } }) }
    }
}

@Composable
fun Chip(label: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, role: Role = Role.RadioButton, lead: (@Composable (Color) -> Unit)? = null) {
    val fill by animateColorAsState(if (on) Tonal else Raised, Motion.switch(), label = "chip")
    val ink by animateColorAsState(if (on) Teal else Ink, Motion.switch(), label = "chipInk")
    val source = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .pressScale(source)
            .clip(ButtonShape)
            .selectable(on, source, ripple(), role = role, onClick = onClick)
            .background(fill)
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp),
    ) {
        lead?.invoke(ink)
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = ink, maxLines = 1)
    }
}

/** A few options side by side with a teal pill that slides to the one picked. [picked] below 0 means none of them. */
@Composable
fun Segments(options: List<String>, picked: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    var width by remember { mutableFloatStateOf(0f) }
    val at by animateFloatAsState(picked.coerceAtLeast(0).toFloat(), Motion.switch(), label = "segment")
    val shown by animateFloatAsState(if (picked >= 0 && enabled) 1f else 0f, Motion.switch(), label = "segmentShown")
    Box(modifier.fillMaxWidth().clip(TileShape).background(Well).padding(4.dp).onSizeChanged { width = it.width.toFloat() }) {
        Row(Modifier.matchParentSize()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = at * width / options.size
                        alpha = shown
                    }
                    .background(Teal, ButtonShape),
            )
            if (options.size > 1) Spacer(Modifier.weight(options.size - 1f))
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            options.forEachIndexed { i, label ->
                val on = i == picked && enabled
                val ink by animateColorAsState(if (on) OnTeal else if (enabled) Ink else Muted, Motion.switch(), label = "segmentInk")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .clip(ButtonShape)
                        .selectable(on, remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.RadioButton) { onPick(i) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = ink, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** A row with a name, a line of explanation and a switch. The whole row is the target. */
@Composable
fun SwitchRow(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .toggleable(on, remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 72.dp)
            .padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = Ink)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        Knob(on, enabled)
    }
}

@Composable
private fun Knob(on: Boolean, enabled: Boolean) {
    val x by animateFloatAsState(if (on) 1f else 0f, Motion.switch(), label = "knob")
    Box(
        Modifier.size(56.dp, 34.dp).graphicsLayer { alpha = if (enabled) 1f else 0.5f }.drawBehind {
            val r = size.height / 2
            val round = androidx.compose.ui.geometry.CornerRadius(r)
            drawRoundRect(Color(0xFF2C2C33), cornerRadius = round)
            if (x > 0f) drawRoundRect(Teal, cornerRadius = round, alpha = x)
            drawCircle(
                androidx.compose.ui.graphics.lerp(Color(0xFFC9C9D0), OnTeal, x),
                radius = 13.dp.toPx(),
                center = Offset(r + x * (size.width - 2 * r), r),
            )
        },
    )
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Line))
}

/** The bottom bar: three places, with a tonal pill that slides to the one you are on. */
@Composable
fun NavBar(tab: HomeTab, onTab: (HomeTab) -> Unit, modifier: Modifier = Modifier) {
    val at by animateFloatAsState(tab.ordinal.toFloat(), androidx.compose.animation.core.tween(200, easing = Motion.Ease), label = "nav")
    val bottom = bottomInset().coerceAtLeast(14.dp)
    Column(modifier.fillMaxWidth().background(Color.Black)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1F1F24)))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 7.dp, bottom = bottom)
                .selectableGroup()
                .drawBehind {
                    val cell = size.width / HomeTab.entries.size
                    val w = 68.dp.toPx()
                    val h = 34.dp.toPx()
                    drawRoundRect(Tonal, Offset(cell * at + (cell - w) / 2, 2.dp.toPx()), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(h / 2))
                },
        ) {
            HomeTab.entries.forEach { t ->
                val on = t == tab
                val ink by animateColorAsState(if (on) Teal else Muted, Motion.switch(), label = "navInk")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 62.dp)
                        .selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { onTab(t) }
                        .padding(top = 7.dp),
                ) {
                    Icon(t.icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
                    // three labels share the width, so these grow only as far as they fit
                    val fit = with(LocalDensity.current) { minOf(14.sp.toDp(), 17.dp).toSp() }
                    Text(t.label, style = MaterialTheme.typography.labelLarge, fontSize = fit, color = ink, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** How far a sheet is out: 0 hidden, 1 open. A finger, a tap and the back gesture all move the same number. */
@Stable
class SheetState(private val scope: CoroutineScope, open: Boolean = false) {
    var x by mutableFloatStateOf(if (open) 1f else 0f)
    private var job: Job? = null
    val visible: Boolean get() = x > 0.001f

    fun hold() = job?.cancel()

    fun open(velocity: Float = 0f) = glide(1f, velocity, 26f, null)

    fun close(velocity: Float = 0f, then: (() -> Unit)? = null) = glide(0f, velocity, 30f, then)

    private fun glide(to: Float, velocity: Float, rate: Float, then: (() -> Unit)?) {
        job?.cancel()
        job = scope.launch {
            animate(x, to, velocity, Motion.settle(rate)) { v, _ -> x = v.coerceIn(0f, 1f) }
            x = to
            then?.invoke()
        }
    }
}

/**
 * The trio's bottom sheet: teal line along the top, a grabber, a title, and content that scrolls inside. Drag the top part
 * down to close it.
 */
@Composable
fun BottomPanel(state: SheetState, title: String, onClosed: () -> Unit, modifier: Modifier = Modifier, height: Dp? = null, content: @Composable ColumnScope.() -> Unit) {
    if (!state.visible) return
    var tall by remember { mutableFloatStateOf(1f) }
    val dragging = rememberDraggableState { d -> state.x = (state.x - d / tall).coerceIn(0f, 1f) }
    val bottom = bottomInset()
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = (1f - state.x) * tall }
            .onSizeChanged { tall = it.height.toFloat().coerceAtLeast(1f) }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Panel)
            .drawWithCache {
                val inset = 28.dp.toPx()
                val teal = Brush.horizontalGradient(listOf(Color.Transparent, Teal, Color.Transparent), startX = inset, endX = size.width - inset)
                onDrawWithContent {
                    drawContent()
                    drawRect(teal, Offset(inset, 0f), androidx.compose.ui.geometry.Size(size.width - 2 * inset, 2.dp.toPx()))
                }
            }
            // nothing under a sheet is ever touched through it
            .pointerInput(Unit) { detectTapGestures { } }
            .semantics { paneTitle = title }
            .imePadding()
            .then(if (height != null) Modifier.height(height + bottom) else Modifier),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .draggable(
                    dragging, Orientation.Vertical,
                    onDragStarted = { state.hold() },
                    onDragStopped = { v ->
                        val flick = FLICK_DP * density()
                        if (v > flick || (v > -flick && state.x < 0.6f)) state.close(-v / tall, onClosed) else state.open(-v / tall)
                    },
                )
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).background(Teal, CircleShape))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Ink, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
        }
        content()
    }
}

private fun density(): Float = android.content.res.Resources.getSystem().displayMetrics.density

/** The dark behind a sheet that covers a page. Touching it closes the sheet. */
@Composable
fun Scrim(state: SheetState, onTap: () -> Unit) {
    if (!state.visible) return
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = state.x * 0.66f }
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { onTap() } }
            .semantics { contentDescription = "Close" },
    )
}

/** A whole sheet over a page, for one that is shown and gone again. */
@Composable
fun PageSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val scope = rememberCoroutineScope()
    val state = remember { SheetState(scope).apply { x = 0.002f } }
    LaunchedEffect(Unit) { state.open() }
    val shut = { state.close(then = onDismiss) }
    BackSwipe(true, onProgress = { state.hold(); state.x = 1f - it * 0.25f }, onCancel = { state.open() }, onBack = shut)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Scrim(state, shut)
        val tallest = maxHeight - WindowInsets.statusBars.asPaddingValues().calculateTopPadding() - 24.dp
        BottomPanel(state, title, onDismiss, Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp).heightIn(max = tallest)) { content(shut) }
    }
}

/** The back gesture, followed while the finger moves. Letting go half way puts everything back. */
@Composable
fun BackSwipe(enabled: Boolean, onProgress: (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Unit) {
    androidx.activity.compose.PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { onProgress(it.progress) }
            onBack()
        } catch (e: CancellationException) {
            onCancel()
            throw e
        }
    }
}

/** One short message at a time, in a light pill near the bottom. */
@Stable
class ToastState(private val scope: CoroutineScope) {
    var text by mutableStateOf("")
        private set
    var shown by mutableStateOf(false)
        private set
    private var job: Job? = null

    /** [keep] leaves it up until the next message, for work that is still going. */
    fun say(message: String, keep: Boolean = false) {
        text = message
        shown = true
        job?.cancel()
        if (!keep) job = scope.launch {
            // long lines get longer to read
            delay(1800L + (message.length - 24).coerceAtLeast(0) * 45L)
            shown = false
        }
    }
}

@Composable
fun ToastPill(state: ToastState, modifier: Modifier = Modifier) {
    val a by animateFloatAsState(if (state.shown) 1f else 0f, Motion.switch(), label = "toast")
    if (a <= 0f) return
    Text(
        state.text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = Color.Black,
        textAlign = TextAlign.Center,
        modifier = modifier
            .graphicsLayer {
                alpha = a
                translationY = (1f - a) * 8.dp.toPx()
            }
            .padding(horizontal = 24.dp)
            .background(Ink, ButtonShape)
            .padding(horizontal = 20.dp, vertical = 13.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}
