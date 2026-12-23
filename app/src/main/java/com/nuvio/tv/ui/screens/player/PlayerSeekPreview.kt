package com.nuvio.tv.ui.screens.player

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.nuvio.tv.livetv.thumbs.SeekThumbAbove
import com.nuvio.tv.livetv.thumbs.SeekThumbSettings
import com.nuvio.tv.livetv.thumbs.SeekThumbs
import com.nuvio.tv.livetv.thumbs.seekThumbTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Nuvio fork: the picture above the seek bar while scrubbing. The thumbnails made on the TV
 * (NuvioPlusIPTV, Settings > Playback > Seek thumbnails) come first; Seekr fills in where they
 * have no picture (torrents, a frame still being made, the setting off).
 */
@Composable
internal fun BoxScope.PlayerSeekPreview(
    viewModel: PlayerViewModel,
    positionMs: Long,
    durationMs: Long
) {
    val pending by remember(viewModel) {
        viewModel.uiState.map { it.pendingPreviewSeekPosition != null }.distinctUntilChanged()
    }.collectAsState(initial = false)
    // A single tap still shows the picture for a moment after the key is let go.
    var lingering by remember { mutableStateOf(false) }
    LaunchedEffect(pending) {
        if (pending) {
            lingering = true
        } else if (lingering) {
            delay(SEEK_PREVIEW_LINGER_MS)
            lingering = false
        }
    }
    val shown = (pending || lingering) && durationMs > 0

    val settings by SeekThumbSettings.values.collectAsState()
    val version by SeekThumbs.version.collectAsState()
    if (settings.enabled && shown) {
        LaunchedEffect(positionMs) { SeekThumbs.want(SeekThumbs.Owner.MAIN, positionMs) }
    }
    val tvFrame = settings.enabled &&
        remember(positionMs, version) { SeekThumbs.frame(SeekThumbs.Owner.MAIN, positionMs) } != null
    var seekrHasThumb by remember { mutableStateOf(false) }

    SeekrPreviewOverlay(
        viewModel = viewModel,
        durationMs = durationMs,
        modifier = Modifier.matchParentSize(),
        hidden = tvFrame,
        onThumbAvailable = { seekrHasThumb = it }
    )
    SeekThumbAbove(
        owner = SeekThumbs.Owner.MAIN,
        positionMs = positionMs,
        fraction = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
        timeLabel = seekThumbTime(positionMs),
        visible = shown && (tvFrame || !seekrHasThumb),
        modifier = Modifier.align(Alignment.TopStart).fillMaxWidth()
    )
}

private const val SEEK_PREVIEW_LINGER_MS = 1_500L
