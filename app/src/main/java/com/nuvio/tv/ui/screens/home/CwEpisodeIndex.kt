package com.nuvio.tv.ui.screens.home

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The watchable episodes of each series in Continue watching, filled as the row resolves their
 * metadata, so a card can say how many episodes are left without fetching anything itself.
 */
internal object CwEpisodeIndex {
    // Per content id: season * 10_000 + episode, sorted.
    private val _state = MutableStateFlow<Map<String, List<Long>>>(emptyMap())
    val state: StateFlow<Map<String, List<Long>>> = _state.asStateFlow()

    fun put(contentId: String, summary: CwMetaSummary) {
        val episodes = summary.watchableEpisodes()
            .mapNotNull { video ->
                val season = video.season ?: return@mapNotNull null
                val episode = video.episode ?: return@mapNotNull null
                if (season <= 0) null else season * 10_000L + episode
            }
            .distinct()
            .sorted()
        if (episodes.isEmpty() || _state.value[contentId] == episodes) return
        _state.update { it + (contentId to episodes) }
    }

    /** Episodes still to watch, the given one included; null when the series is not known yet. */
    fun episodesLeft(index: Map<String, List<Long>>, contentId: String, season: Int?, episode: Int?): Int? {
        if (season == null || episode == null) return null
        val episodes = index[contentId] ?: return null
        val from = season * 10_000L + episode
        return episodes.count { it >= from }.takeIf { it > 0 }
    }
}
