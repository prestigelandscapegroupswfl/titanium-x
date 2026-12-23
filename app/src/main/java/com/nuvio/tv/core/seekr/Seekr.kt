package com.nuvio.tv.core.seekr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Seek previews from Seekr (seekr.tv): while scrubbing, a thumbnail of the scene at the
 * preview position. Needs the user's own free Seekr API key.
 *
 * Flow: GET /sprites with the IMDb id and duration returns a WebVTT url; each VTT cue
 * names a sprite sheet and the "#xywh=" crop of one thumbnail inside it.
 */
object SeekrStore {
    private const val PREFS = "seekr"
    private const val KEY_API_KEY = "api_key"

    private val _apiKey = MutableStateFlow<String?>(null)
    val apiKey: StateFlow<String?> = _apiKey.asStateFlow()
    @Volatile private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        _apiKey.value = prefs(context).getString(KEY_API_KEY, null)?.takeIf { it.isNotBlank() }
        loaded = true
    }

    fun setApiKey(context: Context, key: String?) {
        val clean = key?.trim()?.takeIf { it.isNotEmpty() }
        prefs(context).edit().apply {
            if (clean == null) remove(KEY_API_KEY) else putString(KEY_API_KEY, clean)
        }.apply()
        _apiKey.value = clean
        loaded = true
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

data class SeekrCue(
    val startMs: Long,
    val endMs: Long,
    val sheetUrl: String,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int
)

class SeekrTrack(val cues: List<SeekrCue>) {
    /** Cue covering [positionMs], or the nearest earlier one. */
    fun cueAt(positionMs: Long): SeekrCue? {
        if (cues.isEmpty()) return null
        var lo = 0
        var hi = cues.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (cues[mid].startMs <= positionMs) lo = mid else hi = mid - 1
        }
        return cues[lo]
    }
}

enum class SeekrKeyCheck { VALID, INVALID, UNKNOWN }

