package com.nuvio.tv.core.tmdb

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class TmdbApiKeyInterceptorTest {
    private var sent: Request? = null

    private fun chain(url: String): Interceptor.Chain = mockk {
        every { request() } returns Request.Builder().url(url).build()
        every { proceed(any()) } answers {
            sent = firstArg()
            Response.Builder().request(firstArg()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body("{}".toResponseBody()).build()
        }
    }

    @Test
    fun `no key answers 401 without a request`() {
        val chain = chain("https://api.themoviedb.org/3/movie/1?api_key=")
        assertEquals(401, TmdbApiKeyInterceptor { "" }.intercept(chain).code)
        verify(exactly = 0) { chain.proceed(any()) }
    }

    @Test
    fun `key read after the call was made is filled in`() {
        TmdbApiKeyInterceptor { "own" }.intercept(chain("https://api.themoviedb.org/3/movie/1?api_key=&language=tr"))
        assertEquals("own", sent?.url?.queryParameter("api_key"))
        assertEquals("tr", sent?.url?.queryParameter("language"))
    }

    @Test
    fun `key being checked is sent as it is`() {
        TmdbApiKeyInterceptor { "saved" }.intercept(chain("https://api.themoviedb.org/3/configuration?api_key=typed"))
        assertEquals("typed", sent?.url?.queryParameter("api_key"))
    }

    @Test
    fun `only the short v3 key is used`() {
        assertEquals(true, TmdbApiKey.isUsable(" " + "a".repeat(32) + " "))
        assertEquals(false, TmdbApiKey.isUsable(""))
        assertEquals(false, TmdbApiKey.isUsable("eyJ" + "a".repeat(200)))
    }
}
