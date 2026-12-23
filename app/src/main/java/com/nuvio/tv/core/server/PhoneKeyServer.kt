package com.nuvio.tv.core.server

import android.content.Context
import com.nuvio.tv.R
import fi.iki.elonen.NanoHTTPD
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * A one-field page on the local network for typing an API key on a phone: the TV shows its
 * address as a QR code while the key dialog is open, and the key posted here lands in that dialog.
 */
class PhoneKeyServer private constructor(
    private val context: Context,
    private val texts: Texts,
    private val onKeyReceived: (String) -> Unit,
    port: Int
) : NanoHTTPD(port) {

    /** What the page says about the key it asks for. */
    data class Texts(val title: String, val hint: String, val placeholder: String)

    override fun serve(session: IHTTPSession): Response = when {
        session.method == Method.GET && session.uri == "/" -> html(page(sent = false))
        session.method == Method.POST && session.uri == "/" -> {
            val key = formValue(readBody(session), "key")?.trim().orEmpty()
            if (key.isNotEmpty() && key.length <= 512) onKeyReceived(key)
            html(page(sent = key.isNotEmpty()))
        }
        else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
    }

    private fun html(body: String): Response =
        newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", body)

    private fun page(sent: Boolean): String {
        val title = escape(texts.title)
        val hint = escape(texts.hint)
        val placeholder = escape(texts.placeholder)
        val send = escape(context.getString(R.string.seekr_phone_send))
        val done = escape(context.getString(R.string.seekr_phone_sent))
        val form = if (sent) {
            "<p class=\"ok\">$done</p>"
        } else {
            """
            <form method="post" action="/">
              <input name="key" autocomplete="off" autocapitalize="off" spellcheck="false" placeholder="$placeholder" autofocus>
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
              input{box-sizing:border-box;width:100%;padding:14px;margin:14px 0;border-radius:12px;border:1px solid #3a3b40;background:#1c1d21;color:#fff;font-size:16px}
              button{width:100%;padding:14px;border:0;border-radius:12px;background:#e5484d;color:#fff;font-size:16px;font-weight:600}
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
            texts: Texts,
            onKeyReceived: (String) -> Unit,
            startPort: Int = 8099
        ): PhoneKeyServer? {
            for (port in startPort until startPort + 10) {
                val server = PhoneKeyServer(context.applicationContext, texts, onKeyReceived, port)
                if (runCatching { server.start(SOCKET_READ_TIMEOUT, false) }.isSuccess) return server
            }
            return null
        }
    }
}
