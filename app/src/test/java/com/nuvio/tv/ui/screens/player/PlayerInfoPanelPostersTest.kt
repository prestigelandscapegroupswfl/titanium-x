package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerInfoPanelPostersTest {
    private val pattern = "https://posters.example/{imdb_id}.jpg"
    private val custom = "https://posters.example/tt1.jpg"
    private val own = "https://images.example/own.jpg"

    private fun posters(useCustom: Boolean, original: String? = own, opened: String? = custom, pattern: String = this.pattern) =
        infoPanelPosters(pattern, useCustom, "tt1", null, "series", original, opened)

    @Test
    fun `the custom source only when the panel uses it`() {
        assertEquals(listOf(custom, own), posters(useCustom = true))
        assertEquals(listOf(own), posters(useCustom = false))
        assertEquals(listOf(own), posters(useCustom = true, pattern = ""))
    }

    @Test
    fun `the opening screen's poster stands in unless it is from the custom source`() {
        assertEquals(emptyList<String>(), posters(useCustom = false, original = null))
        assertEquals(listOf("https://a.example/x.jpg"), posters(useCustom = false, original = null, opened = "https://a.example/x.jpg"))
    }

    @Test
    fun `a translated text belongs to its episode only`() {
        val text = TranslatedText(5, 17, "Sheldon")
        assertEquals("Sheldon", text.textFor(5, 17))
        assertNull(text.textFor(5, 18))
        assertNull(null.textFor(5, 17))
    }

    @Test
    fun `episodes take the translated text where there is one`() {
        val videos = listOf(video(17, "Addon text"), video(18, "Addon text"), video(19, "Addon text"))
        val texts = mapOf(
            (5 to 17) to text("Türkçe ad", "Türkçe metin"),
            (5 to 18) to text(null, " ")
        )
        val result = videos.withTexts(texts)
        assertEquals(listOf("Türkçe metin", "Addon text", "Addon text"), result.map { it.overview })
        assertEquals(listOf("Türkçe ad", "Episode 18", "Episode 19"), result.map { it.title })
    }

    private fun text(title: String?, overview: String?) = com.nuvio.tv.core.tmdb.TmdbEpisodeEnrichment(
        title = title, overview = overview, thumbnail = null, airDate = null, runtimeMinutes = null
    )

    private fun video(episode: Int, overview: String) = com.nuvio.tv.domain.model.Video(
        id = "tt1:5:$episode", title = "Episode $episode", released = null, thumbnail = null,
        season = 5, episode = episode, overview = overview
    )
}
