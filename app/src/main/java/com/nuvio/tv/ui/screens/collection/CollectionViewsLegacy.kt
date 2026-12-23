package com.nuvio.tv.ui.screens.collection

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.accentFocusBorder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

// The views of a collection page as Nuvio Legacy draws them: the vertical timeline, the cover
// flow, the saga trail, and the glass selector that switches between all of them.

@Composable
internal fun CollectionViewStyle.label(): String = stringResource(
    when (this) {
        CollectionViewStyle.GRID -> R.string.collection_view_grid
        CollectionViewStyle.TIMELINE -> R.string.collection_view_timeline
        CollectionViewStyle.COVERFLOW -> R.string.collection_view_coverflow
        CollectionViewStyle.RANKING -> R.string.collection_view_ranking
        CollectionViewStyle.SAGA -> R.string.collection_view_saga
        CollectionViewStyle.DECADES -> R.string.collection_view_decades
        CollectionViewStyle.MURAL -> R.string.collection_view_mural
        CollectionViewStyle.SHOWCASE -> R.string.collection_view_showcase
    }
)

internal val CollectionViewStyle.icon: ImageVector
    get() = when (this) {
        CollectionViewStyle.GRID -> Icons.Default.GridView
        CollectionViewStyle.TIMELINE -> Icons.Default.ViewAgenda
        CollectionViewStyle.COVERFLOW -> Icons.Default.ViewCarousel
        CollectionViewStyle.RANKING -> Icons.Default.FormatListNumbered
        CollectionViewStyle.SAGA -> Icons.Default.Layers
        CollectionViewStyle.DECADES -> Icons.Default.CalendarMonth
        CollectionViewStyle.MURAL -> Icons.Default.Dashboard
        CollectionViewStyle.SHOWCASE -> Icons.Default.Tv
    }

/** Views that put the titles in release order, oldest first. */
internal val CollectionViewStyle.isChronological: Boolean
    get() = this == CollectionViewStyle.TIMELINE || this == CollectionViewStyle.COVERFLOW ||
        this == CollectionViewStyle.SAGA || this == CollectionViewStyle.DECADES

