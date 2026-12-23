package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.theme.UiEffects
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.core.tmdb.TmdbApiKey
import com.nuvio.tv.R
import com.nuvio.tv.core.artwork.ArtworkChoice
import com.nuvio.tv.core.artwork.ArtworkChoices
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.local.LayoutPreferenceDataStore
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.data.remote.api.TmdbImage
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.ui.theme.NuvioTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * "Change artwork": pick the backdrop and the logo of a title by hand, like Nuvio Legacy's
 * "Trocar arte". Two tabs; the first card of each is "Automatic" (the usual artwork, and picking it
 * clears the choice). Moving over the cards previews them full screen; OK picks and closes, Back
 * closes without changing anything. The choice is kept per title and profile (ArtworkChoices) and
 * shows on the details page, the Modern home hero and the player.
 *
 * Cards come from the catalog (the add-on's own artwork), MetaHub by IMDb id and TMDB /images:
 * backdrops without text first, then by rating; logos in the app language, then without language,
 * then English. A card whose image fails to load leaves the row.
 */

@Immutable
data class ArtworkCandidate(
    /** Full-size url saved as the choice; null for "Automatic". */
    val url: String?,
    /** Small image for the card. */
    val thumbUrl: String?,
    /** Source or language tag drawn on the card ("Catalog", "TR", "No text"...). */
    val label: String?
)

data class ArtworkPickerUiState(
    val loadingTmdb: Boolean = false,
    val backdrops: List<ArtworkCandidate> = emptyList(),
    val logos: List<ArtworkCandidate> = emptyList()
)

private const val TMDB_IMAGE = "https://image.tmdb.org/t/p/"
private const val METAHUB = "https://images.metahub.space/"
private const val MAX_TMDB_BACKDROPS = 40
private const val MAX_TMDB_LOGOS = 30

@HiltViewModel
class ArtworkPickerViewModel @Inject constructor(
    private val tmdbApi: TmdbApi,
    private val tmdbService: TmdbService,
    private val layoutPreferenceDataStore: LayoutPreferenceDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArtworkPickerUiState())
    val uiState: StateFlow<ArtworkPickerUiState> = _uiState.asStateFlow()
    private var loadedKey: String? = null

    /** [meta] is the title as the add-on gave it, without any hand-picked artwork. */
    fun load(meta: Meta, language: String, labels: ArtworkLabels) {
        val key = ArtworkChoices.key(meta.id) ?: return
        if (loadedKey == key) return
        loadedKey = key

        val imdbId = (meta.imdbId ?: meta.id).substringBefore(':').takeIf { it.startsWith("tt") }
        val automatic = ArtworkCandidate(url = null, thumbUrl = null, label = null)
        val baseBackdrops = buildList {
            add(automatic)
            meta.background?.takeIf { it.isNotBlank() }?.let { add(ArtworkCandidate(it, it, labels.catalog)) }
            imdbId?.let {
                add(ArtworkCandidate("${METAHUB}background/large/$it/img", "${METAHUB}background/medium/$it/img", "MetaHub"))
            }
        }.distinctBy { it.url }
        val baseLogos = buildList {
            add(automatic)
            meta.logo?.takeIf { it.isNotBlank() }?.let { add(ArtworkCandidate(it, it, labels.catalog)) }
            imdbId?.let {
                add(ArtworkCandidate("${METAHUB}logo/medium/$it/img", "${METAHUB}logo/medium/$it/img", "MetaHub"))
            }
        }.distinctBy { it.url }
        val hasTmdbKey = TmdbApiKey.current.isNotBlank()
        _uiState.value = ArtworkPickerUiState(loadingTmdb = hasTmdbKey, backdrops = baseBackdrops, logos = baseLogos)
        if (!hasTmdbKey) return

        viewModelScope.launch {
            val images = withContext(Dispatchers.IO) {
                runCatching {
                    val isTv = meta.apiType.equals("series", ignoreCase = true) || meta.apiType.equals("tv", ignoreCase = true)
                    val tmdbId = tmdbService.ensureTmdbId(meta.id, meta.apiType, meta.imdbId)?.toIntOrNull()
                        ?: return@runCatching null
                    val languages = listOf(language, "en", "null").distinct().joinToString(",")
                    if (isTv) tmdbApi.getTvImages(tmdbId, TmdbApiKey.current, languages).body()
                    else tmdbApi.getMovieImages(tmdbId, TmdbApiKey.current, languages).body()
                }.getOrNull()
            }
            val tmdbBackdrops = images?.backdrops.orEmpty()
                .filter { !it.filePath.isNullOrBlank() }
                .sortedWith(
                    compareBy<TmdbImage> { if (it.iso6391.isNullOrBlank()) 0 else 1 }
                        .thenByDescending { it.voteAverage ?: 0.0 }
                )
                .take(MAX_TMDB_BACKDROPS)
                .map { image ->
                    ArtworkCandidate(
                        url = "${TMDB_IMAGE}w1280${image.filePath}",
                        thumbUrl = "${TMDB_IMAGE}w300${image.filePath}",
                        label = image.iso6391?.takeIf { it.isNotBlank() }?.uppercase() ?: labels.textless
                    )
                }
            val tmdbLogos = images?.logos.orEmpty()
                .filter { !it.filePath.isNullOrBlank() }
                .sortedWith(
                    compareBy<TmdbImage> {
                        when (it.iso6391?.lowercase()) {
                            language -> 0
                            null, "" -> 1
                            "en" -> 2
                            else -> 3
                        }
                    }.thenByDescending { it.voteAverage ?: 0.0 }
                )
                .take(MAX_TMDB_LOGOS)
                .map { image ->
                    ArtworkCandidate(
                        url = "${TMDB_IMAGE}w500${image.filePath}",
                        thumbUrl = "${TMDB_IMAGE}w300${image.filePath}",
                        label = image.iso6391?.takeIf { it.isNotBlank() }?.uppercase() ?: labels.noLanguage
                    )
                }
            _uiState.update { state ->
                state.copy(
                    loadingTmdb = false,
                    backdrops = (state.backdrops + tmdbBackdrops).distinctBy { it.url },
                    logos = (state.logos + tmdbLogos).distinctBy { it.url }
                )
            }
        }
    }

    fun chooseBackdrop(metaId: String, url: String?) {
        val key = ArtworkChoices.key(metaId) ?: return
        viewModelScope.launch {
            layoutPreferenceDataStore.setArtworkChoice(key, backdrop = url, setBackdrop = true, setLogo = false)
        }
    }

    fun chooseLogo(metaId: String, url: String?) {
        val key = ArtworkChoices.key(metaId) ?: return
        viewModelScope.launch {
            layoutPreferenceDataStore.setArtworkChoice(key, logo = url, setBackdrop = false, setLogo = true)
        }
    }
}

