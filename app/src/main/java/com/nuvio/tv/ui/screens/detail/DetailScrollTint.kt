package com.nuvio.tv.ui.screens.detail

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.BitmapImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How much of the art the tint covers once the page has left the hero. */
internal const val DETAIL_SCROLL_TINT_MAX_ALPHA = 0.86f

private const val SAMPLE_WIDTH = 32
private const val SAMPLE_HEIGHT = 18
/** The brightest channel of the tint: dark enough for grey text, light enough to show its hue. */
private const val TINT_BRIGHTEST_CHANNEL = 38f

/**
 * How far the page has moved off the hero, 0 to 1, over the first [rangePx] of scrolling.
 * Read it while drawing, so that scrolling only repaints and never recomposes.
 */
internal fun detailScrollFade(listState: LazyListState, rangePx: Float): Float {
    if (listState.firstVisibleItemIndex > 0) return 1f
    val t = (listState.firstVisibleItemScrollOffset / rangePx).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** A dark tone of the art at [imageUrl]; [fallback] until it is known. */
@Composable
internal fun rememberDetailTint(imageUrl: String?, fallback: Color): State<Color> {
    val context = LocalContext.current
    val tint = remember(imageUrl, fallback) { mutableStateOf(fallback) }
    LaunchedEffect(tint) {
        if (!imageUrl.isNullOrBlank()) sampleTint(context, imageUrl)?.let { tint.value = it }
    }
    return tint
}

private suspend fun sampleTint(context: Context, imageUrl: String): Color? {
    val request = ImageRequest.Builder(context)
        .data(imageUrl)
        .size(SAMPLE_WIDTH, SAMPLE_HEIGHT)
        .allowHardware(false)
        .memoryCacheKey("${imageUrl}_detailTint")
        .build()
    val bitmap = ((context.imageLoader.execute(request) as? SuccessResult)?.image as? BitmapImage)?.bitmap
        ?: return null
    return withContext(Dispatchers.Default) {
        runCatching {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            darkToneOf(pixels)
        }.getOrNull()
    }
}

/** The average colour of the art, brought down to a dark tone of the same hue. */
internal fun darkToneOf(pixels: IntArray): Color? {
    if (pixels.isEmpty()) return null
    var r = 0L
    var g = 0L
    var b = 0L
    for (p in pixels) {
        r += (p shr 16) and 0xff
        g += (p shr 8) and 0xff
        b += p and 0xff
    }
    val n = pixels.size.toFloat()
    val brightest = maxOf(r, g, b) / n
    // Nearly black art keeps its own black.
    val scale = if (brightest > TINT_BRIGHTEST_CHANNEL) TINT_BRIGHTEST_CHANNEL / brightest else 1f
    return Color(
        red = r / n * scale / 255f,
        green = g / n * scale / 255f,
        blue = b / n * scale / 255f
    )
}
