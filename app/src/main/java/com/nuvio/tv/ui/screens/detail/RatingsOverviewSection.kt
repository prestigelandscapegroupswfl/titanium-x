package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.components.glass.overlayGlass
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.domain.model.RottenTomatoesStatus
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.rememberRawSvgPainter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Nuvio Legacy's "Puanlar" block (notasui.c, IMG_5071 / IMG_5076): a summary card on the left —
 * the 0–100 average of every source, critics vs audience with a split bar, who rates higher and
 * the lowest / highest source — and a grid of one tile per source on the right: logo, name, the
 * score in the source's own scale, its distance from the average and a bar with the average
 * marked on it.
 */

private enum class RatingGroup { CRITICS, AUDIENCE }

private sealed interface RatingLogo {
    data class Raw(@RawRes val res: Int) : RatingLogo
    data class Drawable(@DrawableRes val res: Int) : RatingLogo
}

private data class RatingSourceScore(
    val label: String,
    val shortLabel: String,
    val norm100: Int,
    val text: String,
    val group: RatingGroup,
    val logo: RatingLogo,
    val logoHeight: Dp
)

private data class RatingsSummary(
    val count: Int,
    val average: Int,
    val critics: Int?,
    val audience: Int?,
    val lowest: RatingSourceScore?,
    val highest: RatingSourceScore?
)

private fun oneDecimal(value: Double): String = String.format(Locale.getDefault(), "%.1f", value)

/** Legacy's order: IMDb, RT, Popcornmeter, Metacritic, Trakt, TMDB, Letterboxd, MAL. */
private fun ratingSources(r: MDBListRatings): List<RatingSourceScore> = buildList {
    r.imdb?.takeIf { it > 0 }?.let {
        add(RatingSourceScore("IMDb", "IMDb", (it * 10).roundToInt(), oneDecimal(it),
            RatingGroup.AUDIENCE, RatingLogo.Raw(R.raw.imdb_logo_2016), 14.dp))
    }
    r.tomatoes?.takeIf { it > 0 }?.let {
        val logo = when (r.tomatoesStatus) {
            RottenTomatoesStatus.CERTIFIED_FRESH -> R.raw.mdblist_tomatoes_certified
            RottenTomatoesStatus.ROTTEN -> R.raw.mdblist_tomatoes_rotten
            else -> R.raw.mdblist_tomatoes
        }
        add(RatingSourceScore("Rotten Tomatoes", "Rotten Tomatoes", it.roundToInt(), "${it.roundToInt()}%",
            RatingGroup.CRITICS, RatingLogo.Raw(logo), 20.dp))
    }
    r.audience?.takeIf { it > 0 }?.let {
        val logo = when (r.audienceStatus) {
            RottenTomatoesStatus.VERIFIED_HOT -> R.drawable.mdblist_audience_verified_hot
            RottenTomatoesStatus.STALE -> R.drawable.mdblist_audience_stale
            else -> R.drawable.mdblist_audience
        }
        add(RatingSourceScore("Popcornmeter", "Popcornmeter", it.roundToInt(), "${it.roundToInt()}%",
            RatingGroup.AUDIENCE, RatingLogo.Drawable(logo), 20.dp))
    }
    r.metacritic?.takeIf { it > 0 }?.let {
        add(RatingSourceScore("Metacritic", "Metacritic", it.roundToInt(), "${it.roundToInt()}",
            RatingGroup.CRITICS, RatingLogo.Drawable(R.drawable.mdblist_metacritic), 20.dp))
    }
    r.trakt?.takeIf { it > 0 }?.let {
        add(RatingSourceScore("Trakt", "Trakt", it.roundToInt(), "${it.roundToInt()}%",
            RatingGroup.AUDIENCE, RatingLogo.Raw(R.raw.trakt_tv_favicon), 20.dp))
    }
    r.tmdb?.takeIf { it > 0 }?.let {
        add(RatingSourceScore("TMDB", "TMDB", it.roundToInt(), "${it.roundToInt()}%",
            RatingGroup.AUDIENCE, RatingLogo.Raw(R.raw.mdblist_tmdb), 20.dp))
    }
    r.letterboxd?.takeIf { it > 0 }?.let {
        val norm = (it * 20).roundToInt()
        add(RatingSourceScore("Letterboxd", "Letterboxd", norm, "$norm%",
            RatingGroup.AUDIENCE, RatingLogo.Raw(R.raw.mdblist_letterboxd), 20.dp))
    }
    r.mal?.takeIf { it > 0 }?.let {
        add(RatingSourceScore("MyAnimeList", "MAL", (it * 10).roundToInt(), oneDecimal(it),
            RatingGroup.AUDIENCE, RatingLogo.Raw(R.raw.mdblist_mal), 18.dp))
    }
}.map { it.copy(norm100 = it.norm100.coerceIn(0, 100)) }

