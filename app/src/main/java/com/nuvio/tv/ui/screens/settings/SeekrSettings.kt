package com.nuvio.tv.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.core.seekr.SeekrClient
import com.nuvio.tv.core.seekr.SeekrKeyCheck
import com.nuvio.tv.core.seekr.SeekrStore

/** Settings row for the Seekr key that turns on scene thumbnails while seeking. */
@Composable
internal fun SeekrSettingsRow() {
    val context = LocalContext.current
    remember(context) { SeekrStore.ensureLoaded(context) }
    val apiKey by SeekrStore.apiKey.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    SettingsActionRow(
        title = stringResource(R.string.seekr_title),
        subtitle = stringResource(R.string.seekr_subtitle),
        value = stringResource(if (apiKey != null) R.string.seekr_on else R.string.seekr_no_key),
        onClick = { showDialog = true }
    )

    if (showDialog) {
        ApiKeyDialog(
            texts = ApiKeyDialogTexts(
                title = stringResource(R.string.seekr_title),
                subtitle = stringResource(R.string.seekr_dialog_subtitle),
                placeholder = stringResource(R.string.seekr_placeholder),
                invalid = stringResource(R.string.seekr_invalid),
                unverified = stringResource(R.string.seekr_unverified),
                saved = stringResource(R.string.seekr_saved)
            ),
            currentValue = apiKey.orEmpty(),
            validate = { key ->
                when (SeekrClient.validate(key)) {
                    SeekrKeyCheck.VALID -> ApiKeyCheck.VALID
                    SeekrKeyCheck.INVALID -> ApiKeyCheck.INVALID
                    SeekrKeyCheck.UNKNOWN -> ApiKeyCheck.UNKNOWN
                }
            },
            onSave = { key -> SeekrStore.setApiKey(context, key) },
            onClear = { SeekrStore.setApiKey(context, null) },
            onDismiss = { showDialog = false }
        )
    }
}
