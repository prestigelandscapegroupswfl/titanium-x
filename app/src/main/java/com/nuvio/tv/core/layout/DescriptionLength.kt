package com.nuvio.tv.core.layout

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How much of a plot the home hero and the details page show. */
enum class DescriptionLength {
    OFF,
    SHORT,
    LONG;

    /** Lines on the home hero. */
    val homeLines: Int get() = when (this) { OFF -> 0; SHORT -> 3; LONG -> 4 }

    /** Lines on the details page (the full text stays one click away). */
    val detailLines: Int get() = when (this) { OFF -> 0; SHORT -> 3; LONG -> 6 }

    companion object {
        fun fromName(name: String?): DescriptionLength? = entries.firstOrNull { it.name == name }
    }
}

/** The two description lengths, mirrored from the layout preferences of the active profile. */
object DescriptionLengths {
    private val _home = MutableStateFlow(DescriptionLength.SHORT)
    val home: StateFlow<DescriptionLength> = _home.asStateFlow()

    private val _detail = MutableStateFlow(DescriptionLength.SHORT)
    val detail: StateFlow<DescriptionLength> = _detail.asStateFlow()

    fun update(home: DescriptionLength, detail: DescriptionLength) {
        _home.value = home
        _detail.value = detail
    }
}
