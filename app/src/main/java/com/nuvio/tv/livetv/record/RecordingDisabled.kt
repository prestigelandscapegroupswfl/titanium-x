// NuvioPlusIPTV uyarlaması: kayıt (DVR) alınmadı. Bu dosya kayıt paketinin yerine geçen kapalı katmandır.
package com.nuvio.tv.livetv.record

import android.content.Context
import com.nuvio.tv.livetv.data.LiveTvRepository
import com.nuvio.tv.livetv.model.EpgProgram
import com.nuvio.tv.livetv.model.LiveChannel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kayıt özelliği kapalı. NuvioPlusIPTV'nin Canlı TV kodu kaydediciyi ve zamanlayıcıyı her yerde
 * kullandığı için onların yerine aynı adlı, hiçbir şey yapmayan sürümler duruyor: kayıt listesi
 * hep boş, zamanlama hiçbir şey eklemez. Arayüzdeki kayıt girişleri [ENABLED] ile gizlenir.
 */
object RecordingSupport {
    const val ENABLED = false
}

@Singleton
class LiveTvRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val appContext: Context get() = context
    val recordings: StateFlow<List<LiveTvRecording>> = MutableStateFlow<List<LiveTvRecording>>(emptyList()).asStateFlow()

    @Suppress("UNUSED_PARAMETER")
    fun activeFor(channelKey: String): LiveTvRecording? = null

    fun playlistFile(rec: LiveTvRecording): File = File(rec.dir, "index.m3u8")

    fun freeBytes(): Long = 0L

    @Suppress("UNUSED_PARAMETER")
    fun stop(id: String) = Unit
}

/** Bir kaydın kanalı (yalnızca arayüzün okuduğu alanlar). */
data class ChannelSnapshot(val key: String, val sourceId: String, val name: String)

/** Kayda ayarlanmış bir program (kayıt kapalıyken hiç oluşmaz). */
data class RecordingSchedule(
    val id: String,
    val channel: ChannelSnapshot,
    val title: String,
    val startMs: Long,
    val stopMs: Long,
)

/** Dizi ya da anahtar sözcük kayıt kuralı (kayıt kapalıyken hiç oluşmaz). */
data class SeriesRule(
    val id: String,
    val channel: ChannelSnapshot,
    val title: String,
    val matchKeyword: Boolean = false,
) {
    val norm: String get() = LiveTvRepository.normalize(title)
}

enum class KeywordRecordingResult { ADDED, ALREADY_EXISTS, INVALID }

@Suppress("UNUSED_PARAMETER")
@Singleton
class LiveTvRecordingScheduler @Inject constructor() {
    val schedules: StateFlow<List<RecordingSchedule>> = MutableStateFlow<List<RecordingSchedule>>(emptyList()).asStateFlow()
    val series: StateFlow<List<SeriesRule>> = MutableStateFlow<List<SeriesRule>>(emptyList()).asStateFlow()

    fun isScheduled(channelKey: String, program: EpgProgram): Boolean = false
    fun seriesFor(channelKey: String, title: String): SeriesRule? = null
    fun addManual(channel: LiveChannel, title: String, startMs: Long, stopMs: Long, days: Set<Int> = emptySet()): String = ""
    fun add(channel: LiveChannel, program: EpgProgram, seriesId: String? = null): String = ""
    fun cancel(channelKey: String, startMs: Long) = Unit
    fun cancel(id: String) = Unit
    fun addSeries(channel: LiveChannel, program: EpgProgram, newOnly: Boolean = false): String = ""
    suspend fun addKeyword(channel: LiveChannel, keyword: String): KeywordRecordingResult = KeywordRecordingResult.INVALID
    fun removeSeries(id: String) = Unit

    companion object {
        // Kayıttan bağımsız: bir programın bölüm numarası, rehberdeki tam kaydıyla eşleştirilirken kullanılır.
        private val SE = Regex("""(?i)\bS(?:eason)?\s*0*(\d{1,3})\s*[\-.:,x]?\s*E(?:p(?:isode)?)?\s*0*(\d{1,4})\b""")
        private val SXE = Regex("""\b0*(\d{1,2})\s*x\s*0*(\d{1,4})\b""")
        private val XMLTV_NS = Regex("""^\s*(\d{1,3})\s*(?:/\s*\d+)?\s*\.\s*(\d{1,4})""")
        private val EP_ONLY = Regex("""(?i)^\s*(?:e|ep|episode)\.?\s*0*(\d{1,4})\s*$""")

        /** "S2E5", "2x05", XMLTV's "1.4." as one key ("s2e5"); other codes kept as they are. Null: no episode. */
        fun episodeKey(episode: String?): String? {
            val e = episode?.trim().orEmpty()
            if (e.isEmpty()) return null
            SE.find(e)?.let { return "s${it.groupValues[1].toInt()}e${it.groupValues[2].toInt()}" }
            XMLTV_NS.find(e)?.let { return "s${it.groupValues[1].toInt() + 1}e${it.groupValues[2].toInt() + 1}" }
            SXE.find(e)?.let { return "s${it.groupValues[1].toInt()}e${it.groupValues[2].toInt()}" }
            EP_ONLY.find(e)?.let { return "e${it.groupValues[1].toInt()}" }
            return "x:" + e.lowercase().filter { it.isLetterOrDigit() }.ifEmpty { return null }
        }
    }
}

/** Kayıtlarda kalınan yer (kayıt kapalıyken kayıt oynatılmaz; yalnızca imzalar korunuyor). */
@Suppress("UNUSED_PARAMETER")
object RecordingResume {
    const val CONTENT_TYPE = "recording"
    private const val PREFIX = "rec:"
    fun contentIdFor(recordingId: String) = PREFIX + recordingId
    fun save(context: Context, contentId: String?, positionMs: Long, durationMs: Long) = Unit
    fun markWatched(context: Context, recordingId: String) = Unit
    fun load(context: Context, contentId: String?): Pair<Long, Long>? = null
}

/** Bitmiş bir kaydın reklam araları (kayıt kapalı: hep boş). */
@Suppress("UNUSED_PARAMETER")
internal fun recordingCommercialBreaks(context: Context, recording: LiveTvRecording, playlist: File): List<CommercialBreak> = emptyList()
