package com.nuvio.tv.ui.screens.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState

/**
 * The player catches Back at its root, before any panel sees it. A side panel that is on a
 * sub-page registers here while it is open; the player asks it first, and it returns true when
 * it stepped back to its first page itself.
 */
internal object PlayerPanelBack {
    var handler: (() -> Boolean)? = null
}

/** Registers [onBack] with [PlayerPanelBack] while [active]. */
@Composable
internal fun PlayerPanelBackHandler(active: Boolean, onBack: () -> Boolean) {
    val latest = rememberUpdatedState(onBack)
    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose { }
        val handler: () -> Boolean = { latest.value() }
        PlayerPanelBack.handler = handler
        onDispose { if (PlayerPanelBack.handler === handler) PlayerPanelBack.handler = null }
    }
}