/** The line under the header: how many titles and how they are ordered. */
@Composable
internal fun CollectionCaption(style: CollectionViewStyle, items: List<MetaPreview>, isItemWatched: (MetaPreview) -> Boolean) {
    val parts = buildList {
        add(stringResource(R.string.collection_title_count, items.size))
        add(
            stringResource(
                when (style) {
                    CollectionViewStyle.TIMELINE, CollectionViewStyle.COVERFLOW -> R.string.collection_caption_chronological
                    CollectionViewStyle.SAGA -> R.string.collection_caption_saga
                    CollectionViewStyle.DECADES -> R.string.collection_caption_decades
                    CollectionViewStyle.RANKING -> R.string.collection_caption_ranking
                    else -> R.string.collection_caption_selection
                }
            )
        )
        if ((style == CollectionViewStyle.SAGA || style == CollectionViewStyle.TIMELINE) && items.isNotEmpty()) {
            add(stringResource(R.string.collection_saga_watched, items.count(isItemWatched), items.size))
        }
    }
    Text(
        text = parts.joinToString(" · "),
        color = Color.White.copy(alpha = 0.84f),
        fontSize = 11.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

// --- SELECTOR ---------------------------------------------------------------------------------

private val SELECTOR_ORDER = listOf(
    CollectionViewStyle.GRID, CollectionViewStyle.TIMELINE, CollectionViewStyle.COVERFLOW,
    CollectionViewStyle.RANKING, CollectionViewStyle.SAGA, CollectionViewStyle.DECADES,
    CollectionViewStyle.MURAL, CollectionViewStyle.SHOWCASE
)

/**
 * The "View" control of Legacy: a glass pill that shows only the open view until OK unfolds the
 * whole rail. Left/Right walk the rail, OK picks, Back folds it again. The last segment
 * ("Default") hands the folder back to its collection's own view.
 */
@Composable
internal fun CollectionViewSelector(
    current: CollectionViewStyle,
    isDefault: Boolean,
    onSelect: (CollectionViewStyle?) -> Unit,
    modifier: Modifier = Modifier,
    /** The tab style when the folder has tabs (null hides the segment); OK on it moves to the next. */
    tabStyle: CollectionTabStyle? = null,
    onCycleTabStyle: () -> Unit = {},
    /** Focuses the collapsed pill from outside (the showcase view has no natural way up to it). */
    focusRequester: FocusRequester? = null,
    /**
     * Hands focus to the content below on Down (and on Left from the collapsed pill); true when it
     * took it. Null leaves both to the usual focus search.
     */
    onMoveToContent: (() -> Boolean)? = null
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var expanded by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }
    var refocusCollapsed by remember { mutableStateOf(false) }
    // While the rail unfolds the collapsed pill (which had focus) leaves before a segment takes
    // focus: that gap must not fold the rail again.
    var settling by remember { mutableStateOf(false) }
    val collapsedRequester = focusRequester ?: remember { FocusRequester() }
    val segmentRequesters = remember { List(SELECTOR_ORDER.size + 2) { FocusRequester() } }
    val pill = RoundedCornerShape(50)

    BackHandler(enabled = expanded) {
        expanded = false
        refocusCollapsed = true
    }
    // Moving between segments drops the rail's focus for an instant before the next one takes
    // it; only a loss that outlasts a couple of frames means focus really left, so fold then.
    LaunchedEffect(expanded, hasFocus, settling) {
        if (expanded && !hasFocus && !settling) {
            withFrameNanos { }
            withFrameNanos { }
            expanded = false
        }
    }
    LaunchedEffect(expanded) {
        if (expanded) {
            val index = if (isDefault) SELECTOR_ORDER.size else SELECTOR_ORDER.indexOf(current)
            runCatching { segmentRequesters[index.coerceAtLeast(0)].requestFocus() }
            settling = false
        } else if (refocusCollapsed) {
            refocusCollapsed = false
            runCatching { collapsedRequester.requestFocus() }
        }
    }

    // Left/Right stay inside the rail: geometric search would otherwise slip out to the
    // content below, folding the rail before another view could be picked.
    val lastSegment = if (tabStyle != null) SELECTOR_ORDER.size + 1 else SELECTOR_ORDER.size
    var focusedSegment by remember { mutableStateOf(-1) }
    fun segmentModifier(index: Int): Modifier = Modifier
        .focusRequester(segmentRequesters[index])
        .onFocusChanged { if (it.isFocused) focusedSegment = index }
        .focusProperties {
            left = if (index > 0) segmentRequesters[index - 1] else FocusRequester.Cancel
            right = if (index < lastSegment) segmentRequesters[index + 1] else FocusRequester.Cancel
        }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (hasFocus && !expanded) {
            Text(
                text = stringResource(R.string.collection_view_hint),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 10.5.sp
            )
            Spacer(Modifier.width(10.dp))
        }
        Row(
            modifier = Modifier
                .clip(pill)
                .background(Color.White.copy(alpha = 0.08f), pill)
                .border(1.dp, Color.White.copy(alpha = 0.09f), pill)
                .padding(3.dp)
                .onFocusChanged { hasFocus = it.hasFocus }
                // Steps between segments by hand and swallows the key, so nothing above the rail
                // (screen or sidebar handlers) can turn Left into a jump back to the content.
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    val leavesToContent = native.keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
                        (!expanded && native.keyCode == KeyEvent.KEYCODE_DPAD_LEFT)
                    if (onMoveToContent != null && leavesToContent) {
                        if (native.action == KeyEvent.ACTION_DOWN && !onMoveToContent()) {
                            focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (!expanded || focusedSegment < 0) return@onPreviewKeyEvent false
                    val step = when (native.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> -1
                        KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                        else -> return@onPreviewKeyEvent false
                    }
                    if (native.action == KeyEvent.ACTION_DOWN) {
                        val target = (focusedSegment + step).coerceIn(0, lastSegment)
                        if (target != focusedSegment) runCatching { segmentRequesters[target].requestFocus() }
                    }
                    true
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!expanded) {
                SelectorSegment(
                    icon = current.icon,
                    label = current.label(),
                    selected = true,
                    showLabel = true,
                    modifier = Modifier.focusRequester(collapsedRequester),
                    onClick = {
                        settling = true
                        expanded = true
                    }
                )
            } else {
                SELECTOR_ORDER.forEachIndexed { index, style ->
                    val selected = !isDefault && style == current
                    SelectorSegment(
                        icon = style.icon,
                        label = style.label(),
                        selected = selected,
                        showLabel = null,
                        modifier = segmentModifier(index),
                        onClick = {
                            expanded = false
                            refocusCollapsed = true
                            onSelect(style)
                        }
                    )
                }
                Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(16.dp).background(Color.White.copy(alpha = 0.14f)))
                SelectorSegment(
                    icon = Icons.Default.Tune,
                    label = stringResource(R.string.collection_view_default),
                    selected = isDefault,
                    showLabel = null,
                    modifier = segmentModifier(SELECTOR_ORDER.size),
                    onClick = {
                        expanded = false
                        refocusCollapsed = true
                        onSelect(null)
                    }
                )
                if (tabStyle != null) {
                    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(16.dp).background(Color.White.copy(alpha = 0.14f)))
                    SelectorSegment(
                        icon = Icons.Default.ViewAgenda,
                        label = stringResource(R.string.collection_tabs_style, tabStyle.label()),
                        selected = false,
                        showLabel = null,
                        modifier = segmentModifier(SELECTOR_ORDER.size + 1),
                        onClick = onCycleTabStyle
                    )
                }
            }
        }
    }
}

