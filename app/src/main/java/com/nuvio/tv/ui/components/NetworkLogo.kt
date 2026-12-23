package com.nuvio.tv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Scale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow
import kotlin.math.sqrt

// Every platform logo in the app covers about the same area, whatever its shape: a wide one is made
// lower, a narrow one a little taller. All sizes are shares of the height the caller asks for.
private const val LOGO_AREA = 3.52f
private const val LOGO_MAX_WIDTH = 4f
private const val LOGO_MAX_HEIGHT = 1.125f

/** Width and height of a logo of this [aspect] (width / height), as shares of the asked height. */
internal fun balancedLogoSize(aspect: Float): Pair<Float, Float> {
    val height = minOf(sqrt(LOGO_AREA / aspect), LOGO_MAX_HEIGHT, LOGO_MAX_WIDTH / aspect)
    return height * aspect to height
}

// Beside text the HBO Max logo sits just right: its letters are as tall as the text's capitals. Other
// logos start from its height and grow only a little as they get narrower, to stay within the line.
private const val INLINE_REFERENCE_ASPECT = 6.25f
private const val INLINE_REFERENCE_HEIGHT = LOGO_MAX_WIDTH / INLINE_REFERENCE_ASPECT
private const val INLINE_GROWTH = 0.2f
private const val INLINE_MAX_HEIGHT = 0.85f

/** Like [balancedLogoSize], for a logo written in a line of text. */
internal fun inlineLogoSize(aspect: Float): Pair<Float, Float> {
    val height = minOf(
        INLINE_REFERENCE_HEIGHT * (INLINE_REFERENCE_ASPECT / aspect).pow(INLINE_GROWTH),
        INLINE_MAX_HEIGHT,
        LOGO_MAX_WIDTH / aspect
    )
    return height * aspect to height
}

/** Shapes of the logos already seen, so a logo shown again has its size from the first frame. */
private val logoAspects = ConcurrentHashMap<String, Float>()

/**
 * The show's network (HBO, Netflix...) as a small white logo, written before the genres.
 * TMDB network logos are often dark on transparent, so the logo is drawn as a white silhouette
 * that reads on the dark pages. A movie shows the network logo of its streaming service; a service
 * without one is drawn [asIcon]: its square app icon in its own colours, with rounded corners.
 * [height] is the nominal size: see [balancedLogoSize] for how wide and narrow logos are evened out.
 * [inline]: the logo stands in a line of text and follows [inlineLogoSize] instead.
 * Draws nothing when the logo fails to load.
 */
@Composable
fun NetworkLogo(
    url: String,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    alpha: Float = 0.9f,
    asIcon: Boolean = false,
    inline: Boolean = false,
    onFailed: () -> Unit = {},
    onLoaded: () -> Unit = {}
) {
    val context = LocalContext.current
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) return
    val density = LocalDensity.current
    val model = remember(context, url, height, density) {
        with(density) {
            ImageRequest.Builder(context)
                .data(url)
                .size((height * LOGO_MAX_WIDTH).roundToPx(), (height * LOGO_MAX_HEIGHT).roundToPx())
                .scale(if (asIcon) Scale.FILL else Scale.FIT)
                .build()
        }
    }
    if (asIcon) {
        val iconSize = height * if (inline) INLINE_MAX_HEIGHT else LOGO_MAX_HEIGHT
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onSuccess = { onLoaded() },
            onError = {
                failed = true
                onFailed()
            },
            modifier = modifier
                .size(iconSize)
                .clip(RoundedCornerShape(iconSize * 0.22f))
        )
        return
    }
    var aspect by remember(url) { mutableStateOf(logoAspects[url]) }
    // The box keeps the asked height, so logos of all shapes share one centre line.
    Box(modifier = modifier.height(height), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(Color.White.copy(alpha = alpha), BlendMode.SrcIn),
            onSuccess = { success ->
                val image = success.result.image
                if (image.width > 0 && image.height > 0 && aspect == null) {
                    aspect = (image.width.toFloat() / image.height).also { logoAspects[url] = it }
                }
                onLoaded()
            },
            onError = {
                failed = true
                onFailed()
            },
            modifier = aspect?.let {
                val (w, h) = if (inline) inlineLogoSize(it) else balancedLogoSize(it)
                Modifier.requiredSize(height * w, height * h)
            } ?: Modifier.height(height).widthIn(max = height * LOGO_MAX_WIDTH)
        )
    }
}

/**
 * The network's logo in the bottom right corner of a home card, or the top left one ([atTop]), fading in once it has loaded. The white
 * mark gets a soft shade behind it to read on bright art; an app icon ([asIcon]) needs none.
 * Fills the card, so it never moves the card's other content.
 */
@Composable
fun CardNetworkLogo(url: String, asIcon: Boolean, visible: Boolean, atTop: Boolean = false) {
    var loaded by remember(url) { mutableStateOf(false) }
    val logoAlpha = animateFloatAsState(
        targetValue = if (visible && loaded) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "cardNetworkLogo"
    )
    val fadedOut by remember { derivedStateOf { logoAlpha.value == 0f } }
    if (!visible && fadedOut) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = logoAlpha.value }
            .drawWithCache {
                val radius = 120.dp.toPx()
                val ltr = layoutDirection == LayoutDirection.Ltr
                // At the top the shade is wider, to reach the end of a wide logo on bright art.
                val corner = if (atTop) Offset(if (ltr) 0f else size.width, 0f)
                else Offset(if (ltr) size.width else 0f, size.height)
                val shade = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent),
                    center = corner,
                    radius = radius
                )
                onDrawBehind {
                    if (!asIcon) scale(if (atTop) 1.6f else 1f, 1f, pivot = corner) { drawRect(shade) }
                }
            }
    ) {
        NetworkLogo(
            url = url,
            modifier = Modifier
                .align(if (atTop) Alignment.TopStart else Alignment.BottomEnd)
                // At the bottom it is level with the middle of the two caption lines on the left
                // (genres, year and rating), and further in from the rounded corner.
                .padding(horizontal = if (atTop) 12.dp else 20.dp, vertical = if (atTop) 12.dp else 18.dp),
            height = 16.dp,
            asIcon = asIcon,
            onLoaded = { loaded = true }
        )
    }
}
