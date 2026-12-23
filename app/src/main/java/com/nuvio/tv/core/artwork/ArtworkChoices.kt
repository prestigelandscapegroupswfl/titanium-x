package com.nuvio.tv.core.artwork

import androidx.compose.runtime.Immutable
import com.nuvio.tv.domain.model.Meta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The backdrop and logo picked by hand for one title; null follows the usual artwork. */
@Immutable
data class ArtworkChoice(
    val backdrop: String? = null,
    val logo: String? = null
) {
    val isEmpty: Boolean get() = backdrop.isNullOrBlank() && logo.isNullOrBlank()
}

/**
 * Hand-picked artwork of the active profile ("Change artwork" on the details page), mirrored from
 * the layout preferences so the details page, the home hero and the player can read it anywhere.
 */
object ArtworkChoices {
    private val _state = MutableStateFlow<Map<String, ArtworkChoice>>(emptyMap())
    val state: StateFlow<Map<String, ArtworkChoice>> = _state.asStateFlow()

    fun update(choices: Map<String, ArtworkChoice>) {
        _state.value = choices
    }

    /**
     * The choice belongs to the title, not the episode: "tt0903747:2:3" -> "tt0903747",
     * "kitsu:7442:3" -> "kitsu:7442", "tmdb:1399:1:2" -> "tmdb:1399".
     */
    fun key(id: String?): String? {
        val trimmed = id?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(':')
        return if (parts.size == 1 || parts[0].startsWith("tt")) parts[0] else "${parts[0]}:${parts[1]}"
    }

    fun forId(id: String?): ArtworkChoice? = key(id)?.let { _state.value[it] }
}

/** This meta with the hand-picked backdrop and logo of its title, when there are any. */
fun Meta.withArtworkChoice(choice: ArtworkChoice?): Meta {
    if (choice == null || choice.isEmpty) return this
    return copy(
        background = choice.backdrop?.takeIf { it.isNotBlank() } ?: background,
        logo = choice.logo?.takeIf { it.isNotBlank() } ?: logo
    )
}
