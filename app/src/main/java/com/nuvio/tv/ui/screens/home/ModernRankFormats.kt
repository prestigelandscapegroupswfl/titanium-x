package com.nuvio.tv.ui.screens.home

import android.content.Context
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.RankFormat
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.flow.collectLatest

/**
 * The numbers of one ranking row in the wide (Prime Video) or outline (Netflix) format, sized for
 * its cards. One per row: the paints are shared by its cards, and the row's scroll asks it how much
 * room a number takes, so that the number comes on screen with its card.
 */
internal class RankNumbers(
    context: Context,
    val format: RankFormat,
    isLandscape: Boolean,
    cardHeight: Dp,
    itemSpacing: Dp,
    density: Density
) {
    /** Where a number's digits are drawn, and the room it takes before its card, in pixels. */
    class Placed(val text: String, val digitX: FloatArray, val inkWidth: Float, val lead: Float, val room: Float)

    private val outline = format == RankFormat.OUTLINE
    private val cardHeightPx = with(density) { cardHeight.toPx() }
    private val digitHeight = cardHeightPx * when {
        outline -> OUTLINE_HEIGHT
        isLandscape -> WIDE_HEIGHT_LANDSCAPE
        else -> WIDE_HEIGHT_PORTRAIT
    }
    private val outlineWidth = with(density) { 2.5.dp.toPx() }
    private val gap = with(density) { 4.dp.toPx() }
    private val leadPx = with(density) {
        (cardHeightPx * WIDE_LEAD + 8.dp.toPx() - itemSpacing.toPx()).coerceAtLeast(0f)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ResourcesCompat.getFont(
            context,
            if (outline) R.font.rank_digits_outline else R.font.rank_digits_wide
        )
        textSize = digitHeight / DIGIT_EM
        color = if (outline) OUTLINE_FILL else android.graphics.Color.WHITE
    }
    private val stroke = Paint(fill).apply {
        style = Paint.Style.STROKE
        strokeWidth = outlineWidth * 2f
        strokeJoin = Paint.Join.ROUND
        color = OUTLINE_STROKE
    }
    private val digitWidth = Rect().let { fill.getTextBounds("8", 0, 1, it); it.width().toFloat() }
    private val placed = HashMap<Int, Placed>()

    val baseline: Float = (cardHeightPx + digitHeight) / 2f

    /** How far right, under its card, a number rests until its card has focus. */
    val restShift: Float = if (outline) 0f else digitWidth * WIDE_REST_SHIFT

    fun placed(rank: Int): Placed = placed.getOrPut(rank) {
        val text = rank.toString()
        val spacing = fill.textSize * if (outline) OUTLINE_SPACING else WIDE_SPACING
        val edge = if (outline) outlineWidth else 0f
        val bounds = Rect()
        val xs = FloatArray(text.length)
        var pen = 0f
        var end = 0f
        text.forEachIndexed { i, _ ->
            fill.getTextBounds(text, i, i + 1, bounds)
            if (i == 0) pen = edge - bounds.left
            xs[i] = pen
            end = pen + bounds.right + edge
            pen += fill.measureText(text, i, i + 1) + spacing
        }
        // The first number has no card before it: it starts where the row's title does.
        val lead = if (rank == 1) 0f else leadPx
        val room = lead + if (outline) end - digitWidth * OUTLINE_TUCK else end + gap
        Placed(text, xs, end, lead, room)
    }

    fun draw(canvas: android.graphics.Canvas, number: Placed, left: Float) {
        if (!outline) {
            fill.shader = LinearGradient(
                left, 0f, left + number.inkWidth, 0f, WIDE_COLORS, WIDE_STOPS, Shader.TileMode.CLAMP
            )
        }
        number.text.forEachIndexed { i, _ ->
            val x = left + number.digitX[i]
            if (outline) canvas.drawText(number.text, i, i + 1, x, baseline, stroke)
            canvas.drawText(number.text, i, i + 1, x, baseline, fill)
        }
    }

    private companion object {
        /** Height of a digit as a share of the font size, in both fonts. */
        const val DIGIT_EM = 0.70f
        const val WIDE_HEIGHT_PORTRAIT = 0.50f
        const val WIDE_HEIGHT_LANDSCAPE = 0.62f
        const val WIDE_SPACING = -0.05f
        const val WIDE_LEAD = 0.09f
        const val WIDE_REST_SHIFT = 0.24f
        const val OUTLINE_HEIGHT = 0.92f
        const val OUTLINE_SPACING = -0.09f
        /** Share of one digit's width that runs under the card. */
        const val OUTLINE_TUCK = 0.20f
        val OUTLINE_FILL = 0xFF0D0E11.toInt()
        val OUTLINE_STROKE = 0xFF7A7E87.toInt()
        /** The light is strongest at the left, where the number comes out from under the card. */
        val WIDE_COLORS = intArrayOf(0xFFF5F7FA.toInt(), 0xEDF0F3F7.toInt(), 0xA8E1E5EB.toInt())
        val WIDE_STOPS = floatArrayOf(0f, 0.6f, 1f)
    }
}

