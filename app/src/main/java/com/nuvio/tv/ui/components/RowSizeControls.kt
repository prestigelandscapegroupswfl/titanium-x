package com.nuvio.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.layout.RowSize
import com.nuvio.tv.core.layout.RowSizes
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.launch

/**
 * Small / medium / large for the cards of one home row. Applies at once, so the row behind the
 * menu shows the new size while it is still open.
 */
@Composable
fun RowSizeSelector(rowKey: String, focusRequester: FocusRequester? = null) {
    val sizes by RowSizes.state.collectAsState()
    val current = sizes[rowKey] ?: RowSize.MEDIUM
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.row_size_title),
            style = MaterialTheme.typography.labelLarge,
            color = NuvioTheme.colors.TextSecondary,
            modifier = Modifier.padding(start = 10.dp, top = 10.dp)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RowSize.entries.forEach { size ->
                val selected = size == current
                val label = stringResource(
                    when (size) {
                        RowSize.SMALL -> R.string.row_size_small
                        RowSize.MEDIUM -> R.string.row_size_medium
                        RowSize.LARGE -> R.string.row_size_large
                    }
                )
                // Three equal segments: no focus growth and the tick as an icon beside the label,
                // so the chosen one keeps its size and its text on one line.
                Button(
                    onClick = { scope.launch { RowSizes.save(rowKey, size) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .then(if (selected && focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    scale = ButtonDefaults.scale(focusedScale = 1f),
                    colors = ButtonDefaults.colors(
                        containerColor = if (selected) NuvioTheme.colors.Secondary.copy(alpha = 0.28f) else NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary,
                        focusedContainerColor = NuvioTheme.colors.FocusFill,
                        focusedContentColor = NuvioTheme.colors.OnFocusFill
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** The long-press menu of a row that has no other options (a collection row). */
@Composable
fun RowSizeDialog(title: String, rowKey: String, onDismiss: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    NuvioDialog(
        onDismiss = onDismiss,
        title = title,
        menu = true
    ) {
        RowSizeSelector(rowKey = rowKey, focusRequester = focusRequester)
    }
}
