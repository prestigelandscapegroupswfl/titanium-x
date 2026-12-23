package com.nuvio.tv.data.iptv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VodAccountForTest {
    private fun account(id: String, server: String, user: String) =
        XtreamAccount(id = id, name = id, server = server, username = user, password = "p w")

    private val a = account("a", "http://one.example:8080", "ali")
    private val b = account("b", "http://one.example:8080", "ali2")

    @Test
    fun `finds the account a link was made from`() {
        assertEquals(a, vodAccountFor("http://one.example:8080/movie/ali/p+w/5.mkv", listOf(b, a)))
        assertEquals(b, vodAccountFor("http://one.example:8080/series/ali2/p+w/5.mkv", listOf(a, b)))
    }

    @Test
    fun `other links belong to no account`() {
        assertNull(vodAccountFor("https://cdn.example/movie/ali/p+w/5.mkv", listOf(a, b)))
        assertNull(vodAccountFor("http://one.example:8080/live/ali/p+w/5.ts", listOf(a, b)))
    }
}