/** Round half up, as Legacy's nf_resumo does. */
private fun roundedMean(values: List<Int>): Int? =
    if (values.isEmpty()) null else (values.sum() * 2 + values.size) / (values.size * 2)

private fun summarize(sources: List<RatingSourceScore>): RatingsSummary = RatingsSummary(
    count = sources.size,
    average = roundedMean(sources.map { it.norm100 }) ?: 0,
    critics = roundedMean(sources.filter { it.group == RatingGroup.CRITICS }.map { it.norm100 }),
    audience = roundedMean(sources.filter { it.group == RatingGroup.AUDIENCE }.map { it.norm100 }),
    lowest = sources.minByOrNull { it.norm100 },
    highest = sources.maxByOrNull { it.norm100 }
)

private val RatingOrange = Color(0xFFF08A4B)
private val RatingYellow = Color(0xFFE8C547)
private val RatingGreen = Color(0xFF43D39E)
private val CriticsBlue = Color(0xFF7CC4FF)
private val AudienceLilac = Color(0xFFC9A7FF)
private val TextDim = Color(0xFFB4B8C0)
private val TextFaint = Color(0xFF8C9098)

/** Legacy's band: orange under 70, yellow up to 82, green above. */
private fun bandColor(norm100: Int): Color = when {
    norm100 < 70 -> RatingOrange
    norm100 <= 82 -> RatingYellow
    else -> RatingGreen
}

private const val GRID_COLUMNS = 3
private const val FULL_GRID_ROWS = 3
private val SCORE_CARD_WIDTH = 240.dp
private val SCORE_CARD_MIN_HEIGHT = 216.dp
private val COLUMN_GAP = 12.dp
private val TILE_GAP = 8.dp
private val TILE_HEIGHT = 67.dp
private val TILE_MAX_WIDTH = 210.dp

