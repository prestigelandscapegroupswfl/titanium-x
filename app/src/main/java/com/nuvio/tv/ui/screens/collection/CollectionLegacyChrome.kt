package com.nuvio.tv.ui.screens.collection

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.draw.drawWithCache
import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.CollectionFolder
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.PosterAccentController

// Nuvio Legacy's collection page chrome, measured on a 1920x1080 screen (1 dp = 2 px there):
// a small "KOLEKSİYON" kicker, the collection's logo, the count line, the catalog pager and a
// background washed in the collection's own colour.

internal val LegacyCollectionStart = 44.dp
internal val LegacyCollectionEnd = 28.dp
internal val LegacyPosterWidth = 124.dp
internal val LegacyPosterHeight = 186.dp
internal val LegacyGridHGap = 14.dp
internal val LegacyGridVGap = 18.dp
internal val LegacyInfoPanelWidth = 172.dp

/** The collection's colour: its title logo first (Netflix red), then its cover. */
@Composable
internal fun rememberCollectionColor(folder: CollectionFolder): Color {
    val context = LocalContext.current
    val fallback = NuvioTheme.colors.Secondary
    var color by remember(folder.id) { mutableStateOf<Color?>(null) }
    LaunchedEffect(folder.id, folder.titleLogoUrl, folder.coverImageUrl) {
        val fromLogo = folder.titleLogoUrl?.takeIf { it.isNotBlank() }
            ?.let { runCatching { PosterAccentController.resolve(context, it, isLogo = true) }.getOrNull() }
        val colors = fromLogo ?: folder.coverImageUrl?.takeIf { it.isNotBlank() }
            ?.let { runCatching { PosterAccentController.resolve(context, it) }.getOrNull() }
        color = colors?.let { Color(0xFF000000.toInt() or it.second) }
    }
    return color ?: fallback
}

/** Near-black page with the collection colour bleeding in from the top left corner. */
internal fun Modifier.legacyCollectionBackground(color: Color): Modifier = this
    .background(Color(0xFF111215))
    .drawBehind {
        drawRect(
            Brush.linearGradient(
                colors = listOf(color.copy(alpha = 0.40f), color.copy(alpha = 0.12f), Color.Transparent),
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.62f, size.height * 0.95f)
            )
        )
        drawRect(
            Brush.verticalGradient(
                0.55f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.55f)
            )
        )
    }

/** "KOLEKSİYON", the collection's logo (or its name) and, under it, the [caption] line. */
@Composable
internal fun LegacyCollectionTitle(
    folder: CollectionFolder,
    modifier: Modifier = Modifier,
    caption: @Composable () -> Unit = {}
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.collection_kicker),
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.06.em,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        var logoFailed by remember(folder.titleLogoUrl) { mutableStateOf(false) }
        if (!folder.titleLogoUrl.isNullOrBlank() && !logoFailed) {
            AsyncImage(
                model = folder.titleLogoUrl,
                contentDescription = folder.title,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                onError = { logoFailed = true },
                modifier = Modifier
                    .height(60.dp)
                    .widthIn(max = 320.dp)
            )
        } else {
            Text(
                text = folder.coverEmoji?.takeIf { it.isNotBlank() }?.let { "$it ${folder.title}" } ?: folder.title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        caption()
    }
}

/**
 * The showcase's small header in the top right corner: "KOLEKSİYON" and the collection's logo (or
 * its name) on one line that ends above the view selector. A soft shade in the corner keeps both
 * readable on bright art.
 */
@Composable
internal fun ShowcaseCollectionTitle(folder: CollectionFolder, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .drawWithCache {
                val radius = 300.dp.toPx()
                val corner = Offset(if (layoutDirection == LayoutDirection.Ltr) size.width else 0f, 0f)
                val shade = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent),
                    center = corner,
                    radius = radius
                )
                onDrawBehind {
                    scale(1f, 0.4f, pivot = corner) { drawCircle(shade, radius = radius, center = corner) }
                }
            }
            .padding(top = 12.dp, end = LegacyCollectionEnd)
            .height(28.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.collection_kicker),
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Spacer(Modifier.width(9.dp))
        var logoFailed by remember(folder.titleLogoUrl) { mutableStateOf(false) }
        if (!folder.titleLogoUrl.isNullOrBlank() && !logoFailed) {
            AsyncImage(
                model = folder.titleLogoUrl,
                contentDescription = folder.title,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterEnd,
                onError = { logoFailed = true },
                modifier = Modifier
                    .height(28.dp)
                    .widthIn(max = 180.dp)
            )
        } else {
            Text(
                text = folder.title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 280.dp)
            )
        }
    }
}

/**
 * The catalog pager: ◀ round button, the catalog in a pill (filled with the accent while it has
 * focus), ▶, and a dot per catalog with the open one drawn as a short bar. Left/Right turn the
 * page; the buttons are drawn, not focusable, so the pill stays the only stop.
 */
@Composable
internal fun LegacyCatalogPager(
    tabs: List<FolderTab>,
    selectedIndex: Int,
    onClickTab: (Int) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var direction by remember { mutableStateOf(1) }
    val accent = NuvioTheme.colors.Secondary
    val onAccent = com.nuvio.tv.ui.theme.readableOn(accent)
    val pill = RoundedCornerShape(50)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        PagerArrow(symbol = "◀", enabled = selectedIndex > 0)
        Spacer(Modifier.width(5.dp))
        Surface(
            onClick = {},
            modifier = Modifier
                .height(22.dp)
                .width(163.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (native.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (selectedIndex > 0) { direction = -1; onClickTab(selectedIndex - 1) }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (selectedIndex < tabs.lastIndex) { direction = 1; onClickTab(selectedIndex + 1) }
                            true
                        }
                        else -> false
                    }
                },
            shape = ClickableSurfaceDefaults.shape(pill),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color.White.copy(alpha = 0.07f),
                focusedContainerColor = accent,
                pressedContainerColor = accent,
                contentColor = Color.White,
                focusedContentColor = onAccent,
                pressedContentColor = onAccent
            ),
            border = ClickableSurfaceDefaults.border(
                border = androidx.tv.material3.Border(
                    androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                    shape = pill
                )
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = selectedIndex,
                    transitionSpec = {
                        (slideInHorizontally(tween(200)) { it * direction / 2 } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it * direction / 2 } + fadeOut(tween(140)))
                    },
                    label = "legacyCatalogPage"
                ) { index ->
                    Text(
                        text = tabs.getOrNull(index)?.displayLabel().orEmpty(),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.width(5.dp))
        PagerArrow(symbol = "▶", enabled = selectedIndex < tabs.lastIndex)
        Spacer(Modifier.width(9.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.indices.forEach { index ->
                val active = index == selectedIndex
                val width by animateDpAsState(if (active) 10.dp else 3.5.dp, tween(200), label = "pagerDot")
                Box(
                    modifier = Modifier
                        .height(3.5.dp)
                        .width(width)
                        .background(
                            if (active) accent else Color.White.copy(alpha = if (focused) 0.5f else 0.32f),
                            RoundedCornerShape(50)
                        )
                )
            }
        }
    }
}

@Composable
private fun PagerArrow(symbol: String, enabled: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .background(Color.White.copy(alpha = 0.06f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = Color.White.copy(alpha = if (enabled) 0.9f else 0.3f),
            fontSize = 6.5.sp
        )
    }
}
