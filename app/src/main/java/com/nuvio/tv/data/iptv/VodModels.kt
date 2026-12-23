package com.nuvio.tv.data.iptv

enum class VodKind { MOVIE, SERIES }

/** One movie or series from a provider's on-demand list. */
data class VodEntry(
    val accountId: String,
    val kind: VodKind,
    /** stream_id (movies) or series_id (series). */
    val id: String,
    val name: String,
    val year: Int?,
    val tmdbId: String?,
    /** File type of a movie ("mkv", "mp4"…). */
    val ext: String?
)

/** One episode of a provider's series (from get_series_info). */
data class VodEpisode(
    val season: Int,
    val episode: Int,
    val id: String,
    val ext: String,
    val title: String,
    /** What the provider says about the file (its "info"), if anything. */
    val media: VodMedia? = null
)

/** A provider file's picture and sound, from Xtream's "info" (get_vod_info / get_series_info). */
data class VodMedia(
    val width: Int? = null,
    val height: Int? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val channels: Int? = null,
    val durationSecs: Long? = null,
    val bitrateKbps: Long? = null,
    /** ffprobe's color_transfer: "smpte2084" (HDR10), "arib-std-b67" (HLG). */
    val colorTransfer: String? = null,
    /** The audio track's language tag ("tur", "eng"). */
    val audioLanguage: String? = null
) {
    /** Bytes, worked out from the bitrate and length (providers don't give the size). */
    fun estimatedBytes(): Long? {
        val kbps = bitrateKbps?.takeIf { it > 0 } ?: return null
        val secs = durationSecs?.takeIf { it > 0 } ?: return null
        return kbps * 1000 / 8 * secs
    }

    companion object {
        /** Reads an Xtream "info" object; null when it says nothing useful. */
        fun from(info: org.json.JSONObject?): VodMedia? {
            if (info == null) return null
            val video = info.optJSONObject("video")
            val audio = info.optJSONObject("audio")
            fun num(o: org.json.JSONObject?, key: String) = o?.optString(key)?.trim()?.toDoubleOrNull()
            val media = VodMedia(
                width = num(video, "width")?.toInt()?.takeIf { it > 0 },
                height = num(video, "height")?.toInt()?.takeIf { it > 0 },
                videoCodec = video?.optString("codec_name")?.takeIf { it.isNotBlank() },
                audioCodec = audio?.optString("codec_name")?.takeIf { it.isNotBlank() },
                channels = num(audio, "channels")?.toInt()?.takeIf { it > 0 },
                durationSecs = num(info, "duration_secs")?.toLong()?.takeIf { it > 0 },
                bitrateKbps = num(info, "bitrate")?.toLong()?.takeIf { it > 0 },
                colorTransfer = video?.optString("color_transfer")?.trim()?.takeIf { it.isNotBlank() },
                audioLanguage = (audio?.optJSONObject("tags")?.optString("language") ?: audio?.optString("language"))
                    ?.trim()?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
            )
            return media.takeIf { it != VodMedia() }
        }
    }
}
