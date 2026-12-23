package com.nuvio.tv.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.core.island.StatusIsland
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.UiEffects
import kotlinx.coroutines.delay

private val PillShape = RoundedCornerShape(50)

/**
 * The home's top-right island: a status pill (offline, syncing, Trakt dropped, profile switched),
 * the title left mid-playback and the clock. Every part folds away when it has nothing to say.
 *
 * [onResume] plays the resume card's title the way its Continue Watching card would.
 */
@Composable
fun StatusIslandBar(
    continueWatchingItems: List<ContinueWatchingItem>,
    onResume: (ContinueWatchingItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val clockEnabled by UiEffects.showClock.collectAsState()
    val offline by StatusIsland.offline.collectAsState()
    val syncSince by StatusIsland.syncSinceMs.collectAsState()
    val flash by StatusIsland.flash.collectAsState()
    val resume by StatusIsland.resume.collectAsState()
    val liveTvUpdate by StatusIsland.liveTvUpdate.collectAsState()

    // "Syncing" only after it has run a while; the usual pass would just flicker the pill.
    var syncVisible by remember { mutableStateOf(false) }
    LaunchedEffect(syncSince) {
        val since = syncSince
        if (since == null) {
            syncVisible = false
        } else {
            delay((since + StatusIsland.SYNC_SHOW_AFTER_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            syncVisible = true
        }
    }
    LaunchedEffect(flash) {
        val current = flash ?: return@LaunchedEffect
        delay((current.shownUntilMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
        StatusIsland.clearFlash(current.id)
    }
    LaunchedEffect(resume) {
        val card = resume ?: return@LaunchedEffect
        delay((card.setAtMs + StatusIsland.RESUME_CARD_TTL_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
        StatusIsland.clearResumeIf(card.contentId)
    }

    // Priority: offline stays until the network is back, then a fresh notice, then a long sync.
    val currentFlash = flash
    val pill: IslandPill? = when {
        offline -> IslandPill(Icons.Default.CloudOff, stringResource(R.string.island_offline), IslandTone.ERROR)
        currentFlash != null -> when (currentFlash.notice) {
            StatusIsland.Notice.TRAKT_DISCONNECTED ->
                IslandPill(Icons.Default.LinkOff, stringResource(R.string.island_trakt_disconnected), IslandTone.ERROR)
            StatusIsland.Notice.PROFILE_SWITCHED ->
                IslandPill(Icons.Default.Person, stringResource(R.string.island_profile_switched, currentFlash.text.orEmpty()), IslandTone.INFO)
        }
        liveTvUpdate != null -> IslandPill(Icons.Default.Sync, liveTvUpdate.orEmpty(), IslandTone.INFO)
        syncVisible -> IslandPill(Icons.Default.Sync, stringResource(R.string.island_syncing), IslandTone.INFO)
        else -> null
    }

    val resumeItem = resume?.let { card -> continueWatchingItems.firstOrNull { it.contentIdOrNull() == card.contentId } }

    val showPill = pill != null
    val showResume = resumeItem != null
    if (!clockEnabled && !showPill && !showResume) return

    // One slim dark strip: clock | status | last played. Only the resume segment is focusable,
    // but its focus outline runs round the whole island, clock included.
    var resumeFocused by remember { mutableStateOf(false) }
    val islandFocused = resumeFocused && resumeItem != null
    val accent = NuvioTheme.colors.Secondary
    Row(
        modifier = modifier
            .padding(top = 16.dp, end = 32.dp)
            .height(IslandHeight)
            .clip(PillShape)
            .background(IslandBackground, PillShape)
            .border(
                if (islandFocused) 1.5.dp else 1.dp,
                if (islandFocused) accent else Color.White.copy(alpha = 0.08f),
                PillShape
            )
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (clockEnabled) {
            HomeClockText(
                modifier = Modifier.padding(horizontal = 10.dp),
                fontSize = 15.sp,
                withShadow = false
            )
        }

        var shownPill by remember { mutableStateOf(pill) }
        if (pill != null) shownPill = pill
        AnimatedVisibility(
            visible = showPill,
            enter = fadeIn(tween(180)) + expandHorizontally(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), expandFrom = Alignment.Start),
            exit = fadeOut(tween(160)) + shrinkHorizontally(tween(220), shrinkTowards = Alignment.Start)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (clockEnabled) IslandDivider()
                shownPill?.let { StatusSegment(it) }
            }
        }

        if (resumeItem != null) {
            if (clockEnabled || showPill) IslandDivider()
            ResumeSegment(
                item = resumeItem,
                onFocusChange = { resumeFocused = it },
                onClick = {
                    StatusIsland.clearResume()
                    onResume(resumeItem)
                }
            )
        }
    }
}

private val IslandHeight = 36.dp
private val IslandBackground = Color(0xFF24272F).copy(alpha = 0.88f)

private enum class IslandTone { INFO, ERROR }

private data class IslandPill(val icon: ImageVector, val text: String, val tone: IslandTone)

@Composable
private fun IslandDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(14.dp)
            .background(Color.White.copy(alpha = 0.22f))
    )
}

@Composable
private fun StatusSegment(pill: IslandPill) {
    val tint = when (pill.tone) {
        IslandTone.ERROR -> Color(0xFFFF7A7A)
        IslandTone.INFO -> Color.White.copy(alpha = 0.9f)
    }
    Row(
        modifier = Modifier.padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(pill.icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = pill.text,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 340.dp)
        )
    }
}

/** The title the player was left on: OK picks it up again, Back, Down or Left hand focus to the page. */
@Composable
private fun ResumeSegment(
    item: ContinueWatchingItem,
    onFocusChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val contentRequester = LocalContentFocusRequester.current
    val accent = NuvioTheme.colors.Secondary
    var focused by remember { mutableStateOf(false) }

    val latestRequester by rememberUpdatedState(requester)
    DisposableEffect(Unit) {
        StatusIsland.focusResumeCard = { runCatching { latestRequester.requestFocus() }.getOrDefault(false) }
        onDispose { StatusIsland.focusResumeCard = null }
    }

    val strMinLeft = stringResource(R.string.island_min_left)
    val strHoursMinLeft = stringResource(R.string.island_hours_min_left)
    val title: String
    val episode: String?
    val poster: String?
    val fraction: Float
    val remainingMs: Long?
    when (item) {
        is ContinueWatchingItem.InProgress -> {
            val p = item.progress
            title = p.name
            episode = if (p.season != null && p.episode != null) stringResource(R.string.season_episode_format, p.season, p.episode) else null
            poster = p.poster
            fraction = p.progressPercentage
            remainingMs = if (p.duration > 0L && p.position in 1 until p.duration) p.duration - p.position else null
        }
        is ContinueWatchingItem.NextUp -> {
            title = item.info.name
            episode = stringResource(R.string.season_episode_format, item.info.season, item.info.episode)
            poster = item.info.poster
            fraction = 0f
            remainingMs = null
        }
    }
    val remaining = remainingMs?.let {
        val totalMin = (it / 60_000L).coerceAtLeast(1L)
        if (totalMin >= 60) strHoursMinLeft.format(totalMin / 60, totalMin % 60) else strMinLeft.format(totalMin)
    }
    val meta = listOfNotNull(episode, remaining).joinToString(" • ")
        .ifBlank { stringResource(R.string.island_resume) }

    val textColor = Color.White
    val segmentShape = RoundedCornerShape(50)

    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(IslandHeight - 8.dp)
            .focusRequester(requester)
            .onFocusChanged {
                focused = it.isFocused
                onFocusChange(it.isFocused)
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    // Leave to the page's own focus restorer (the row the viewer was on), never a
                    // geometric search: from the top-right corner that can skip rows or open the menu.
                    Key.Back, Key.DirectionDown, Key.DirectionLeft -> {
                        val moved = runCatching { contentRequester.requestFocus() }.getOrDefault(false)
                        if (!moved) focusManager.moveFocus(FocusDirection.Down)
                        true
                    }
                    Key.DirectionUp, Key.DirectionRight -> true
                    else -> false
                }
            },
        shape = ClickableSurfaceDefaults.shape(segmentShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent,
            pressedContainerColor = accent.copy(alpha = 0.18f),
            contentColor = Color.White,
            focusedContentColor = Color.White,
            pressedContentColor = Color.White
        ),
        // Focus is a thin accent outline round the whole island (drawn there), as in Nuvio Legacy.
        border = ClickableSurfaceDefaults.border(focusedBorder = Border.None),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 6.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!poster.isNullOrBlank()) {
                AsyncImage(
                    model = poster,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .height(22.dp)
                        .width(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.width(8.dp))
            }
            Column(
                modifier = Modifier.width(IntrinsicSize.Max),
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = title,
                        color = textColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 240.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = meta,
                        color = textColor.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
                if (fraction > 0f) {
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(PillShape)
                            .background(textColor.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                                .background(accent, PillShape)
                        )
                    }
                }
            }
        }
    }
}

private fun ContinueWatchingItem.contentIdOrNull(): String? = when (this) {
    is ContinueWatchingItem.InProgress -> progress.contentId
    is ContinueWatchingItem.NextUp -> info.contentId
}
