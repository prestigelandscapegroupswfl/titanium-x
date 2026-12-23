package com.nuvio.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * The frosted panel of the Modern sidebar, shared with dialogs and settings: the panel colour
 * tinted with the accent at the top, clearer towards the bottom, like Nuvio Legacy's menus.
 * It follows the live accent, so it takes the colour of the poster or logo in focus.
 *
 * [alpha] below 1 lets what is behind show through a little (dialogs over a dimmed screen).
 */
@Composable
fun accentGlassBrush(
    base: Color,
    topTint: Float = 0.16f,
    bottomTint: Float = 0.05f,
    alpha: Float = 1f
): Brush {
    val accent = NuvioTheme.colors.Secondary
    return remember(base, accent, topTint, bottomTint, alpha) {
        // AMOLED black stays black: a tint would turn it grey.
        if (base == Color.Black) {
            Brush.verticalGradient(listOf(base, base))
        } else {
            // A touch lighter than the raw panel colour, so menus and dialogs do not read as black.
            val lifted = lerp(base, Color.White, GLASS_LIFT)
            Brush.verticalGradient(
                listOf(
                    lerp(lifted, accent, topTint).copy(alpha = alpha),
                    lerp(lifted, accent, bottomTint).copy(alpha = (alpha + 0.04f).coerceAtMost(1f))
                )
            )
        }
    }
}

private const val GLASS_LIFT = 0.06f

/** A faint accent edge for tinted panels. */
@Composable
fun accentGlassBorder(): Color = NuvioTheme.colors.Secondary.copy(alpha = 0.28f)

/**
 * Black or white, whichever reads better on [background] (the higher WCAG contrast ratio).
 * A plain 0.5 luminance cut picks white on mid-bright accents such as orange or light green.
 */
fun readableOn(background: Color): Color {
    val l = background.luminance()
    val contrastWithBlack = (l + 0.05f) / 0.05f
    val contrastWithWhite = 1.05f / (l + 0.05f)
    return if (contrastWithBlack >= contrastWithWhite) Color.Black else Color.White
}
