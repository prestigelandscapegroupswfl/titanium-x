package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.theme.UiEffects
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.nuvio.tv.core.util.endsAtLabel
import com.nuvio.tv.core.util.formatRuntimeMinutes
import com.nuvio.tv.core.util.isEpisodeReleaseAired
import com.nuvio.tv.core.util.parseEpisodeReleaseInstant
import com.nuvio.tv.core.util.parseRuntimeMinutes
import com.nuvio.tv.ui.util.releaseDayText
import com.nuvio.tv.ui.util.upcomingEpisodeDayText
import com.nuvio.tv.ui.theme.NuvioMotion

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.nuvio.tv.R
import com.nuvio.tv.core.tracking.TrackingRatingState
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.NextToWatch
import com.nuvio.tv.domain.model.isSeriesWithWatchableEpisodes
import com.nuvio.tv.domain.model.isWatchedAsOneItem
import com.nuvio.tv.ui.components.HeroAgeRatingStatusBadges
import com.nuvio.tv.ui.components.ImdbRatingSourceLabel
import com.nuvio.tv.ui.components.MDBListRatingsRow
import com.nuvio.tv.ui.components.availableRatingProviders
import com.nuvio.tv.ui.components.heroAgeRatingBadgeText
import com.nuvio.tv.ui.components.rememberHeroStatusBadgeText
import com.nuvio.tv.ui.components.SynopsisDescription
import com.nuvio.tv.ui.theme.NuvioTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.painter.Painter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.ui.util.localizedGenreLabel
import com.nuvio.tv.ui.util.rememberLongPressKeyTracker
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.rememberRawSvgPainter
import java.time.Instant
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private const val MAX_VISIBLE_HERO_GENRES = 2

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HeroContentSection(
    meta: Meta,
    nextEpisode: Video?,
    nextToWatch: NextToWatch?,
    onPlayClick: () -> Unit,
    isPlayEnabled: Boolean = true,
    onPlayLongPress: (() -> Unit)? = null,
    isInLibrary: Boolean,
    onToggleLibrary: () -> Unit,
    onLibraryLongPress: () -> Unit,
    isMovieWatched: Boolean,
    isMovieWatchedPending: Boolean,
    onToggleMovieWatched: () -> Unit,
    ratingState: TrackingRatingState = TrackingRatingState(),
    onRateClick: () -> Unit = {},
    trailerAvailable: Boolean = false,
    onTrailerClick: () -> Unit = {},
    showRandomEpisodeButton: Boolean = false,
    episodeShuffle: com.nuvio.tv.domain.model.EpisodeShuffleSettings = com.nuvio.tv.domain.model.EpisodeShuffleSettings(),
    shuffleActionPending: Boolean = false,
    onRandomEpisodeClick: () -> Unit = {},
    randomEpisodeFocusRequester: FocusRequester? = null,
    hideLogoDuringTrailer: Boolean = false,
    mdbListRatings: MDBListRatings? = null,
    mdbListRatingOrder: List<String> = com.nuvio.tv.domain.model.MDBListSettings.DEFAULT_RATING_ORDER,
    hideMetaInfoImdb: Boolean = false,
    tmdbRating: Float? = null,
    showFullReleaseDate: Boolean = true,
    isTrailerPlaying: Boolean = false,
    playButtonFocusRequester: FocusRequester? = null,
    restorePlayFocusToken: Int = 0,
    onHeroActionFocused: () -> Unit = {},
    onPlayFocusRestored: () -> Unit = {},
    onShowFullDescription: () -> Unit = {},
    onTruncationChanged: (Boolean) -> Unit = {},
    onChangeArtwork: (() -> Unit)? = null,
    /** What Play opens, for the "ends at" time; null for a film. */
    playVideo: Video? = null
) {
    val context = LocalContext.current
    val isSeriesApi = remember(meta.apiType) {
        meta.apiType.equals("series", ignoreCase = true) || meta.apiType.equals("tv", ignoreCase = true)
    }
    val canToggleWatched = remember(meta) {
        meta.isWatchedAsOneItem() || meta.isSeriesWithWatchableEpisodes()
    }
    val logoModel =remember(context, meta.logo) {
        meta.logo?.let { logo ->
            ImageRequest.Builder(context)
                .data(logo)
                .crossfade(!UiEffects.lightMode.value)
                .build()
        }
    }
    var logoLoadFailed by remember(meta.logo) { mutableStateOf(false) }
    val shouldShowLogo =
        !meta.logo.isNullOrBlank() &&
            !logoLoadFailed
    val libraryAddPainter = rememberRawSvgPainter(rawIconRes = com.nuvio.tv.R.raw.library_add_plus)
    val trailerPainter = rememberRawSvgPainter(rawIconRes = com.nuvio.tv.R.raw.trailer_play_button)
    val strCreator = stringResource(R.string.hero_creator)
    val strDirector = stringResource(R.string.hero_director)
    val strWriter = stringResource(R.string.hero_writer)
    val creditLine = remember(meta.director, meta.writer, isSeriesApi) {
        val directorLine = meta.director.takeIf { it.isNotEmpty() }?.joinToString(", ")
        val writerLine = meta.writer.takeIf { it.isNotEmpty() }?.joinToString(", ")
        when {
            !directorLine.isNullOrBlank() -> {
                if (isSeriesApi) strCreator.format(directorLine) else strDirector.format(directorLine)
            }
            !writerLine.isNullOrBlank() -> strWriter.format(writerLine)
            else -> null
        }
    }

    // When the logo is hidden for the trailer it stays in layout (so nothing jumps) and the
    // whole block slides down and fades together. Leaving the trailer snaps back instantly.
    val hideForTrailer = isTrailerPlaying && hideLogoDuringTrailer
    val hideSlideOffset by animateDpAsState(
        targetValue = if (hideForTrailer) 140.dp else 0.dp,
        animationSpec = if (hideForTrailer) tween(600) else snap(),
        label = "heroHideSlide"
    )
    val logoHideAlpha by animateFloatAsState(
        targetValue = if (hideForTrailer) 0f else 1f,
        animationSpec = if (hideForTrailer) tween(NuvioMotion.tokens.durations.overlay) else snap(),
        label = "logoHideAlpha"
    )
    // Animate logo properties for trailer mode
    val logoHeight by animateDpAsState(
        targetValue = if (isTrailerPlaying && !hideLogoDuringTrailer) 60.dp else 100.dp,
        animationSpec = tween(600),
        label = "logoHeight"
    )
    val logoBottomPadding by animateDpAsState(
        targetValue = if (isTrailerPlaying && !hideLogoDuringTrailer) NuvioTheme.spacing.xl else NuvioTheme.spacing.lg,
        animationSpec = tween(600),
        label = "logoPadding"
    )
    val logoMaxWidth by animateFloatAsState(
        targetValue = if (isTrailerPlaying && !hideLogoDuringTrailer) 0.25f else 0.4f,
        animationSpec = tween(600),
        label = "logoWidth"
    )
    // During a trailer the hero fills the screen so the logo sits at the bottom
    // on screens taller than the hero (lower-density TV boxes).
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val heroHeight by animateDpAsState(
        targetValue = if (isTrailerPlaying) maxOf(540.dp, screenHeight) else 540.dp,
        animationSpec = tween(600),
        label = "heroHeight"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // At least the hero height; an opened synopsis makes it taller instead of being cut at the top.
            .heightIn(min = heroHeight),
        verticalArrangement = Arrangement.Bottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = hideSlideOffset.toPx() }
                .animateContentSize(
                    animationSpec = tween(600)
                )
                .padding(start = NuvioTheme.spacing.xxxl, end = NuvioTheme.spacing.xxxl, bottom = NuvioTheme.spacing.lg),
            verticalArrangement = Arrangement.Bottom
        ) {
            // Logo/Title — always visible during trailer, animates size
            if (shouldShowLogo) {
                AsyncImage(
                    model = logoModel,
                    contentDescription = meta.name,
                    onError = { logoLoadFailed = true },
                    modifier = Modifier
                        .height(logoHeight)
                        .fillMaxWidth(logoMaxWidth)
                        .padding(bottom = logoBottomPadding)
                        .graphicsLayer { alpha = logoHideAlpha },
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart
                )
            } else {
                // Text title hides entirely during trailer
                AnimatedVisibility(
                    visible = !isTrailerPlaying,
                    enter = fadeIn(tween(NuvioMotion.tokens.durations.overlay)),
                    exit = fadeOut(tween(NuvioMotion.tokens.durations.overlay))
                ) {
                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = NuvioTheme.colors.TextPrimary,
                        modifier = Modifier.padding(bottom = NuvioTheme.spacing.sm)
                    )
                }
            }

            // Everything below the logo fades out during trailer
            AnimatedVisibility(
                visible = isTrailerPlaying && !hideLogoDuringTrailer,
                enter = fadeIn(tween(600)),
                exit = fadeOut(tween(300))
            ) {
                Text(
                    text = stringResource(R.string.hero_press_back_trailer),
                    style = MaterialTheme.typography.labelMedium,
                    color = NuvioTheme.colors.TextTertiary,
                    modifier = Modifier.padding(bottom = NuvioTheme.spacing.sm)
                )
            }

            // Everything below the logo fades out during trailer
            AnimatedVisibility(
                visible = !isTrailerPlaying,
                enter = EnterTransition.None,
                exit = ExitTransition.None
            ) {
                val actionsAlpha by transition.animateFloat(
                    transitionSpec = { tween(NuvioMotion.tokens.durations.overlay) },
                    label = "heroActionsAlpha"
                ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
                Column(
                    modifier = Modifier.graphicsLayer {
                        alpha = actionsAlpha
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                ) {
                    if (isPlayEnabled && hasResumeLine(nextToWatch)) {
                        HeroResumeLine(nextToWatch)
                    } else {
                        HeroNextEpisodeLine(meta)
                        HeroMovieReleaseLine(meta)
                    }
                    // Only Play shows at first; Right on it unfolds the other actions (library,
                    // watched, artwork...), and they fold away again once focus leaves the row.
                    var actionsRevealed by remember { mutableStateOf(false) }
                    var focusFirstAction by remember { mutableStateOf(false) }
                    val firstActionRequester = remember { FocusRequester() }
                    var actionsRowHasFocus by remember { mutableStateOf(false) }
                    // Stepping between the action buttons drops the row's focus for an instant;
                    // only a loss that lasts past a couple of frames means focus really left.
                    LaunchedEffect(actionsRevealed, actionsRowHasFocus, focusFirstAction) {
                        if (actionsRevealed && !actionsRowHasFocus && !focusFirstAction) {
                            withFrameNanos { }
                            withFrameNanos { }
                            actionsRevealed = false
                        }
                    }
                    LaunchedEffect(focusFirstAction) {
                        if (focusFirstAction) {
                            firstActionRequester.requestFocusAfterFrames()
                            focusFirstAction = false
                        }
                    }
                    Row(
                        modifier = Modifier
                            // Play is ~46dp tall, the action buttons 48dp: without a floor the row
                            // grew 2dp on unfolding and the hero's animateContentSize bounced
                            // everything below it.
                            .heightIn(min = NuvioTheme.spacing.xxxl)
                            .onFocusChanged { actionsRowHasFocus = it.hasFocus }
                            .onPreviewKeyEvent { event ->
                                if (!actionsRevealed &&
                                    event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                                    event.key == androidx.compose.ui.input.key.Key.DirectionRight
                                ) {
                                    actionsRevealed = true
                                    focusFirstAction = true
                                    true
                                } else {
                                    false
                                }
                            },
                        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Back on Play (Left from the actions) folds them away again.
                        Box(
                            modifier = Modifier.onFocusChanged {
                                if (it.hasFocus && actionsRevealed && !focusFirstAction) actionsRevealed = false
                            }
                        ) {
                        PlayButton(
                            text = if (isPlayEnabled) playButtonText(nextToWatch, isMovieWatched) else stringResource(R.string.playback_unavailable),
                            enabled = isPlayEnabled,
                            onClick = onPlayClick,
                            onLongPress = onPlayLongPress,
                            focusRequester = playButtonFocusRequester,
                            restoreFocusToken = restorePlayFocusToken,
                            onFocusRestored = {
                                onHeroActionFocused()
                                onPlayFocusRestored()
                            }
                        )
                        }

                        if (!actionsRevealed) {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = actionsRevealed,
                            // clip = false: the first action takes focus mid-unfold, and its focus
                            // scale and ring would be cut square until the unfold ends.
                            enter = fadeIn(tween(180)) + expandHorizontally(tween(220), expandFrom = Alignment.Start, clip = false),
                            exit = fadeOut(tween(140)) + shrinkHorizontally(tween(180), shrinkTowards = Alignment.Start, clip = false)
                        ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        ActionIconButton(
                            focusRequester = firstActionRequester,
                            icon = if (isInLibrary) Icons.Default.Bookmark else null,
                            painter = if (!isInLibrary) {
                                libraryAddPainter
                            } else {
                                null
                            },
                            contentDescription = if (isInLibrary) stringResource(R.string.hero_remove_from_library) else stringResource(R.string.hero_add_to_library),
                            onClick = onToggleLibrary,
                            onLongPress = onLibraryLongPress,
                            onFocused = onHeroActionFocused
                        )

                        if (canToggleWatched) {
                            ActionIconButton(
                                icon = if (isMovieWatched) {
                                    Icons.Default.Visibility
                                } else {
                                    Icons.Default.VisibilityOff
                                },
                                contentDescription = if (isMovieWatched) {
                                    stringResource(R.string.hero_mark_unwatched)
                                } else {
                                    stringResource(R.string.hero_mark_watched)
                                },
                                onClick = onToggleMovieWatched,
                                enabled = !isMovieWatchedPending,
                                selected = isMovieWatched,
                                toggleable = true,
                                selectedContainerColor = Color.White,
                                selectedContentColor = Color.Black,
                                onFocused = onHeroActionFocused
                            )
                        }

                        if (ratingState.isAvailable) {
                            RatingActionButton(
                                rating = ratingState.rating,
                                onClick = onRateClick,
                                onFocused = onHeroActionFocused
                            )
                        }

                        if (trailerAvailable) {
                            ActionIconButtonPainter(
                                painter = trailerPainter,
                                contentDescription = stringResource(R.string.hero_play_trailer),
                                onClick = onTrailerClick,
                                onFocused = onHeroActionFocused
                            )
                        }

                        if (showRandomEpisodeButton) {
                            ActionIconButton(
                                icon = if (episodeShuffle.enabled) Icons.Default.Stop else Icons.Default.Shuffle,
                                contentDescription = stringResource(
                                    if (episodeShuffle.enabled) R.string.shuffle_stop else R.string.random_episode_title
                                ),
                                onClick = { if (!shuffleActionPending) onRandomEpisodeClick() },
                                focusRequester = randomEpisodeFocusRequester,
                                onFocused = onHeroActionFocused
                            )
                        }

                        if (onChangeArtwork != null) {
                            ActionIconButton(
                                icon = Icons.Default.Wallpaper,
                                contentDescription = stringResource(R.string.artwork_change),
                                onClick = onChangeArtwork,
                                onFocused = onHeroActionFocused
                            )
                        }
                        }
                        }
                    }

                    Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))

                    // Director/Writer line and ratings share one row, so the plot
                    // isn't pushed down by two stacked lines of small print.
                    val hasCreditLine = !creditLine.isNullOrBlank()
                    val hasMdbRatings = mdbListRatings != null &&
                        availableRatingProviders(mdbListRatings, mdbListRatingOrder).isNotEmpty()
                    if (hasCreditLine || hasMdbRatings) {
                        Row(
                            modifier = Modifier.fillMaxWidth(0.72f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
                        ) {
                            if (hasCreditLine) {
                                Text(
                                    text = creditLine.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        textDirection = creditLine.orEmpty().contentTextDirection()
                                    ),
                                    color = NuvioTheme.extendedColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            if (hasMdbRatings) {
                                MDBListRatingsRow(ratings = mdbListRatings, order = mdbListRatingOrder)
                            }
                        }
                        Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
                    }

                    val detailDescriptionLength by com.nuvio.tv.core.layout.DescriptionLengths.detail.collectAsState()
                    val synopsisLines = detailDescriptionLength.detailLines
                    val synopsisText = meta.description?.takeIf { synopsisLines > 0 }
                    if (synopsisText == null) {
                        LaunchedEffect(Unit) { onTruncationChanged(false) }
                    }
                    synopsisText?.let { description ->
                        SynopsisDescription(
                            description = description,
                            onShowFullDescription = onShowFullDescription,
                            maxLines = synopsisLines,
                            upFocusRequester = playButtonFocusRequester,
                            onFocused = onHeroActionFocused,
                            onTruncationChanged = onTruncationChanged,
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .padding(bottom = NuvioTheme.spacing.md)
                        )
                    }

                    MetaInfoRow(
                        meta = meta,
                        hideImdbRating = hideMetaInfoImdb,
                        showFullReleaseDate = showFullReleaseDate,
                        tmdbRating = tmdbRating,
                        endsAtText = if (isPlayEnabled) rememberEndsAtText(meta, playVideo, nextToWatch) else null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun PlayButton(
    text: String?,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    restoreFocusToken: Int = 0,
    onFocusRestored: () -> Unit = {}
) {
    var longPressTriggered by remember { mutableStateOf(false) }
    val longPressKeyTracker = rememberLongPressKeyTracker()
    val playFallbackLabel = stringResource(R.string.hero_play)

    LaunchedEffect(restoreFocusToken) {
        if (restoreFocusToken > 0 && focusRequester != null) {
            focusRequester.requestFocusAfterFrames()
        }
    }
    val playPainter = rememberRawSvgPainter(rawIconRes = com.nuvio.tv.R.raw.ic_player_play)

    Button(
        enabled = enabled,
        onClick = {
            if (longPressTriggered) {
                longPressTriggered = false
            } else {
                onClick()
            }
        },
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                if (it.isFocused) {
                    onFocusRestored()
                }
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_DOWN && native.repeatCount == 0 && isSelectKey(native.keyCode)) {
                    longPressTriggered = false
                }
                if (enabled && onLongPress != null && native.action == AndroidKeyEvent.ACTION_DOWN) {
                    if (native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                        longPressTriggered = true
                        if (native.repeatCount == 0) onLongPress()
                        return@onPreviewKeyEvent true
                    }
                }
                if (enabled && onLongPress != null &&
                    longPressKeyTracker.handle(native, ::isSelectKey) {
                        longPressTriggered = true
                        onLongPress()
                    }
                ) {
                    if (native.action == AndroidKeyEvent.ACTION_UP) {
                        longPressTriggered = false
                    }
                    return@onPreviewKeyEvent true
                }

                if (native.action == AndroidKeyEvent.ACTION_UP && longPressTriggered) {
                    if (isSelectOrMenuKey(native.keyCode)) {
                        longPressTriggered = false
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
            .focusProperties { up = FocusRequester.Cancel }
            .then(
                if (text == null) {
                    Modifier.semantics { this.contentDescription = playFallbackLabel }
                } else {
                    Modifier
                }
            ),
        colors = ButtonDefaults.colors(
            // Play takes the accent (the poster's colour when "accent from poster" is on).
            containerColor = NuvioTheme.colors.Secondary,
            focusedContainerColor = NuvioTheme.colors.SecondaryVariant,
            contentColor = NuvioTheme.colors.OnSecondary,
            focusedContentColor = NuvioTheme.colors.OnSecondaryVariant
        ),
        shape = ButtonDefaults.shape(
            shape = RoundedCornerShape(NuvioTheme.spacing.xxl)
        ),
        border = ButtonDefaults.border(
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = RoundedCornerShape(NuvioTheme.spacing.xxl)
            )
        ),
        contentPadding = PaddingValues(horizontal = NuvioTheme.spacing.xl, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
            modifier = Modifier.animateContentSize(
                animationSpec = tween(
                    durationMillis = NuvioMotion.tokens.durations.fast,
                    easing = NuvioMotion.tokens.easings.standard
                )
            )
        ) {
            Icon(
                painter = playPainter,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            AnimatedVisibility(
                visible = text != null,
                enter = fadeIn(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
                exit = fadeOut(animationSpec = tween(NuvioMotion.tokens.durations.quick))
            ) {
                Text(
                    text = text ?: "",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun ActionIconButtonPainter(
    painter: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    enabled: Boolean = true
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(NuvioTheme.spacing.xxxl)
            .onFocusChanged { state ->
                if (state.isFocused) onFocused()
            }
            .focusProperties { up = FocusRequester.Cancel },
        colors = IconButtonDefaults.colors(
            containerColor = NuvioTheme.colors.BackgroundCard,
            focusedContainerColor = NuvioTheme.colors.Secondary,
            contentColor = NuvioTheme.colors.TextPrimary,
            focusedContentColor = NuvioTheme.colors.OnSecondary
        ),
        border = IconButtonDefaults.border(
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = CircleShape
            )
        ),
        shape = IconButtonDefaults.shape(
            shape = CircleShape
        )
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun ActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    painter: Painter? = null,
    contentDescription: String,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    // When true this icon button is a state toggle (watched/unwatched) and announces itself as
    // such; the library add/remove button is a plain action and leaves this off.
    toggleable: Boolean = false,
    selectedContainerColor: Color = Color(0xFF7CFF9B),
    selectedContentColor: Color = Color.Black,
    onFocused: () -> Unit = {},
    focusRequester: FocusRequester? = null
) {
    var longPressTriggered by remember { mutableStateOf(false) }
    val longPressKeyTracker = rememberLongPressKeyTracker()

    IconButton(
        onClick = {
            if (longPressTriggered) {
                longPressTriggered = false
            } else {
                onClick()
            }
        },
        enabled = enabled,
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .size(NuvioTheme.spacing.xxxl)
            .onFocusChanged { state ->
                if (state.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_DOWN && native.repeatCount == 0 && isSelectKey(native.keyCode)) {
                    longPressTriggered = false
                }
                if (onLongPress != null && native.action == AndroidKeyEvent.ACTION_DOWN) {
                    if (native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                        longPressTriggered = true
                        if (native.repeatCount == 0) onLongPress()
                        return@onPreviewKeyEvent true
                    }
                }
                if (onLongPress != null &&
                    longPressKeyTracker.handle(native, ::isSelectKey) {
                        longPressTriggered = true
                        onLongPress()
                    }
                ) {
                    if (native.action == AndroidKeyEvent.ACTION_UP) {
                        longPressTriggered = false
                    }
                    return@onPreviewKeyEvent true
                }

                if (native.action == AndroidKeyEvent.ACTION_UP && longPressTriggered) {
                    if (isSelectOrMenuKey(native.keyCode)) {
                        longPressTriggered = false
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
            .focusProperties { up = FocusRequester.Cancel }
            .semantics {
                if (toggleable) {
                    role = Role.Checkbox
                    toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
                }
            },
        colors = IconButtonDefaults.colors(
            containerColor = if (selected) selectedContainerColor else NuvioTheme.colors.BackgroundCard,
            focusedContainerColor = NuvioTheme.colors.Secondary,
            contentColor = if (selected) selectedContentColor else NuvioTheme.colors.TextPrimary,
            focusedContentColor = NuvioTheme.colors.OnSecondary
        ),
        border = IconButtonDefaults.border(
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = CircleShape
            )
        ),
        shape = IconButtonDefaults.shape(
            shape = CircleShape
        )
    ) {
        when {
            painter != null -> Icon(
                painter = painter,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp)
            )
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(NuvioTheme.spacing.xl)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MetaInfoRow(
    meta: Meta,
    hideImdbRating: Boolean,
    showFullReleaseDate: Boolean = true,
    tmdbRating: Float? = null,
    endsAtText: String? = null
) {
    val context = LocalContext.current
    val genresText = remember(meta.genres) {
        meta.genres
            .take(MAX_VISIBLE_HERO_GENRES)
            .joinToString(" • ") { localizedGenreLabel(context, it) }
    }
    val runtimeText = remember(meta.runtime) { meta.runtime?.let { formatRuntime(it) } }
    val yearText = remember(meta.releaseInfo, meta.released, meta.type, showFullReleaseDate) {
        if (showFullReleaseDate && meta.type == ContentType.MOVIE) {
            meta.released
                ?.let { runCatching { java.time.OffsetDateTime.parse(it).toLocalDate() }.getOrNull() }
                ?.let { val locale = java.util.Locale.getDefault(); java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMMy"), locale).format(java.util.Date(it.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())) }
                ?: formatYearRange(meta.releaseInfo)
        } else {
            formatYearRange(meta.releaseInfo)
        }
    }
    val imdbRating = if (hideImdbRating) null else meta.imdbRating
    val reserveImdbRatingHeight = meta.imdbRating != null
    val shouldShowImdbRating = imdbRating != null
    val shouldShowTmdbRating = tmdbRating != null
    val tmdbModel = remember(context) {
        ImageRequest.Builder(context)
            .data(com.nuvio.tv.R.raw.mdblist_tmdb)
            .build()
    }
    val ageRatingBadge = remember(meta.ageRating) { heroAgeRatingBadgeText(meta.ageRating) }
    val statusBadge = rememberHeroStatusBadgeText(
        status = meta.status,
        isSeries = meta.type == ContentType.SERIES || meta.type == ContentType.TV
    )

    // One line, in the same order as the home hero: network, year, runtime (and when it would
    // end), genres, age rating, status, then the country and language codes.
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (reserveImdbRatingHeight) Modifier.height(30.dp) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val networkLogo = remember(meta.networks) {
                meta.networks.firstOrNull { !it.logo.isNullOrBlank() }?.let { it.badgeLogo ?: it.logo }
            }
            val provider = remember(meta.watchProviders) {
                meta.watchProviders.firstOrNull { !it.logo.isNullOrBlank() }
            }
            if (networkLogo != null) {
                com.nuvio.tv.ui.components.NetworkLogo(url = networkLogo, height = 18.dp, inline = true)
            } else if (provider != null) {
                com.nuvio.tv.ui.components.NetworkLogo(
                    url = provider.logo.orEmpty(),
                    height = 18.dp,
                    asIcon = !provider.hasNetworkLogo,
                    inline = true
                )
            }
            val facts = remember(yearText, runtimeText, endsAtText, genresText) {
                listOfNotNull(yearText, runtimeText, endsAtText, genresText).filter { it.isNotBlank() }
            }
            facts.forEachIndexed { index, fact ->
                if (index > 0) MetaInfoDivider()
                Text(
                    text = fact,
                    // Only the genres, the longest part, give way when the line is full.
                    modifier = if (fact === genresText) Modifier.weight(1f, fill = false) else Modifier,
                    style = MaterialTheme.typography.labelLarge,
                    color = NuvioTheme.extendedColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HeroAgeRatingStatusBadges(
                ageRatingBadge = ageRatingBadge,
                statusBadge = statusBadge,
                textStyle = MaterialTheme.typography.labelMedium,
                contentColor = NuvioTheme.colors.TextPrimary
            )
            val origin = remember(meta.country, meta.language) { originNote(meta) }
            if (origin != null) {
                if (facts.isNotEmpty() || ageRatingBadge != null || statusBadge != null) MetaInfoDivider()
                Text(
                    text = origin,
                    style = MaterialTheme.typography.labelLarge,
                    color = NuvioTheme.extendedColors.textSecondary,
                    maxLines = 1
                )
            }
            if ((shouldShowImdbRating || shouldShowTmdbRating) &&
                (facts.isNotEmpty() || ageRatingBadge != null || statusBadge != null || origin != null)
            ) {
                MetaInfoDivider()
            }

            imdbRating?.let { rating ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs)
                ) {
                    ImdbRatingSourceLabel(
                        logoModifier = Modifier.size(30.dp),
                        textStyle = MaterialTheme.typography.labelLarge,
                        textColor = NuvioTheme.extendedColors.textSecondary
                    )
                    val ratingText = remember(rating) { String.format("%.1f", rating) }
                    Text(
                        text = ratingText,
                        style = MaterialTheme.typography.labelLarge,
                        color = NuvioTheme.extendedColors.textSecondary
                    )
                }
            }

            tmdbRating?.let { rating ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs)
                ) {
                    AsyncImage(
                        model = tmdbModel,
                        contentDescription = null,
                        modifier = Modifier.size(NuvioTheme.spacing.xl),
                        contentScale = ContentScale.Fit
                    )
                    val ratingText = remember(rating) { (rating * 10).toInt().toString() }
                    Text(
                        text = ratingText,
                        style = MaterialTheme.typography.labelLarge,
                        color = NuvioTheme.extendedColors.textSecondary
                    )
                }
            }
        }

    }
}

private fun isSelectKey(keyCode: Int): Boolean {
    return keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
}

private fun isSelectOrMenuKey(keyCode: Int): Boolean {
    return isSelectKey(keyCode) || keyCode == AndroidKeyEvent.KEYCODE_MENU
}


private fun formatYearRange(releaseInfo: String?): String? {
    if (releaseInfo.isNullOrBlank()) return null
    return releaseInfo.trim()
}

/**
 * Null when the runtime is zero or unparseable-as-positive.
 *
 * TMDB answers with runtime 0, not null, for a title whose length it does not know yet, so
 * every branch below could reach the end with a total of zero and render a literal "0m" in the
 * metadata row. The caller already drops a null.
 */
private fun formatRuntime(runtime: String): String? {
    val trimmed = runtime.trim()
    // Already in "Xh Ym" or "Xh" format
    if (trimmed.contains('h') || trimmed.contains('m')) {
        val hours = Regex("(\\d+)\\s*h").find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val mins = Regex("(\\d+)\\s*m").find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        formatRuntimeMinutes(hours * 60 + mins)?.let { return it }
    }
    // "H:MM" or "HH:MM" format
    if (trimmed.contains(':')) {
        val parts = trimmed.split(':')
        val hours = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val mins = parts.getOrNull(1)?.toIntOrNull() ?: 0
        formatRuntimeMinutes(hours * 60 + mins)?.let { return it }
    }
    // Plain number (minutes)
    val minutes = trimmed.filter { it.isDigit() }.toIntOrNull() ?: return runtime
    return formatRuntimeMinutes(minutes)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MetaInfoDivider() {
    Text(
        text = "•",
        style = MaterialTheme.typography.labelLarge,
        color = NuvioTheme.extendedColors.textTertiary
    )
}


/**
 * "23:40'ta biter": when it would end if Play were pressed now. Counts what is left when resuming,
 * otherwise the episode's (or film's) whole length. Null when the length is unknown or it is not out yet.
 */
@Composable
private fun rememberEndsAtText(meta: Meta, playVideo: Video?, nextToWatch: NextToWatch?): String? {
    val context = LocalContext.current
    val lengthMs = remember(meta.runtime, meta.released, playVideo, nextToWatch) {
        playLengthMs(meta, playVideo, nextToWatch)
    } ?: return null
    val format = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(60_000L - nowMs % 60_000L + 50L)
        }
    }
    return remember(context, format, nowMs, lengthMs) {
        endsAtLabel(context, format.format(Date(nowMs + lengthMs)))
    }
}

private fun playLengthMs(meta: Meta, playVideo: Video?, nextToWatch: NextToWatch?): Long? {
    val released = if (playVideo != null) playVideo.released else meta.released
    if (playVideo?.available == false || isEpisodeReleaseAired(released) == false) return null
    val totalMs = (playVideo?.runtime?.takeIf { it > 0 } ?: parseRuntimeMinutes(meta.runtime)?.takeIf { it > 0 })
        ?.let { it * 60_000L }
    val progress = nextToWatch?.takeIf { it.isResume }?.watchProgress?.takeIf { it.isInProgress() }
        ?: return totalMs
    return if (progress.duration > 0L) {
        (progress.duration - progress.position).takeIf { it > 0L }
    } else {
        totalMs?.let { (it * (1f - progress.progressPercentage)).toLong() }
    }
}

private fun hasResumeLine(nextToWatch: NextToWatch?): Boolean =
    nextToWatch?.takeIf { it.isResume }?.watchProgress
        ?.let { it.isInProgress() && it.progressPercentage > 0f } == true

/** The soonest episode still to come; specials (season 0) do not count. */
private fun nextAiringEpisode(meta: Meta): Video? =
    meta.videos
        .filter { it.season != 0 && isEpisodeReleaseAired(it.released) == false }
        .minByOrNull { parseEpisodeReleaseInstant(it.released) ?: Instant.MAX }

/** "S2 · B6 • Yeni Bölüm 24 Aralık Perşembe", in the resume line's place when there is nothing to resume. */
@Composable
private fun HeroNextEpisodeLine(meta: Meta) {
    if (meta.type != ContentType.SERIES && meta.type != ContentType.TV) return
    val context = LocalContext.current
    val label = remember(meta.videos, context) {
        nextAiringEpisode(meta)?.let { video ->
            upcomingEpisodeDayText(context, video.released)?.let { day ->
                val episode = if (video.season != null && video.episode != null) {
                    context.getString(R.string.detail_resume_episode, video.season, video.episode)
                } else null
                listOfNotNull(episode, context.getString(R.string.detail_next_episode_airs, day)).joinToString(" • ")
            }
        }
    } ?: return
    Text(
        text = label,
        modifier = Modifier.padding(bottom = NuvioTheme.spacing.sm),
        style = MaterialTheme.typography.labelLarge,
        color = NuvioTheme.colors.TextSecondary
    )
}

/** The one release day of a film worth a line, see [releaseToShow]. */
internal enum class MovieRelease { THEATRICAL, DIGITAL, PLATFORM }

/**
 * The next step still to come: cinemas, then to rent or buy at home, then on a streaming service.
 * Once all are past, the day it came home, or to cinemas when that is all there is. A platform
 * counts only until its day: after that its logo stands among the facts below. A film that comes
 * home on a platform right away is the platform's until then. The days are yyyy-MM-dd.
 */
internal fun releaseToShow(theatrical: String?, digital: String?, platform: String?, today: String): MovieRelease? {
    val days = listOfNotNull(
        platform?.takeIf { it >= today }?.let { MovieRelease.PLATFORM to it },
        digital?.let { MovieRelease.DIGITAL to it },
        theatrical?.let { MovieRelease.THEATRICAL to it }
    )
    return (days.filter { it.second >= today }.minByOrNull { it.second } ?: days.firstOrNull())?.first
}

/**
 * The platform's logo and "29 Aralık Salı", or "Dijital Çıkış: 6 Ekim 2026" when no platform
 * is still to come, in the same place, for a film.
 */
@Composable
private fun HeroMovieReleaseLine(meta: Meta) {
    if (meta.type != ContentType.MOVIE) return
    val context = LocalContext.current
    val platform = meta.streamingPlatform
    val release = remember(meta.theatricalReleaseDate, meta.digitalReleaseDate, platform, meta.streamingReleaseDate) {
        releaseToShow(
            theatrical = meta.theatricalReleaseDate,
            digital = meta.digitalReleaseDate,
            platform = meta.streamingReleaseDate.takeIf { platform != null },
            today = java.time.LocalDate.now().toString()
        )
    } ?: return
    val date = when (release) {
        MovieRelease.THEATRICAL -> meta.theatricalReleaseDate
        MovieRelease.DIGITAL -> meta.digitalReleaseDate
        MovieRelease.PLATFORM -> meta.streamingReleaseDate
    }
    val day = remember(date, context) { releaseDayText(context, date) } ?: return
    val label = when (release) {
        MovieRelease.THEATRICAL -> stringResource(R.string.detail_theatrical_release, day)
        MovieRelease.DIGITAL -> stringResource(R.string.detail_digital_release, day)
        MovieRelease.PLATFORM -> "$platform: $day"
    }
    val logo = meta.streamingPlatformLogo.takeIf { release == MovieRelease.PLATFORM }
    var logoFailed by remember(logo) { mutableStateOf(false) }
    val showsLogo = logo != null && !logoFailed
    Row(
        modifier = Modifier
            .padding(bottom = NuvioTheme.spacing.sm)
            .clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (logo != null && showsLogo) {
            com.nuvio.tv.ui.components.NetworkLogo(url = logo, height = 18.dp, inline = true, onFailed = { logoFailed = true })
        }
        Text(
            text = if (showsLogo) day else label,
            style = MaterialTheme.typography.labelLarge,
            color = NuvioTheme.colors.TextSecondary
        )
    }
}

/** "S2 · B5 • 18 dk kaldı" with a thin accent progress bar, shown above Play when resuming. */
@Composable
private fun HeroResumeLine(nextToWatch: NextToWatch?) {
    val progress = nextToWatch?.takeIf { it.isResume }?.watchProgress ?: return
    if (!progress.isInProgress()) return
    val fraction = progress.progressPercentage
    if (fraction <= 0f) return
    val remainingMin = if (progress.duration > 0) {
        ((progress.duration - progress.position).coerceAtLeast(0L) / 60_000L).toInt().coerceAtLeast(1)
    } else null
    val episodeLabel = if (progress.season != null && progress.episode != null) {
        stringResource(R.string.detail_resume_episode, progress.season, progress.episode)
    } else null
    val remainingLabel = remainingMin?.let { stringResource(R.string.detail_resume_remaining, it) }
        ?: stringResource(R.string.detail_resume_percent, (fraction * 100).toInt())
    val label = listOfNotNull(episodeLabel, remainingLabel).joinToString(" • ")
    Column(modifier = Modifier.padding(bottom = NuvioTheme.spacing.sm)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = NuvioTheme.colors.TextSecondary
        )
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .width(220.dp)
                .height(4.dp)
                .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .height(4.dp)
                    .background(NuvioTheme.colors.Secondary, RoundedCornerShape(2.dp))
            )
        }
    }
}

private const val MAX_ORIGIN_COUNTRIES = 3

/** "US, GB • EN": always codes, and few of them, so a co-production does not fill the line. */
private fun originNote(meta: Meta): String? {
    val countries = meta.country.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_ORIGIN_COUNTRIES)
        .joinToString(", ") { shortCode(it, COUNTRY_CODES) }
    val language = meta.language?.trim().orEmpty().let { shortCode(it, LANGUAGE_CODES) }
    return listOf(countries, language).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { null }
}

/** Some addons send English names instead of codes; an unknown name is kept as it is. */
private fun shortCode(value: String, codesByName: Map<String, String>): String =
    if (value.length <= 3) value.uppercase(Locale.ROOT) else codesByName[value.lowercase(Locale.ROOT)] ?: value

private val COUNTRY_CODES: Map<String, String> by lazy {
    Locale.getISOCountries().associateBy { Locale("", it).getDisplayCountry(Locale.ENGLISH).lowercase(Locale.ROOT) }
}

private val LANGUAGE_CODES: Map<String, String> by lazy {
    Locale.getISOLanguages().associate {
        Locale(it).getDisplayLanguage(Locale.ENGLISH).lowercase(Locale.ROOT) to it.uppercase(Locale.ROOT)
    }
}

/**
 * The Play button's text: "Watch again" once the film, or every episode of the show, is watched. A
 * title that is partway through again keeps its Resume or Next text.
 */
@Composable
internal fun playButtonText(nextToWatch: NextToWatch?, isWatched: Boolean): String? {
    if (nextToWatch == null || !isWatched || nextToWatch.isResume || nextToWatch.isNextUp) {
        return nextToWatch?.displayText
    }
    val season = nextToWatch.nextSeason
    val episode = nextToWatch.nextEpisode
    return if (season != null && episode != null) {
        stringResource(R.string.detail_btn_watch_again_episode, season, episode)
    } else {
        stringResource(R.string.detail_btn_watch_again)
    }
}
