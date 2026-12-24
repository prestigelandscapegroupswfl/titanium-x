package com.nuvio.tv.ui.screens.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.core.layout.RowSize
import com.nuvio.tv.core.layout.RowSizes
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.HomeRowDecoration
import com.nuvio.tv.domain.model.HomeRowStyle
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.RankFormat
import com.nuvio.tv.ui.components.glass.QuickRow
import com.nuvio.tv.ui.components.glass.overlayGlass
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.formatHeroRuntime

/**
 * Where the card that was long-pressed sits on screen, so the quick look can grow out of it
 * (Nuvio Legacy) instead of opening a dialog in the middle of the page.
 */
object PosterAnchor {
    @Volatile private var bounds: Rect? = null
    @Volatile private var capturedAt = 0L

    fun capture(coordinates: LayoutCoordinates?) {
        bounds = coordinates?.takeIf { it.isAttached }?.boundsInWindow()
        capturedAt = android.os.SystemClock.uptimeMillis()
    }

    /** The card long-pressed within [maxAgeMs]: older is someone else's card, not this menu's. */
    fun recent(maxAgeMs: Long): Rect? =
        bounds?.takeIf { android.os.SystemClock.uptimeMillis() - capturedAt <= maxAgeMs }
}

@Stable
data class QuickAction(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/** Fills the whole window, so the content can be placed in window coordinates. */
private object FullWindowPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset.Zero
}


/**
 * The OK still held from the long press must not click the first row when it is released:
 * select keys are swallowed until a fresh press starts inside the overlay.
 */
private fun Modifier.swallowHeldSelect(ready: Array<Boolean>): Modifier = this.onPreviewKeyEvent { event ->
    val native = event.nativeKeyEvent
    val select = native.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
        native.keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
        native.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER ||
        native.keyCode == android.view.KeyEvent.KEYCODE_MENU
    if (!select) return@onPreviewKeyEvent false
    if (native.action == android.view.KeyEvent.ACTION_DOWN && native.repeatCount == 0) ready[0] = true
    !ready[0]
}

/**
 * Long press on a poster: the poster turns into a landscape info card in place, with the
 * actions beside it and the page dimmed behind. [meta] null shows the menu alone (rows
 * whose cards are not titles, such as collection folders).
 */
@Composable
fun PosterQuickLook(
    title: String,
    meta: MetaPreview?,
    actions: List<QuickAction>,
    onDismiss: () -> Unit
) {
    val anchor = remember { PosterAnchor.recent(maxAgeMs = 2_000L) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
    }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
    val accent = NuvioTheme.colors.Secondary
    val density = LocalDensity.current
    val gap = with(density) { 10.dp.roundToPx() }
    val margin = with(density) { 16.dp.roundToPx() }
    val cardWidth = with(density) { 250.dp.roundToPx() }
    val menuWidth = with(density) { 252.dp.roundToPx() }
    val lift = with(density) { 14.dp.roundToPx() }
    // Where the card was placed: the layer below grows it out of the poster's own rectangle.
    val placedCard = remember { arrayOf(IntRect.Zero) }

    com.nuvio.tv.ui.components.OpenWindows.Track()
    Popup(
        popupPositionProvider = FullWindowPosition,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        val selectReady = remember { arrayOf(false) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .swallowHeldSelect(selectReady)
                .background(Color.Black.copy(alpha = 0.55f))
        ) {
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    if (meta != null) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                val p = progress.value
                                val placed = placedCard[0]
                                val from = anchor
                                if (from != null && placed.width > 0 && placed.height > 0) {
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = lerp(from.width / placed.width, 1f, p)
                                    scaleY = lerp(from.height / placed.height, 1f, p)
                                    translationX = lerp(from.left - placed.left, 0f, p)
                                    translationY = lerp(from.top - placed.top, 0f, p)
                                }
                            }
                        ) {
                            QuickLookInfoCard(
                                meta = meta,
                                contentAlpha = { ((progress.value - 0.35f) / 0.65f).coerceIn(0f, 1f) },
                                accent = accent
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.graphicsLayer {
                            val p = ((progress.value - 0.25f) / 0.75f).coerceIn(0f, 1f)
                            alpha = p
                            translationX = (1f - p) * -24f
                        }
                    ) {
                        QuickMenu(
                            title = title,
                            actions = actions,
                            firstFocus = firstFocus,
                            accent = accent
                        )
                    }
                }
            ) { measurables, constraints ->
                val screenW = constraints.maxWidth
                val screenH = constraints.maxHeight
                val cardMeasurable = if (meta != null) measurables[0] else null
                val menuMeasurable = measurables.last()
                val card = cardMeasurable?.measure(Constraints.fixedWidth(cardWidth).copy(maxHeight = screenH - margin * 2))
                val menu = menuMeasurable.measure(Constraints(maxWidth = menuWidth, maxHeight = screenH - margin * 2))
                val a = anchor ?: Rect(
                    (screenW / 2 - cardWidth / 2).toFloat(), (screenH / 3).toFloat(),
                    (screenW / 2).toFloat(), (screenH / 2).toFloat()
                )
                layout(screenW, screenH) {
                    var menuX: Int
                    var menuY: Int
                    if (card != null) {
                        val cx = a.left.toInt().coerceIn(margin, (screenW - card.width - margin).coerceAtLeast(margin))
                        val cy = (a.top.toInt() - lift).coerceIn(margin, (screenH - card.height - margin).coerceAtLeast(margin))
                        placedCard[0] = IntRect(cx, cy, cx + card.width, cy + card.height)
                        card.place(cx, cy)
                        menuX = cx + card.width + gap
                        if (menuX + menu.width > screenW - margin) menuX = cx - gap - menu.width
                        menuY = cy
                    } else {
                        menuX = (a.right.toInt() + gap)
                        if (menuX + menu.width > screenW - margin) menuX = a.left.toInt() - gap - menu.width
                        menuY = a.top.toInt()
                    }
                    menuX = menuX.coerceIn(margin, (screenW - menu.width - margin).coerceAtLeast(margin))
                    menuY = menuY.coerceIn(margin, (screenH - menu.height - margin).coerceAtLeast(margin))
                    menu.place(menuX, menuY)
                }
            }
        }
    }
}

