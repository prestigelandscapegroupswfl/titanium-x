package com.nuvio.tv.data.iptv

// The account and channel models follow Nuvio One's Live TV (github.com/zoga2o3-ops/Nuvio-One,
// GPL-3.0, livetv/model/LiveTvModels.kt: PlaylistSource, LiveChannel), cut down to Xtream logins.

import kotlinx.serialization.Serializable

/**
 * One Xtream Codes login. Kept only in protected, per-profile storage (never synced or logged):
 * [toString] leaves the login out.
 */
@Serializable
data class XtreamAccount(
    val id: String,
    val name: String,
    val server: String,
    val username: String,
    val password: String,
    val enabled: Boolean = true,
    /** "auto", "ts" or "m3u8". Auto: TS unless the account only allows HLS. */
    val streamFormat: String = "auto",
    /** Sent with every request when set; some providers only answer a given player. */
    val userAgent: String = "",
    val lastUpdatedMs: Long = 0L,
    val lastError: String? = null,
    val channelCount: Int = 0
) {
    /** The server's host: the name an account gets when it is added. */
    fun host(): String = runCatching { java.net.URI(base()).host }.getOrNull() ?: base()

    /**
     * NuvioTV fork: the name shown on sources. A name the user gave (Settings > IPTV > account > Account name)
     * stays as typed; the host name an account starts with is shortened ("line.example.com" → "Example").
     */
    fun displayLabel(): String = if (name == host() || name == server) shortAccountLabel(name) else name

    /** Just scheme://host:port, even if a full link (get.php?…, player_api.php) was pasted. */
    fun base(): String = cleanXtreamServer(server)

    fun apiUrl(): String = "${base()}/player_api.php?username=${enc(username)}&password=${enc(password)}"

    /** The classic one-shot playlist, for panels whose API fails. */
    fun playlistUrl(): String =
        "${base()}/get.php?username=${enc(username)}&password=${enc(password)}&type=m3u_plus&output=ts"

    /** The provider's XMLTV guide. */
    fun epgUrl(): String = "${base()}/xmltv.php?username=${enc(username)}&password=${enc(password)}"

    override fun toString(): String = "XtreamAccount(id=$id, name=$name)"

    companion object {
        private fun enc(s: String) = java.net.URLEncoder.encode(s.trim(), "UTF-8")

        /**
         * A typed or pasted link made safe: dashes that only look like "-" become a real hyphen,
         * and invisible characters and spaces that came along with a paste are dropped.
         */
        fun tidyLink(raw: String): String = raw
            .replace(Regex("[\\u2010-\\u2015\\u2212\\uFE58\\uFE63\\uFF0D]"), "-")
            .replace(Regex("[\\u200B-\\u200D\\u2060\\uFEFF\\u00A0\\s]"), "")

        /** "host:8080", "http://host:8080/get.php?…" → "http://host:8080". */
        fun cleanXtreamServer(raw: String): String {
            val t = raw.trim()
            val schemeLen = Regex("^[a-zA-Z]+://").find(t)?.value?.length ?: 0
            val hostEnd = t.indexOf('/', schemeLen).let { if (it < 0) t.length else it }
            val hostPart = t.substring(schemeLen, hostEnd)
                .replace(Regex("[\\u200B-\\u200D\\u2060\\uFEFF\\u00A0\\s]"), "")
                .replace(Regex("[^\\x00-\\x7F]"), "-")
            val fixed = t.substring(0, schemeLen) + hostPart + t.substring(hostEnd)
            var s = tidyLink(fixed)
            if (s.isEmpty()) return s
            if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
            return runCatching {
                val u = java.net.URI(s)
                val host = u.host ?: return@runCatching s.trimEnd('/')
                val port = if (u.port > 0) ":${u.port}" else ""
                "${u.scheme.lowercase()}://$host$port"
            }.getOrDefault(s.trimEnd('/'))
        }

        /** Username / password from a pasted link like ".../get.php?username=a&password=b". */
        fun credentialsFromLink(raw: String): Pair<String, String>? {
            val query = tidyLink(raw).substringAfter('?', "")
            if (query.isEmpty()) return null
            val params = query.split('&').associate {
                it.substringBefore('=').lowercase() to
                    runCatching { java.net.URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") }.getOrDefault("")
            }
            val user = params["username"].orEmpty()
            val pass = params["password"].orEmpty()
            return if (user.isNotBlank() && pass.isNotBlank()) user to pass else null
        }
    }
}

/** What player_api.php says about an account. */
data class XtreamAccountInfo(
    val status: String?,
    /** Epoch seconds; null when the panel gives no end date. */
    val expiresAtEpochSec: Long?,
    val maxConnections: Int?,
    val allowedOutputFormats: Set<String>
)

enum class XtreamFailure {
    AUTH_FAILED,
    EXPIRED,
    /** Banned, disabled or otherwise not "Active". */
    INACTIVE,
    /** Over the connection limit or blocked for the moment (HTTP 456/458/461, 401/403). */
    REFUSED,
    UNREACHABLE,
    BAD_RESPONSE,
    NO_CHANNELS
}

class XtreamException(val failure: XtreamFailure, message: String? = null) : Exception(message ?: failure.name)

/**
 * A short account tag for category and source names: "line.example-tv.com" → "Example-tv". A name the
 * user typed (not a host) stays as it is.
 */
fun shortAccountLabel(name: String): String {
    if (' ' in name || '.' !in name) return name
    val labels = name.lowercase().split('.').filter { it.isNotEmpty() }
    if (labels.all { part -> part.all { it.isDigit() } }) return name // an IP address
    var domain = labels.getOrNull(labels.size - 2) ?: return name
    // "example.co.uk": the part before "co".
    if (domain.length <= 3 && labels.size >= 3) domain = labels[labels.size - 3]
    // A dynamic-DNS host ("abc.dynu.net"): the name is the part the provider chose.
    if (domain in DYNAMIC_DNS && labels.size >= 3) domain = labels[labels.size - 3]
    return domain.replaceFirstChar { it.uppercase() }
}

private val DYNAMIC_DNS = setOf(
    "dynu", "duckdns", "ddns", "noip", "no-ip", "hopto", "zapto", "sytes", "myftp", "serveftp",
    "freeddns", "dyndns", "dynv6", "ydns", "afraid", "ddnsking", "dynalias", "mooo"
)