object SeekrClient {
    private const val TAG = "Seekr"
    private const val API = "https://api.seekr.tv"
    private const val SPRITES_BASE = "https://sprites.seekr.tv"

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val trackCache = LruCache<String, SeekrTrack>(8)
    private val trackMutex = Mutex()
    // Sprite sheets are decoded region by region; keep the few in use around.
    private val decoders = object : LruCache<String, BitmapRegionDecoder>(3) {
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: BitmapRegionDecoder, newValue: BitmapRegionDecoder?) {
            if (evicted) oldValue.recycle()
        }
    }
    private val thumbs = LruCache<String, Bitmap>(48)
    private val sheetMutex = Mutex()

    suspend fun validate(apiKey: String): SeekrKeyCheck = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("$API/v1/keys/validate")
                .header("X-API-Key", apiKey)
                .build()
            http.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> SeekrKeyCheck.VALID
                    401, 403 -> SeekrKeyCheck.INVALID
                    else -> SeekrKeyCheck.UNKNOWN
                }
            }
        }.getOrDefault(SeekrKeyCheck.UNKNOWN)
    }

    /**
     * Thumbnails for one title. [contentId] must be an IMDb id ("tt…", ids like
     * "tt123:1:2" are trimmed). Season and episode are null for films.
     */
    suspend fun loadTrack(
        apiKey: String,
        contentId: String,
        season: Int?,
        episode: Int?,
        durationMs: Long
    ): SeekrTrack? {
        val imdb = contentId.substringBefore(':')
        if (!imdb.startsWith("tt") || durationMs <= 0) return null
        val isEpisode = season != null && episode != null && episode > 0
        val cacheKey = "$imdb:${season ?: 0}:${episode ?: 0}"
        trackCache.get(cacheKey)?.let { return it }
        return trackMutex.withLock {
            trackCache.get(cacheKey)?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                runCatching {
                    val url = if (isEpisode) {
                        "$API/sprites?duration_ms=$durationMs&show_imdb_id=$imdb&season=$season&episode=$episode"
                    } else {
                        "$API/sprites?duration_ms=$durationMs&imdb_id=$imdb"
                    }
                    val lookup = http.newCall(
                        Request.Builder().url(url).header("X-API-Key", apiKey).build()
                    ).execute().use { response ->
                        if (!response.isSuccessful) {
                            Log.i(TAG, "lookup HTTP ${response.code} for $imdb")
                            return@runCatching null
                        }
                        response.body?.string()
                    } ?: return@runCatching null
                    val rawVtt = JSONObject(lookup).optString("vtt_url").takeIf { it.isNotBlank() }
                        ?: return@runCatching null
                    val vttUrl = if (rawVtt.startsWith("/")) SPRITES_BASE + rawVtt else rawVtt
                    val vttText = http.newCall(Request.Builder().url(vttUrl).build()).execute().use { response ->
                        if (!response.isSuccessful) return@runCatching null
                        response.body?.string()
                    } ?: return@runCatching null
                    parseVtt(vttText, vttUrl).takeIf { it.isNotEmpty() }?.let(::SeekrTrack)
                }.onFailure { Log.w(TAG, "lookup failed for $imdb", it) }.getOrNull()
            }?.also { trackCache.put(cacheKey, it) }
        }
    }

    /** The thumbnail of [cue], cut from its sprite sheet. */
    suspend fun thumbnail(cue: SeekrCue): Bitmap? {
        val key = "${cue.sheetUrl}#${cue.x},${cue.y},${cue.w},${cue.h}"
        thumbs.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val decoder = sheetMutex.withLock { decoders.get(cue.sheetUrl) ?: openSheet(cue.sheetUrl) }
                ?: return@withContext null
            runCatching {
                val rect = Rect(cue.x, cue.y, cue.x + cue.w, cue.y + cue.h)
                rect.intersect(0, 0, decoder.width, decoder.height)
                val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                synchronized(decoder) { decoder.decodeRegion(rect, options) }
            }.getOrNull()?.also { thumbs.put(key, it) }
        }
    }

    @Suppress("DEPRECATION")
    private fun openSheet(url: String): BitmapRegionDecoder? = runCatching {
        val bytes = http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            response.body?.bytes()
        } ?: return@runCatching null
        BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false)
    }.getOrNull()?.also { decoders.put(url, it) }

    internal fun parseVtt(text: String, baseUrl: String): List<SeekrCue> {
        val base = baseUrl.toHttpUrlOrNull()
        val lines = text.lines()
        val cues = ArrayList<SeekrCue>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val arrow = line.indexOf("-->")
            if (arrow < 0) { i++; continue }
            val start = parseTime(line.substring(0, arrow))
            val end = parseTime(line.substring(arrow + 3).trim().substringBefore(' '))
            var j = i + 1
            while (j < lines.size && lines[j].isBlank()) j++
            val target = lines.getOrNull(j)?.trim().orEmpty()
            i = j + 1
            if (start == null || end == null || target.isEmpty()) continue
            val hash = target.indexOf("#xywh=")
            if (hash < 0) continue
            val parts = target.substring(hash + 6).split(',').mapNotNull { it.trim().toIntOrNull() }
            if (parts.size != 4) continue
            val rawSheet = target.substring(0, hash)
            val sheet = if (rawSheet.startsWith("http")) rawSheet else base?.resolve(rawSheet)?.toString() ?: continue
            cues += SeekrCue(start, end, sheet, parts[0], parts[1], parts[2], parts[3])
        }
        cues.sortBy { it.startMs }
        return cues
    }

    /** "HH:MM:SS.mmm" or "MM:SS.mmm" to milliseconds. */
    private fun parseTime(raw: String): Long? {
        val parts = raw.trim().split(':')
        if (parts.size !in 2..3) return null
        val seconds = parts.last().replace(',', '.').toDoubleOrNull() ?: return null
        val minutes = parts[parts.size - 2].toLongOrNull() ?: return null
        val hours = if (parts.size == 3) parts[0].toLongOrNull() ?: return null else 0L
        return ((hours * 3600 + minutes * 60) * 1000) + (seconds * 1000).toLong()
    }
}
