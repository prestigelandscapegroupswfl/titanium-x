package com.nuvio.tv.ui.screens.home

import androidx.compose.ui.draw.clipToBounds

import kotlin.math.roundToInt
import kotlinx.coroutines.launch

import androidx.compose.ui.layout.layout

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.nuvio.tv.ui.theme.NuvioTheme

/** Expanding-poster row in focus: its header sits this far down the screen (Prime Video: ~19%). */
internal const val EXPAND_ROW_TOP_FRACTION = 0.19f

/** Spotlight row (Apple TV style): header position and card height as shares of the screen. */
internal const val SPOTLIGHT_ROW_TOP_FRACTION = 0.14f
internal const val SPOTLIGHT_ROW_CARD_HEIGHT_FRACTION = 0.64f
internal const val SPOTLIGHT_CARD_ASPECT = 0.8f

/** Expanding-poster row: card height as a share of the screen height (Prime Video: ~54%). */
internal const val EXPAND_ROW_CARD_HEIGHT_FRACTION = 0.54f

/** How long focus rests in an "expanding poster" row before its cards load their wide art ahead. */
internal const val EXPAND_ROW_WIDEN_DELAY_MS = 350L

/** "Trailer Delay" setting in ms: an expanding-poster card starts its trailer after this long. */
internal val LocalExpandRowTrailerDelayMs = androidx.compose.runtime.staticCompositionLocalOf { 7000L }

/**
 * Key of the expanding-poster row that focus has settled in. The row's lead card is always wide;
 * while this is set, the row's other cards load their wide art ahead too.
 */
internal val LocalWideExpandRowKey =
    androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.State<String?>> {
        androidx.compose.runtime.mutableStateOf(null)
    }

/** Ranks get a number only up to this position, as in a "Top 25" row. */
internal const val MODERN_RANK_LIMIT = 25

/**
 * Lays a big solid rank number to the left of [card], as Nuvio Legacy does: the number
 * sits in the gap before the card, its baseline on the card's bottom edge, and the card,
 * drawn on top, covers only its right tip ([RANK_TUCK] of its width). Every rank has the
 * same size (digits ~43% of the card height); two-digit ranks do not shrink, their gap
 * grows instead. A one-digit rank leaves [RANK_GAP_FRACTION] of the card height between
 * cards, and every rank keeps the same small clearance to the previous card. The first one has
 * no card before it and starts at the row's edge.
 */
@Composable
internal fun ModernRankedCard(
    rank: Int,
    cardHeight: Dp,
    itemSpacing: Dp = 0.dp,
    color: Color = Color(0xFFDADADA),
    card: @Composable () -> Unit
) {
    val density = LocalDensity.current
    // Digits are ~0.72 of the font size tall, so this makes them ~43% of the card.
    val fontSize = with(density) { (cardHeight * RANK_DIGIT_HEIGHT / RANK_DIGIT_EM).toSp() }
    val style = remember(fontSize, color) { rankStyle(fontSize, color) }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val (digitPx, rankPx) = remember(rank, style) {
        measurer.measure("8", style).size.width.toFloat() to
            measurer.measure(rank.toString(), style).size.width.toFloat()
    }
    val slotPx = with(density) {
        val gapPx = (cardHeight * RANK_GAP_FRACTION - itemSpacing).toPx()
        // The clearance a one-digit rank leaves to the previous card, kept for every rank.
        val clearance = (gapPx - digitPx * (1f - RANK_TUCK)).coerceAtLeast((cardHeight * 0.04f).toPx())
        if (rank == 1) {
            // No card before it: the digit itself starts where the row's title does.
            rankPx * (1f - RANK_TUCK) - fontSize.toPx() * RANK_ONE_INSET
        } else {
            clearance + rankPx * (1f - RANK_TUCK)
        }
    }
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .width(with(density) { slotPx.toDp() })
                .height(cardHeight)
        ) {
            Text(
                text = rank.toString(),
                style = style,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.layout { measurable, _ ->
                    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints())
                    val baseline = placeable[androidx.compose.ui.layout.FirstBaseline]
                        .takeIf { it != androidx.compose.ui.layout.AlignmentLine.Unspecified }
                        ?: placeable.height
                    val boxHeight = cardHeight.roundToPx()
                    layout(0, boxHeight) {
                        // Right edge sits RANK_TUCK of the number's width inside the card;
                        // the baseline lands on the card's bottom edge.
                        val x = (slotPx - placeable.width * (1f - RANK_TUCK)).roundToInt()
                        placeable.place(x, boxHeight - baseline)
                    }
                }
            )
        }
        card()
    }
}

