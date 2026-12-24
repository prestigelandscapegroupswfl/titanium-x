package com.nuvio.tv.domain.model

/** How dark and how see-through the app's windows and the side menu are. */
enum class GlassTone {
    DARK, MEDIUM, LIGHT;

    companion object {
        fun fromStored(value: String?): GlassTone = entries.firstOrNull { it.name == value } ?: DARK
    }
}
