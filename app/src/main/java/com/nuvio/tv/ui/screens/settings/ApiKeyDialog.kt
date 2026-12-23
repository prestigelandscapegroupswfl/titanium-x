package com.nuvio.tv.ui.screens.settings

import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import com.nuvio.tv.core.qr.QrCodeGenerator
import com.nuvio.tv.core.server.DeviceIpAddress
import com.nuvio.tv.core.server.PhoneKeyServer
import kotlinx.coroutines.Dispatchers
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import com.nuvio.tv.ui.components.glass.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.launch

internal enum class ApiKeyCheck { VALID, INVALID, UNKNOWN }

internal data class ApiKeyDialogTexts(
    val title: String,
    val subtitle: String,
    val placeholder: String,
    val invalid: String,
    val unverified: String,
    val saved: String
)

/** Asks for a service's API key, typed here or sent from a phone, and checks it before saving. */
@Composable
internal fun ApiKeyDialog(
    texts: ApiKeyDialogTexts,
    currentValue: String,
    validate: suspend (String) -> ApiKeyCheck,
    onSave: suspend (String) -> Unit,
    onClear: suspend () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var value by remember(currentValue) { mutableStateOf(currentValue) }
    var checking by remember { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Down from the field goes to the phone button by hand: a plain focus move could leave the
    // dialog for the settings list behind it.
    val phoneButtonRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(10.dp)

    fun save(raw: String) {
        val key = raw.trim()
        if (key.isEmpty() || checking) return
        checking = true
        scope.launch {
            when (val result = validate(key)) {
                ApiKeyCheck.INVALID -> {
                    Toast.makeText(context, texts.invalid, Toast.LENGTH_SHORT).show()
                    checking = false
                }
                else -> {
                    onSave(key)
                    val message = if (result == ApiKeyCheck.VALID) texts.saved else texts.unverified
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }
        }
    }

    // Typing a long key with the remote is a chore: the phone can send it over the local network.
    var phoneMode by remember { mutableStateOf(false) }
    var phoneUrl by remember { mutableStateOf<String?>(null) }
    var phoneQr by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    val networkError = stringResource(R.string.error_network_required)
    val portError = stringResource(R.string.error_server_ports_unavailable)
    if (phoneMode) {
        DisposableEffect(Unit) {
            val ip = DeviceIpAddress.get(context)
            val server = if (ip == null) null else PhoneKeyServer.start(
                context = context,
                texts = PhoneKeyServer.Texts(texts.title, texts.subtitle, texts.placeholder),
                onKeyReceived = { key ->
                    scope.launch(Dispatchers.Main) {
                        value = key
                        save(key)
                    }
                }
            )
            when {
                ip == null -> phoneError = networkError
                server == null -> phoneError = portError
                else -> {
                    val url = "http://$ip:${server.listeningPort}"
                    phoneUrl = url
                    phoneQr = runCatching { QrCodeGenerator.generate(url, 420) }.getOrNull()
                    phoneError = null
                }
            }
            onDispose { server?.stop() }
        }
    }

    LaunchedEffect(Unit) { inputFocusRequester.requestFocus() }

    NuvioDialog(
        onDismiss = onDismiss,
        title = texts.title,
        subtitle = texts.subtitle,
        width = 700.dp
    ) {
        // While the code is shown the key comes from the phone: the field steps aside for room.
        if (!phoneMode) {
            Card(
                onClick = { inputFocusRequester.requestFocus() },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { inputFocused = it.isFocused || it.hasFocus },
                colors = CardDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundElevated,
                    focusedContainerColor = NuvioTheme.colors.BackgroundElevated
                ),
                border = CardDefaults.border(
                    border = Border(BorderStroke(NuvioTheme.spacing.hairline, NuvioTheme.colors.Border), shape = shape),
                    focusedBorder = Border(NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs), shape = shape)
                ),
                shape = CardDefaults.shape(shape),
                scale = CardDefaults.scale(focusedScale = 1f)
            ) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = NuvioTheme.spacing.md)) {
                    BasicTextField(
                        value = value,
                        onValueChange = { value = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(inputFocusRequester)
                            .onKeyEvent { event ->
                                event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER &&
                                    event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                            }
                            .onPreviewKeyEvent { event ->
                                val native = event.nativeKeyEvent
                                if (native.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                    if (native.action == KeyEvent.ACTION_DOWN) {
                                        keyboard?.hide()
                                        runCatching { phoneButtonRequester.requestFocus() }
                                    }
                                    true
                                } else false
                            },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = NuvioTheme.colors.TextPrimary),
                        cursorBrush = SolidColor(if (inputFocused) NuvioTheme.colors.Primary else Color.Transparent),
                        decorationBox = { inner ->
                            if (value.isBlank()) {
                                Text(
                                    text = texts.placeholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NuvioTheme.colors.TextTertiary
                                )
                            }
                            inner()
                        }
                    )
                }
            }
        }

        Button(
            onClick = { phoneMode = !phoneMode },
            modifier = Modifier.fillMaxWidth().focusRequester(phoneButtonRequester),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundElevated,
                contentColor = NuvioTheme.colors.TextPrimary
            )
        ) {
            Text(
                text = stringResource(if (phoneMode) R.string.seekr_phone_hide else R.string.seekr_phone_entry),
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }

        if (phoneMode) {
            // The dialog is narrow: the code, its address and one hint line, stacked and centred.
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                phoneQr?.takeIf { phoneError == null }?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.seekr_phone_entry),
                        modifier = Modifier
                            .size(118.dp)
                            .background(Color.White, RoundedCornerShape(8.dp))
                            .padding(5.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                phoneUrl?.takeIf { phoneError == null }?.let { url ->
                    Text(
                        text = url,
                        style = MaterialTheme.typography.labelLarge,
                        color = NuvioTheme.colors.TextPrimary,
                        maxLines = 1
                    )
                }
                Text(
                    text = phoneError ?: stringResource(R.string.seekr_phone_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = NuvioTheme.colors.TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            val buttonColors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundElevated,
                contentColor = NuvioTheme.colors.TextPrimary
            )
            Button(onClick = onDismiss, colors = buttonColors) {
                Text(stringResource(R.string.action_cancel))
            }
            Spacer(modifier = Modifier.width(NuvioTheme.spacing.sm))
            Button(
                onClick = {
                    scope.launch {
                        onClear()
                        onDismiss()
                    }
                },
                colors = buttonColors
            ) {
                Text(stringResource(R.string.seekr_clear))
            }
            Spacer(modifier = Modifier.width(NuvioTheme.spacing.sm))
            Button(
                enabled = !checking && value.isNotBlank(),
                onClick = { save(value) },
                colors = buttonColors
            ) {
                Text(stringResource(R.string.seekr_save))
            }
        }
    }
}