data class ArtworkLabels(val catalog: String, val textless: String, val noLanguage: String)

/** Clicks this soon after opening are the key-up of the button that opened the screen. */
private const val OPEN_CLICK_GUARD_MS = 400L
/** The full-size preview is only fetched once focus rests on a card, not on every step of a held arrow. */
private const val PREVIEW_SETTLE_MS = 200L

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ArtworkPickerDialog(
    /** The title without hand-picked artwork. */
    meta: Meta,
    current: ArtworkChoice?,
    onDismiss: () -> Unit,
    viewModel: ArtworkPickerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val labels = ArtworkLabels(
        catalog = stringResource(R.string.artwork_source_catalog),
        textless = stringResource(R.string.artwork_textless),
        noLanguage = stringResource(R.string.artwork_no_language)
    )
    val language = remember(context) {
        context.resources.configuration.locales[0]?.language?.lowercase().orEmpty().ifBlank { "en" }
    }
    LaunchedEffect(meta.id) { viewModel.load(meta, language, labels) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val openedAt = remember { SystemClock.uptimeMillis() }

    var tab by remember { mutableIntStateOf(0) }
    // Cards whose image failed: they leave the row, like a source without that artwork.
    val failed = remember { mutableStateListOf<String>() }
    val candidates = (if (tab == 0) uiState.backdrops else uiState.logos)
        .filter { it.thumbUrl == null || it.thumbUrl !in failed }
    var focusedCandidate by remember { mutableStateOf<ArtworkCandidate?>(null) }

    val automaticBackdrop = meta.backdropUrl
    val automaticLogo = meta.logo
    val currentBackdrop = current?.backdrop ?: automaticBackdrop
    val currentLogo = current?.logo ?: automaticLogo

    val focusedFull = focusedCandidate?.let { it.url ?: if (tab == 0) automaticBackdrop else automaticLogo }
    var previewBackdrop by remember { mutableStateOf(currentBackdrop) }
    LaunchedEffect(tab, focusedFull) {
        if (tab != 0) {
            previewBackdrop = currentBackdrop
            return@LaunchedEffect
        }
        delay(PREVIEW_SETTLE_MS)
        previewBackdrop = focusedFull ?: currentBackdrop
    }
    val previewLogo = if (tab == 1 && focusedCandidate != null) focusedFull else currentLogo

    val selectedUrl = if (tab == 0) current?.backdrop else current?.logo
    val listState = rememberLazyListState()
    val firstFocus = remember { FocusRequester() }
    val initialIndex = candidates.indexOfFirst { it.url == selectedUrl }.coerceAtLeast(0)

    // Switching tabs (focus on a tab) keeps focus on the tabs, so Left/Right can move between them.
    LaunchedEffect(tab) {
        focusedCandidate = null
        listState.scrollToItem(initialIndex)
    }
    // On opening, focus lands on the card in use.
    LaunchedEffect(Unit) {
        repeat(6) {
            withFrameNanos { }
            if (runCatching { firstFocus.requestFocus(); true }.getOrDefault(false)) return@LaunchedEffect
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(previewBackdrop).crossfade(!UiEffects.lightMode.value).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.35f),
                            0.45f to Color.Transparent,
                            0.62f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.92f)
                        )
                    )
            )
            if (!previewLogo.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(previewLogo).crossfade(!UiEffects.lightMode.value).build(),
                    contentDescription = meta.name,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 56.dp, top = 48.dp)
                        .width(420.dp)
                        .height(150.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 56.dp, end = 56.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkTab(stringResource(R.string.artwork_tab_backdrops), selected = tab == 0) { tab = 0 }
                    ArtworkTab(stringResource(R.string.artwork_tab_logos), selected = tab == 1) { tab = 1 }
                    Text(
                        text = if (uiState.loadingTmdb) stringResource(R.string.artwork_loading) else stringResource(R.string.artwork_hint),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }

                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 56.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(candidates, key = { _, c -> "${tab}_${c.url ?: "auto"}" }) { index, candidate ->
                        ArtworkCard(
                            candidate = candidate,
                            isLogo = tab == 1,
                            isSelected = candidate.url == selectedUrl,
                            automaticLabel = stringResource(R.string.artwork_automatic),
                            automaticSubtitle = stringResource(R.string.artwork_automatic_sub),
                            modifier = if (index == initialIndex) Modifier.focusRequester(firstFocus) else Modifier,
                            onFocused = { focusedCandidate = candidate },
                            onFailed = { url -> if (url !in failed) failed.add(url) },
                            onClick = {
                                if (SystemClock.uptimeMillis() - openedAt < OPEN_CLICK_GUARD_MS) return@ArtworkCard
                                if (tab == 0) viewModel.chooseBackdrop(meta.id, candidate.url)
                                else viewModel.chooseLogo(meta.id, candidate.url)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ArtworkTab(label: String, selected: Boolean, onSelect: () -> Unit) {
    val accent = NuvioTheme.colors.Secondary
    Surface(
        onClick = onSelect,
        modifier = Modifier.onFocusChanged { if (it.isFocused) onSelect() },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
            focusedContainerColor = accent.copy(alpha = 0.45f),
            contentColor = Color.White,
            focusedContentColor = Color.White
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ArtworkCard(
    candidate: ArtworkCandidate,
    isLogo: Boolean,
    isSelected: Boolean,
    automaticLabel: String,
    automaticSubtitle: String,
    modifier: Modifier,
    onFocused: () -> Unit,
    onFailed: (String) -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val accent = NuvioTheme.colors.Secondary
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .width(240.dp)
            .height(135.dp)
            .onFocusChanged { if (it.isFocused) onFocused() },
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isLogo) Color(0xFF1C1C22) else Color(0xFF141418),
            focusedContainerColor = if (isLogo) Color(0xFF2A2A33) else Color(0xFF141418)
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isSelected) Border(BorderStroke(2.dp, accent.copy(alpha = 0.7f)), shape = shape) else Border.None,
            focusedBorder = Border(BorderStroke(3.dp, accent), shape = shape)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (candidate.url == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(automaticLabel, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(automaticSubtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                }
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(candidate.thumbUrl).crossfade(!UiEffects.lightMode.value).build(),
                    contentDescription = null,
                    contentScale = if (isLogo) ContentScale.Fit else ContentScale.Crop,
                    onError = { candidate.thumbUrl?.let(onFailed) },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isLogo) Modifier.padding(18.dp) else Modifier)
                )
            }
            if (!candidate.label.isNullOrBlank()) {
                Text(
                    text = candidate.label,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
