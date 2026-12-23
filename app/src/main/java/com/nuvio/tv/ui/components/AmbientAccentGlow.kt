package com.nuvio.tv.ui.components

import androidx.compose.animation.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.PosterAccentController
import com.nuvio.tv.ui.theme.PosterAccentEffect
import kotlinx.coroutines.flow.collectLatest

/**
 * Soft light in the current accent colour, like the glow a screen throws into a dark
 * room. Fades between colours when the accent follows a new poster. Draws nothing
 * while "accent from poster" is off.
 */
@Composable
fun AmbientAccentGlow(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    Box(modifier = modifier.ambientAccentGlow(intensity))
}

/**
 * [AmbientAccentGlow] as a background. The accent is read while drawing only, so a new colour
 * repaints the light without recomposing the screen it lies under.
 */
@Composable
fun Modifier.ambientAccentGlow(intensity: Float = 1f): Modifier {
    val enabled by PosterAccentController.enabled.collectAsState()
    val lightMode by com.nuvio.tv.ui.theme.UiEffects.lightMode.collectAsState()
    if (!enabled || lightMode) return this
    val colors = NuvioTheme.colors
    val accent = remember(colors) { Animatable(Snapshot.withoutReadObservation { colors.Secondary }) }
    LaunchedEffect(colors) {
        snapshotFlow { colors.Secondary }.collectLatest { accent.animateTo(it, tween(durationMillis = 250)) }
    }
    return drawBehind {
        val color = accent.value
        val w = size.width
        val h = size.height
        // Wide pool of light under the rows.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.26f * intensity), Color.Transparent),
                center = Offset(w * 0.32f, h * 1.05f),
                radius = w * 0.62f
            )
        )
        // Faint echo in the upper right corner.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.14f * intensity), Color.Transparent),
                center = Offset(w * 0.95f, h * 0.05f),
                radius = w * 0.42f
            )
        )
    }
}

/** The artwork of the card in focus, on screens without a hero (Discover, Search, Library, Calendar). */
@Stable
class FocusedArtwork {
    internal var poster by mutableStateOf<String?>(null)
        private set
    internal var logo by mutableStateOf<String?>(null)
        private set

    /** Artwork missing on the new card leaves the previous colour on. */
    fun focus(id: String, poster: String?, logo: String?) {
        val pickedLogo = com.nuvio.tv.core.artwork.ArtworkChoices.forId(id)?.logo ?: logo
        if (poster.isNullOrBlank() && pickedLogo.isNullOrBlank()) return
        this.poster = poster
        this.logo = pickedLogo
    }
}

/** Makes the app accent follow [artwork]. Reads it here so the screen itself is not recomposed. */
@Composable
fun FocusedArtworkAccent(artwork: FocusedArtwork) {
    // Longer than a held D-pad's step: colours are not sampled for cards that are only passed over.
    PosterAccentEffect(imageUrl = artwork.poster, settleMillis = 150L, logoUrl = artwork.logo)
}
