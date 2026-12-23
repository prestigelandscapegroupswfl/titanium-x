package com.nuvio.tv.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp

@Stable
class NuvioFocusRingStyle internal constructor(
    private val palette: () -> ThemeColorPalette
) {
    private var brushPalette: ThemeColorPalette? = null
    private var cachedBrush: Brush? = null

    /** Read on each use, so a ring follows an accent that changes at runtime. */
    val solidColor: Color get() = palette().focusRing
    private val gradientColors: List<Color> get() = palette().focusRingGradient
    private val fullBrush: Brush
        get() {
            val current = palette()
            if (current !== brushPalette) {
                brushPalette = current
                cachedBrush = createThemeBrush(current.focusRingGradient)
            }
            return cachedBrush!!
        }

    fun brush(alpha: Float = 1f): Brush {
        val normalizedAlpha = alpha.coerceIn(0f, 1f)
        if (normalizedAlpha == 1f) return fullBrush
        return createThemeBrush(gradientColors.map { color ->
            color.copy(alpha = color.alpha * normalizedAlpha)
        })
    }

    fun border(width: Dp, alpha: Float = 1f): BorderStroke {
        return BorderStroke(width, brush(alpha))
    }
}

fun ThemeColorPalette.accentBrush(): Brush = createThemeBrush(accentGradient)

internal fun createThemeBrush(colors: List<Color>): Brush {
    return if (colors.size == 1) {
        SolidColor(colors.first())
    } else {
        Brush.linearGradient(colors)
    }
}

internal fun createFocusRingStyle(palette: ThemeColorPalette): NuvioFocusRingStyle =
    NuvioFocusRingStyle { palette }

internal fun createFocusRingStyle(palette: State<ThemeColorPalette>): NuvioFocusRingStyle =
    NuvioFocusRingStyle { palette.value }

/**
 * Focus ring for a card: in the live poster accent while [isFocused], otherwise the
 * theme ring. Only focused cards read the accent, so accent changes stay cheap.
 */
@androidx.compose.runtime.Composable
fun accentFocusBorder(width: Dp, isFocused: Boolean): BorderStroke =
    if (isFocused) {
        val brush = NuvioTheme.colors.accentFocusRingBrush()
        androidx.compose.runtime.remember(brush, width) { BorderStroke(width, brush) }
    } else {
        NuvioTheme.focusRing.border(width)
    }