/** Rank digits' height as a share of the card height (Legacy's "9"). */
private const val RANK_DIGIT_HEIGHT = 0.43f
/** Digit height as a share of the font size. */
private const val RANK_DIGIT_EM = 0.72f
/** Share of the number's width that runs under its card. */
private const val RANK_TUCK = 0.20f
/** Empty space the font leaves to the left of a "1", as a share of the font size. */
private const val RANK_ONE_INSET = 0.05f
/** Gap between cards for a one-digit rank, as a share of the card height. */
private const val RANK_GAP_FRACTION = 0.35f

private fun rankStyle(fontSize: androidx.compose.ui.unit.TextUnit, color: Color) = TextStyle(
    fontSize = fontSize,
    lineHeight = fontSize,
    fontWeight = FontWeight.Black,
    letterSpacing = (-0.06).em,
    color = color,
    shadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 6f), blurRadius = 18f)
)

private val TIMELINE_YEAR_REGEX = Regex("""(19|20)\d{2}""")

internal fun timelineYear(releaseInfo: String?, released: String?): String? =
    releaseInfo?.let { TIMELINE_YEAR_REGEX.find(it)?.value } ?: released?.let { TIMELINE_YEAR_REGEX.find(it)?.value }

private val TIMELINE_NAME_TERMS = listOf(
    "saga", "franquia", "franchise", "filmograf", "timeline", "cronolog", "kronolog",
    "linha do tempo", "zaman çizelgesi"
)
private val TURKISH_LOCALE: java.util.Locale = java.util.Locale.forLanguageTag("tr")

/**
 * The decoration a catalog row gets when nobody picked a style for it (Legacy home.c
 * perfilCatalogo): a saga, filmography or chronology row is about order, so it becomes a
 * timeline. Reads only the catalog's public name. Lowercased both ways, so "KRONOLOJİ" and
 * "TIMELINE" both match.
 */
internal fun autoCatalogRowDecoration(catalogName: String): com.nuvio.tv.domain.model.HomeRowDecoration {
    val root = catalogName.lowercase(java.util.Locale.ROOT)
    val turkish = catalogName.lowercase(TURKISH_LOCALE)
    return if (TIMELINE_NAME_TERMS.any { root.contains(it) || turkish.contains(it) }) {
        com.nuvio.tv.domain.model.HomeRowDecoration.TIMELINE
    } else {
        com.nuvio.tv.domain.model.HomeRowDecoration.NONE
    }
}

private val TIMELINE_DATE_REGEX = Regex("""(19|20)\d{2}-\d{2}-\d{2}""")

/**
 * Where a title goes on a timeline row: its release date ("2014-11-05") when [released] has one
 * in the year the row shows, else just the year, so a year-only title sorts before the dated
 * ones of its year. Null when there is no year: those go last.
 */
internal fun timelineSortKey(releaseInfo: String?, released: String?): String? {
    val year = timelineYear(releaseInfo, released) ?: return null
    val date = released?.let { TIMELINE_DATE_REGEX.find(it)?.value }
    return if (date != null && date.startsWith(year)) date else year
}

/**
 * Puts [card] over a timeline (Nuvio Legacy "Linha do tempo", desenhaLinhaTempo): a thin grey
 * line runs under the whole row with a dot under each card, and an accent line runs over it
 * from the first dot to the focused one. [headColumn] is the row's focus position, animated
 * by a spring, so the accent part grows and shrinks with focus; dots up to it are accent,
 * the rest grey. The focused card's dot is larger, glows, and shows its year in a pill.
 *
 * [revealColumn] is how far the line has drawn itself since the row came on screen, in
 * columns: nothing right of it is drawn (line, dot, year, tick). A year is written under the
 * dot only when it differs from [previousYear]; a short tick in the gap on the left marks a
 * new decade. Everything here is drawn: focus never re-measures the card.
 */
