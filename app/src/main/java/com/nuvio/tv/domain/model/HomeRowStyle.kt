package com.nuvio.tv.domain.model

/** Extra decoration drawn around the cards of a Modern home row. */
enum class HomeRowDecoration {
    NONE,
    /** Big rank numbers beside the first cards (Top 25). */
    RANK,
    /** A line under the cards with a dot per title and the focused title's year. */
    TIMELINE,
    /** Large landscape cards with logo and genres inside ("titled strip"). */
    STRIP,
    /** The focused portrait poster widens into a landscape card that plays the trailer. */
    EXPAND,
    /** Tall 4:5 cards with art, logo and genres inside; the hero hides while the row has focus. */
    SPOTLIGHT
}

/**
 * Card style a single Modern home row can be set to from the poster long-press menu.
 * Rows without a choice follow the global landscape poster setting.
 * Names are stored in preferences: never rename an entry.
 */
enum class HomeRowStyle(val isLandscape: Boolean, val decoration: HomeRowDecoration) {
    PORTRAIT(isLandscape = false, decoration = HomeRowDecoration.NONE),
    LANDSCAPE(isLandscape = true, decoration = HomeRowDecoration.NONE),
    TOP10_PORTRAIT(isLandscape = false, decoration = HomeRowDecoration.RANK),
    TOP10_LANDSCAPE(isLandscape = true, decoration = HomeRowDecoration.RANK),
    TIMELINE(isLandscape = false, decoration = HomeRowDecoration.TIMELINE),
    TIMELINE_LANDSCAPE(isLandscape = true, decoration = HomeRowDecoration.TIMELINE),
    TITLED_STRIP(isLandscape = true, decoration = HomeRowDecoration.STRIP),
    EXPANDING_POSTER(isLandscape = false, decoration = HomeRowDecoration.EXPAND),
    SPOTLIGHT_POSTER(isLandscape = true, decoration = HomeRowDecoration.SPOTLIGHT);

    companion object {
        fun fromName(name: String?): HomeRowStyle? = entries.firstOrNull { it.name == name }
    }
}
