package com.nuvio.tv.ui.screens.ambient

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmbientYearsTest {
    @Test
    fun `shows the years a title ran`() {
        assertEquals("2024", ambientYears("2024"))
        assertEquals("2008 – 2013", ambientYears("2008-2013"))
        assertEquals("2008 – 2013", ambientYears("2008–2013"))
        assertEquals("2022", ambientYears("2022-"))
        assertEquals("2019", ambientYears("2019-2019"))
        assertEquals("2024", ambientYears("2024-02-27"))
    }

    @Test
    fun `shows nothing without a year`() {
        assertNull(ambientYears(null))
        assertNull(ambientYears("Yakında"))
    }
}
