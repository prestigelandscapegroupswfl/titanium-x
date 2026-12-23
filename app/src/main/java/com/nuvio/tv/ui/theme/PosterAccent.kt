package com.nuvio.tv.ui.theme

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil3.BitmapImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import com.nuvio.tv.domain.model.CustomThemeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Accent colours taken from the artwork in focus (Modern home hero, details page).
 *
 * Screens take a slot with [PosterAccentEffect]; the newest slot wins, so a details
 * page opened from home takes over and home's colour comes back when it closes.
 * A slot whose artwork has no usable colour leaves the previous colour in place;
 * with no colour at all the selected theme is used.
 */
object PosterAccentController {
    private class Slot(val owner: Any, var colors: CustomThemeColors?)

    private val slots = mutableListOf<Slot>()
    private val cache = object : LinkedHashMap<String, CustomThemeColors?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CustomThemeColors?>?) =
            size > CACHE_SIZE
    }

    private val _accent = MutableStateFlow<CustomThemeColors?>(null)
    val accent: StateFlow<CustomThemeColors?> = _accent.asStateFlow()

    private val _enabled = MutableStateFlow(false)
    /** Mirrors the "accent from poster" setting; screens skip sampling while it is off. */
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
    }

    @Volatile private var sticky = false

    /** With the "Accent" theme the last colour stays when no screen offers one (player, settings). */
    fun setSticky(sticky: Boolean) {
        this.sticky = sticky
        if (!sticky) publish() else if (_accent.value == null) _accent.value = lastColors
    }

    /** The last colour any screen gave, for the "Accent" theme switched on where none is shown. */
    @Volatile private var lastColors: CustomThemeColors? = null

    private val _logoFirst = MutableStateFlow(true)
    /**
     * Mirrors the "colour from the logo first" setting: a colourful logo is the title's brand colour
     * (Stranger Things red, Breaking Bad green); a white or grey logo falls back to the poster.
     */
    val logoFirst: StateFlow<Boolean> = _logoFirst.asStateFlow()

    fun setLogoFirst(logoFirst: Boolean) {
        _logoFirst.value = logoFirst
    }

    internal fun register(owner: Any) {
        if (slots.none { it.owner === owner }) slots += Slot(owner, null)
    }

    internal fun update(owner: Any, colors: CustomThemeColors?) {
        val slot = slots.firstOrNull { it.owner === owner } ?: return
        if (slot.colors == colors) return
        slot.colors = colors
        publish()
    }

    internal fun release(owner: Any) {
        slots.removeAll { it.owner === owner }
        publish()
    }

    private fun publish() {
        // Newest slot that has a colour: a slot still sampling its artwork keeps the
        // previous colour on screen instead of flashing the theme colour.
        val newest = slots.lastOrNull { it.colors != null }?.colors
        if (newest != null) lastColors = newest
        if (newest == null && sticky) return
        _accent.value = newest
    }

    internal suspend fun resolve(context: Context, imageUrl: String, isLogo: Boolean = false): CustomThemeColors? {
        val cacheKey = if (isLogo) "logo|$imageUrl" else imageUrl
        if (cache.containsKey(cacheKey)) return cache[cacheKey]
        val request = ImageRequest.Builder(context)
            .data(imageUrl)
            .allowHardware(false)
            .size(Size(SAMPLE_SIZE, SAMPLE_SIZE))
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return null
        val bitmap = (result.image as? BitmapImage)?.bitmap ?: return null
        val colors = withContext(Dispatchers.Default) {
            runCatching {
                extractPosterAccent(
                    bitmap.samplePixels(),
                    minColourfulShare = if (isLogo) MIN_LOGO_COLOURFUL_SHARE else MIN_COLOURFUL_SHARE
                )
            }.getOrNull()
        }
        cache[cacheKey] = colors
        return colors
    }

    private const val CACHE_SIZE = 128
    private const val SAMPLE_SIZE = 64
}

/**
 * Makes the app accent follow [imageUrl] while this composable is on screen.
 * With [logoUrl] and the "logo first" setting on, a colourful logo gives the colour and the
 * poster is the fallback. Waits [settleMillis] so fast D-pad scrolling does not repaint the theme
 * on every step.
 */
