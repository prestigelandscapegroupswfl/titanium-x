package com.nuvio.tv.core.tmdb

import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * The active profile's own TMDB key. The app ships without one: it is typed in the TMDB settings or
 * arrives with the Nuvio account, and TmdbSettingsDataStore keeps this copy up to date.
 */
object TmdbApiKey {
    /** null until the profile's settings have been read once. */
    private val state = MutableStateFlow<String?>(null)

    /** The key, or an empty string when there is none (or it has not been read yet). */
    val current: String get() = state.value.orEmpty()

    val isSet: Boolean get() = current.isNotEmpty()

    private val changeListeners = CopyOnWriteArrayList<() -> Unit>()

    /** Every call uses the short v3 key; TMDB's long access token would be refused each time. */
    fun isUsable(key: String): Boolean = key.trim().let { it.length == 32 && !it.startsWith("eyJ") }

    fun set(key: String) {
        val usable = key.trim().takeIf(::isUsable).orEmpty()
        val previous = state.getAndUpdate { usable }
        if (previous != null && previous != usable) changeListeners.forEach { it() }
    }

    /** For app-long singletons that remember empty answers a missing or refused key gave them. */
    fun onChange(listener: () -> Unit) {
        changeListeners += listener
    }

    /** Waits for the first read of the settings; only for background threads. */
    internal fun awaitBlocking(timeoutMs: Long = 3_000L): String =
        state.value ?: runBlocking {
            withTimeoutOrNull(timeoutMs) { state.filterNotNull().first() }
        }.orEmpty()
}

/**
 * Fills in the key for requests made before it was read at launch, and answers 401 without going to
 * the network when there is no key.
 */
internal class TmdbApiKeyInterceptor(
    private val awaitKey: () -> String = { TmdbApiKey.awaitBlocking() }
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.queryParameter("api_key").isNullOrBlank()) return chain.proceed(request)
        val key = awaitKey()
        if (key.isBlank()) {
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("No TMDB API key")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        }
        val url = request.url.newBuilder().setQueryParameter("api_key", key).build()
        return chain.proceed(request.newBuilder().url(url).build())
    }
}