@Composable
private fun QuickLookInfoCard(
    meta: MetaPreview,
    contentAlpha: () -> Float,
    accent: Color
) {
    val shape = RoundedCornerShape(20.dp)
    val image = meta.background ?: meta.landscapePoster ?: meta.backdropUrl ?: meta.poster
    val typeText = if (meta.type == ContentType.SERIES) stringResource(R.string.type_series) else stringResource(R.string.type_movie)
    val year = extractYearText(meta.type, meta.releaseInfo, meta.released, showFullDate = false)
    val runtime = formatHeroRuntime(meta.runtime)
    val metaLine = listOfNotNull(typeText, year, runtime).joinToString(" · ")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .overlayGlass(shape, accent)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF22242A))
        ) {
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f)))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .graphicsLayer { alpha = contentAlpha() }
            ) {
                if (!meta.logo.isNullOrBlank()) {
                    AsyncImage(
                        model = meta.logo,
                        contentDescription = meta.name,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomStart,
                        modifier = Modifier
                            .height(40.dp)
                            .widthIn(max = 180.dp)
                    )
                } else {
                    Text(
                        text = meta.name,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)
                .graphicsLayer { alpha = contentAlpha() },
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = metaLine,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!meta.ageRating.isNullOrBlank()) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = meta.ageRating,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
            if (meta.genres.isNotEmpty()) {
                Text(
                    text = meta.genres.take(3).joinToString(" · "),
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!meta.description.isNullOrBlank()) {
                Text(
                    text = meta.description,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickMenu(
    title: String,
    actions: List<QuickAction>,
    firstFocus: FocusRequester,
    accent: Color
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .width(252.dp)
            .overlayGlass(shape, accent)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 6.dp)
        )
        actions.forEachIndexed { index, action ->
            QuickRow(
                label = action.label,
                enabled = action.enabled,
                onClick = action.onClick,
                accent = accent,
                modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                leading = {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}

internal val RowStyleOptions: List<Pair<HomeRowStyle?, Int>> = listOf(
    null to R.string.home_row_style_default,
    HomeRowStyle.PORTRAIT to R.string.home_row_style_portrait,
    HomeRowStyle.LANDSCAPE to R.string.home_row_style_landscape,
    HomeRowStyle.TOP10_PORTRAIT to R.string.home_row_style_top10_portrait,
    HomeRowStyle.TOP10_LANDSCAPE to R.string.home_row_style_top10_landscape,
    HomeRowStyle.TIMELINE to R.string.home_row_style_timeline,
    HomeRowStyle.TIMELINE_LANDSCAPE to R.string.home_row_style_timeline_landscape,
    HomeRowStyle.TITLED_STRIP to R.string.home_row_style_titled_strip,
    HomeRowStyle.EXPANDING_POSTER to R.string.home_row_style_expanding_poster,
    HomeRowStyle.SPOTLIGHT_POSTER to R.string.home_row_style_spotlight_poster
)

/** The small card silhouette in front of each style name. */
@Composable
private fun RowStyleGlyph(style: HomeRowStyle?, color: Color) {
    val (w, h) = when {
        style == null -> 11.dp to 11.dp
        style == HomeRowStyle.TITLED_STRIP -> 14.dp to 7.dp
        style == HomeRowStyle.SPOTLIGHT_POSTER -> 9.dp to 11.dp
        style.isLandscape -> 14.dp to 9.dp
        else -> 9.dp to 13.dp
    }
    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(width = w, height = h)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
    }
}

/**
 * Styles with a size to pick. Expanding-poster and spotlight cards follow the screen height, titled
 * strip cards are large already, and "Default" has no size of its own.
 */
private val HomeRowStyle?.hasCardSize: Boolean
    get() = this != null && this != HomeRowStyle.EXPANDING_POSTER &&
        this != HomeRowStyle.SPOTLIGHT_POSTER && this != HomeRowStyle.TITLED_STRIP

/** The sizes offered beside a style; small is only for collection cards, in their own menu. */
private val StyleRowSizes = listOf(RowSize.MEDIUM, RowSize.LARGE)

/** "‹ Medium ›" after a style's name. An arrow fades at its end of the range. */
@Composable
private fun RowSizeStepper(size: RowSize, color: Color, focused: Boolean) {
    val label = stringResource(
        when (size) {
            RowSize.SMALL -> R.string.row_size_small
            RowSize.MEDIUM -> R.string.row_size_medium
            RowSize.LARGE -> R.string.row_size_large
        }
    )
    OptionStepper(
        label = label,
        atStart = size == StyleRowSizes.first(),
        atEnd = size == StyleRowSizes.last(),
        color = color,
        focused = focused
    )
}

/** "‹ Classic ›": how the ranking styles above it draw their numbers. */
@Composable
private fun RankFormatStepper(format: RankFormat, color: Color, focused: Boolean) {
    OptionStepper(
        label = stringResource(
            when (format) {
                RankFormat.CLASSIC -> R.string.rank_format_classic
                RankFormat.WIDE -> R.string.rank_format_wide
                RankFormat.OUTLINE -> R.string.rank_format_outline
                RankFormat.CORNER -> R.string.rank_format_corner
            }
        ),
        atStart = format == RankFormat.entries.first(),
        atEnd = format == RankFormat.entries.last(),
        color = color,
        focused = focused
    )
}

@Composable
private fun OptionStepper(label: String, atStart: Boolean, atEnd: Boolean, color: Color, focused: Boolean) {
    val textAlpha = if (focused) 1f else 0.55f
    @Composable
    fun arrow(text: String, active: Boolean) = Text(
        text = text,
        color = color.copy(alpha = if (!focused) 0f else if (active) 1f else 0.25f),
        fontSize = 16.sp,
        maxLines = 1
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        arrow("‹", active = !atStart)
        // A fixed width, so the arrows stay put while the name changes.
        Text(
            text = label,
            color = color.copy(alpha = textAlpha),
            fontSize = 12.sp,
            maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.width(58.dp)
        )
        arrow("›", active = !atEnd)
    }
}

/** Left and right step through the sizes; neither moves focus. */
private fun Modifier.stepRowSize(size: () -> RowSize, onSize: (RowSize) -> Unit): Modifier =
    stepSideways { step -> StyleRowSizes.getOrNull(StyleRowSizes.indexOf(size()) + step)?.let(onSize) }

private fun Modifier.stepSideways(onStep: (Int) -> Unit): Modifier =
    this.onPreviewKeyEvent { event ->
        val native = event.nativeKeyEvent
        val step = when (native.keyCode) {
            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> -1
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> 1
            else -> return@onPreviewKeyEvent false
        }
        if (native.action == android.view.KeyEvent.ACTION_DOWN) {
            onStep(step)
        }
        true
    }

/**
 * The row style list floating next to the card that was long-pressed: the current style is
 * filled white, the others are see-through, as in Nuvio Legacy. Left and right pick the card size
 * beside a style, for that style alone; OK applies both. [onSelect] gets no size when the row's size
 * is to stay as it is.
 */
@Composable
fun RowStylePicker(
    current: HomeRowStyle?,
    /** The row's key in [RowSizes]. */
    sizeKey: String,
    onSelect: (HomeRowStyle?, RowSize?) -> Unit,
    onDismiss: () -> Unit
) {
    val anchor = remember { PosterAnchor.recent(maxAgeMs = 60_000L) }
    val accent = NuvioTheme.colors.Secondary
    // The list names the ranking styles once; their number format has a row of its own.
    val listed = current?.listed
    var rankFormat by remember(sizeKey) { mutableStateOf(current?.rankFormat ?: RankFormat.CLASSIC) }
    val currentIndex = RowStyleOptions.indexOfFirst { it.first == listed }.coerceAtLeast(0)
    val requesters = remember { List(RowStyleOptions.size) { FocusRequester() } }
    LaunchedEffect(Unit) { runCatching { requesters[currentIndex].requestFocus() } }
    val sizes = remember(sizeKey) {
        androidx.compose.runtime.mutableStateMapOf<HomeRowStyle, RowSize>().apply {
            RowStyleOptions.forEach { (style, _) ->
                if (style != null && style.hasCardSize) {
                    val size = if (style == listed) RowSizes.of(sizeKey) else RowSizes.ofStyle(sizeKey, style.name)
                    put(style, size.takeIf { it in StyleRowSizes } ?: RowSize.MEDIUM)
                }
            }
        }
    }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(180)) }
    val density = LocalDensity.current
    val gap = with(density) { 12.dp.roundToPx() }
    val margin = with(density) { 16.dp.roundToPx() }
    val drop = with(density) { 40.dp.roundToPx() }

    com.nuvio.tv.ui.components.OpenWindows.Track()
    Popup(
        popupPositionProvider = FullWindowPosition,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        val selectReady = remember { arrayOf(false) }
        Layout(
            modifier = Modifier
                .fillMaxSize()
                .swallowHeldSelect(selectReady)
                .background(Color.Black.copy(alpha = 0.25f)),
            content = {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .graphicsLayer { alpha = appear.value }
                        .overlayGlass(RoundedCornerShape(20.dp), accent)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RowStyleOptions.forEachIndexed { index, (style, label) ->
                        val selected = style == listed
                        // Null for the styles without a size to pick.
                        val size = style?.let { sizes[it] }
                        QuickRow(
                            label = stringResource(label),
                            selected = selected,
                            onClick = {
                                onSelect(
                                    style?.withRankFormat(rankFormat),
                                    when {
                                        size != null -> size
                                        // "Follow settings" and a titled strip start at the usual size.
                                        (style == null || style == HomeRowStyle.TITLED_STRIP) &&
                                            style != listed -> RowSize.MEDIUM
                                        else -> null
                                    }
                                )
                            },
                            accent = accent,
                            trailing = if (size != null) {
                                { color, focused -> RowSizeStepper(size, color, focused) }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .heightIn(max = 36.dp)
                                .then(
                                    if (style != null && size != null) {
                                        Modifier.stepRowSize({ sizes[style] ?: size }) { sizes[style] = it }
                                    } else {
                                        Modifier
                                    }
                                )
                                .focusRequester(requesters[index]),
                            leading = {
                                RowStyleGlyph(style, if (selected) NuvioTheme.colors.OnSecondary else Color.White.copy(alpha = 0.85f))
                            }
                        )
                        if (style == HomeRowStyle.TOP10_LANDSCAPE) {
                            // OK applies the format to the row's ranking style, or starts the portrait one.
                            QuickRow(
                                label = stringResource(R.string.rank_format_title),
                                onClick = {
                                    val ranking = listed?.takeIf { it.decoration == HomeRowDecoration.RANK }
                                        ?: HomeRowStyle.TOP10_PORTRAIT
                                    onSelect(ranking.withRankFormat(rankFormat), sizes[ranking])
                                },
                                accent = accent,
                                trailing = { color, focused -> RankFormatStepper(rankFormat, color, focused) },
                                modifier = Modifier
                                    .heightIn(max = 36.dp)
                                    .stepSideways { step ->
                                        RankFormat.entries.getOrNull(rankFormat.ordinal + step)?.let { rankFormat = it }
                                    },
                                leading = {
                                    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "1",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        ) { measurables, constraints ->
            val screenW = constraints.maxWidth
            val screenH = constraints.maxHeight
            val panel = measurables[0].measure(Constraints(maxWidth = screenW, maxHeight = screenH - margin * 2))
            val a = anchor ?: Rect(screenW / 3f, screenH / 3f, screenW / 3f, screenH * 2f / 3f)
            layout(screenW, screenH) {
                var x = a.right.toInt() + gap
                if (x + panel.width > screenW - margin) x = a.left.toInt() - gap - panel.width
                val y = (a.bottom.toInt() + drop - panel.height)
                panel.place(
                    x.coerceIn(margin, (screenW - panel.width - margin).coerceAtLeast(margin)),
                    y.coerceIn(margin, (screenH - panel.height - margin).coerceAtLeast(margin))
                )
            }
        }
    }
}

internal object QuickIcons {
    val Save = Icons.Default.BookmarkBorder
    val Saved = Icons.Default.Bookmark
    val Watched = Icons.Default.Visibility
    val Unwatched = Icons.Default.VisibilityOff
    val RowStyle = Icons.Default.ViewAgenda
    val CardSize = Icons.Default.PhotoSizeSelectLarge
    val Lists = Icons.AutoMirrored.Filled.PlaylistAdd
}
