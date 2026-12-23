package com.nuvio.tv.ui.screens.player

/**
 * The release (binge group) a show was watched from before the episode about to play. The stream
 * screen notes it here because the stored one is overwritten as soon as a source is chosen, and the
 * player's sources panel still has to say that a source was picked for being the same release.
 */
internal object PreviousRelease {
    @Volatile
    private var noted: Pair<String, String>? = null

    fun note(videoId: String, bingeGroup: String?) {
        noted = bingeGroup?.takeIf { it.isNotBlank() }?.let { videoId to it }
    }

    fun before(videoId: String?): String? = noted?.takeIf { it.first == videoId }?.second
}
