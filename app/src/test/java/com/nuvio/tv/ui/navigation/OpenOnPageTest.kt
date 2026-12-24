package com.nuvio.tv.ui.navigation

import com.nuvio.tv.domain.model.DiscoverLocation
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenOnPageTest {
    @Test
    fun `stored values are read back and unknown ones fall back to home`() {
        OpenOnPage.entries.forEach { assertEquals(it, OpenOnPage.fromStored(it.name)) }
        assertEquals(OpenOnPage.HOME, OpenOnPage.fromStored(null))
        assertEquals(OpenOnPage.HOME, OpenOnPage.fromStored("SPORTS"))
    }

    @Test
    fun `pages turned off in the layout settings are not offered`() {
        assertEquals(OpenOnPage.entries.toList(), OpenOnPage.available(DiscoverLocation.IN_SEARCH, hideCalendar = false))
        assertEquals(
            listOf(OpenOnPage.HOME, OpenOnPage.LIVE_TV, OpenOnPage.SEARCH, OpenOnPage.LIBRARY),
            OpenOnPage.available(DiscoverLocation.OFF, hideCalendar = true)
        )
    }
}
