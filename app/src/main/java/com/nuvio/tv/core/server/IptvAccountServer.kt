package com.nuvio.tv.core.server

import android.content.Context
import com.nuvio.tv.R
import fi.iki.elonen.NanoHTTPD
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

/**
 * A page on the local network for typing the Xtream account on a phone: the TV shows its address
 * as a QR code while the sign-in dialog is open, and what is posted here lands in that dialog.
 * The address carries a random token, so only someone who scanned the code can post to it.
 */
class IptvAccountServer private constructor(
    private val context: Context,
    private val token: String,
    private val onReceived: (server: String, username: String, password: String) -> Unit,
    port: Int
) : NanoHTTPD(port) {

    val path: String get() = "/$token"

    override fun serve(session: IHTTPSession): Response = when {
        session.uri != path -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        session.method == Method.GET -> html(page(sent = false))
        session.method == Method.POST -> {
            val body = readBody(session)
            val server = formValue(body, "server")?.trim().orEmpty()
            val username = formValue(body, "username")?.trim().orEmpty()
            val password = formValue(body, "password").orEmpty()
            // A pasted get.php link carries the login itself.
            val hasLogin = (username.isNotEmpty() && password.isNotEmpty()) ||
                com.nuvio.tv.data.iptv.XtreamAccount.credentialsFromLink(server) != null
            val valid = server.isNotEmpty() && hasLogin &&
                server.length <= 1024 && username.length <= 256 && password.length <= 256
            if (valid) onReceived(server, username, password)
            html(page(sent = valid))
        }
        else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
    }

    private fun html(body: String): Response =
        newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", body).apply {
            addHeader("Cache-Control", "no-store")
        }

    private fun page(sent: Boolean): String {
        val title = escape(context.getString(R.string.iptv_sign_in_title))
        val hint = escape(context.getString(R.string.iptv_add_account_subtitle))
        val serverLabel = escape(context.getString(R.string.servers_address))
        val serverHint = escape(context.getString(R.string.iptv_address_hint))
        val userLabel = escape(context.getString(R.string.servers_username))
        val passLabel = escape(context.getString(R.string.servers_password))
        val send = escape(context.getString(R.string.seekr_phone_send))
        val done = escape(context.getString(R.string.seekr_phone_sent))
        val form = if (sent) {
            "<p class=\"ok\">$done</p>"
        } else {
            """
            <form method="post" action="$path">
              <label>$serverLabel</label>
              <input name="server" type="url" inputmode="url" autocomplete="off" autocapitalize="off" spellcheck="false" placeholder="$serverHint" autofocus>
              <label>$userLabel</label>
              <input name="username" autocomplete="off" autocapitalize="off" spellcheck="false">
              <label>$passLabel</label>
              <input name="password" type="password" autocomplete="off">
              <button type="submit">$send</button>
            </form>
            """.trimIndent()
        }
        return """
            <!DOCTYPE html>
            <html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>$title</title>
            <style>
              body{margin:0;padding:28px 20px;background:#111215;color:#f2f2f2;font-family:system-ui,sans-serif}
              h1{font-size:20px;margin:0 0 8px}
              p{color:#b8b8bd;font-size:14px;line-height:1.45}
              label{display:block;color:#b8b8bd;font-size:13px;margin-top:14px}
              input{box-sizing:border-box;width:100%;padding:14px;margin:6px 0 0;border-radius:12px;border:1px solid #3a3b40;background:#1c1d21;color:#fff;font-size:16px}
              button{width:100%;padding:14px;margin-top:20px;border:0;border-radius:12px;background:#e5484d;color:#fff;font-size:16px;font-weight:600}
              .ok{color:#7ddc8f;font-size:16px}
            </style></head>
            <body><h1>$title</h1><p>$hint</p>$form</body></html>
        """.trimIndent()
    }

    private fun readBody(session: IHTTPSession): String {
        val length = session.headers["content-length"]?.toIntOrNull()?.coerceAtMost(8192) ?: return ""
        if (length <= 0) return ""
        val buffer = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = session.inputStream.read(buffer, offset, length - offset)
            if (read <= 0) break
            offset += read
        }
        return String(buffer, 0, offset, StandardCharsets.UTF_8)
    }

    private fun formValue(body: String, name: String): String? =
        body.split('&').firstNotNullOfOrNull { pair ->
            val parts = pair.split('=', limit = 2)
            if (parts.size == 2 && parts[0] == name) {
                runCatching { URLDecoder.decode(parts[1], "UTF-8") }.getOrNull()
            } else null
        }

    private fun escape(text: String): String = text
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    companion object {
        fun start(
            context: Context,
            onReceived: (server: String, username: String, password: String) -> Unit,
            startPort: Int = 8110
        ): IptvAccountServer? {
            val bytes = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val token = bytes.joinToString("") { "%02x".format(it) }
            for (port in startPort until startPort + 10) {
                val server = IptvAccountServer(context.applicationContext, token, onReceived, port)
                if (runCatching { server.start(SOCKET_READ_TIMEOUT, false) }.isSuccess) return server
            }
            return null
        }
    }
}
