package com.nuvio.tv.core.tmdb

import java.util.Locale

/** A service sold through another one ("HBO Max Amazon Channel") is still that service. */
private val RESELLER_SUFFIX = Regex("""\s+(amazon|apple tv|roku premium) channel$""")

/** Start of a TMDB watch provider's name to the TMDB network of the same service. Longer names first. */
private val NETWORK_ID_BY_PROVIDER = listOf(
    "netflix" to 213,
    "amazon prime video" to 1024,
    "prime video" to 1024,
    "disney plus" to 2739,
    "disney+" to 2739,
    "apple tv store" to null,
    "apple tv" to 2552,
    "apple tv+" to 2552,
    "hbo max" to 8304,
    "max" to 8304,
    "hulu" to 453,
    "paramount plus" to 4330,
    "paramount+" to 4330,
    "peacock" to 3353,
    "crunchyroll" to 1112,
    "exxen" to 4405,
    "gain" to 4409,
    "tod" to 6972,
    "blutv" to 1747,
    "tabii" to 6854,
    "mgm plus" to 6219,
    "mgm+" to 6219,
    "starz" to 318,
    "showtime" to 67,
    "discovery+" to 4353,
    "discovery plus" to 4353,
    "shahid" to 3626,
    "itvx" to 5871,
    "youtube premium" to 1436
)

/**
 * The TMDB network of a movie's streaming service, so a movie can show the same logo as a show from
 * that service. Null when the service has no known network; its app icon is shown then.
 */
internal fun networkIdForProvider(providerName: String): Int? {
    val name = providerName.trim().lowercase(Locale.ROOT).replace(RESELLER_SUFFIX, "")
    return NETWORK_ID_BY_PROVIDER.firstOrNull { (start, _) -> name == start || name.startsWith("$start ") }?.second
}

private const val HBO_MAX_NETWORK_ID = 8304
private const val MAX_NETWORK_ID = 6783

/**
 * The network whose logo stands for this one on posters, the hero and details. TMDB keeps HBO, Max
 * and an older HBO Max apart; all of them show the current HBO Max logo. Null: its own logo.
 */
internal fun badgeNetworkId(networkId: Int?, networkName: String): Int? {
    if (networkId == HBO_MAX_NETWORK_ID) return null
    val name = networkName.trim().lowercase(Locale.ROOT)
    val isHbo = networkId == MAX_NETWORK_ID || name == "hbo" || name.startsWith("hbo ")
    return if (isHbo) HBO_MAX_NETWORK_ID else null
}
