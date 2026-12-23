package com.nuvio.tv.ui.screens.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MovieReleaseLineTest {
    private fun shown(theatrical: String?, digital: String?, platform: String?) =
        releaseToShow(theatrical, digital, platform, today = "2026-12-23")

    @Test
    fun `the next step still to come`() {
        assertEquals(MovieRelease.THEATRICAL, shown("2027-01-12", "2027-03-01", null))
        assertEquals(MovieRelease.DIGITAL, shown("2026-12-04", "2026-12-25", "2027-02-01"))
        assertEquals(MovieRelease.PLATFORM, shown("2026-07-31", "2026-10-06", "2026-12-29"))
        assertEquals(MovieRelease.PLATFORM, shown("2026-07-31", "2026-10-06", "2026-12-23"))
    }

    @Test
    fun `a film that comes straight to a platform is the platform's until then`() {
        assertEquals(MovieRelease.PLATFORM, shown("2026-12-04", "2026-12-25", "2026-12-25"))
        assertEquals(MovieRelease.DIGITAL, shown("2026-07-31", "2026-10-06", "2026-10-06"))
    }

    @Test
    fun `once all are past the day it came home`() {
        assertEquals(MovieRelease.DIGITAL, shown("2026-07-31", "2026-10-06", "2026-12-01"))
        assertEquals(MovieRelease.THEATRICAL, shown("2026-07-31", null, null))
        assertNull(shown(null, null, null))
    }
}
