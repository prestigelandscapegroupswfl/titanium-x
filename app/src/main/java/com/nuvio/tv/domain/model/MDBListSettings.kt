package com.nuvio.tv.domain.model

data class MDBListSettings(
    val enabled: Boolean = false,
    val apiKey: String = "",
    val showTrakt: Boolean = true,
    val showImdb: Boolean = true,
    val showTmdb: Boolean = true,
    val showLetterboxd: Boolean = true,
    val showTomatoes: Boolean = true,
    val showAudience: Boolean = true,
    val showMetacritic: Boolean = true,
    val showMal: Boolean = true,
    val showOnHero: Boolean = false,
    val ratingOrder: List<String> = DEFAULT_RATING_ORDER,
    /** Ratings shown at the top of the detail page; the Ratings section always shows them all. */
    val detailTopRatings: Set<String> = DEFAULT_DETAIL_TOP_RATINGS
) {
    fun hasEnabledProviders(): Boolean =
        showTrakt || showImdb || showTmdb || showLetterboxd ||
            showTomatoes || showAudience || showMetacritic || showMal

    /** Returns the rating order filtered to only include enabled providers. */
    fun enabledRatingOrder(): List<String> = ratingOrder.filter { provider ->
        when (provider) {
            "trakt" -> showTrakt
            "imdb" -> showImdb
            "tmdb" -> showTmdb
            "letterboxd" -> showLetterboxd
            "tomatoes" -> showTomatoes
            "audience" -> showAudience
            "metacritic" -> showMetacritic
            "mal" -> showMal
            else -> false
        }
    }

    /** The enabled ratings chosen for the top of the detail page, in the rating order. */
    fun detailTopRatingOrder(): List<String> = enabledRatingOrder().filter { it in detailTopRatings }

    companion object {
        val DEFAULT_DETAIL_TOP_RATINGS = setOf("imdb", "tomatoes", "trakt")
        val DEFAULT_RATING_ORDER = listOf(
            "imdb", "trakt", "tmdb", "tomatoes", "audience",
            "letterboxd", "metacritic", "mal"
        )
    }
}
