package com.nuvio.tv.core.layout

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Card size of one home row, picked from its long-press menu: small, medium (the usual) or large. */
enum class RowSize(val scale: Float) {
    SMALL(0.82f),
    MEDIUM(1f),
    LARGE(1.22f);

    companion object {
        fun fromName(name: String?): RowSize? = entries.firstOrNull { it.name == name }
    }
}

/** The sizes chosen per row key, mirrored from the layout preferences of the active profile. */
object RowSizes {
    private val _state = MutableStateFlow<Map<String, RowSize>>(emptyMap())
    val state: StateFlow<Map<String, RowSize>> = _state.asStateFlow()

    fun update(sizes: Map<String, RowSize>) {
        _state.value = sizes
    }

    fun of(rowKey: String): RowSize = _state.value[rowKey] ?: RowSize.MEDIUM

    /** Saves to the profile's layout preferences; set by MainActivity. */
    @Volatile
    var writer: (suspend (String, RowSize) -> Unit)? = null

    /** Applies at once (the rows resize while the menu is open) and saves. */
    suspend fun save(rowKey: String, size: RowSize) {
        _state.value = if (size == RowSize.MEDIUM) _state.value - rowKey else _state.value + (rowKey to size)
        writer?.invoke(rowKey, size)
    }

    private fun styleKey(rowKey: String, style: String) = "$rowKey#style:$style"

    /** The size a row last had in [style], so that each style keeps its own. */
    fun ofStyle(rowKey: String, style: String): RowSize = of(styleKey(rowKey, style))

    /** Remembers the row's size for [style] only; the row itself does not change. */
    suspend fun saveForStyle(rowKey: String, style: String, size: RowSize) {
        val key = styleKey(rowKey, style)
        if (of(key) != size) save(key, size)
    }
}
