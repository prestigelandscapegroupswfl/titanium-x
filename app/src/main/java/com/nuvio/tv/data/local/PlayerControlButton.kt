package com.nuvio.tv.data.local

/**
 * Player control-bar buttons the user can hide from Settings › Player.
 * Play/pause and the more-actions toggle are always shown, so they are not listed.
 * [key] is what is stored; do not rename it.
 */
enum class PlayerControlButton(val key: String) {
    NEXT_EPISODE("next_episode"),
    SUBTITLES("subtitles"),
    AUDIO("audio"),
    CHAPTERS("chapters"),
    SOURCES("sources"),
    DISC_TITLES("disc_titles"),
    EPISODES("episodes"),
    PARTY("party"),
    SPEED("speed"),
    ASPECT_RATIO("aspect_ratio"),
    SWITCH_ENGINE("switch_engine"),
    EXTERNAL_PLAYER("external_player"),
    STREAM_INFO("stream_info"),
    REPORT_ISSUE("report_issue");

    companion object {
        fun fromKeys(keys: Set<String>): Set<PlayerControlButton> =
            entries.filterTo(mutableSetOf()) { it.key in keys }
    }
}