/** One segment: icon always; the name when [showLabel] says so, or (null) when focused. */
@Composable
private fun SelectorSegment(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showLabel: Boolean?,
    modifier: Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val accent = NuvioTheme.colors.Secondary
    val onAccent = com.nuvio.tv.ui.theme.readableOn(accent)
    val pill = RoundedCornerShape(50)
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(26.dp)
            .onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(pill),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent,
            focusedContainerColor = accent,
            pressedContainerColor = accent,
            contentColor = Color.White.copy(alpha = if (selected) 1f else 0.62f),
            focusedContentColor = onAccent,
            pressedContentColor = onAccent
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(15.dp))
            if (showLabel ?: focused) {
                Spacer(Modifier.width(6.dp))
                Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

// --- TIMELINE ---------------------------------------------------------------------------------

private val TL_ROW = 100.dp
private val TL_GAP = 12.dp

/**
 * Timeline (Legacy): one row per title in release order. On the left the line of time, filled up
 * to the title in focus, with a dot per year (a check when watched); on the right a glass row with
 * the 16:9 artwork, name, genres, state and plot.
 */
@Composable
internal fun CollectionTimeline(
    items: List<MetaPreview>,
    isItemWatched: (MetaPreview) -> Boolean,
    onOpen: (MetaPreview) -> Unit,
    onFocused: (MetaPreview) -> Unit,
    onLongPress: (MetaPreview) -> Unit,
    onLoadMore: () -> Unit
) {
    val state = rememberLazyListState()
    LoadMoreWhenNearEnd(state, items.size, onLoadMore)
    var focusedIndex by remember { mutableIntStateOf(-1) }
    var listHasFocus by remember { mutableStateOf(false) }
    val accent = NuvioTheme.colors.Secondary
    val lightMode by com.nuvio.tv.ui.theme.UiEffects.lightMode.collectAsState()
    LazyColumn(
        state = state,
        modifier = Modifier
            .fillMaxSize()
            .onFocusChanged { listHasFocus = it.hasFocus },
        contentPadding = PaddingValues(start = 16.dp, end = 40.dp, top = 6.dp, bottom = NuvioTheme.spacing.xxxl)
    ) {
        itemsIndexed(items, key = { index, item -> "tl_${item.id}_$index" }) { index, item ->
            val isFocused = listHasFocus && index == focusedIndex
            val t by animateFloatAsState(
                if (isFocused) 1f else 0f,
                animationSpec = if (lightMode) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(),
                label = "tlFocus"
            )
            val watched = isItemWatched(item)
            Row(modifier = Modifier.fillMaxWidth().height(TL_ROW + TL_GAP), verticalAlignment = Alignment.CenterVertically) {
                // The year, right-aligned against the line; the focused one grows and lights up.
                Box(modifier = Modifier.width(58.dp), contentAlignment = Alignment.CenterEnd) {
                    Text(
                        text = item.yearOrNull()?.toString() ?: "—",
                        color = Color(0xFFF5F0E6).copy(alpha = 0.55f + 0.45f * t),
                        fontSize = (10.5f + 3f * t).sp,
                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(12.dp))
                TimelineRail(
                    passed = focusedIndex >= 0 && index < focusedIndex,
                    current = index == focusedIndex,
                    focusT = t,
                    selected = isFocused,
                    watched = watched,
                    accent = accent,
                    modifier = Modifier.width(26.dp).fillMaxHeight()
                )
                Spacer(Modifier.width(14.dp))
                TimelineCard(
                    item = item,
                    watched = watched,
                    dim = listHasFocus && !isFocused,
                    onClick = { onOpen(item) },
                    onLongPress = { onLongPress(item) },
                    onFocused = {
                        focusedIndex = index
                        onFocused(item)
                    },
                    modifier = Modifier.weight(1f).height(TL_ROW)
                )
            }
        }
    }
}

@Composable
private fun TimelineRail(
    passed: Boolean,
    current: Boolean,
    focusT: Float,
    selected: Boolean,
    watched: Boolean,
    accent: Color,
    modifier: Modifier
) {
    Box(
        modifier = modifier.drawBehind {
            val cx = size.width / 2f
            val cy = size.height / 2f
            // The segments of consecutive rows meet, so the line reads as one.
            drawLine(Color(0xFF7A7875).copy(alpha = 0.45f), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2.dp.toPx())
            val fillTo = when {
                passed -> size.height
                current -> cy
                else -> 0f
            }
            if (fillTo > 0f) {
                drawLine(accent.copy(alpha = 0.95f), Offset(cx, 0f), Offset(cx, fillTo), strokeWidth = 4.dp.toPx())
            }
            if (!watched) {
                val d = (8f + 5f * focusT).dp.toPx()
                if (focusT > 0.01f) drawCircle(accent.copy(alpha = 0.28f * focusT), radius = d / 2f + 4.dp.toPx(), center = Offset(cx, cy))
                val dot = when {
                    selected -> Color(0xFFF2F2F7)
                    passed || current -> accent
                    else -> Color(0xFF4C4C52)
                }
                drawCircle(dot, radius = d / 2f, center = Offset(cx, cy))
            }
        },
        contentAlignment = Alignment.Center
    ) {
        if (watched) {
            Box(
                modifier = Modifier.size(22.dp).background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = com.nuvio.tv.ui.theme.readableOn(accent),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun TimelineCard(
    item: MetaPreview,
    watched: Boolean,
    dim: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier
) {
    val accent = NuvioTheme.colors.Secondary
    val shape = RoundedCornerShape(16.dp)
    val alpha by animateFloatAsState(if (dim) 0.7f else 1f, label = "tlDim")
    Surface(
        onClick = onClick,
        onLongClick = onLongPress,
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .onFocusChanged { if (it.isFocused) onFocused() },
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (watched) accent.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.05f),
            focusedContainerColor = Color.White.copy(alpha = 0.13f),
            contentColor = Color.White,
            focusedContentColor = Color.White
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.01f)
    ) {
        Row(modifier = Modifier.fillMaxSize().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(NuvioTheme.colors.BackgroundCard)
            ) {
                val backdrop = item.background ?: item.landscapePoster
                if (backdrop != null) {
                    AsyncImage(model = backdrop, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else if (item.poster != null) {
                    // No backdrop: the poster fills the frame dimmed, and sits sharp in the middle.
                    AsyncImage(model = item.poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = 0.45f })
                    AsyncImage(model = item.poster, contentDescription = item.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
            Column(
                modifier = Modifier.weight(1f).padding(start = 18.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(item.name, color = Color(0xFFF2F3F7), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.genres.isNotEmpty()) {
                    Text(item.genres.take(3).joinToString(" · "), color = Color(0xFFBBC2CF), fontSize = 10.sp, maxLines = 1)
                }
                val state = listOfNotNull(
                    if (watched) stringResource(R.string.collection_watched) else null,
                    item.runtime?.takeIf { it.isNotBlank() }
                ).joinToString("  ·  ")
                if (state.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (watched) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(state, color = if (watched) accent else Color(0xFFE2E6EE), fontSize = 10.sp, maxLines = 1)
                    }
                }
                item.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color(0xFFD1D6E1), fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = if (state.isNotEmpty()) 2 else 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// --- COVER FLOW -------------------------------------------------------------------------------

private val FLX_W = 127.dp
private val FLX_H = 190.dp

/**
 * Cover flow (Legacy): the focused poster big in the middle, its neighbours straight behind it,
 * smaller, darker and overlapping. Under it the line of time with each year, and under that the
 * card of the title. Left/Right walk through time.
 */
@Composable
internal fun CollectionCoverFlow(
    items: List<MetaPreview>,
    onOpen: (MetaPreview) -> Unit,
    onFocused: (MetaPreview) -> Unit,
    onLongPress: (MetaPreview) -> Unit,
    onLoadMore: () -> Unit
) {
    if (items.isEmpty()) return
    var index by remember { mutableIntStateOf(0) }
    if (index > items.lastIndex) index = items.lastIndex
    var hasFocus by remember { mutableStateOf(false) }
    // Light mode (weak TV boxes): two neighbours a side instead of six, and no glide.
    val lightMode by com.nuvio.tv.ui.theme.UiEffects.lightMode.collectAsState()
    val neighbours = if (lightMode) 2 else 6
    val pos by animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = if (lightMode) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        label = "flowPos"
    )
    val focusedItem = items[index]
    LaunchedEffect(index, hasFocus) {
        if (hasFocus) onFocused(items[index])
        if (index >= items.size - 8) onLoadMore()
    }
    val accent = NuvioTheme.colors.Secondary

    Column(modifier = Modifier.fillMaxSize().padding(top = 2.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(FLX_H + 52.dp)) {
            val width = maxWidth
            val center = width / 2
            val a = FLX_W * 0.78f
            val step = max((FLX_W * 0.3f).value, (center - a).value) / 5f * 0.97f
            Surface(
                onClick = { onOpen(focusedItem) },
                onLongClick = { onLongPress(focusedItem) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FLX_H + 8.dp)
                    .onFocusChanged { hasFocus = it.hasFocus || it.isFocused }
                    .onPreviewKeyEvent { event ->
                        val native = event.nativeKeyEvent
                        if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                        when (native.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                if (index > 0) { index--; true } else false
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (index < items.lastIndex) { index++; true } else true
                            }
                            else -> false
                        }
                    },
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(0.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    pressedContainerColor = Color.Transparent
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val near = pos.roundToInt()
                    for (k in (near - neighbours).coerceAtLeast(0)..(near + neighbours).coerceAtMost(items.lastIndex)) {
                        val d = k - pos
                        val ad = abs(d)
                        val s = min(ad, 1f)
                        val beyond = max(0f, ad - 1f)
                        val off = if (ad < 1f) a * d else (a + (step * beyond).dp) * sign(d)
                        val scale = max(0.4f, 1f - 0.18f * s - 0.07f * beyond)
                        val shade = min(0.85f, 0.5f * s + 0.1f * beyond)
                        val isCenter = k == index
                        Box(
                            modifier = Modifier
                                .zIndex(-ad)
                                .offset(x = center + off - FLX_W / 2, y = 4.dp)
                                .size(FLX_W, FLX_H)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(NuvioTheme.colors.BackgroundCard)
                                .then(
                                    if (isCenter && hasFocus) Modifier.border(3.dp, accent, RoundedCornerShape(12.dp))
                                    else Modifier
                                )
                        ) {
                            AsyncImage(
                                model = items[k].poster ?: items[k].background,
                                contentDescription = items[k].name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (shade > 0.01f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = shade)))
                        }
                    }
                }
            }
            // The line of time: filled up to the middle once past the first title, a tick and the
            // year under each poster; the focused year grows.
            val lineY = FLX_H + 13.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = lineY)
                    .height(2.dp)
                    .background(Color(0xFF7A7875).copy(alpha = 0.45f))
            )
            if (pos > 0f) {
                Box(
                    modifier = Modifier
                        .offset(y = lineY - 1.dp)
                        .width(center * min(pos, 1f))
                        .height(4.dp)
                        .background(accent.copy(alpha = 0.95f))
                )
            }
            val near = pos.roundToInt()
            for (k in (near - neighbours).coerceAtLeast(0)..(near + neighbours).coerceAtMost(items.lastIndex)) {
                val d = k - pos
                val ad = abs(d)
                val beyond = max(0f, ad - 1f)
                val off = if (ad < 1f) a * d else (a + (step * beyond).dp) * sign(d)
                val x = center + off
                if (x < 0.dp || x > width) continue
                val t = 1f - min(ad, 1f)
                val shade = min(0.85f, 0.5f * min(ad, 1f) + 0.1f * beyond)
                Box(
                    modifier = Modifier
                        .offset(x = x - 1.dp, y = lineY - 6.dp)
                        .size(2.dp, 14.dp)
                        .background(Color(0xFF9E9C99).copy(alpha = 1f - shade))
                )
                Text(
                    text = items[k].yearOrNull()?.toString() ?: "—",
                    color = Color(0xFFF5F0E6).copy(alpha = if (t > 0.5f) t else 0.55f * (1f - shade * 0.5f)),
                    fontSize = (14 + 6 * t).sp,
                    fontWeight = if (t > 0.5f) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .offset(x = x - 40.dp, y = lineY + 10.dp)
                        .width(80.dp)
                )
            }
            Box(
                modifier = Modifier
                    .offset(x = center - 7.dp, y = lineY - 6.dp)
                    .size(14.dp)
                    .background(Color(0xFFF2F2F7), CircleShape)
            )
        }
        CoverFlowInfo(item = focusedItem, modifier = Modifier.padding(start = LegacyCollectionStart, top = 2.dp).widthIn(max = 560.dp))
    }
}

@Composable
private fun CoverFlowInfo(item: MetaPreview, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        var logoFailed by remember(item.logo) { mutableStateOf(false) }
        if (!item.logo.isNullOrBlank() && !logoFailed) {
            AsyncImage(
                model = item.logo,
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                onError = { logoFailed = true },
                modifier = Modifier.width(180.dp).height(34.dp)
            )
        } else {
            Text(item.name, color = Color(0xFFF5F5F5), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val facts = listOfNotNull(item.yearOrNull()?.toString(), item.runtime?.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (facts.isNotEmpty()) Text(facts, color = Color(0xFFF0F1F4), fontSize = 12.sp)
            if (item.genres.isNotEmpty()) Text(item.genres.take(3).joinToString(", "), color = Color(0xFFC4CDDB), fontSize = 11.5.sp, maxLines = 1)
            item.imdbRating?.takeIf { it > 0f }?.let { rating ->
                Text(
                    text = "IMDb",
                    color = Color.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.background(Color(0xFFF5C518), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)
                )
                Text(String.format(Locale.getDefault(), "%.1f", rating), color = Color.White, fontSize = 12.sp)
            }
        }
        item.description?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = Color(0xFFE2E5EC), fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// --- SAGA -------------------------------------------------------------------------------------

/**
 * Saga (Legacy): three landscape chapters per row in release order. Above each row a trail with a
 * node per chapter, filled in the accent once watched, the stretch between two watched chapters
 * lit: where you stopped in the franchise, without opening anything.
 */
@Composable
internal fun CollectionSagaGrid(
    items: List<MetaPreview>,
    isItemWatched: (MetaPreview) -> Boolean,
    onOpen: (MetaPreview) -> Unit,
    onFocused: (MetaPreview) -> Unit,
    onLongPress: (MetaPreview) -> Unit,
    onLoadMore: () -> Unit
) {
    val state = rememberLazyGridState()
    LoadMoreWhenNearEndGrid(state, items.size, onLoadMore)
    val accent = NuvioTheme.colors.Secondary
    val columns = 3
    val gap = NuvioTheme.spacing.lg
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = NuvioTheme.spacing.xxxl, end = NuvioTheme.spacing.md, top = NuvioTheme.spacing.sm, bottom = NuvioTheme.spacing.xxxl),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(items, key = { index, item -> "saga_${item.id}_$index" }) { index, item ->
            val watched = isItemWatched(item)
            val next = items.getOrNull(index + 1)?.takeIf { (index + 1) % columns != 0 }
            val nextWatched = next != null && isItemWatched(next)
            var focused by remember { mutableStateOf(false) }
            Column {
                // The trail: a node over each chapter and the stretch to the next one in the row.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .drawBehind {
                            val cy = size.height / 2f
                            val cx = size.width / 2f
                            if (next != null) {
                                val x2 = size.width + gap.toPx() + cx
                                if (watched && nextWatched) {
                                    drawLine(accent.copy(alpha = 0.9f), Offset(cx, cy), Offset(x2, cy), strokeWidth = 4.dp.toPx())
                                } else {
                                    drawLine(Color.White.copy(alpha = 0.2f), Offset(cx, cy), Offset(x2, cy), strokeWidth = 2.dp.toPx())
                                }
                            }
                            val r = (if (focused) 11.dp else 8.dp).toPx()
                            if (watched) {
                                drawCircle(accent, radius = r, center = Offset(cx, cy))
                            } else {
                                drawCircle(Color(0xFF1F2126), radius = r, center = Offset(cx, cy))
                                drawCircle(
                                    Color.White.copy(alpha = if (focused) 0.95f else 0.45f),
                                    radius = r - 1.dp.toPx(),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                )
                Spacer(Modifier.height(6.dp))
                val shape = RoundedCornerShape(12.dp)
                Card(
                    onClick = { onOpen(item) },
                    onLongClick = { onLongPress(item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .onFocusChanged {
                            focused = it.isFocused
                            if (it.isFocused) onFocused(item)
                        },
                    shape = CardDefaults.shape(shape),
                    scale = CardDefaults.scale(focusedScale = 1.03f),
                    colors = CardDefaults.colors(containerColor = NuvioTheme.colors.BackgroundCard),
                    border = CardDefaults.border(focusedBorder = Border(accentFocusBorder(2.dp, focused), shape = shape))
                ) {
                    Box(Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = item.background ?: item.landscapePoster ?: item.poster,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))
                            )
                        )
                        Text(
                            text = String.format(Locale.ROOT, "%02d", index + 1),
                            color = Color(0xFFF6F7FA),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 8.dp)
                        )
                        if (watched) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(24.dp)
                                    .background(accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = com.nuvio.tv.ui.theme.readableOn(accent),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Text(
                        stringResource(R.string.collection_saga_chapter, index + 1),
                        color = Color(0xFFAAB0BC),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    item.yearOrNull()?.let { Text(it.toString(), color = Color(0xFFAAB0BC), fontSize = 12.sp) }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun LoadMoreWhenNearEndGrid(state: androidx.compose.foundation.lazy.grid.LazyGridState, itemCount: Int, onLoadMore: () -> Unit) {
    LaunchedEffect(state, itemCount) {
        androidx.compose.runtime.snapshotFlow {
            (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to state.layoutInfo.totalItemsCount
        }.collect { (last, total) ->
            if (total > 0 && last >= total - 6) onLoadMore()
        }
    }
}
