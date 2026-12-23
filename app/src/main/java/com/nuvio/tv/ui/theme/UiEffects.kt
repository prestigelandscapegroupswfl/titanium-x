package com.nuvio.tv.ui.theme

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-wide look switches mirrored from the layout settings, readable anywhere
 * without threading them through every screen.
 */
object UiEffects {
    private val _lightMode = MutableStateFlow(false)
    /**
     * Light mode: no ambient light, no poster glow or grow, no panel animations, no moving
     * loading placeholders, and pictures and pages switch without a fade or zoom.
     */
    val lightMode: StateFlow<Boolean> = _lightMode.asStateFlow()

    private val _pageTransitions = MutableStateFlow(true)
    /** Animated transition from a poster into its details page. */
    val pageTransitions: StateFlow<Boolean> = _pageTransitions.asStateFlow()

    private val _showClock = MutableStateFlow(true)
    val showClock: StateFlow<Boolean> = _showClock.asStateFlow()

    fun update(lightMode: Boolean, pageTransitions: Boolean, showClock: Boolean) {
        _lightMode.value = lightMode
        _pageTransitions.value = pageTransitions
        _showClock.value = showClock
    }
}
