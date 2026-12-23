package com.nuvio.tv.ui.screens.stream

import com.nuvio.tv.data.local.CachedStreamLink
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.ui.screens.player.findCurrentStreamIndex

/** The source in [streams] that [link] was played from, or null when none can be told for certain. */
internal fun findLastUsedStream(streams: List<Stream>, link: CachedStreamLink?): Stream? {
    if (link == null) return null
    if (link.nzbUrl != null) {
        // Usenet links are kept without their API key, so the release title identifies them.
        return streams.filter { it.nzbUrl != null && it.title != null && it.title == link.releaseTitle }.singleOrNull()
    }
    val index = findCurrentStreamIndex(
        streams = streams,
        currentStreamInfoHash = link.infoHash,
        currentStreamFileIdx = link.fileIdx,
        currentStreamAddonName = link.addonName,
        currentStreamUrl = link.url,
        currentStreamName = link.streamName,
        currentStreamDescription = link.streamDescription,
        currentFilename = link.filename
    )
    return streams.getOrNull(index)
}

/** The [streams] listed under the cards: all but those whose [Stream.stableKey] is in [pinnedKeys]. */
internal fun streamsBelowCards(streams: List<Stream>, pinnedKeys: Set<String>): List<Stream> =
    if (pinnedKeys.isEmpty()) streams else streams.filterNot { it.stableKey(0) in pinnedKeys }
