package com.nuvio.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.UiEffects

/**
 * Empty cards in the place the posters of a grid will take, shown while its first page loads.
 * Give it the grid's own cell size, padding and spacing, so nothing moves when the posters arrive.
 * The cards take no focus. In light mode they stand still.
 */
@Composable
fun PosterGridPlaceholder(
    posterCardStyle: PosterCardStyle,
    contentPadding: PaddingValues,
    horizontalSpacing: Dp,
    verticalSpacing: Dp,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    /** For a grid with a set number of columns; otherwise as many as fit. */
    fixedColumns: Int? = null
) {
    val landscape = LocalLandscapePosterMode.current
    val lightMode by UiEffects.lightMode.collectAsState()
    val shimmer = if (lightMode) null else rememberPlaceholderShimmerOffsetState(label = "posterGridPlaceholder")
    val shape = remember(posterCardStyle.cornerRadius) { RoundedCornerShape(posterCardStyle.cornerRadius) }
    val cardColor = NuvioTheme.colors.BackgroundCard
    val cellWidth = if (landscape) posterCardStyle.height else posterCardStyle.width
    val cardHeight = if (landscape) cellWidth / PosterShape.LANDSCAPE.aspectRatio() else posterCardStyle.height
    val configuration = LocalConfiguration.current
    // Enough cards to fill the screen whatever the card size.
    val cardCount = remember(configuration, cellWidth, cardHeight, fixedColumns) {
        val columns = fixedColumns ?: (configuration.screenWidthDp / cellWidth.value).toInt().coerceAtLeast(1)
        val rows = (configuration.screenHeightDp / cardHeight.value).toInt() + 1
        columns * rows
    }
    val loadingText = stringResource(R.string.poster_grid_loading)
    LazyVerticalGrid(
        columns = if (fixedColumns != null) GridCells.Fixed(fixedColumns) else GridCells.Adaptive(minSize = cellWidth),
        userScrollEnabled = false,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = loadingText }
    ) {
        items(cardCount) {
            Box(modifier = Modifier.padding(bottom = if (showLabel) LABEL_SPACE else 0.dp)) {
                Box(
                    modifier = Modifier
                        .then(
                            if (landscape) Modifier.fillMaxWidth().aspectRatio(PosterShape.LANDSCAPE.aspectRatio())
                            else Modifier.width(posterCardStyle.width).height(posterCardStyle.height)
                        )
                        .clip(shape)
                        .background(cardColor)
                        .then(if (shimmer != null) Modifier.placeholderCardShimmer(shimmer) else Modifier)
                )
            }
        }
    }
}

/** The title line under a card: its top padding and line height. */
private val LABEL_SPACE = 32.dp
