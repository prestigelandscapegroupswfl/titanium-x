package com.nuvio.tv.ui.components

import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.Icons
import com.nuvio.tv.ui.components.glass.GlassMenuRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.NuvioTheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PlayManualOverrideDialog(
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    showPlayManually: Boolean = true,
    onPlayManually: () -> Unit,
    showStartFromBeginning: Boolean = false,
    onStartFromBeginning: () -> Unit = {}
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    NuvioDialog(onDismiss = onDismiss, title = title, subtitle = subtitle, menu = true) {
        if (showPlayManually) {
            GlassMenuRow(
                label = stringResource(R.string.play_manually),
                icon = Icons.Default.PlayArrow,
                onClick = onPlayManually,
                modifier = Modifier.focusRequester(primaryFocusRequester)
            )
        }
        if (showStartFromBeginning) {
            GlassMenuRow(
                label = stringResource(R.string.cw_action_start_from_beginning),
                icon = Icons.Default.Replay,
                onClick = onStartFromBeginning,
                modifier = if (!showPlayManually) Modifier.focusRequester(primaryFocusRequester) else Modifier
            )
        }
    }
}
