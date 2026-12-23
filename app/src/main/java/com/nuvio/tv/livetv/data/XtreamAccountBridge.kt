// NuvioTV fork: bizim Ayarlar > IPTV'deki Xtream hesaplarını Canlı TV'nin listelerine bir kez aktarır.
package com.nuvio.tv.livetv.data

import android.content.Context
import com.nuvio.tv.data.iptv.XtreamAccount
import com.nuvio.tv.data.iptv.XtreamRepository
import com.nuvio.tv.livetv.model.PlaylistSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Copies the Xtream logins kept in Settings > IPTV (used there for films and series) into Live
 * TV's own playlists, once each. A login is known by its server and username: one Live TV
 * already has is not added again, and one copied before is never copied again, so a playlist
 * removed in Live TV's settings stays removed. Live TV's playlists are shared by every profile;
 * each profile's logins are copied when that profile is in use. Films and series stay with
 * Settings > IPTV (the playlist is added with its On Demand import off).
 */
@Singleton
class XtreamAccountBridge @Inject constructor(
    @ApplicationContext private val context: Context,
    private val accounts: XtreamRepository,
    private val liveTv: LiveTvRepository,
    private val prefs: LiveTvPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    @Volatile private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            combine(accounts.accountsLoaded, accounts.accounts) { loaded, list -> if (loaded) list else null }
                .collect { list -> if (list != null) runCatching { copyNew(list) } }
        }
    }

    private suspend fun copyNew(list: List<XtreamAccount>) = mutex.withLock {
        val store = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val copied = store.getStringSet(KEY_COPIED, null).orEmpty().toMutableSet()
        val existing = prefs.currentPlaylists()
            .filter { it.xtreamServer.isNotBlank() }
            .map { loginKey(it.xtreamServer, it.xtreamUsername) }
            .toSet()
        var changed = false
        for (account in list) {
            if (!account.enabled || account.username.isBlank()) continue
            val key = loginKey(account.base(), account.username)
            if (key in copied) continue
            if (key !in existing) {
                liveTv.addXtream(
                    name = account.name,
                    server = account.base(),
                    username = account.username,
                    password = account.password,
                    importVod = false,
                )
            }
            copied += key
            changed = true
        }
        if (changed) store.edit().putStringSet(KEY_COPIED, copied).apply()
    }

    /**
     * NuvioTV fork (yedek dosyası): a restored backup already has Live TV's playlists as they were on
     * the other TV, so these logins are marked copied and never added again (one removed in Live TV
     * there stays removed here).
     */
    suspend fun markCopied(list: List<XtreamAccount>) = mutex.withLock {
        val store = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val copied = store.getStringSet(KEY_COPIED, null).orEmpty().toMutableSet()
        list.filter { it.username.isNotBlank() }.forEach { copied += loginKey(it.base(), it.username) }
        store.edit().putStringSet(KEY_COPIED, copied).commit()
    }

    private fun loginKey(server: String, username: String): String =
        PlaylistSource.cleanXtreamServer(server).trimEnd('/').lowercase() + "|" + username.trim()

    private companion object {
        const val PREFS = "livetv_xtream_bridge"
        const val KEY_COPIED = "copied_logins"
    }
}
