package com.nuvio.tv.ui.screens.stream

import com.nuvio.tv.data.local.CachedStreamLink
import com.nuvio.tv.domain.model.Stream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastUsedStreamTest {
    private fun stream(name: String, url: String? = null, title: String? = null, nzbUrl: String? = null, infoHash: String? = null) = Stream(
        name = name, title = title, description = null, url = url, ytId = null, infoHash = infoHash, fileIdx = null,
        externalUrl = null, behaviorHints = null, addonName = "A", addonLogo = null, nzbUrl = nzbUrl
    )

    private fun link(url: String = "", name: String = "x", infoHash: String? = null, nzbUrl: String? = null, releaseTitle: String? = null) =
        CachedStreamLink(url = url, streamName = name, headers = emptyMap(), cachedAtMs = 1L, infoHash = infoHash,
            nzbUrl = nzbUrl, releaseTitle = releaseTitle, addonName = "A")

    @Test
    fun `no saved link marks nothing`() = assertNull(findLastUsedStream(listOf(stream("a", "u1")), null))

    @Test
    fun `finds the source by its link`() {
        val b = stream("same", "u2")
        assertEquals(b, findLastUsedStream(listOf(stream("same", "u1"), b), link("u2", "same")))
    }

    @Test
    fun `finds a source whose link changed by its unique name`() {
        val b = stream("b", "new")
        assertEquals(b, findLastUsedStream(listOf(stream("a", "u1"), b), link("old", "b")))
    }

    @Test
    fun `marks nothing when the name is shared`() =
        assertNull(findLastUsedStream(listOf(stream("b", "u1"), stream("b", "u2")), link("old", "b")))

    @Test
    fun `finds torrents by hash and usenet by release title`() {
        val torrent = stream("n", infoHash = "ABC")
        val nzb = stream("n", title = "Rel.1", nzbUrl = "https://i/1?apikey=k")
        val all = listOf(stream("n", title = "Rel.2", nzbUrl = "https://i/2"), torrent, nzb)
        assertEquals(torrent, findLastUsedStream(all, link(infoHash = "abc")))
        assertEquals(nzb, findLastUsedStream(all, link(nzbUrl = "https://i/1", releaseTitle = "Rel.1")))
    }

    @Test
    fun `a source with a card is not listed again`() {
        val a = stream("a", "u1")
        val b = stream("b", "u2")
        val c = stream("c", "u3")
        val all = listOf(a, b, a, c)
        assertEquals(listOf(b, c), streamsBelowCards(all, setOf(a.stableKey(0))))
        assertEquals(listOf(b), streamsBelowCards(all, setOf(a.stableKey(0), c.stableKey(0))))
        assertEquals(all, streamsBelowCards(all, emptySet()))
    }
}
