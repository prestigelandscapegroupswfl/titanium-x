package com.nuvio.tv.core.player

import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamBehaviorHints
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendedSourceTest {
    private val turkish = Locale.forLanguageTag("tr")
    private val gb = 1024L * 1024L * 1024L

    @Test
    fun `higher resolution wins over subtitles`() {
        assertEquals("4K", pick(stream("1080p TR.SUB"), stream("4K"))?.name)
    }

    @Test
    fun `app language subtitles win at the same resolution`() {
        assertEquals("1080p b", pick(stream("1080p a"), stream("1080p b", "Film.2024.1080p.TR.SUB.mkv"))?.name)
    }

    @Test
    fun `equal sources keep the list order`() {
        assertEquals("1080p a", pick(stream("1080p a"), stream("1080p b"))?.name)
    }

    @Test
    fun `a file too heavy for the connection falls behind a lighter one`() {
        val streams = arrayOf(stream("4K", bytes = 60 * gb), stream("1080p", bytes = 10 * gb))
        // 60 GB in two hours is about 72 Mbps.
        assertEquals("1080p", pick(*streams, runtime = 120, speed = 100_000_000)?.name)
        assertEquals("4K", pick(*streams, runtime = 120, speed = 103_000_000)?.name)
        assertEquals("4K", pick(streams[0], runtime = 120, speed = 100_000_000)?.name)
    }

    @Test
    fun `the better origin wins at the same resolution, before subtitles`() {
        val ordered = listOf("BluRay REMUX", "Blu-ray", "WEB-DL TR.SUB", "WEBRip", "HDTV").map { stream("1080p $it") }
        ordered.indices.forEach { from ->
            assertEquals(ordered[from].name, pick(*ordered.drop(from).reversed().toTypedArray())?.name)
        }
        assertEquals("1080p Remux", pick(stream("1080p WEB-DL TR.SUB"), stream("1080p Remux"))?.name)
        assertEquals("1080p b", pick(stream("1080p a", "Charlottes.Web.1080p.mkv"), stream("1080p b", "Film.1080p.WEB.h264.mkv"))?.name)
        assertEquals("4K WEBRip", pick(stream("1080p Remux"), stream("4K WEBRip"))?.name)
    }

    @Test
    fun `squeezed and upscaled files fall behind but stay`() {
        val good = stream("1080p WEB-DL")
        listOf("Film.2160p.BluRay-YTS.MX.mkv", "Film.2160p.AI.Upscaled.mkv", "Film.2160p.AI-Enhanced.mkv", "Show.2160p-MeGusta.mkv").forEach {
            val poor = stream("4K", it)
            assertEquals(it, good.name, pick(poor, good)?.name)
            assertEquals(it, "4K", pick(poor)?.name)
        }
    }

    @Test
    fun `a file too small for its label falls behind`() {
        val good = stream("1080p WEB-DL", bytes = 5 * gb)
        // Two hours: 3 GB is about 3.6 Mbps, 12 GB about 14.
        assertEquals("1080p WEB-DL", pick(stream("4K WEB-DL", bytes = 3 * gb), good, runtime = 120)?.name)
        assertEquals("4K WEB-DL", pick(stream("4K WEB-DL", bytes = 12 * gb), good, runtime = 120)?.name)
        assertEquals("1080p WEB-DL", pick(stream("4K Remux", bytes = 12 * gb), good, runtime = 120)?.name)
        assertEquals("4K WEB-DL", pick(stream("4K WEB-DL", bytes = 3 * gb), good)?.name)
        // An episode of 24 minutes in 200 MB is about 1.2 Mbps: enough for HEVC only.
        val other = stream("720p WEB-DL", bytes = gb)
        assertEquals("1080p HEVC WEB-DL", pick(stream("1080p HEVC WEB-DL", bytes = gb / 5), other, runtime = 24)?.name)
        assertEquals("720p WEB-DL", pick(stream("1080p WEB-DL", bytes = gb / 5), other, runtime = 24)?.name)
    }

    @Test
    fun `a source that just failed to open comes last`() {
        val streams = arrayOf(stream("4K", binge = "same"), stream("1080p"), stream("720p"))
        assertEquals("1080p", pick(*streams, failed = setOf("4K"))?.name)
        assertEquals("1080p", pick(*streams, episode = true, previous = "same", failed = setOf("4K"))?.name)
        assertEquals("4K", pick(*streams, failed = setOf("4K", "1080p", "720p"))?.name)
        val better = RecommendedSource.releaseOrBetter(streams[0], streams[1], null, hasFailed = { it.name == "4K" })
        assertEquals("1080p", better.name)
        assertEquals("4K", RecommendedSource.releaseOrBetter(streams[0], null, null, hasFailed = { true }).name)
    }

    @Test
    fun `the search is cut short only for all this screen can show`() {
        val hdr = RecommendedSource.DeviceLimits(hdrScreen = true, dolbyVisionScreen = false)
        fun wait(picked: Stream, device: RecommendedSource.DeviceLimits = hdr, previous: String? = null, found: List<Stream> = listOf(picked), failed: Boolean = false, runtime: Int? = null, speed: Long? = null) =
            RecommendedSource.waitForBetterMs(picked, found, previous, runtime, device, speed) { failed }
        val best = stream("4K HDR10 WEB-DL", bytes = 20 * gb)
        assertEquals(0L, wait(stream("4K HDR10 Remux")))
        assertEquals(2_000L, wait(best))
        assertNull(wait(stream("4K WEB-DL")))
        assertNull(wait(stream("4K DV")))
        assertNull(wait(stream("1080p HDR10 Remux")))
        assertNull(wait(stream("4K HDR10 YTS")))
        assertNull(wait(best, failed = true))
        // 20 GB in two hours is about 24 Mbps.
        assertNull(wait(best, runtime = 120, speed = 30_000_000))
        assertEquals(2_000L, wait(best, runtime = 120, speed = 40_000_000))
        assertEquals(2_000L, wait(stream("1080p WEB-DL"), device = RecommendedSource.DeviceLimits(maxHeight = 1080)))
        // The show's own release has not come in yet.
        assertNull(wait(best, previous = "same"))
        assertEquals(2_000L, wait(best, previous = "same", found = listOf(best, stream("1080p", binge = "same"))))
    }

    @Test
    fun `without a speed or a length no file is too heavy`() {
        val streams = arrayOf(stream("1080p", bytes = 10 * gb), stream("4K", bytes = 90 * gb))
        assertEquals("4K", pick(*streams, runtime = 120)?.name)
        assertEquals("4K", pick(*streams, speed = 20_000_000)?.name)
    }

    @Test
    fun `HDR wins at the same resolution on an HDR screen only`() {
        val streams = arrayOf(stream("4K a"), stream("4K HDR10"), stream("1080p HDR"))
        val hdr = RecommendedSource.DeviceLimits(hdrScreen = true, dolbyVisionScreen = false)
        assertEquals("4K HDR10", pick(*streams, device = hdr)?.name)
        assertEquals("4K a", pick(*streams)?.name)
        assertEquals("4K", pick(stream("1080p HDR"), stream("4K"), device = hdr)?.name)
    }

    @Test
    fun `Dolby Vision alone falls behind on a screen without it`() {
        val device = RecommendedSource.DeviceLimits(hdrScreen = true, dolbyVisionScreen = false)
        assertEquals("1080p", pick(stream("4K DV"), stream("1080p"), device = device)?.name)
        assertEquals("4K DV HDR", pick(stream("4K DV HDR"), stream("1080p"), device = device)?.name)
        assertEquals("4K DV", pick(stream("4K DV"), device = device)?.name)
        assertEquals("4K DV", pick(stream("4K"), stream("4K DV"), device = device.copy(dolbyVisionScreen = true))?.name)
    }

    @Test
    fun `the card names what the screen shows`() {
        val hdr = RecommendedSource.DeviceLimits(hdrScreen = true, dolbyVisionScreen = false)
        fun shown(name: String, device: RecommendedSource.DeviceLimits) =
            RecommendedSource.reasonFor(stream(name), null, turkish, device).dynamicRange
        assertEquals("HDR", shown("4K DV HDR10", hdr))
        assertNull(shown("4K DV", hdr))
        assertEquals("Dolby Vision", shown("4K DV HDR10", hdr.copy(dolbyVisionScreen = true)))
        assertNull(shown("4K HDR10", RecommendedSource.DeviceLimits(hdrScreen = false, dolbyVisionScreen = false)))
    }

    @Test
    fun `a box that reports 1080p counts as 4K with an HDR screen and a 4K decoder`() {
        assertEquals(2160, RecommendedSource.screenHeight(1080, hdr = true, decodes4k = true))
        assertEquals(1080, RecommendedSource.screenHeight(1080, hdr = false, decodes4k = true))
        assertEquals(1080, RecommendedSource.screenHeight(1080, hdr = true, decodes4k = false))
        assertEquals(720, RecommendedSource.screenHeight(576, hdr = false, decodes4k = false))
        assertEquals(2160, RecommendedSource.screenHeight(null, hdr = false, decodes4k = false))
    }

    @Test
    fun `cinema recordings and pending downloads are left out`() {
        assertNull(pick(stream("1080p", "Film.2024.1080p.HDTS.mkv"), stream("1080p TS"), stream("4K Download")))
        assertEquals("1080p", pick(stream("1080p", "Film.2024.1080p.ts"))?.name)
    }

    @Test
    fun `video without a decoder is left out`() {
        val device = RecommendedSource.DeviceLimits(maxHeight = 1080, av1 = false, dolbyVision = false)
        assertEquals("1080p", pick(stream("4K"), stream("1080p AV1"), stream("1080p DV"), stream("1080p"), device = device)?.name)
        assertEquals("1080p DV HDR", pick(stream("1080p DV HDR"), device = device)?.name)
    }

    @Test
    fun `the previous episode's release comes first unless there is a higher resolution`() {
        val streams = arrayOf(stream("1080p TR.SUB"), stream("1080p", binge = "same"))
        assertEquals("1080p", pick(*streams, episode = true, previous = "same")?.name)
        assertEquals("1080p TR.SUB", pick(*streams, previous = "same")?.name)

        val with4k = streams + stream("4K", bytes = 60 * gb)
        assertEquals("4K", pick(*with4k, episode = true, previous = "same")?.name)
        val fullHd = RecommendedSource.DeviceLimits(maxHeight = 1080)
        assertEquals("1080p", pick(*with4k, episode = true, previous = "same", device = fullHd)?.name)
        assertEquals("1080p", pick(*with4k, episode = true, previous = "same", runtime = 50, speed = 50_000_000)?.name)
    }

    @Test
    fun `a release of unknown resolution is not given up`() {
        val streams = arrayOf(stream("4K"), stream("Provider copy", binge = "same"))
        assertEquals("Provider copy", pick(*streams, episode = true, previous = "same")?.name)
        assertFalse(RecommendedSource.canBeBeaten(streams[1], RecommendedSource.DeviceLimits()))
        assertFalse(RecommendedSource.canBeBeaten(streams[0], RecommendedSource.DeviceLimits()))
        assertTrue(RecommendedSource.canBeBeaten(stream("1080p"), RecommendedSource.DeviceLimits()))
        assertFalse(RecommendedSource.canBeBeaten(stream("1080p"), RecommendedSource.DeviceLimits(maxHeight = 1080)))
    }

    @Test
    fun `subtitle language is read beside the subtitle word only`() {
        listOf("Film.TR.SUB", "Subs: EN, TR", "Türkçe altyazı", "TUR ENG Subs", "💬 🇬🇧 🇹🇷", "Turkish Subtitles").forEach {
            assertTrue(it, RecommendedSource.hasSubtitlesIn(it, turkish))
        }
        listOf("Film.TR.EN.1080p", "Film.EN.Sub.TR.Dub", "TR.Dub.EN.Sub", "🇹🇷\nSubs: EN", "Submarine TR").forEach {
            assertFalse(it, RecommendedSource.hasSubtitlesIn(it, turkish))
        }
    }

    private fun pick(
        vararg streams: Stream,
        episode: Boolean = false,
        previous: String? = null,
        device: RecommendedSource.DeviceLimits = RecommendedSource.DeviceLimits(),
        runtime: Int? = null,
        speed: Long? = null,
        failed: Set<String> = emptySet()
    ) = RecommendedSource.pick(streams.toList(), episode, previous, device, turkish, runtime, speed, { it.name in failed }) { true }

    private fun stream(name: String, filename: String? = null, bytes: Long? = null, binge: String? = null) = Stream(
        name = name, title = null, description = null, url = "https://example.com/$name", ytId = null,
        infoHash = null, fileIdx = null, externalUrl = null,
        behaviorHints = StreamBehaviorHints(
            notWebReady = null, bingeGroup = binge, countryWhitelist = null, proxyHeaders = null,
            videoSize = bytes, filename = filename
        ),
        addonName = "Addon", addonLogo = null
    )
}
