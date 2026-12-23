package com.nuvio.tv.ui.screens.player

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class PlayerInfoPanelTest {
    private val full = PlayerInfoPanelData(
        stream = StreamInfoData(
            videoCodec = "HEVC", videoHdr = "HDR10", videoWidth = 3840, videoHeight = 2160, videoFrameRate = 23.976f,
            videoBitrate = 18_400_000, audioCodec = "EAC3", audioChannels = "5.1", audioSampleRate = 48_000
        ),
        poster = null, sourceName = "AIOStreams", durationMs = 0L
    )

    private fun texts(data: PlayerInfoPanelData, detailed: Boolean = true, size: String? = "6.1 GB"): List<String> {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            return infoPanelFacts(data, detailed, "48m", size).map { it.text }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `detailed line starts with the length and ends with the source`() = assertEquals(
        listOf("48m", "4K", "HEVC", "HDR10", "23.976 fps", "18.4 Mbps", "EAC3 5.1", "48 kHz", "6.1 GB", "AIOStreams"),
        texts(full)
    )

    @Test
    fun `simple line has only the basics`() =
        assertEquals(listOf("48m", "4K", "5.1", "AIOStreams"), texts(full, detailed = false))

    @Test
    fun `unknown facts are left out`() {
        val bare = PlayerInfoPanelData(StreamInfoData(audioChannels = "Stereo"), null, " ", 0L)
        assertEquals(listOf("48m", "2.0"), texts(bare, size = null))
    }

    @Test
    fun `a long line loses the sample rate, then the frame rate`() {
        val facts = infoPanelFacts(full, true, "48m", "6.1 GB")
        val nine = factsThatFit(facts) { it.size <= 9 }.map { it.text }
        val eight = factsThatFit(facts) { it.size <= 8 }.map { it.text }
        assertEquals(false, nine.any { it.endsWith("kHz") })
        assertEquals(true, nine.any { it.endsWith("fps") })
        assertEquals(false, eight.any { it.endsWith("fps") })
        val least = factsThatFit(facts) { false }.map { it.text }
        assertEquals("48m", least.first())
        assertEquals("AIOStreams", least.last())
    }

    @Test
    fun `names the format on screen`() {
        assertEquals("Dolby Vision", shownHdrFormat("Profile 5", null))
        assertEquals("Dolby Vision", shownHdrFormat("Profile 7 FEL → 8.1 · CMv4.0", C.COLOR_TRANSFER_ST2084))
        assertEquals("HDR10", shownHdrFormat("Profile 7 → HDR10 · CMv2.9", C.COLOR_TRANSFER_ST2084))
        assertEquals("HDR10", shownHdrFormat(null, C.COLOR_TRANSFER_ST2084))
        assertEquals("HLG", shownHdrFormat(null, C.COLOR_TRANSFER_HLG))
        assertNull(shownHdrFormat(null, C.COLOR_TRANSFER_SDR))
        assertNull(shownHdrFormat(null, null))
    }
}
