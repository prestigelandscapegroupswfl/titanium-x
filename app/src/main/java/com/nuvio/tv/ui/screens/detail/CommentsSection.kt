package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.util.isRtlLayout
import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import com.nuvio.tv.ui.components.glass.Card
import com.nuvio.tv.ui.components.glass.GlassDialogSurface
import com.nuvio.tv.ui.components.glass.overlayGlass
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.TraktCommentReview
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.OpenWindows
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.keepLtr
import com.nuvio.tv.ui.util.localizeEpisodeTitle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.max
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.nuvio.tv.ui.screens.ambient.AmbientDialogEffect

@OptIn(ExperimentalComposeUiApi::class, ExperimentalTvMaterial3Api::class)
@Composable
fun CommentsSection(
    comments: List<TraktCommentReview>,
    commentsMode: CommentsMode,
    canToggleEpisodeComments: Boolean,
    titleModeFocusRequester: FocusRequester? = null,
    episodeModeFocusRequester: FocusRequester? = null,
    selectedEpisode: Video?,
    allEpisodes: List<Video>,
    selectedSeason: Int?,
    availableSeasons: List<Int>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    error: String?,
    upFocusRequester: FocusRequester? = null,
    entryFocusToken: Int = 0,
    onEntryFocusHandled: () -> Unit = {},
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onCommentsModeSelected: (CommentsMode) -> Unit,
    onEpisodeSelected: (Video) -> Unit,
    onCommentClick: (TraktCommentReview) -> Unit,
    listState: LazyListState,
    rowEntryFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
    windowResetKey: String? = null
) {
    val cardShape = RoundedCornerShape(NuvioTheme.radii.md)
    val isRtl = isRtlLayout()
    val firstItemFocusRequester = remember { FocusRequester() }
    val internalTitleModeFocusRequester = remember { FocusRequester() }
    val internalEpisodeModeFocusRequester = remember { FocusRequester() }
    val resolvedTitleModeFocusRequester = titleModeFocusRequester ?: internalTitleModeFocusRequester
    val resolvedEpisodeModeFocusRequester = episodeModeFocusRequester ?: internalEpisodeModeFocusRequester
    val commentFocusRequesters = remember(comments) { mutableMapOf<Long, FocusRequester>() }
    var showEpisodePicker by remember { mutableStateOf(false) }
    var pickerSeason by rememberSaveable { mutableStateOf<Int?>(null) }
    var lastFocusedCommentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var lockCommentFocusId by remember { mutableStateOf(false) }
    val controlsFocusRequester = if (commentsMode == CommentsMode.EPISODE) {
        resolvedEpisodeModeFocusRequester
    } else {
        resolvedTitleModeFocusRequester
    }
    val commentsScrollResetKey = "${commentsMode.name}:${selectedEpisode?.id.orEmpty()}"
    val commentWindowIds = remember(comments) { comments.map { it.id.toString() } }
    val anchoredCommentId = listState.keepDetailRowWindow(
        itemIds = commentWindowIds,
        lazyKeyAt = { index -> comments.getOrNull(index)?.id },
        resetKey = "${windowResetKey.orEmpty()}:$commentsScrollResetKey"
    )
    val visibleFirstCommentId = anchoredCommentId()?.toLongOrNull()
        ?: comments.getOrNull(max(listState.firstVisibleItemIndex, 0))?.id
    val hasFocusableCommentContent = isLoading || !error.isNullOrBlank() || comments.isNotEmpty()
    val commentsFocusTargetId = if (!hasFocusableCommentContent) {
        null
    } else {
        lastFocusedCommentId?.takeIf { id -> comments.any { it.id == id } }
            ?: visibleFirstCommentId
            ?: comments.firstOrNull()?.id
    }
    val commentsTargetFocusRequester = remember(
        comments,
        commentsFocusTargetId,
        hasFocusableCommentContent
    ) {
        if (!hasFocusableCommentContent) return@remember null
        commentsFocusTargetId?.let { commentFocusRequesters.getOrPut(it) { FocusRequester() } }
            ?: firstItemFocusRequester
    }
    val pickerDefaultSeason = selectedEpisode?.season
        ?: selectedSeason
        ?: availableSeasons.firstOrNull()
    val pickerEpisodes = remember(allEpisodes, pickerSeason) {
        val season = pickerSeason
        if (season == null) {
            emptyList()
        } else {
            allEpisodes
                .filter { it.season == season }
                .sortedBy { it.episode }
        }
    }
    val upFocusModifier = if (upFocusRequester != null) {
        Modifier.focusProperties { up = upFocusRequester }
    } else {
        Modifier
    }
    val subtitleText = if (commentsMode == CommentsMode.EPISODE && selectedEpisode != null) {
        stringResource(
            R.string.detail_comments_subtitle_episode,
            selectedEpisode.season ?: 0,
            selectedEpisode.episode ?: 0
        )
    } else {
        stringResource(R.string.detail_comments_subtitle)
    }

    LaunchedEffect(listState, comments.size, canLoadMore, isLoadingMore, isLoading, error) {
        if (isLoading || !error.isNullOrBlank()) return@LaunchedEffect
        snapshotFlow {
            val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val totalItems = listState.layoutInfo.totalItemsCount
            canLoadMore && !isLoadingMore && totalItems > 0 && lastVisibleIndex >= totalItems - 3
        }
            .distinctUntilChanged()
            .collect { shouldLoadMore ->
                if (shouldLoadMore) onLoadMore()
            }
    }

    LaunchedEffect(showEpisodePicker, pickerDefaultSeason) {
        if (showEpisodePicker) {
            pickerSeason = pickerDefaultSeason
        }
    }

    var appliedCommentsScrollResetKey by rememberSaveable { mutableStateOf(commentsScrollResetKey) }
    LaunchedEffect(commentsScrollResetKey) {
        if (appliedCommentsScrollResetKey == commentsScrollResetKey) return@LaunchedEffect
        appliedCommentsScrollResetKey = commentsScrollResetKey
        lastFocusedCommentId = null
        if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(entryFocusToken) {
        if (entryFocusToken > 0) {
            controlsFocusRequester.requestFocusAfterFrames()
            onEntryFocusHandled()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = NuvioTheme.spacing.sm)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = NuvioTheme.spacing.xxxl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
        ) {
            Image(
                painter = painterResource(id = R.drawable.trakt_logo_wordmark),
                contentDescription = stringResource(R.string.cd_trakt_logo),
                modifier = Modifier
                    .offset(y = (-1).dp)
                    .width(47.dp)
                    .height(20.dp),
                colorFilter = ColorFilter.tint(NuvioTheme.colors.TextPrimary)
            )
            Text(
                text = stringResource(R.string.detail_comments_title),
                style = MaterialTheme.typography.titleLarge,
                color = NuvioTheme.colors.TextPrimary
            )
        }
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.xs))
        Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodyMedium,
            color = NuvioTheme.colors.TextSecondary,
            modifier = Modifier.padding(horizontal = NuvioTheme.spacing.xxxl)
        )
        if (canToggleEpisodeComments) {
            Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
            Row(
                modifier = Modifier
                    .padding(horizontal = NuvioTheme.spacing.xxxl)
                    .focusRestorer(controlsFocusRequester),
                horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CommentModeButton(
                    text = stringResource(R.string.detail_comments_mode_show),
                    selected = commentsMode == CommentsMode.TITLE,
                    focusRequester = resolvedTitleModeFocusRequester,
                    upFocusRequester = upFocusRequester,
                    downFocusRequester = commentsTargetFocusRequester,
                    leftFocusRequester = if (isRtl) resolvedEpisodeModeFocusRequester else FocusRequester.Cancel,
                    rightFocusRequester = if (isRtl) FocusRequester.Cancel else resolvedEpisodeModeFocusRequester,
                    onClick = { onCommentsModeSelected(CommentsMode.TITLE) }
                )
                CommentModeButton(
                    text = if (commentsMode == CommentsMode.EPISODE && selectedEpisode != null) {
                        stringResource(
                            R.string.detail_comments_mode_episode_change,
                            selectedEpisodeLabel(selectedEpisode)
                        )
                    } else {
                        stringResource(R.string.detail_comments_mode_episode)
                    },
                    selected = commentsMode == CommentsMode.EPISODE,
                    focusRequester = resolvedEpisodeModeFocusRequester,
                    upFocusRequester = upFocusRequester,
                    downFocusRequester = commentsTargetFocusRequester,
                    leftFocusRequester = if (isRtl) FocusRequester.Cancel else resolvedTitleModeFocusRequester,
                    rightFocusRequester = if (isRtl) resolvedTitleModeFocusRequester else FocusRequester.Cancel,
                    onClick = {
                        if (commentsMode == CommentsMode.EPISODE && allEpisodes.isNotEmpty()) {
                            showEpisodePicker = true
                        } else {
                            onCommentsModeSelected(CommentsMode.EPISODE)
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        when {
            isLoading -> {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            commentsTargetFocusRequester?.let { Modifier.focusRestorer(it) } ?: Modifier
                        ),
                    contentPadding = PaddingValues(horizontal = NuvioTheme.spacing.xxxl, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
                ) {
                    items(3) { index ->
                        LoadingCommentCard(
                            shape = cardShape,
                            modifier = Modifier.then(
                                if (index == 0) {
                                    Modifier
                                        .focusRequester(firstItemFocusRequester)
                                        .then(
                                            if (canToggleEpisodeComments) {
                                                Modifier.focusProperties {
                                                    up = controlsFocusRequester
                                                }
                                            } else {
                                                upFocusModifier
                                            }
                                        )
                                } else {
                                    Modifier.then(upFocusModifier)
                                }
                            )
                        )
                    }
                }
            }

            !error.isNullOrBlank() -> {
                Column(
                    modifier = Modifier.padding(horizontal = NuvioTheme.spacing.xxxl),
                    verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = error.contentTextDirection()
                        ),
                        color = NuvioTheme.colors.TextSecondary
                    )
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .focusRequester(firstItemFocusRequester)
                            .then(
                                if (canToggleEpisodeComments) {
                                    Modifier.focusProperties {
                                        up = controlsFocusRequester
                                    }
                                } else {
                                    upFocusModifier
                                }
                            ),
                        colors = ButtonDefaults.colors(
                            containerColor = NuvioTheme.colors.BackgroundCard,
                            contentColor = NuvioTheme.colors.TextPrimary,
                            focusedContainerColor = NuvioTheme.colors.FocusFill,
                            focusedContentColor = NuvioTheme.colors.OnFocusFill
                        ),
                        scale = ButtonDefaults.scale(focusedScale = 1f)
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }

            comments.isEmpty() -> {
                Text(
                    text = stringResource(R.string.detail_comments_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NuvioTheme.colors.TextSecondary,
                    modifier = Modifier.padding(horizontal = NuvioTheme.spacing.xxxl)
                )
            }

            else -> {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { event ->
                            if (
                                event.type == KeyEventType.KeyDown &&
                                (event.key == Key.DirectionUp || event.key == Key.DirectionDown)
                            ) {
                                lockCommentFocusId = true
                            }
                            false
                        }
                        .onFocusChanged { state ->
                            if (!state.hasFocus) lockCommentFocusId = false
                        }
                        .focusProperties {
                            onEnter = {
                                commentsTargetFocusRequester?.requestFocus()
                            }
                        }
                        .focusGroup(),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = NuvioTheme.spacing.xxxl, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
                ) {
                    items(comments, key = { it.id }) { review ->
                        val commentFocusRequester = commentFocusRequesters.getOrPut(review.id) { FocusRequester() }
                        CommentCard(
                            review = review,
                            shape = cardShape,
                            modifier = Modifier
                                .then(
                                    if (rowEntryFocusRequester != null && review.id == commentsFocusTargetId) {
                                        Modifier.focusRequester(rowEntryFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                )
                                .focusRequester(commentFocusRequester)
                                .then(
                                    if (canToggleEpisodeComments) {
                                        Modifier.focusProperties { up = controlsFocusRequester }
                                    } else {
                                        upFocusModifier
                                    }
                                )
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused && !lockCommentFocusId) {
                                        lastFocusedCommentId = review.id
                                    }
                                },
                            onClick = { onCommentClick(review) }
                        )
                    }
                    if (isLoadingMore) {
                        item(key = "loading_more_comments") {
                            LoadingCommentCard(shape = cardShape)
                        }
                    }
                }
            }
        }
    }

    if (showEpisodePicker && pickerEpisodes.isNotEmpty()) {
        EpisodeCommentPickerDialog(
            seasons = availableSeasons,
            episodes = pickerEpisodes,
            season = pickerSeason ?: pickerDefaultSeason,
            selectedEpisodeId = selectedEpisode?.id,
            onDismiss = { showEpisodePicker = false },
            onSeasonSelected = { pickerSeason = it },
            onEpisodeSelected = {
                showEpisodePicker = false
                onEpisodeSelected(it)
            }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CommentModeButton(
    text: String,
    selected: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    leftFocusRequester: FocusRequester? = null,
    rightFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .focusRequester(focusRequester)
            .focusProperties {
                if (upFocusRequester != null) {
                    up = upFocusRequester
                }
                if (downFocusRequester != null) {
                    down = downFocusRequester
                }
                if (leftFocusRequester != null) {
                    left = leftFocusRequester
                }
                if (rightFocusRequester != null) {
                    right = rightFocusRequester
                }
            }
            .semantics {
                role = Role.Tab
                this.selected = selected
            },
        colors = ButtonDefaults.colors(
            containerColor = if (selected) NuvioTheme.colors.Secondary else NuvioTheme.colors.BackgroundCard,
            contentColor = if (selected) NuvioTheme.colors.OnSecondary else NuvioTheme.colors.TextPrimary
        )
    ) {
        Text(text)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CommentCard(
    review: TraktCommentReview,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bodyText = if (review.hasSpoilerContent) {
        stringResource(R.string.detail_comments_spoiler_hidden)
    } else {
        review.comment
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .width(360.dp)
            .height(230.dp),
        colors = CardDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent
        ),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = shape
            )
        ),
        shape = CardDefaults.shape(shape),
        scale = CardDefaults.scale(focusedScale = 1f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .overlayGlass(shape, NuvioTheme.colors.Secondary)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = review.authorDisplayName,
                style = MaterialTheme.typography.titleMedium,
                color = NuvioTheme.colors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (review.review) {
                CommentChip(text = stringResource(R.string.detail_comments_badge_review))
            }

            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 20.sp,
                    textDirection = bodyText.contentTextDirection()
                ),
                color = if (review.hasSpoilerContent) {
                    NuvioTheme.colors.Warning
                } else {
                    NuvioTheme.colors.TextSecondary
                },
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)) {
                review.rating?.let { rating ->
                    Text(
                        text = stringResource(R.string.detail_comments_badge_rating, rating),
                        style = MaterialTheme.typography.labelMedium,
                        color = NuvioTheme.colors.TextTertiary,
                        maxLines = 1
                    )
                }
                Text(
                    text = stringResource(R.string.detail_comments_likes, review.likes),
                    style = MaterialTheme.typography.labelMedium,
                    color = NuvioTheme.colors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CommentChip(text: String) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .background(
                color = Color.White.copy(alpha = 0.08f),
                shape = shape
            )
            .padding(horizontal = NuvioTheme.spacing.sm, vertical = NuvioTheme.spacing.xs)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = NuvioTheme.colors.TextPrimary,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun EpisodeCommentPickerDialog(
    seasons: List<Int>,
    episodes: List<Video>,
    season: Int?,
    selectedEpisodeId: String?,
    onDismiss: () -> Unit,
    onSeasonSelected: (Int) -> Unit,
    onEpisodeSelected: (Video) -> Unit
) {
    val primaryFocusRequester = remember { FocusRequester() }
    val selectedSeasonFocusRequester = remember { FocusRequester() }
    val selectedEpisodeFocusRequester = remember { FocusRequester() }
    val seasonListState = rememberLazyListState()
    val episodeListState = rememberLazyListState()
    val sortedSeasons = remember(seasons) {
        seasons.filter { it > 0 }.sorted() + seasons.filter { it == 0 }
    }

    LaunchedEffect(season, selectedEpisodeId, episodes, sortedSeasons) {
        season?.let { activeSeason ->
            val selectedSeasonIndex = sortedSeasons.indexOf(activeSeason)
            if (selectedSeasonIndex >= 0) {
                seasonListState.scrollToItem(selectedSeasonIndex)
            }
        }
        selectedEpisodeId?.let { activeEpisodeId ->
            val selectedEpisodeIndex = episodes.indexOfFirst { it.id == activeEpisodeId }
            if (selectedEpisodeIndex >= 0) {
                episodeListState.scrollToItem(selectedEpisodeIndex)
            }
        }
        withFrameNanos { }
        if (selectedEpisodeId != null && episodes.any { it.id == selectedEpisodeId }) {
            selectedEpisodeFocusRequester.requestFocus()
        } else {
            primaryFocusRequester.requestFocus()
        }
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.detail_comments_episode_picker_title),
        subtitle = stringResource(R.string.detail_comments_episode_picker_subtitle),
        width = 560.dp,
        suppressFirstKeyUp = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            if (seasons.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    state = seasonListState,
                    contentPadding = PaddingValues(horizontal = NuvioTheme.spacing.md, vertical = NuvioTheme.spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                ) {
                    items(sortedSeasons, key = { it }) { seasonNumber ->
                        val seasonModifier = if (seasonNumber == season) {
                            Modifier.focusRequester(selectedSeasonFocusRequester)
                        } else {
                            Modifier
                        }
                        Button(
                            onClick = { onSeasonSelected(seasonNumber) },
                            modifier = seasonModifier.semantics {
                                role = Role.Tab
                                selected = seasonNumber == season
                            },
                            colors = ButtonDefaults.colors(
                                containerColor = if (seasonNumber == season) {
                                    NuvioTheme.colors.Secondary
                                } else {
                                    NuvioTheme.colors.BackgroundCard
                                },
                                contentColor = if (seasonNumber == season) {
                                    NuvioTheme.colors.OnSecondary
                                } else {
                                    NuvioTheme.colors.TextPrimary
                                }
                            )
                        ) {
                            Text(
                                text = if (seasonNumber == 0) {
                                    stringResource(R.string.episodes_specials)
                                } else {
                                    stringResource(R.string.episodes_season, seasonNumber)
                                }
                            )
                        }
                    }
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                state = episodeListState,
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(episodes, key = { it.id }) { episode ->
                    val episodeModifier = when {
                        episode.id == selectedEpisodeId -> Modifier
                            .fillMaxWidth()
                            .focusRequester(selectedEpisodeFocusRequester)
                        episode.id == episodes.firstOrNull()?.id -> Modifier
                            .fillMaxWidth()
                            .focusRequester(primaryFocusRequester)
                        else -> Modifier.fillMaxWidth()
                    }
                    Button(
                        onClick = { onEpisodeSelected(episode) },
                        modifier = episodeModifier,
                        colors = ButtonDefaults.colors(
                            containerColor = if (episode.id == selectedEpisodeId) {
                                NuvioTheme.colors.FocusBackground
                            } else {
                                NuvioTheme.colors.BackgroundCard
                            },
                            contentColor = NuvioTheme.colors.TextPrimary
                        )
                    ) {
                        Text(
                            text = "${selectedEpisodeLabel(episode)} - ${episode.title.localizeEpisodeTitle(androidx.compose.ui.platform.LocalContext.current)}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CommentOverlay(
    review: TraktCommentReview,
    episode: Video?,
    canNavigatePrevious: Boolean,
    canNavigateNext: Boolean,
    isLoadingNext: Boolean,
    transitionDirection: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit
) {
    // The window itself holds the focus and handles every key, so the focus is never lost while
    // one comment slides out and the next one slides in.
    val windowFocusRequester = remember { FocusRequester() }
    val scrollStates = remember { mutableMapOf<Long, ScrollState>() }
    val scrollState = scrollStates.getOrPut(review.id) { ScrollState(0) }
    val revealedSpoilers = remember { mutableStateMapOf<Long, Boolean>() }
    val coroutineScope = rememberCoroutineScope()
    // In RTL the sequence runs right-to-left like the comment row it was opened from:
    // Left means next, Right means previous, and the slide animation follows the same side.
    val isRtl = isRtlLayout()
    val previousKey = if (isRtl) Key.DirectionRight else Key.DirectionLeft
    val nextKey = if (isRtl) Key.DirectionLeft else Key.DirectionRight
    val slideSign = if (isRtl) -1 else 1

    OpenWindows.Track()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AmbientDialogEffect(onDismiss)
        LaunchedEffect(Unit) { windowFocusRequester.requestFocus() }
        LaunchedEffect(review.id) { scrollState.scrollTo(0) }

        GlassDialogSurface(
            modifier = Modifier
                .width(COMMENT_WINDOW_WIDTH)
                .height(COMMENT_WINDOW_HEIGHT)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        previousKey -> {
                            if (canNavigatePrevious) onPrevious()
                            canNavigatePrevious
                        }
                        nextKey -> {
                            if (canNavigateNext && !isLoadingNext) onNext()
                            canNavigateNext
                        }
                        Key.DirectionDown -> {
                            coroutineScope.launch {
                                scrollState.animateScrollTo(
                                    (scrollState.value + COMMENT_SCROLL_STEP).coerceAtMost(scrollState.maxValue)
                                )
                            }
                            true
                        }
                        Key.DirectionUp -> {
                            coroutineScope.launch {
                                scrollState.animateScrollTo(
                                    (scrollState.value - COMMENT_SCROLL_STEP).coerceAtLeast(0)
                                )
                            }
                            true
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            // A repeat is the press that opened the window, still held down.
                            if (review.hasSpoilerContent && event.nativeKeyEvent.repeatCount == 0) {
                                revealedSpoilers[review.id] = true
                            }
                            true
                        }
                        else -> false
                    }
                }
                .focusRequester(windowFocusRequester)
                .focusable()
                // Read out as one item: the author, the details and the comment.
                .semantics(mergeDescendants = true) { }
        ) {
            AnimatedContent(
                targetState = review,
                transitionSpec = {
                    when {
                        transitionDirection > 0 -> {
                            slideInHorizontally(initialOffsetX = { slideSign * it / 5 }) + fadeIn() togetherWith
                                slideOutHorizontally(targetOffsetX = { -slideSign * it / 5 }) + fadeOut()
                        }
                        transitionDirection < 0 -> {
                            slideInHorizontally(initialOffsetX = { -slideSign * it / 5 }) + fadeIn() togetherWith
                                slideOutHorizontally(targetOffsetX = { slideSign * it / 5 }) + fadeOut()
                        }
                        else -> fadeIn() togetherWith fadeOut()
                    }
                },
                label = "comment_overlay_transition",
                modifier = Modifier.fillMaxSize()
            ) { currentReview ->
                CommentOverlayContent(
                    review = currentReview,
                    episode = episode,
                    scrollState = scrollStates.getOrPut(currentReview.id) { ScrollState(0) },
                    isSpoilerHidden = currentReview.hasSpoilerContent && revealedSpoilers[currentReview.id] != true,
                    isLoadingNext = isLoadingNext
                )
            }
        }
    }
}

@Composable
private fun CommentOverlayContent(
    review: TraktCommentReview,
    episode: Video?,
    scrollState: ScrollState,
    isSpoilerHidden: Boolean,
    isLoadingNext: Boolean
) {
    val commentText = if (isSpoilerHidden) {
        stringResource(R.string.detail_comments_spoiler_hidden)
    } else {
        review.comment
    }
    val formattedCommentDate = remember(review.createdAt, review.updatedAt) {
        formatCommentTimestamp(review.createdAt, review.updatedAt)
    }
    val labels = buildList {
        review.authorUsername?.takeIf { it.isNotBlank() }?.let { add("@$it".keepLtr()) }
        episode?.let { add(selectedEpisodeLabel(it)) }
        if (review.review) add(stringResource(R.string.detail_comments_badge_review))
        if (review.hasSpoilerContent) add(stringResource(R.string.detail_comments_badge_spoiler))
        review.rating?.let { add(stringResource(R.string.detail_comments_badge_rating, it)) }
        formattedCommentDate?.let { add(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(NuvioTheme.spacing.xl)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = review.authorDisplayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(NuvioTheme.spacing.lg))
            Image(
                painter = painterResource(id = R.drawable.trakt_logo_wordmark),
                contentDescription = stringResource(R.string.cd_trakt_logo),
                modifier = Modifier
                    .width(47.dp)
                    .height(20.dp),
                colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.72f))
            )
        }
        if (labels.isNotEmpty()) {
            Text(
                text = labels.joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = NuvioTheme.spacing.xs)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = NuvioTheme.spacing.lg)
                .verticalScroll(scrollState),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = commentText,
                style = readerCommentStyle(commentText.length).copy(
                    textDirection = commentText.contentTextDirection()
                ),
                color = if (isSpoilerHidden) NuvioTheme.colors.Warning else Color.White,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
            Text(
                text = stringResource(R.string.detail_comments_likes, review.likes),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
            if (isLoadingNext) {
                Text(
                    text = "...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.5f)
                )
            }
        }
    }
}

private val COMMENT_WINDOW_WIDTH = 640.dp
private val COMMENT_WINDOW_HEIGHT = 400.dp

/** How far one press of Up or Down moves a long comment, in pixels. */
private const val COMMENT_SCROLL_STEP = 260

/** Short comments are set larger, so they do not look lost in the window. */
@Composable
private fun readerCommentStyle(length: Int): TextStyle {
    val typography = MaterialTheme.typography
    return when {
        length <= 160 -> typography.titleLarge.copy(fontSize = 28.sp, lineHeight = 36.sp)
        length <= 420 -> typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp)
        else -> typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp)
    }
}

private fun formatCommentTimestamp(createdAt: String?, updatedAt: String?): String? {
    val rawTimestamp = createdAt?.trim()?.takeIf { it.isNotBlank() }
        ?: updatedAt?.trim()?.takeIf { it.isNotBlank() }
        ?: return null

    val instant = runCatching {
        if (rawTimestamp.all { it.isDigit() }) {
            val epoch = rawTimestamp.toLong()
            val epochMillis = if (epoch < 100_000_000_000L) epoch * 1000L else epoch
            Instant.ofEpochMilli(epochMillis)
        } else {
            runCatching { Instant.parse(rawTimestamp) }.getOrElse {
                runCatching { OffsetDateTime.parse(rawTimestamp).toInstant() }.getOrElse {
                    LocalDateTime.parse(rawTimestamp).atZone(ZoneId.systemDefault()).toInstant()
                }
            }
        }
    }.getOrNull() ?: return null

    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    return formatter.format(instant.atZone(ZoneId.systemDefault()))
}

@Composable
private fun selectedEpisodeLabel(video: Video): String =
    stringResource(R.string.season_episode_format, video.season ?: 0, video.episode ?: 0)

@Composable
private fun LoadingCommentCard(
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(360.dp)
            .height(230.dp)
            .overlayGlass(shape, NuvioTheme.colors.Secondary)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(18.dp)
                .background(Color.White.copy(alpha = 0.08f), shape = shape)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(NuvioTheme.spacing.xl)
                        .background(Color.White.copy(alpha = 0.08f), shape = shape)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .background(Color.White.copy(alpha = 0.08f), shape = shape)
        )
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(NuvioTheme.spacing.lg)
                .background(Color.White.copy(alpha = 0.08f), shape = shape)
        )
    }
}
