package com.nuvio.tv.core.tmdb

import com.nuvio.tv.domain.model.MetaPreview

/** With the logo of the show's network, or for a movie of the service it streams on; as it is without either. */
internal fun MetaPreview.withNetworkLogo(enrichment: TmdbEnrichment): MetaPreview {
    val network = enrichment.networks.firstOrNull { !it.logo.isNullOrBlank() }?.let { it.badgeLogo ?: it.logo }
    if (network != null) return copy(networkLogo = network, networkLogoIsIcon = false)
    val provider = enrichment.watchProviders.firstOrNull { !it.logo.isNullOrBlank() } ?: return this
    return copy(networkLogo = provider.logo, networkLogoIsIcon = !provider.hasNetworkLogo)
}
