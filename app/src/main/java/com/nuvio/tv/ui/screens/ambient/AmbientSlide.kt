package com.nuvio.tv.ui.screens.ambient

data class AmbientSlide(
    val id: String,
    val title: String,
    val backdropUrl: String,
    val logoUrl: String?,
    val genres: List<String>,
    /** Year and length, e.g. "2024", "2 sa 46 dk" or "5 sezon"; without what is not known. */
    val facts: List<String> = emptyList(),
    val imdbRating: String? = null
)
