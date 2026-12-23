package com.nuvio.tv.ui.screens.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle

/** Soft drop shadow so small player overlay text stays readable on bright frames. */
internal val playerOverlayTextStyle = TextStyle(
    shadow = Shadow(
        color = Color.Black.copy(alpha = 0.75f),
        offset = Offset(0f, 2f),
        blurRadius = 6f
    )
)
