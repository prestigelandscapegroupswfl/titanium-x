// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb. Canlı TV modu için alındı.
package com.nuvio.tv.livetv.mui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.SoundEffectConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import com.nuvio.tv.livetv.data.ForkHttp
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/*
 * Pieces shared by the Modern screens: the theme hook (AMOLED / Super AMOLED / accent), the
 * focus-move sound, the animated "playing" bars, league colours and logo colours.
 */

/** Only the colours of [MuiTheme] (accent, AMOLED): for screens with a look of their own (Music, NuTube) whose highlights follow the accent. */
@Composable
internal fun MuiSyncColors() {
    val c = NuvioTheme.colors
    val black = Color.Black
    val amoled = c.Background == black
    val deep = amoled && c.BackgroundCard == black
    val accent = c.Secondary
    val onAccent = c.OnSecondary
    remember(amoled, deep, accent, onAccent) { Mui.sync(amoled, deep, accent, onAccent) }
}

/**
 * Wraps a Modern screen so its colours follow the app's Appearance settings: AMOLED turns the
 * background pure black, Super AMOLED also darkens the cards, and the accent colour drives the
 * focus ring, selected pills, progress and icons. Reads the real app theme (not the legacy guide's).
 */
@Composable
internal fun MuiTheme(content: @Composable () -> Unit) {
    MuiSyncColors()
    val c = NuvioTheme.colors
    // Match theme: the Modern background that goes with the app's theme.
    val appTheme = com.nuvio.tv.ui.theme.LocalAppTheme.current
    remember(appTheme, c) {
        Mui.themeBackdrop = when (appTheme) {
            com.nuvio.tv.domain.model.AppTheme.ARCTIC_BLUE, com.nuvio.tv.domain.model.AppTheme.OCEAN -> "arctic"
            com.nuvio.tv.domain.model.AppTheme.ROSE_GOLD, com.nuvio.tv.domain.model.AppTheme.ROSE -> "rose"
            com.nuvio.tv.domain.model.AppTheme.EMERALD, com.nuvio.tv.domain.model.AppTheme.JADE -> "emerald"
            com.nuvio.tv.domain.model.AppTheme.GRAPHITE -> "graphite"
            com.nuvio.tv.domain.model.AppTheme.GOLD, com.nuvio.tv.domain.model.AppTheme.AMBER -> "copper"
            com.nuvio.tv.domain.model.AppTheme.VIOLET -> "original"
            com.nuvio.tv.domain.model.AppTheme.WHITE -> "auto"
            // Crimson, Custom: the theme's own colours, as the classic guide's Match theme does.
            else -> com.nuvio.tv.livetv.ui.GuideColors.backdrop("auto", c)
        }
    }
    // The app's own font (Settings > Appearance > Fonts): every Text in the redesigned screens and their
    // menus inherits it, instead of the platform default.
    val family = androidx.tv.material3.MaterialTheme.typography.bodyMedium.fontFamily
    androidx.compose.material3.ProvideTextStyle(
        androidx.compose.material3.LocalTextStyle.current.merge(androidx.compose.ui.text.TextStyle(fontFamily = family)),
        content,
    )
}

// ------------------------------------------------------------------ sound

/** Remembers the last D-pad key so the focus that follows it can click in the right direction. */
internal object MuiSound {
    @Volatile private var code: Key? = null
    @Volatile private var at = 0L

    fun note(key: Key) {
        code = key
        at = System.currentTimeMillis()
    }

    /** The system click for the focus move that just happened, or null when no D-pad key caused it. */
    fun take(): Int? {
        if (System.currentTimeMillis() - at > 400L) return null
        at = 0L
        return when (code) {
            Key.DirectionUp -> SoundEffectConstants.NAVIGATION_UP
            Key.DirectionDown -> SoundEffectConstants.NAVIGATION_DOWN
            Key.DirectionLeft -> SoundEffectConstants.NAVIGATION_LEFT
            Key.DirectionRight -> SoundEffectConstants.NAVIGATION_RIGHT
            else -> null
        }
    }
}

/** Put on a screen's root: notes the D-pad keys that move the focus (it never consumes them). */
internal fun Modifier.muiKeySound(): Modifier = this.onPreviewKeyEvent { e ->
    if (e.type == KeyEventType.KeyDown) {
        val k = e.key
        if (k == Key.DirectionUp || k == Key.DirectionDown || k == Key.DirectionLeft || k == Key.DirectionRight) {
            MuiSound.note(k)
        }
    }
    false
}

// ------------------------------------------------------------------ playing bars

/**
 * Three rounded bars that move while a channel plays. They are driven by the frame clock and a sine
 * wave (not by the animation system), so they keep moving in every Motion setting, after coming back
 * from full screen, and when the system's animation scale is lowered. The clock is only read while
 * drawing, so a frame redraws this tiny canvas and recomposes nothing.
 */
