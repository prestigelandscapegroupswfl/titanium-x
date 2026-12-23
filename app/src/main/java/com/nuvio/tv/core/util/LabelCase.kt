package com.nuvio.tv.core.util

import java.util.Locale

/** Names that keep their own spelling: Turkish casing would turn "MDBList" into "MDBLİST". */
private val BRAND_WORDS = setOf("simkl", "mdblist", "dolby", "vision", "fusion", "nuvio", "wi-fi", "iptv")

/** English programme types from TV guides: Turkish casing would turn "Movie" into "MOVİE". */
private val ENGLISH_GENRE_WORDS = setOf(
    "movie", "movies", "series", "miniseries", "fiction", "non-fiction", "sci-fi", "science", "action",
    "animation", "animated", "music", "musical", "crime", "thriller", "children", "children's", "kids",
    "family", "reality", "politics", "political", "religion", "religious", "cooking", "entertainment",
    "education", "educational", "romantic", "history", "historical", "variety", "business", "lifestyle",
    "live", "nature", "wildlife", "society", "social", "magazine", "interview", "motoring", "medical",
    "biography", "soccer", "racing", "tennis", "boxing", "wrestling", "cycling", "fashion", "mini-series"
)
private val WORD = Regex("[^ /,;&()]+")

/**
 * Upper-cases a translated heading in the user's language, so Turkish "Diller" becomes "DİLLER".
 * Kotlin's plain uppercase() ignores the language and gives "DILLER".
 */
fun String.uppercaseLabel(locale: Locale = Locale.getDefault()): String =
    WORD.replace(this) { match ->
        val key = match.value.lowercase(Locale.ROOT)
        match.value.uppercase(if (key in BRAND_WORDS || key in ENGLISH_GENRE_WORDS) Locale.ROOT else locale)
    }