@Composable
internal fun ModernTimelineCard(
    year: String?,
    previousYear: String?,
    itemSpacing: Dp,
    index: Int,
    isLast: Boolean,
    headColumn: () -> Float,
    revealColumn: () -> Float,
    rowFocused: () -> Boolean,
    /** Large portrait rows: line and year sit closer to the card, so both fit on the screen. */
    compact: Boolean = false,
    card: @Composable () -> Unit
) {
    val lineY = if (compact) TIMELINE_COMPACT_LINE_Y else TIMELINE_LINE_Y
    val stripHeight = if (compact) TIMELINE_COMPACT_STRIP_HEIGHT else TIMELINE_STRIP_HEIGHT
    val yearGap = if (compact) 8.dp else 10.dp
    var focused by remember { mutableStateOf(false) }
    val accent = NuvioTheme.colors.Secondary
    val lineColor = Color.White.copy(alpha = 0.22f)
    val restDotColor = Color.White.copy(alpha = 0.55f)
    val tickColor = Color.White.copy(alpha = 0.30f)
    val dotSize by animateDpAsState(if (focused) 12.dp else 7.dp, tween(220), label = "timelineDotSize")
    val newYear = year != null && year != previousYear
    val yearNum = year?.toIntOrNull()
    val previousNum = previousYear?.toIntOrNull()
    val newDecade = index > 0 && yearNum != null && previousNum != null && yearNum / 10 != previousNum / 10
    Column(
        modifier = Modifier
            .onFocusChanged { focused = it.hasFocus }
            .drawBehind {
                // The line runs across this card and half the gap on each side, so the
                // segments of neighbouring cards join into one line.
                val y = size.height - stripHeight.toPx() + lineY.toPx()
                val extra = itemSpacing.toPx() / 2f + 1f
                val center = size.width / 2f
                val pitch = size.width + itemSpacing.toPx()
                val reveal = revealColumn()
                val revealX = center + (reveal - index) * pitch
                val lineEnd = minOf(size.width + extra, revealX)
                if (lineEnd > -extra) {
                    drawLine(
                        color = lineColor,
                        start = Offset(-extra, y),
                        end = Offset(lineEnd, y),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
                // The accent part: from the line's left end (under the first card too, so
                // the first dot has accent on both sides) to the focus position.
                val headX = center + (headColumn() - index) * pitch
                val startX = -extra
                // On the last card nothing follows the dot: the accent runs on to the line's end.
                val tail = if (isLast) (headColumn() - (index - 1)).coerceIn(0f, 1f) * (size.width + extra - center) else 0f
                val endX = minOf(headX + tail, lineEnd)
                if (endX > startX) {
                    drawLine(
                        color = accent.copy(alpha = if (rowFocused()) 0.95f else 0.55f),
                        start = Offset(startX, y),
                        end = Offset(endX, y),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                // A new decade: a short upright tick in the gap before this card.
                if (newDecade && index <= reveal + 0.01f) {
                    drawLine(
                        color = tickColor,
                        start = Offset(-itemSpacing.toPx() / 2f, y - 6.dp.toPx()),
                        end = Offset(-itemSpacing.toPx() / 2f, y + 6.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        card()
        Box(
            modifier = Modifier
                .height(stripHeight)
                .graphicsLayer { alpha = if (index <= revealColumn() + 0.01f) 1f else 0f },
            contentAlignment = Alignment.TopCenter
        ) {
            // A fixed box at the largest size; the dot grows in the draw phase only, so focus
            // never re-measures the card.
            Box(
                modifier = Modifier
                    .padding(top = lineY - TIMELINE_DOT_MAX / 2)
                    .size(TIMELINE_DOT_MAX)
                    .drawBehind {
                        if (focused) drawCircle(color = accent.copy(alpha = 0.35f), radius = 9.dp.toPx())
                        val lit = index <= headColumn() + 0.01f
                        drawCircle(color = if (lit) accent else restDotColor, radius = dotSize.toPx() / 2f)
                    }
            )
            if (focused && year != null) {
                Text(
                    text = year,
                    color = NuvioTheme.colors.OnSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(top = lineY + yearGap)
                        .background(accent, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 1.dp)
                )
            } else if (newYear) {
                Text(
                    text = year.orEmpty(),
                    color = TIMELINE_YEAR_COLOR,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = lineY + yearGap + 1.dp)
                )
            }
        }
    }
}

/**
 * The focused title's year in a timeline row's header, in the accent. When focus moves it
 * counts year by year to the new one on a spring (Legacy tempoAno, NV_MOLA_FOCO * 0.6).
 */
@Composable
internal fun ModernTimelineYearCounter(
    indexState: MutableIntState,
    years: List<Int?>,
    style: TextStyle,
    bottomPadding: Dp
) {
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(years) {
        androidx.compose.runtime.snapshotFlow { indexState.intValue }.collect { index ->
            val target = years.getOrNull(index) ?: return@collect
            if (shown.value < 1000f) {
                shown.snapTo(target.toFloat())
            } else {
                launch { shown.animateTo(target.toFloat(), TIMELINE_YEAR_SPRING) }
            }
        }
    }
    if (indexState.intValue < 0 || years.getOrNull(indexState.intValue) == null) return
    val value = shown.value
    if (value < 1000f) return
    Text(
        text = value.roundToInt().toString(),
        style = style,
        color = NuvioTheme.colors.Secondary,
        modifier = Modifier.withoutRowHeight().padding(end = 14.dp, bottom = bottomPadding)
    )
}

private val TIMELINE_YEAR_COLOR = Color(0xFFAAB0BC)

/** Legacy NV_MOLA_FOCO * 0.6: w = 15 rad/s, so stiffness w² = 225. */
private val TIMELINE_YEAR_SPRING: androidx.compose.animation.core.AnimationSpec<Float> =
    androidx.compose.animation.core.spring(
        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
        stiffness = 225f
    )

/** The line drawing itself in when a timeline row comes on screen: 900 ms, cubic ease-out. */
internal val TIMELINE_REVEAL_SPEC: androidx.compose.animation.core.AnimationSpec<Float> =
    tween(durationMillis = 900, easing = { t -> 1f - (1f - t) * (1f - t) * (1f - t) })

private val TIMELINE_STRIP_HEIGHT = 46.dp
private val TIMELINE_DOT_MAX = 12.dp
private val TIMELINE_LINE_Y = 14.dp
private val TIMELINE_COMPACT_LINE_Y = 10.dp
internal val TIMELINE_COMPACT_STRIP_HEIGHT = 38.dp

/** A large portrait timeline row sits this much higher than the others while it has focus. */
internal val LARGE_TIMELINE_ROW_LIFT = 12.dp

/** Free space under a row of large portrait cards, and under the years of a large timeline. */
internal val LARGE_ROW_BOTTOM_MARGIN = 16.dp
internal val LARGE_TIMELINE_BOTTOM_MARGIN = 5.dp

/** Titled strip cards are this much larger than the row's landscape cards. */
internal const val MODERN_STRIP_SCALE = 1.45f

/**
 * Horizontal row scroll of Nuvio Legacy (anim_mola2, w = 11.5 rad/s): a critically damped
 * spring that starts slowly, never overshoots, and chases a new target without restarting
 * when the key is held. Compose stiffness = w².
 */
internal val LEGACY_ROW_SCROLL_SPRING: androidx.compose.animation.core.AnimationSpec<Float> =
    androidx.compose.animation.core.spring(
        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
        stiffness = 132f
    )

/** How the timeline's accent line follows focus (Legacy NV_MOLA_FOCO, w = 25 rad/s). */
internal val TIMELINE_HEAD_SPRING: androidx.compose.animation.core.AnimationSpec<Float> =
    androidx.compose.animation.core.spring(
        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
        stiffness = 625f
    )


/**
 * For what a row's header shows only while the row has focus: drawn where it would be, centred in
 * the header, but adding nothing to its height. The counter is taller than the title, so it used to
 * push the row's cards down 3 dp each time focus came in, and let them jump back when it left.
 */
private fun Modifier.withoutRowHeight(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    layout(placeable.width, 0) { placeable.placeRelative(0, -placeable.height / 2) }
}

/** Short accent line written right after a row's title while the row has focus. */
@Composable
internal fun ModernRowTitleAccent(
    indexState: MutableIntState,
    bottomPadding: Dp
) {
    if (indexState.intValue < 0) return
    Box(
        modifier = Modifier
            .withoutRowHeight()
            .padding(start = 12.dp, bottom = bottomPadding)
            .width(28.dp)
            .height(3.dp)
            .background(NuvioTheme.colors.Secondary, RoundedCornerShape(2.dp))
    )
}

/** "4 / 20" position counter, shown at the end of a row header while it has focus. */
@Composable
internal fun androidx.compose.foundation.layout.RowScope.ModernRowCounter(
    indexState: MutableIntState,
    total: Int,
    hasMore: Boolean,
    bottomPadding: Dp,
    /** Drawn just left of the counter while the row has focus (a timeline row's year). */
    beforeCounter: (@Composable () -> Unit)? = null
) {
    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
    val index = indexState.intValue
    if (index < 0 || total <= 0) return
    beforeCounter?.invoke()
    // Legacy: a dark pill behind the counter, so it stays readable over bright hero art.
    Text(
        text = "${index + 1} / $total${if (hasMore) "+" else ""}",
        color = Color(0xFFEEF0F5),
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .withoutRowHeight()
            .padding(end = 52.dp, bottom = bottomPadding)
            .background(Color(0xFF0A0B0E).copy(alpha = 0.62f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