@Composable
internal fun MuiPlayingBars(modifier: Modifier = Modifier, color: Color = Mui.Text, size: Dp = 24.dp) {
    var clock by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { clock = it }
    }
    Canvas(modifier.size(size)) {
        val t = clock / 1_000_000_000f
        val tau = (2.0 * Math.PI).toFloat()
        // Three periods that do not line up, so the bars never move in step.
        drawBars(
            color,
            0.62f + 0.38f * kotlin.math.sin(t * tau / 0.90f),
            0.58f + 0.42f * kotlin.math.sin(t * tau / 1.25f + 1.7f),
            0.60f + 0.40f * kotlin.math.sin(t * tau / 1.05f + 3.4f),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBars(color: Color, a: Float, b: Float, c: Float) {
    val bw = size.width * 0.24f
    val gap = (size.width - bw * 3f) / 2f
    val hs = floatArrayOf(a, b, c)
    for (i in 0..2) {
        val h = size.height * hs[i]
        drawRoundRect(
            color, topLeft = Offset(i * (bw + gap), size.height - h), size = Size(bw, h),
            cornerRadius = CornerRadius(bw / 2f, bw / 2f),
        )
    }
}

/** Decode a bitmap downsampled so its longest side is near [targetLongest], so a large image never allocates a full-size bitmap first. */
/**
 * The body of an image answer, or null when it is bigger than [maxBytes]. A chunked answer has no length to check up
 * front ([okhttp3.ResponseBody.contentLength] is -1), so the read stops one byte past the limit instead of buffering
 * whatever the server sends.
 */
private fun readCapped(body: okhttp3.ResponseBody, maxBytes: Long): ByteArray? {
    if (body.contentLength() > maxBytes) return null
    val src = body.source()
    src.request(maxBytes + 1)
    if (src.buffer.size > maxBytes) return null
    return src.buffer.readByteArray()
}

/** The same colour a shade lighter. */
internal fun lighter(c: Color, by: Float = 0.24f): Color = androidx.compose.ui.graphics.lerp(c, Color.White, by)

/**
 * A card colour made deep and saturated, the way the design's gradients are: never pale, never washed out
 * towards white. A colour with a real hue gets its saturation raised; a grey or white team colour stays grey
 * but dark (it does not turn red). Used for the match card gradients.
 */
internal fun deepen(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    val coloured = hsv[1] >= 0.15f
    hsv[1] = if (coloured) maxOf(hsv[1], 0.80f) else hsv[1]
    // Deep: the brightness is pulled down and capped (a light team colour used to come out pastel).
    hsv[2] = if (coloured) (hsv[2] * 0.80f).coerceIn(0.24f, 0.58f) else hsv[2].coerceIn(0.20f, 0.34f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * The subtle gradient behind logos (league badges, tiles): the base colour at the start, a slightly darker shade
 * of the same colour at the end, along a 75 degree line (nearly top to bottom, leaning a little to the right).
 */
internal fun Modifier.badgeGradient(base: Color): Modifier = drawBehind {
    val a = Math.toRadians(75.0)
    val dx = kotlin.math.cos(a).toFloat()
    val dy = kotlin.math.sin(a).toFloat()
    val half = (kotlin.math.abs(dx * size.width) + kotlin.math.abs(dy * size.height)) / 2f
    val c = Offset(size.width / 2f, size.height / 2f)
    drawRect(
        Brush.linearGradient(
            listOf(base, androidx.compose.ui.graphics.lerp(base, Color.Black, 0.26f)),
            start = Offset(c.x - dx * half, c.y - dy * half), end = Offset(c.x + dx * half, c.y + dy * half),
        )
    )
}

/**
 * A linear gradient along a CSS-style angle ([cssDegrees]: 0 = to the top, 90 = to the right, 135 = towards the bottom
 * right) whose line is as long as the box needs it to be, so the first colour sits exactly in one corner and the
 * last in the opposite one (the same as CSS `linear-gradient(135deg, ...)`), whatever the box's proportions.
 */
internal fun Modifier.angleGradient(colors: List<Color>, cssDegrees: Float, stops: List<Float>? = null): Modifier = drawBehind {
    val a = Math.toRadians(cssDegrees.toDouble())
    val dx = kotlin.math.sin(a).toFloat()
    val dy = -kotlin.math.cos(a).toFloat()
    val half = (kotlin.math.abs(dx * size.width) + kotlin.math.abs(dy * size.height)) / 2f
    val c = Offset(size.width / 2f, size.height / 2f)
    val start = Offset(c.x - dx * half, c.y - dy * half)
    val end = Offset(c.x + dx * half, c.y + dy * half)
    val brush = if (stops == null) Brush.linearGradient(colors, start = start, end = end)
    else Brush.linearGradient(*stops.zip(colors).toTypedArray(), start = start, end = end)
    drawRect(brush)
}

/**
 * A card colour as the spec has it: a vivid display colour, not the official brand one. A colour with a hue gets
 * saturation 0.80 to 0.90 and a bright value (0.50 to 0.90); white or grey team colours stay grey, mid-bright.
 */
internal fun vivid(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    if (hsv[1] < 0.15f) {
        hsv[1] = 0f
        hsv[2] = hsv[2].coerceIn(0.42f, 0.60f)
    } else {
        hsv[1] = hsv[1].coerceIn(0.80f, 0.90f)
        hsv[2] = hsv[2].coerceIn(0.50f, 0.90f)
    }
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** The card's middle stop: a 50/50 mix of both colours at about half its brightness (the hue stays a blend of both). */
internal fun cardMiddle(a: Color, b: Color, k: Float = 0.5f): Color = Color(
    red = (a.red + b.red) / 2f * k, green = (a.green + b.green) / 2f * k, blue = (a.blue + b.blue) / 2f * k, alpha = 1f,
)

/**
 * The match card: `linear-gradient(135deg, A 0%, M 50%, B 100%)` (the spec; unchanged shape), with the colour handling
 * of the MatchBackdrop system on top so the two sides blend smoothly and neither is washed out:
 *  - two sides of the same colour family: B travels about 26 degrees round the wheel, so the card has two colours;
 *  - the brighter side is eased, so a yellow team does not swamp a navy one;
 *  - the middle goes along the SHORT hue arc and is dark (never an RGB blend, which passes through grey), and a
 *    red/green middle stays neutral instead of olive;
 *  - two extra stops (25% and 75%) ease each corner into the middle, so there is no hard edge at the transition.
 */
internal fun Modifier.matchGradient(a: Color, b: Color): Modifier {
    var va = vivid(a)
    var vb = vivid(b)
    val ha = FloatArray(3).also { android.graphics.Color.colorToHSV(va.toArgb(), it) }
    val hb = FloatArray(3).also { android.graphics.Color.colorToHSV(vb.toArgb(), it) }
    val coloured = ha[1] > 0.15f && hb[1] > 0.15f
    // 1. Same family on both sides: keep A, move B away.
    if (coloured) {
        val gap = kotlin.math.abs(ha[0] - hb[0]).let { minOf(it, 360f - it) }
        if (gap < 35f) {
            val lean = if (ha[0] < 200f || ha[0] >= 330f) 1f else -1f
            hb[0] = ((ha[0] + lean * 26f) % 360f + 360f) % 360f
            hb[2] = (hb[2] + 0.04f).coerceIn(0.62f, 0.92f)
            vb = Color(android.graphics.Color.HSVToColor(hb))
        }
    }
    // 2. Balance: ease the brighter side (relative luminance) so neither washes the other out.
    fun luma(c: Color) = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
    val ya = luma(va); val yb = luma(vb)
    fun ease(c: Color, own: Float, other: Float): Color =
        if (own <= 1.6f * other || own <= 0f) c else androidx.compose.ui.graphics.lerp(Color.Black, c, (1.6f * other / own).coerceIn(0.80f, 1f))
    va = ease(va, ya, yb)
    vb = ease(vb, yb, ya)
    // 3. The dark middle along the short hue arc.
    android.graphics.Color.colorToHSV(va.toArgb(), ha)
    android.graphics.Color.colorToHSV(vb.toArgb(), hb)
    val mid = if (coloured) {
        val d = ((hb[0] - ha[0] + 540f) % 360f) - 180f
        val hm = (ha[0] + d / 2f + 360f) % 360f
        val mud = hm in 40f..110f
        val sat = if (mud) 0.22f else minOf(0.62f, (ha[1] + hb[1]) / 2f)
        val v = (((ha[2] + hb[2]) / 2f) * 0.36f).coerceIn(0.18f, 0.34f)
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hm, sat, v)))
    } else cardMiddle(va, vb)
    val q1 = androidx.compose.ui.graphics.lerp(va, mid, 0.62f)
    val q3 = androidx.compose.ui.graphics.lerp(mid, vb, 0.38f)
    return angleGradient(listOf(va, q1, mid, q3, vb), 135f, listOf(0f, 0.25f, 0.5f, 0.75f, 1f))
}

/** Vivid card colours measured in the design render, by team name (matched as whole words). */
private val TEAM_VIVID: List<Pair<Regex, Long>> = listOf(
    "arsenal" to 0xFFC71E27L, "chelsea" to 0xFF193B8BL, "sevilla" to 0xFFC5181DL, "valencia" to 0xFFE2821AL,
    "roma" to 0xFF851931L, "napoli" to 0xFF1899D2L, "lyon|lyonnais" to 0xFF1B4A9AL, "marseille" to 0xFF2C9ED3L,
).map { Regex("\\b(${it.first})\\b", RegexOption.IGNORE_CASE) to it.second }

/** The exact vivid colour for a team the design render measured, else null. */
internal fun measuredTeamColor(name: String): Color? = TEAM_VIVID.firstOrNull { it.first.containsMatchIn(name) }?.let { Color(it.second) }

/** A second colour for a card that has only one (a fight card, a tour event): the same colour turned along the wheel. */
internal fun companion(c: Color, degrees: Float = 32f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[0] = (hsv[0] + degrees) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

