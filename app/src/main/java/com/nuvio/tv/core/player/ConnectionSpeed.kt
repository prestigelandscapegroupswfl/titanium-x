package com.nuvio.tv.core.player

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * How fast this device's connection has proven to be, from what it downloaded while playing.
 *
 * The player's own estimate is no use for this: it also counts the time the player waits with a
 * full buffer, so a light film makes a fast line look slow. This keeps the best few seconds of
 * each playback, and the best of the last [KEPT] playbacks, so one slow server does not count.
 */
object ConnectionSpeed {
    private const val PREFS = "connection_speed"
    private const val KEY = "recent_bps"
    private const val KEPT = 5

    private var prefs: android.content.SharedPreferences? = null
    private var recent: List<Long> = emptyList()

    /** Bits per second, or null until something was measured. */
    @Volatile
    var bitsPerSecond: Long? = null
        private set

    /** Reads what earlier playbacks measured; call off the main thread. */
    @Synchronized
    fun load(context: Context) {
        val store = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = store
        publish(store.getString(KEY, null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }.filter { it > 0 })
    }

    /** [bps] is the best of the playback so far; [first] when it had none before. */
    @Synchronized
    internal fun record(bps: Long, first: Boolean) {
        publish((if (first) recent else recent.dropLast(1)) + bps)
        prefs?.edit()?.putString(KEY, recent.joinToString(","))?.apply()
    }

    private fun publish(values: List<Long>) {
        recent = values.takeLast(KEPT)
        bitsPerSecond = recent.maxOrNull()
    }

    /** False for this device and the home network: their speed says nothing about the internet's. */
    internal fun isInternetHost(host: String?): Boolean {
        val name = host?.lowercase()?.trim('[', ']')?.takeIf { it.isNotBlank() } ?: return false
        if (name == "localhost" || name.endsWith(".local") || name == "::1") return false
        if (':' in name) return !name.startsWith("fe80") && !name.startsWith("fc") && !name.startsWith("fd")
        val parts = name.split('.').map { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it == null }) return '.' in name
        val (first, second) = parts
        return !(first == 127 || first == 10 || first == 0 || (first == 192 && second == 168) ||
            (first == 169 && second == 254) || (first == 172 && second in 16..31))
    }
}

/** Finds the fastest few seconds of one playback. */
internal class SpeedWindow(private val onBest: (bps: Long, first: Boolean) -> Unit) {
    private var countFromMs = 0L
    private var lastMs = 0L
    private var bytes = 0L
    private var best = 0L

    @Synchronized
    fun add(count: Int, nowMs: Long) {
        // After a pause, what piled up meanwhile arrives at once: let that pass first.
        if (lastMs == 0L || nowMs - lastMs > PAUSE_MS) restart(nowMs + SETTLE_MS)
        lastMs = nowMs
        if (nowMs < countFromMs) return
        bytes += count
        val elapsed = nowMs - countFromMs
        if (elapsed < WINDOW_MS) return
        val bps = bytes * 8_000L / elapsed
        // Rewriting it for every small gain would only wear the storage.
        if (bytes >= MIN_BYTES && bps > best + best / 20) {
            val first = best == 0L
            best = bps
            onBest(bps, first)
        }
        restart(nowMs)
    }

    private fun restart(fromMs: Long) {
        countFromMs = fromMs
        bytes = 0L
    }

    private companion object {
        const val WINDOW_MS = 3_000L
        const val SETTLE_MS = 1_000L
        const val PAUSE_MS = 500L
        const val MIN_BYTES = 2L * 1024 * 1024
    }
}

/** Passes everything on to the player's own listener and measures the connection on the way. */
@UnstableApi
internal class SpeedTransferListener(private val delegate: TransferListener?) : TransferListener {
    private val window = SpeedWindow(ConnectionSpeed::record)

    @Volatile
    private var lastUri: Uri? = null

    @Volatile
    private var lastIsInternet = false

    override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
        delegate?.onTransferInitializing(source, dataSpec, isNetwork)
    }

    override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
        delegate?.onTransferStart(source, dataSpec, isNetwork)
    }

    override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
        delegate?.onBytesTransferred(source, dataSpec, isNetwork, bytesTransferred)
        if (!isNetwork || bytesTransferred <= 0) return
        if (dataSpec.uri !== lastUri) {
            lastIsInternet = ConnectionSpeed.isInternetHost(dataSpec.uri.host)
            lastUri = dataSpec.uri
        }
        if (lastIsInternet) window.add(bytesTransferred, SystemClock.elapsedRealtime())
    }

    override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
        delegate?.onTransferEnd(source, dataSpec, isNetwork)
    }
}
