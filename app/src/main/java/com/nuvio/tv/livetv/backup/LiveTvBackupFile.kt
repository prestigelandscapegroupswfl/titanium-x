// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb,
// livetv/sync/LiveTvBackupFile.kt. NuvioTV fork: yalnızca dosya biçimi alındı (bulut, Drive ve TV'ye kaydetme yok).
package com.nuvio.tv.livetv.backup

import android.os.Build
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A Live TV backup as a file (".nptv"): playlists with their logins, guides, favorites, groups and
 * Live TV settings, plus the Xtream accounts of Settings > IPTV. Plain JSON inside. It moves between
 * TVs through a phone on the home network ([BackupPhoneServer]); nothing is sent anywhere else.
 */
object LiveTvBackupFile {
    const val EXTENSION = "nptv"
    const val MIME = "application/octet-stream"
    private const val FORMAT = "nuviotv-fork-livetv-backup"
    private const val VERSION = 1
    /** Bigger than any real setup; a file this big isn't one of ours. */
    const val MAX_BYTES = 8 * 1024 * 1024

    /** Live TV's own settings (LiveTvPreferences.exportForBackup). */
    const val KEY_LIVE_TV = "liveTv"
    /** Settings > IPTV accounts (XtreamRepository.exportForBackup). */
    const val KEY_IPTV_ACCOUNTS = "iptvAccounts"

    /** What a backup file holds, read back. */
    class Backup(val data: JSONObject, val createdAt: Long, val device: String)

    fun fileName(now: Long = System.currentTimeMillis()): String =
        "NuvioAlpha Canli TV yedegi ${SimpleDateFormat("yyyy-MM-dd HHmm", Locale.US).format(Date(now))}.$EXTENSION"

    fun encode(data: JSONObject, now: Long = System.currentTimeMillis()): ByteArray = JSONObject()
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("createdAt", now)
        .put("app", com.nuvio.tv.BuildConfig.VERSION_NAME)
        .put("device", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
        .put("data", data)
        .toString()
        .toByteArray(Charsets.UTF_8)

    /** The backup in [bytes], or null when it isn't one of ours (or is from a newer app). */
    fun decode(bytes: ByteArray): Backup? = runCatching {
        if (bytes.size > MAX_BYTES) return null
        val root = JSONObject(String(bytes, Charsets.UTF_8).trim().removePrefix("\uFEFF"))
        if (root.opt("format") != FORMAT || root.optInt("version", 0) !in 1..VERSION) return null
        val data = root.optJSONObject("data") ?: return null
        if (data.optJSONObject(KEY_LIVE_TV) == null && data.optString(KEY_IPTV_ACCOUNTS).isBlank()) return null
        Backup(data, root.optLong("createdAt"), root.optString("device"))
    }.getOrNull()
}
