package com.nuvio.tv.core.island

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The status island beside the home clock: one place for the app to say what it already knows
 * (offline, syncing, Trakt dropped, profile switched) and to hold the title left mid-playback.
 *
 * Sources only report state here; the island composable decides what shows and for how long.
 * Main-thread friendly: every update is a StateFlow write.
 */
object StatusIsland {

    enum class Notice { TRAKT_DISCONNECTED, PROFILE_SWITCHED }

    /** A short-lived message; [shownUntilMs] is on the [SystemClock.elapsedRealtime] clock. */
    data class Flash(val notice: Notice, val text: String?, val shownUntilMs: Long, val id: Long)

    /** The title the player was left on, offered back from the island. */
    data class ResumeCard(val contentId: String, val setAtMs: Long)

    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    /** Nested sync runs; the island shows "Syncing" only once one has run for a while. */
    private val _syncSinceMs = MutableStateFlow<Long?>(null)
    val syncSinceMs: StateFlow<Long?> = _syncSinceMs.asStateFlow()
    private var syncDepth = 0

    private val _flash = MutableStateFlow<Flash?>(null)
    val flash: StateFlow<Flash?> = _flash.asStateFlow()
    private var flashSeq = 0L

    /** Live TV's playlist / guide update, as its pill text ("Updating Live TV · 1:20"); null when idle. */
    private val _liveTvUpdate = MutableStateFlow<String?>(null)
    val liveTvUpdate: StateFlow<String?> = _liveTvUpdate.asStateFlow()

    fun setLiveTvUpdate(text: String?) {
        _liveTvUpdate.value = text
    }

    private val _resume = MutableStateFlow<ResumeCard?>(null)
    val resume: StateFlow<ResumeCard?> = _resume.asStateFlow()

    /** Back from the player mid-title lands on home with the resume card (instead of the details page). */
    private val _exitToHome = MutableStateFlow(true)
    val exitToHome: StateFlow<Boolean> = _exitToHome.asStateFlow()

    /** Set by the island while the resume card is on screen; returns true when it took focus. */
    @Volatile
    var focusResumeCard: (() -> Boolean)? = null

    fun setOffline(offline: Boolean) {
        _offline.value = offline
    }

    @Synchronized
    fun beginSync() {
        syncDepth++
        if (syncDepth == 1) _syncSinceMs.value = SystemClock.elapsedRealtime()
    }

    @Synchronized
    fun endSync() {
        syncDepth = (syncDepth - 1).coerceAtLeast(0)
        if (syncDepth == 0) _syncSinceMs.value = null
    }

    fun flash(notice: Notice, text: String? = null, durationMs: Long) {
        _flash.value = Flash(notice, text, SystemClock.elapsedRealtime() + durationMs, ++flashSeq)
    }

    fun clearFlash(id: Long) {
        _flash.update { if (it?.id == id) null else it }
    }

    @Volatile private var focusContinueWatchingPending = false

    /** True once after the player hands back to home: the first Continue watching card takes focus. */
    fun consumeContinueWatchingFocus(): Boolean {
        if (!focusContinueWatchingPending) return false
        focusContinueWatchingPending = false
        return true
    }

    fun setResume(contentId: String) {
        _resume.value = ResumeCard(contentId, SystemClock.elapsedRealtime())
        focusContinueWatchingPending = true
    }

    fun clearResume() {
        _resume.value = null
    }

    fun clearResumeIf(contentId: String) {
        _resume.update { if (it?.contentId == contentId) null else it }
    }

    fun setExitToHome(enabled: Boolean) {
        _exitToHome.value = enabled
    }

    /** The resume card leaves on its own after this long: a TV left on doesn't offer it all night. */
    const val RESUME_CARD_TTL_MS = 30 * 60 * 1000L

    /** A sync shorter than this never shows: the normal cycle would only flicker the pill. */
    const val SYNC_SHOW_AFTER_MS = 3_000L
}
