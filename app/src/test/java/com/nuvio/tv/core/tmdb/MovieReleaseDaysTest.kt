package com.nuvio.tv.core.tmdb

import com.nuvio.tv.data.remote.api.TmdbMovieReleaseDateCountry
import com.nuvio.tv.data.remote.api.TmdbMovieReleaseDateItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MovieReleaseDaysTest {
    private fun release(type: Int, day: String, note: String? = null) =
        TmdbMovieReleaseDateItem(type = type, releaseDate = "${day}T00:00:00.000Z", note = note)

    private fun country(code: String, vararg releases: TmdbMovieReleaseDateItem) =
        TmdbMovieReleaseDateCountry(iso31661 = code, releaseDates = releases.toList())

    @Test
    fun `cinema day is the American one, else the first anywhere`() {
        val us = country("US", release(3, "2026-12-04"), release(2, "2026-11-20"))
        assertEquals("2026-12-04", selectTheatricalRelease(listOf(country("TR", release(3, "2026-12-01")), us)))
        assertEquals("2026-05-01", selectTheatricalRelease(listOf(country("JP", release(3, "2026-06-01")), country("KR", release(3, "2026-05-01")))))
        assertEquals("2026-11-20", selectTheatricalRelease(listOf(country("US", release(2, "2026-11-20")))))
        assertNull(selectTheatricalRelease(listOf(country("US", release(4, "2026-12-04")))))
    }

    @Test
    fun `platform on the day itself or later`() {
        val direct = country("US", release(4, "2026-12-25", "Netflix"))
        assertEquals(DigitalRelease("2026-12-25", "Netflix", "2026-12-25"), selectDigitalRelease(listOf(direct)))
        val later = country("US", release(4, "2026-12-29", "Netflix (theatrical and extended versions)"), release(4, "2026-10-06", ""))
        assertEquals(DigitalRelease("2026-10-06", "Netflix", "2026-12-29"), selectDigitalRelease(listOf(later)))
        val turkish = country("TR", release(4, "2026-10-01", "Tabii"))
        assertEquals(DigitalRelease("2026-10-06", "Netflix", "2026-12-29"), selectDigitalRelease(listOf(turkish, later)))
        assertEquals("Tabii", selectDigitalRelease(listOf(turkish))?.platform)
        assertNull(selectDigitalRelease(emptyList()))
    }

    @Test
    fun `platforms as release notes name them have a logo`() {
        listOf("Netflix", "Prime Video", "HBO Max", "Max", "Disney+", "Hulu", "Apple TV+", "Paramount+", "MGM+").forEach {
            assertNotNull(it, networkIdForProvider(it))
        }
    }

    @Test
    fun `only platform names are read from a note`() {
        listOf("Prime Video", "HBO Max", "Disney+", "MGM+", "Shudder / AMC+", "Hulu / FOX One").forEach { assertEquals(it, platformIn(it)) }
        listOf(null, "", "4K Digital", "VOD", "Extended Cut", "Digital HD",
            "Date of Gremlins rough cut being released online via @someone").forEach { assertNull("$it", platformIn(it)) }
    }
}