@Composable
fun PosterAccentEffect(
    imageUrl: String?,
    settleMillis: Long = 40L,
    logoUrl: String? = null
) {
    val context = LocalContext.current
    val enabled by PosterAccentController.enabled.collectAsState()
    val logoFirst by PosterAccentController.logoFirst.collectAsState()
    val owner = remember { Any() }

    DisposableEffect(owner) {
        PosterAccentController.register(owner)
        onDispose { PosterAccentController.release(owner) }
    }

    LaunchedEffect(owner, imageUrl, logoUrl, enabled, logoFirst) {
        val logo = logoUrl?.takeIf { logoFirst && it.isNotBlank() }
        if (!enabled || (imageUrl.isNullOrBlank() && logo == null)) {
            PosterAccentController.update(owner, null)
            return@LaunchedEffect
        }
        delay(settleMillis)
        val colors = logo?.let { PosterAccentController.resolve(context, it, isLogo = true) }
            ?: imageUrl?.takeIf { it.isNotBlank() }?.let { PosterAccentController.resolve(context, it) }
        PosterAccentController.update(owner, colors)
    }
}

private fun Bitmap.samplePixels(): IntArray {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    return pixels
}

/**
 * Picks the dominant vivid hue of a poster and turns it into a three stop accent
 * gradient that stays readable on the dark app background. Returns null for artwork
 * without a clear colour (monochrome, very dark or washed out posters).
 */
internal fun extractPosterAccent(
    pixels: IntArray,
    minColourfulShare: Float = MIN_COLOURFUL_SHARE
): CustomThemeColors? {
    val binWeight = FloatArray(HUE_BINS)
    val binX = FloatArray(HUE_BINS)
    val binY = FloatArray(HUE_BINS)
    val binSaturation = FloatArray(HUE_BINS)
    val binBrightness = FloatArray(HUE_BINS)
    val hsv = FloatArray(3)
    var counted = 0
    var opaque = 0

    for (pixel in pixels) {
        if ((pixel ushr 24) < 0x80) continue
        opaque++
        android.graphics.Color.colorToHSV(pixel, hsv)
        val hue = hsv[0]
        val saturation = hsv[1]
        val brightness = hsv[2]
        if (brightness < MIN_BRIGHTNESS || saturation < MIN_SATURATION) continue
        // Saturation squared favours vivid areas over large muddy ones.
        val weight = saturation * saturation * brightness
        val bin = ((hue / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
        val radians = hue * PI.toFloat() / 180f
        binWeight[bin] += weight
        binX[bin] += cos(radians) * weight
        binY[bin] += sin(radians) * weight
        binSaturation[bin] += saturation * weight
        binBrightness[bin] += brightness * weight
        counted++
    }
    // Measured against the visible pixels: a logo is mostly transparent around its letters.
    if (opaque == 0 || counted < opaque * minColourfulShare) return null

    var bestBin = 0
    var bestScore = -1f
    for (bin in 0 until HUE_BINS) {
        val score = binWeight[bin] +
            0.5f * (binWeight[(bin + HUE_BINS - 1) % HUE_BINS] + binWeight[(bin + 1) % HUE_BINS])
        if (score > bestScore) {
            bestScore = score
            bestBin = bin
        }
    }

    var weight = 0f
    var x = 0f
    var y = 0f
    var saturation = 0f
    var brightness = 0f
    for (offset in -1..1) {
        val bin = (bestBin + offset + HUE_BINS) % HUE_BINS
        weight += binWeight[bin]
        x += binX[bin]
        y += binY[bin]
        saturation += binSaturation[bin]
        brightness += binBrightness[bin]
    }
    if (weight <= 0f) return null

    val hue = ((atan2(y, x) * 180f / PI.toFloat()) + 360f) % 360f
    val accentSaturation = (saturation / weight).coerceIn(0.5f, 0.85f)
    val accentBrightness = (brightness / weight).coerceIn(0.82f, 0.96f)

    fun rgb(h: Float, s: Float, v: Float) = Color.hsv((h + 360f) % 360f, s, v).toArgb() and 0xFFFFFF
    return CustomThemeColors(
        first = rgb(hue - 14f, (accentSaturation + 0.1f).coerceAtMost(0.95f), accentBrightness - 0.2f),
        second = rgb(hue, accentSaturation, accentBrightness),
        third = rgb(hue + 12f, accentSaturation * 0.55f, 1f)
    )
}

private const val HUE_BINS = 24
private const val MIN_BRIGHTNESS = 0.2f
private const val MIN_SATURATION = 0.25f
private const val MIN_COLOURFUL_SHARE = 0.04f
/** A logo counts as colourful only when a good part of it is: a small red dot on white letters is not its colour. */
private const val MIN_LOGO_COLOURFUL_SHARE = 0.15f
