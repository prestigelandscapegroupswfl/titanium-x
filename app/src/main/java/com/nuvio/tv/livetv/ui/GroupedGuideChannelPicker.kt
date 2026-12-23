// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb. Canlı TV modu için alındı.
package com.nuvio.tv.livetv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.R
import com.nuvio.tv.livetv.model.EpgProgram
import com.nuvio.tv.livetv.model.LiveChannel
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.launch

/** The feeds belonging to one station in the current guide group (copies of the same channel). */
@Composable
internal fun GroupedGuideChannelPicker(
    viewModel: LiveTvViewModel,
    station: LiveChannel,
    feeds: List<LiveChannel>,
    programs: Map<String, List<EpgProgram>>,
    playingKey: String?,
    now: Long,
    use24h: Boolean,
    onDismiss: () -> Unit,
    onPick: (LiveChannel) -> Unit,
) {
    if (feeds.size < 2) {
        LaunchedEffect(station.key) { onDismiss() }
        return
    }
    val currentFeed = remember(station.key) { playingKey?.takeIf { key -> feeds.any { it.key == key } } ?: station.key }
    val focus = remember(station.key) { FocusRequester() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var starting by remember(station.key) { mutableStateOf<String?>(null) }
    // The guide already ordered these feeds using Channel Order; they stay in that order.
    // (Yayın kontrolü alınmadı: kopyalar önceden denenip sıralanmaz.)
    val rows = feeds
    val guideSettings by viewModel.settings.collectAsStateWithLifecycle()
    val block by remember(list) { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex / 8 } }
    ChannelGuideWindow(viewModel, rows, block * 8, now, guideSettings.epgOffsetMinutes)
    val focusKey = currentFeed.takeIf { key -> rows.any { it.key == key } } ?: rows.first().key
    val initialIndex by rememberUpdatedState(rows.indexOfFirst { it.key == focusKey })
    LiveDialog(onDismiss = onDismiss, width = 600.dp) {
        LaunchedEffect(station.key) {
            list.scrollToItem(initialIndex)
            withFrameNanos { }
            runCatching { focus.requestFocus() }
        }
        LiveText(station.name, size = 21.sp, weight = FontWeight.Bold, maxLines = 1)
        LiveText(
            pluralStringResource(R.plurals.iptv_grouped_stream_count, feeds.size, feeds.size),
            size = 12.sp, color = NuvioTheme.colors.TextSecondary,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(top = 10.dp),
            state = list,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            itemsIndexed(rows, key = { _, feed -> feed.key }) { _, feed ->
                val key = feed.key
                val program = programs[key]?.firstOrNull { now >= it.startMs && now < it.stopMs }
                LiveFocusRow(
                    modifier = (if (key == focusKey) Modifier.focusRequester(focus) else Modifier).fillMaxWidth(),
                    selected = playingKey == key,
                    onClick = {
                        if (starting == null) {
                            starting = key
                            scope.launch {
                                try {
                                    val chosen = viewModel.prepareStationFeed(station.key, key)
                                    if (chosen == null) onDismiss() else onPick(chosen)
                                } finally {
                                    starting = null
                                }
                            }
                        }
                    },
                ) { focused ->
                    ChannelLogo(feed.logo, backup = feed.logoBackup, size = 28.dp)
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        val sub = when {
                            starting == key -> "…"
                            else -> listOfNotNull(
                                feed.sourceName.takeIf { it.isNotBlank() },
                                feed.group.takeIf { it.isNotBlank() },
                                program?.title?.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                        }
                        LiveText(
                            listOfNotNull(feed.name, backupQuality(feed.name)).joinToString("  "),
                            size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1,
                            color = if (playingKey == key && !focused) NuvioTheme.colors.OnSecondary else focusedTextColor(focused),
                        )
                        if (sub.isNotBlank()) LiveText(
                            sub, size = 12.sp, maxLines = 1,
                            color = if (playingKey == key && !focused) NuvioTheme.colors.OnSecondary else focusedSecondaryTextColor(focused),
                        )
                    }
                }
            }
        }
    }
}
