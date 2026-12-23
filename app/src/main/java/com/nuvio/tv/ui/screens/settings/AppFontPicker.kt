@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.ui.components.glass.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.player.SubtitleFontStore
import com.nuvio.tv.domain.model.AppFont
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.screens.addon.QrCodeOverlay
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.getFontFamily

/**
 * App font picker: the built-in fonts plus fonts imported from a phone by QR code,
 * the same way (and from the same pool) as subtitle fonts.
 */
@Composable
internal fun AppFontPickerDialog(
    selectedFont: AppFont,
    customFontId: String?,
    onBuiltInSelected: (AppFont) -> Unit,
    onCustomSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: SubtitleFontsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val fonts by viewModel.fonts.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val lastImported by viewModel.lastImported.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    // A font uploaded from the phone becomes the app font right away.
    LaunchedEffect(lastImported) {
        lastImported?.let {
            viewModel.consumeLastImported()
            onCustomSelected(it.id)
        }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocusAfterFrames() }

    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.appearance_font_dialog_title),
        subtitle = stringResource(R.string.sub_font_import_desc),
        width = 560.dp,
        usePlatformDefaultWidth = false,
        suppressFirstKeyUp = false
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs),
            contentPadding = PaddingValues(vertical = NuvioTheme.spacing.xs)
        ) {
            items(AppFont.entries, key = { "app_${it.name}" }) { font ->
                val selected = customFontId == null && font == selectedFont
                FontOptionCard(
                    label = font.displayName,
                    family = getFontFamily(font),
                    selected = selected,
                    onClick = { onBuiltInSelected(font) },
                    modifier = if (selected || (customFontId != null && font == AppFont.entries.first())) {
                        Modifier.focusRequester(focusRequester)
                    } else {
                        Modifier
                    }
                )
            }
            items(fonts, key = { it.id }) { font ->
                val family = remember(font.id) {
                    SubtitleFontStore.get(context).typeface(font.id)?.let { FontFamily(it) }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                ) {
                    FontOptionCard(
                        label = font.name,
                        family = family,
                        selected = font.id == customFontId,
                        onClick = { onCustomSelected(font.id) },
                        modifier = Modifier.weight(1f)
                    )
                    FontActionCard(
                        icon = Icons.Outlined.Delete,
                        label = stringResource(R.string.sub_font_remove, font.name),
                        onClick = {
                            if (font.id == customFontId) onBuiltInSelected(selectedFont)
                            viewModel.removeFont(font)
                        }
                    )
                }
            }
            item(key = "import") {
                FontActionCard(
                    icon = Icons.Default.QrCode2,
                    label = stringResource(R.string.sub_font_import),
                    showLabel = true,
                    onClick = { viewModel.startImport(applyToSubtitles = false) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (importState.isActive) {
        Dialog(
            onDismissRequest = viewModel::stopImport,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            QrCodeOverlay(
                qrBitmap = importState.qrCodeBitmap,
                serverUrl = importState.serverUrl,
                instruction = importState.error ?: stringResource(R.string.sub_font_import_qr),
                onClose = viewModel::stopImport
            )
        }
    }
}

@Composable
private fun FontOptionCard(
    label: String,
    family: FontFamily?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.colors(
            containerColor = if (selected) NuvioTheme.colors.FocusBackground else Color.Transparent,
            focusedContainerColor = NuvioTheme.colors.FocusBackground
        ),
        shape = CardDefaults.shape(RoundedCornerShape(50)),
        scale = CardDefaults.scale(focusedScale = 1f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NuvioTheme.spacing.lg, vertical = NuvioTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Aa",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = family,
                color = NuvioTheme.colors.TextPrimary,
                modifier = Modifier.width(52.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = family,
                color = NuvioTheme.colors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Spacer(modifier = Modifier.width(NuvioTheme.spacing.md))
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = NuvioTheme.colors.Primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun FontActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = false
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = NuvioTheme.colors.FocusBackground
        ),
        shape = CardDefaults.shape(RoundedCornerShape(50)),
        scale = CardDefaults.scale(focusedScale = 1f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = NuvioTheme.spacing.lg, vertical = NuvioTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = NuvioTheme.colors.TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (showLabel) {
                Spacer(modifier = Modifier.width(NuvioTheme.spacing.md))
                Text(text = label, style = MaterialTheme.typography.bodyLarge, color = NuvioTheme.colors.TextPrimary)
            }
        }
    }
}
