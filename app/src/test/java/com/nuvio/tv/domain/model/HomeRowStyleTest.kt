package com.nuvio.tv.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRowStyleTest {
    @Test
    fun `every ranking style has every number format and lists under its classic one`() {
        listOf(HomeRowStyle.TOP10_PORTRAIT, HomeRowStyle.TOP10_LANDSCAPE).forEach { classic ->
            RankFormat.entries.forEach { format ->
                val style = classic.withRankFormat(format)
                assertEquals(format, style.rankFormat)
                assertEquals(classic.isLandscape, style.isLandscape)
                assertEquals(HomeRowDecoration.RANK, style.decoration)
                assertEquals(classic, style.listed)
                assertEquals(style, HomeRowStyle.fromName(style.name))
            }
        }
    }

    @Test
    fun `other styles ignore the number format`() {
        HomeRowStyle.entries.filter { it.decoration != HomeRowDecoration.RANK }.forEach { style ->
            assertEquals(style, style.withRankFormat(RankFormat.WIDE))
            assertEquals(style, style.listed)
        }
    }
}