/**
 * [card] with its rank before it, in the row's [numbers]. A wide number rests grey, partly under its
 * card; when the card takes focus it slides out to the left and lights up. Only the layer moves:
 * the card is never measured again and the number is not redrawn.
 */
@Composable
internal fun ModernRankFormatCard(
    rank: Int,
    numbers: RankNumbers,
    cardHeight: Dp,
    /** This card has focus and no key is held down. Read outside composition. */
    raised: () -> Boolean,
    card: @Composable () -> Unit
) {
    val number = remember(numbers, rank) { numbers.placed(rank) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val moves = numbers.format == RankFormat.WIDE
    val progress = remember { Animatable(0f) }
    val latestRaised = rememberUpdatedState(raised)
    if (moves) {
        LaunchedEffect(progress) {
            snapshotFlow { latestRaised.value() }.collectLatest { up ->
                progress.animateTo(if (up) 1f else 0f, LEGACY_ROW_SCROLL_SPRING)
            }
        }
    }
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .width(with(LocalDensity.current) { number.room.toDp() })
                .height(cardHeight)
                .graphicsLayer {
                    if (moves) {
                        val p = progress.value.coerceIn(0f, 1f)
                        translationX = (1f - p) * numbers.restShift * if (rtl) -1f else 1f
                        alpha = WIDE_REST_ALPHA + (1f - WIDE_REST_ALPHA) * p
                        // The digits do not overlap, so no off-screen buffer is needed.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                }
                .drawBehind {
                    val left = if (rtl) size.width - number.lead - number.inkWidth else number.lead
                    drawIntoCanvas { numbers.draw(it.nativeCanvas, number, left) }
                }
        )
        card()
    }
}

private const val WIDE_REST_ALPHA = 0.48f

private val RankDigitsFamily = FontFamily(Font(R.font.rank_digits_wide))

/** Corner format (Disney+): the rank in the accent on a dark tab in the poster's top start corner. */
@Composable
internal fun ModernRankCornerBadge(rank: Int, cardHeight: Dp, modifier: Modifier = Modifier) {
    val accent = NuvioTheme.colors.Secondary
    // A dark accent would not read on the dark tab.
    val color = remember(accent) {
        if (accent.luminance() < 0.18f) lerp(accent, Color.White, 0.45f) else accent
    }
    val fontSize = with(LocalDensity.current) { (cardHeight * 0.13f).coerceIn(18.dp, 30.dp).toSp() }
    Text(
        text = rank.toString(),
        style = TextStyle(
            fontFamily = RankDigitsFamily,
            fontSize = fontSize,
            lineHeight = fontSize,
            color = color
        ),
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .background(Color(0xFF0D0E11), RoundedCornerShape(bottomEnd = 12.dp))
            .padding(start = 9.dp, end = 9.dp, top = 6.dp, bottom = 5.dp)
    )
}