@Composable
fun RatingsOverviewSection(
    ratings: MDBListRatings,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null
) {
    val sources = remember(ratings) { ratingSources(ratings) }
    if (sources.isEmpty()) return
    val summary = remember(sources) { summarize(sources) }
    val rows = (sources.size + GRID_COLUMNS - 1) / GRID_COLUMNS
    val gridHeight = TILE_HEIGHT * rows + TILE_GAP * (rows - 1)
    val cardHeight = max(gridHeight.value, SCORE_CARD_MIN_HEIGHT.value).dp
    var focused by remember { mutableStateOf(false) }

    // One focus stop for the whole section: Down from the episodes (series) or the hero
    // (movies) lands here, so the list scrolls the section into view instead of skipping it.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            // Down goes to the active people tab: plain focus search picked whichever tab lay
            // nearest and switched the section under it.
            .focusProperties { if (downFocusRequester != null) down = downFocusRequester }
            .focusable()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = NuvioTheme.spacing.xxxl),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ratings_overview_title),
                style = MaterialTheme.typography.titleLarge,
                color = NuvioTheme.colors.TextPrimary
            )
            if (focused) {
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .width(28.dp)
                        .height(3.dp)
                        .background(NuvioTheme.colors.Secondary, RoundedCornerShape(2.dp))
                )
            }
        }
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NuvioTheme.spacing.xxxl)
        ) {
            val gridWidth = maxWidth - SCORE_CARD_WIDTH - COLUMN_GAP
            val tileWidth = ((gridWidth - TILE_GAP * (GRID_COLUMNS - 1)) / GRID_COLUMNS)
                .coerceAtMost(TILE_MAX_WIDTH)
            // The card's height follows its text, so it is measured first: three rows of tiles
            // then stretch to end level with it. Fewer rows keep their own height.
            val fillsCard = rows >= FULL_GRID_ROWS
            Layout(content = {
                ScoreCard(
                    summary = summary,
                    modifier = Modifier
                        .width(SCORE_CARD_WIDTH)
                        // At least as tall as the tiles; taller when its lines need it (the
                        // last line was cut with few sources).
                        .heightIn(min = cardHeight)
                )
                Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    sources.chunked(GRID_COLUMNS).forEach { rowSources ->
                        Row(
                            modifier = if (fillsCard) Modifier.weight(1f) else Modifier.height(TILE_HEIGHT),
                            horizontalArrangement = Arrangement.spacedBy(TILE_GAP)
                        ) {
                            rowSources.forEach { source ->
                                SourceTile(
                                    source = source,
                                    average = summary.average,
                                    showDelta = summary.count > 1,
                                    modifier = Modifier
                                        .width(tileWidth)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }) { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val card = measurables[0].measure(loose)
                val gap = COLUMN_GAP.roundToPx()
                val gridSpace = loose.copy(maxWidth = (constraints.maxWidth - card.width - gap).coerceAtLeast(0))
                val grid = measurables[1].measure(
                    if (fillsCard) gridSpace.copy(minHeight = card.height, maxHeight = card.height) else gridSpace
                )
                layout(constraints.maxWidth, maxOf(card.height, grid.height)) {
                    card.placeRelative(0, 0)
                    grid.placeRelative(card.width + gap, 0)
                }
            }
        }
    }
}

/** The same dark glass as the app's windows. */
@Composable
private fun Modifier.ratingsPanel(radius: Dp): Modifier {
    val accent = NuvioTheme.colors.Secondary
    val shape = RoundedCornerShape(radius)
    return this
        .overlayGlass(shape, accent)
}

@Composable
private fun ScoreCard(summary: RatingsSummary, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .ratingsPanel(12.dp)
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = summary.average.toString(),
                fontSize = 62.sp,
                lineHeight = 62.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF5F5F5),
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = stringResource(R.string.ratings_overview_out_of_100),
                fontSize = 12.sp,
                color = TextDim,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
        Text(
            text = if (summary.count > 1) {
                stringResource(R.string.ratings_overview_average_of, summary.count)
            } else {
                stringResource(R.string.ratings_overview_single_source)
            },
            fontSize = 12.sp,
            color = TextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val critics = summary.critics
        val audience = summary.audience
        if (critics != null && audience != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                GroupFigure(critics, stringResource(R.string.ratings_overview_critics))
                GroupFigure(audience, stringResource(R.string.ratings_overview_audience))
            }
            Spacer(modifier = Modifier.height(5.dp))
            val total = (critics + audience).coerceAtLeast(1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(critics.coerceAtLeast(1).toFloat() / total)
                        .height(7.dp)
                        .background(CriticsBlue, RoundedCornerShape(50))
                )
                Box(
                    modifier = Modifier
                        .weight(audience.coerceAtLeast(1).toFloat() / total)
                        .height(7.dp)
                        .background(AudienceLilac, RoundedCornerShape(50))
                )
            }
            Spacer(modifier = Modifier.height(13.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.09f))
            )
            Spacer(modifier = Modifier.height(10.dp))
            val diff = audience - critics
            Text(
                text = when {
                    abs(diff) <= 3 -> stringResource(R.string.ratings_overview_agree)
                    diff > 0 -> stringResource(R.string.ratings_overview_audience_higher, diff)
                    else -> stringResource(R.string.ratings_overview_critics_higher, -diff)
                },
                fontSize = 14.sp,
                lineHeight = 18.sp,
                color = TextDim,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.weight(1f))
        val low = summary.lowest
        val high = summary.highest
        if (summary.count > 1 && low != null && high != null) {
            // The lowest and the highest each keep a line of their own.
            stringResource(
                R.string.ratings_overview_low_high,
                low.shortLabel, low.norm100, high.shortLabel, high.norm100
            ).lines().forEach { line ->
                Text(
                    text = line,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = TextFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GroupFigure(value: Int, label: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = value.toString(),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFF5F5F5),
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextDim,
            maxLines = 1,
            modifier = Modifier.padding(bottom = 1.dp)
        )
    }
}

@Composable
private fun ratingLogoPainter(logo: RatingLogo): Painter = when (logo) {
    is RatingLogo.Raw -> rememberRawSvgPainter(logo.res, 40.dp)
    is RatingLogo.Drawable -> painterResource(logo.res)
}

@Composable
private fun SourceTile(
    source: RatingSourceScore,
    average: Int,
    showDelta: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .ratingsPanel(12.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = ratingLogoPainter(source.logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                modifier = Modifier
                    // Only the IMDb mark, the shortest one, is wider than it is tall.
                    .width(if (source.logoHeight < 18.dp) 30.dp else 22.dp)
                    .height(source.logoHeight)
            )
            Text(
                text = source.label,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = Color(0xFFBEC2CA),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = source.text,
                    fontSize = 20.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF5F5F5),
                    maxLines = 1
                )
                if (showDelta) {
                    val d = source.norm100 - average
                    Text(
                        text = when {
                            d > 0 -> "+$d"
                            d < 0 -> "−${-d}"
                            else -> "0"
                        },
                        fontSize = 12.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            d > 0 -> RatingGreen
                            d < 0 -> RatingOrange
                            else -> TextFaint
                        },
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        ScoreBar(
            norm100 = source.norm100,
            average = average.takeIf { showDelta },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 8.dp)
        )
    }
}

@Composable
private fun ScoreBar(norm100: Int, average: Int?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        val fill = (maxWidth * (norm100 / 100f)).coerceAtLeast(4.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
        )
        Box(
            modifier = Modifier
                .width(fill)
                .height(4.dp)
                .background(bandColor(norm100), RoundedCornerShape(50))
        )
        if (average != null) {
            Box(
                modifier = Modifier
                    .offset(x = maxWidth * (average / 100f) - 0.5.dp)
                    .size(width = 1.dp, height = 8.dp)
                    .background(Color.White.copy(alpha = 0.72f))
            )
        }
    }
}
