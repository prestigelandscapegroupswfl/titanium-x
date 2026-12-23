package com.nuvio.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Whether an options window or dialog is open over the page. Trailers that start by themselves
 * look at it: none starts behind a window, and one already playing stops until it closes.
 */
object OpenWindows {
    private var count by mutableIntStateOf(0)

    val anyOpen: Boolean get() = count > 0

    /** Counts the calling window as open for as long as it is composed. */
    @Composable
    fun Track() {
        DisposableEffect(Unit) {
            count++
            onDispose { count-- }
        }
    }
}
