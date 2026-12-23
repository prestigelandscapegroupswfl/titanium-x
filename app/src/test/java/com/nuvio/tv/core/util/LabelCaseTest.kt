package com.nuvio.tv.core.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelCaseTest {
    private val turkish = Locale("tr", "TR")

    @Test
    fun englishGenresKeepTheirOwnI() {
        assertEquals("MOVIE", "Movie".uppercaseLabel(turkish))
        assertEquals("MOVIE/DRAMA", "Movie/Drama".uppercaseLabel(turkish))
        assertEquals("SCI-FI & ACTION", "Sci-Fi & Action".uppercaseLabel(turkish))
    }

    @Test
    fun turkishWordsGetTheDottedI() {
        assertEquals("DİZİ", "Dizi".uppercaseLabel(turkish))
        assertEquals("YERLİ FİLM", "Yerli film".uppercaseLabel(turkish))
        assertEquals("MDBLIST PUANLARI", "MDBList puanları".uppercaseLabel(turkish))
    }
}
