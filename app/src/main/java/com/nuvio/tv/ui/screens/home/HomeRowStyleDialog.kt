package com.nuvio.tv.ui.screens.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme

/** Picks the card style of one Modern row (home or collection); "Default" follows the global setting. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun HomeRowStyleDialog(
    current: com.nuvio.tv.domain.model.HomeRowStyle?,
    onSelect: (com.nuvio.tv.domain.model.HomeRowStyle?) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    val options = listOf(
        null to R.string.home_row_style_default,
        com.nuvio.tv.domain.model.HomeRowStyle.PORTRAIT to R.string.home_row_style_portrait,
        com.nuvio.tv.domain.model.HomeRowStyle.LANDSCAPE to R.string.home_row_style_landscape,
        com.nuvio.tv.domain.model.HomeRowStyle.TOP10_PORTRAIT to R.string.home_row_style_top10_portrait,
        com.nuvio.tv.domain.model.HomeRowStyle.TOP10_LANDSCAPE to R.string.home_row_style_top10_landscape,
        com.nuvio.tv.domain.model.HomeRowStyle.TIMELINE to R.string.home_row_style_timeline,
        com.nuvio.tv.domain.model.HomeRowStyle.TIMELINE_LANDSCAPE to R.string.home_row_style_timeline_landscape,
        com.nuvio.tv.domain.model.HomeRowStyle.TITLED_STRIP to R.string.home_row_style_titled_strip,
        com.nuvio.tv.domain.model.HomeRowStyle.EXPANDING_POSTER to R.string.home_row_style_expanding_poster,
        com.nuvio.tv.domain.model.HomeRowStyle.SPOTLIGHT_POSTER to R.string.home_row_style_spotlight_poster
    )
    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.home_row_style),
        subtitle = stringResource(R.string.home_row_style_subtitle)
    ) {
        // Nine choices do not fit a TV-height dialog: the list scrolls with focus.
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
        options.forEachIndexed { index, (style, label) ->
            val selected = style == current
            Button(
                onClick = { onSelect(style) },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                scale = ButtonDefaults.scale(focusedScale = 1f),
                colors = ButtonDefaults.colors(
                    containerColor = if (selected) NuvioTheme.colors.Secondary.copy(alpha = 0.22f) else NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary,
                    focusedContainerColor = NuvioTheme.colors.FocusFill,
                    focusedContentColor = NuvioTheme.colors.OnFocusFill
                )
            ) {
                Text(if (selected) "✓  " + stringResource(label) else stringResource(label))
            }
        }
        }
    }
}
