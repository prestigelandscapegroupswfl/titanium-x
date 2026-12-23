package com.nuvio.tv.ui.screens.collection

import com.nuvio.tv.domain.model.AddonCatalogCollectionSource
import com.nuvio.tv.domain.model.CollectionFolder

/**
 * A home catalog row opened in full ("Show all"): it is shown as a one-source collection folder,
 * so it gets the same views, card settings and view-style picker as a real collection.
 * The row travels in the folder id; nothing is saved to the collections.
 */
object HomeRowFolder {
    const val COLLECTION_ID = "__home_row__"
    private const val SEP = '\u001F'

    fun folderId(addonId: String, type: String, catalogId: String, title: String): String =
        listOf(addonId, type, catalogId, title).joinToString(SEP.toString())

    fun folderFor(collectionId: String, folderId: String): CollectionFolder? {
        if (collectionId != COLLECTION_ID) return null
        val parts = folderId.split(SEP)
        if (parts.size < 4 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) return null
        return CollectionFolder(
            id = folderId,
            title = parts[3],
            sources = listOf(
                AddonCatalogCollectionSource(addonId = parts[0], type = parts[1], catalogId = parts[2])
            )
        )
    }
}
