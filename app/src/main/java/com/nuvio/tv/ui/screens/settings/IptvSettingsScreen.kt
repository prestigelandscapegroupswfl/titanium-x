@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import android.widget.Toast
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import com.nuvio.tv.core.qr.QrCodeGenerator
import com.nuvio.tv.core.server.DeviceIpAddress
import com.nuvio.tv.core.server.IptvAccountServer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.iptv.XtreamAccount
import com.nuvio.tv.data.iptv.XtreamFailure
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.screens.account.InputField
import com.nuvio.tv.ui.theme.NuvioTheme
import java.text.DateFormat
import java.util.Date

/** Opens Live TV's own settings page; provided by the navigation host. */
val LocalOpenLiveTvSettings = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun IptvSettingsContent(
    viewModel: IptvSettingsViewModel = hiltViewModel(),
    initialFocusRequester: FocusRequester? = null,
    /** Canlı TV'nin kendi ayarları (listeler, rehber, kanal seçenekleri). */
    onOpenLiveTvSettings: (() -> Unit)? = LocalOpenLiveTvSettings.current
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val vodStatus by viewModel.vodStatus.collectAsStateWithLifecycle()
    val channelChoices by viewModel.choices.collectAsStateWithLifecycle()
    var showSignIn by remember { mutableStateOf(false) }
    var openAccountId by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsDetailHeader(
            title = stringResource(R.string.iptv_title),
            subtitle = stringResource(R.string.iptv_settings_subtitle)
        )
        SettingsGroupCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val listState = rememberLazyListState()
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = NuvioTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(accounts, key = { _, item -> item.id }) { index, account ->
                        SettingsActionRow(
                            title = account.name,
                            subtitle = accountSummary(account),
                            value = if (account.enabled) null else stringResource(R.string.iptv_account_disabled),
                            leadingIcon = Icons.Default.LiveTv,
                            onClick = { openAccountId = account.id },
                            modifier = if (index == 0 && initialFocusRequester != null) {
                                Modifier.focusRequester(initialFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                    }
                    item(key = "iptv_add") {
                        SettingsActionRow(
                            title = stringResource(R.string.iptv_add_account),
                            subtitle = stringResource(R.string.iptv_add_account_subtitle),
                            leadingIcon = Icons.Default.Add,
                            onClick = { showSignIn = true },
                            modifier = if (accounts.isEmpty() && initialFocusRequester != null) {
                                Modifier.focusRequester(initialFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                    }
                    if (onOpenLiveTvSettings != null) {
                        item(key = "iptv_live_tv_settings") {
                            SettingsActionRow(
                                title = stringResource(R.string.iptv_settings_live_tv),
                                subtitle = stringResource(R.string.iptv_settings_playlists_tv_guide_and_channel_options),
                                leadingIcon = Icons.Default.LiveTv,
                                onClick = onOpenLiveTvSettings
                            )
                        }
                    }
                    if (accounts.any { it.enabled }) {
                        item(key = "iptv_vod_status") {
                            SettingsActionRow(
                                title = stringResource(R.string.iptv_vod_title),
                                subtitle = when {
                                    vodStatus.importing -> stringResource(R.string.iptv_vod_importing)
                                    vodStatus.failure != null && vodStatus.movies + vodStatus.series == 0 ->
                                        vodStatus.failure!!.message()
                                    vodStatus.lastUpdatedMs > 0L ->
                                        stringResource(R.string.iptv_vod_counts_short, vodStatus.movies, vodStatus.series) +
                                            " · " + updatedAtLabel(LocalContext.current, vodStatus.lastUpdatedMs)
                                    else -> stringResource(R.string.iptv_vod_counts, vodStatus.movies, vodStatus.series)
                                },
                                value = stringResource(R.string.iptv_vod_refresh),
                                leadingIcon = Icons.Default.Movie,
                                enabled = !vodStatus.importing,
                                onClick = { viewModel.refreshVod() }
                            )
                        }
                        item(key = "iptv_vod_in_streams") {
                            SettingsToggleRow(
                                title = stringResource(R.string.iptv_vod_in_streams),
                                subtitle = stringResource(R.string.iptv_vod_in_streams_subtitle),
                                checked = channelChoices.vodInStreams,
                                onToggle = { viewModel.setVodInStreams(!channelChoices.vodInStreams) }
                            )
                        }
                        if (channelChoices.vodInStreams) {
                            item(key = "iptv_vod_position") {
                                SettingsActionRow(
                                    title = stringResource(R.string.iptv_vod_position),
                                    subtitle = stringResource(R.string.iptv_vod_position_subtitle),
                                    value = stringResource(
                                        when (channelChoices.vodPosition) {
                                            com.nuvio.tv.data.iptv.VodPosition.AFTER_FIRST -> R.string.iptv_vod_position_after_first
                                            com.nuvio.tv.data.iptv.VodPosition.LAST -> R.string.iptv_vod_position_last
                                            else -> R.string.iptv_vod_position_first
                                        }
                                    ),
                                    onClick = { viewModel.cycleVodPosition() }
                                )
                            }
                        }
                    }
                }
                SettingsVerticalScrollIndicators(state = listState)
            }
        }
    }

    if (showSignIn) {
        IptvSignInDialog(
            viewModel = viewModel,
            onConnected = { showSignIn = false },
            onDismiss = { showSignIn = false }
        )
    }
    accounts.firstOrNull { it.id == openAccountId }?.let { account ->
        IptvAccountDialog(
            account = account,
            viewModel = viewModel,
            onDismiss = { openAccountId = null }
        )
    }
}

/** The provider's server (no login in it), or the last error. */
@Composable
private fun accountSummary(account: XtreamAccount): String {
    account.lastError?.let { name ->
        runCatching { XtreamFailure.valueOf(name) }.getOrNull()?.let { return it.message() }
    }
    return account.base()
}

@Composable
private fun IptvAccountDialog(
    account: XtreamAccount,
    viewModel: IptvSettingsViewModel,
    onDismiss: () -> Unit
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    LaunchedEffect(account.id) { viewModel.checkStatus(account.id) }
    // NuvioTV fork: hesap adı (kaynak listesinde “📡 Ad” olarak görünür). Bitti’ye basınca ya da pencere
    // kapanınca kaydedilir; boş bırakılırsa sunucunun adına döner.
    var name by remember(account.id) { mutableStateOf(account.name) }
    val saveName = { if (name.trim() != account.name) viewModel.rename(account.id, name) }
    val close = { saveName(); onDismiss() }

    NuvioDialog(
        onDismiss = close,
        title = account.name,
        subtitle = account.displayServer(),
        width = 640.dp
    ) {
        IptvField(label = stringResource(R.string.iptv_account_name)) {
            InputField(
                value = name,
                onValueChange = { name = it },
                placeholder = account.host(),
                imeAction = ImeAction.Done,
                onImeAction = { saveName() },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            text = stringResource(R.string.iptv_account_name_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = NuvioTheme.colors.TextSecondary
        )
        Text(
            text = "${stringResource(R.string.iptv_account_status)}: ${statusSubtitle(status)}",
            style = MaterialTheme.typography.bodySmall,
            color = if (status.error != null) NuvioTheme.colors.Error else NuvioTheme.colors.TextSecondary
        )
        SettingsToggleRow(
            title = stringResource(R.string.iptv_enabled),
            subtitle = stringResource(R.string.iptv_enabled_subtitle),
            checked = account.enabled,
            onToggle = { viewModel.setEnabled(account.id, !account.enabled) }
        )
        IptvField(label = stringResource(R.string.iptv_stream_format)) {
            SettingsDialogActionRow(horizontalAlignment = Alignment.Start) {
                listOf(
                    "auto" to stringResource(R.string.iptv_stream_format_auto),
                    "ts" to "TS",
                    "m3u8" to "HLS"
                ).forEach { (value, label) ->
                    SettingsDialogActionButton(
                        text = if (account.streamFormat == value) "✓ $label" else label,
                        onClick = { viewModel.setStreamFormat(account.id, value) },
                        primary = account.streamFormat == value
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.iptv_stream_format_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = NuvioTheme.colors.TextSecondary
        )
        SettingsDialogActionRow {
            SettingsDialogActionButton(
                text = stringResource(R.string.iptv_sign_out),
                onClick = {
                    viewModel.remove(account.id)
                    onDismiss()
                }
            )
            SettingsDialogActionButton(
                text = stringResource(R.string.action_close),
                onClick = close,
                primary = true
            )
        }
    }
}

@Composable
private fun statusSubtitle(status: IptvAccountStatus): String {
    if (status.checking) return stringResource(R.string.iptv_status_checking)
    status.error?.let { return it.message() }
    val info = status.info ?: return stringResource(R.string.iptv_status_checking)
    val expiry = info.expiresAtEpochSec?.takeIf { it > 0 }?.let {
        stringResource(R.string.iptv_expires, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it * 1000)))
    } ?: stringResource(R.string.iptv_no_expiry)
    val connections = info.maxConnections?.let { stringResource(R.string.iptv_max_connections, it) }
    return listOfNotNull(expiry, connections).joinToString(" · ")
}

@Composable
private fun IptvSignInDialog(
    viewModel: IptvSettingsViewModel,
    onConnected: () -> Unit,
    onDismiss: () -> Unit
) {
    val state by viewModel.signIn.collectAsStateWithLifecycle()
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    // A pasted get.php link carries the login itself.
    val linkHasLogin = XtreamAccount.credentialsFromLink(server) != null
    val canConnect = !state.connecting && server.isNotBlank() &&
        (linkHasLogin || (username.isNotBlank() && password.isNotEmpty()))
    val connect = {
        if (canConnect) {
            viewModel.connect(server, username, password) {
                password = ""
                onConnected()
            }
        }
    }

    LaunchedEffect(Unit) { viewModel.resetSignIn() }

    // Typing a server address and password with the remote is a chore: a phone on the same
    // network can send them. What arrives fills the fields and connects right away.
    val context = LocalContext.current
    var phoneMode by remember { mutableStateOf(false) }
    var phoneUrl by remember { mutableStateOf<String?>(null) }
    var phoneQr by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    val networkError = stringResource(R.string.error_network_required)
    val portError = stringResource(R.string.error_server_ports_unavailable)
    if (phoneMode) {
        DisposableEffect(Unit) {
            val ip = DeviceIpAddress.get(context)
            val phoneServer = if (ip == null) null else IptvAccountServer.start(context, onReceived = { s, u, p ->
                mainHandler.post {
                    server = s
                    username = u
                    password = p
                    phoneMode = false
                    viewModel.connect(s, u, p) {
                        password = ""
                        onConnected()
                    }
                }
            })
            when {
                ip == null -> phoneError = networkError
                phoneServer == null -> phoneError = portError
                else -> {
                    val url = "http://$ip:${phoneServer.listeningPort}${phoneServer.path}"
                    phoneUrl = url
                    phoneQr = runCatching { QrCodeGenerator.generate(url, 420) }.getOrNull()
                    phoneError = null
                }
            }
            onDispose {
                phoneServer?.stop()
                phoneUrl = null
                phoneQr = null
            }
        }
    }

    NuvioDialog(
        onDismiss = { if (!state.connecting) onDismiss() },
        title = stringResource(R.string.iptv_sign_in_title),
        subtitle = stringResource(R.string.iptv_sign_in_subtitle),
        width = 640.dp
    ) {
        if (!phoneMode) {
        IptvField(label = stringResource(R.string.servers_address)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                InputField(
                    value = server,
                    onValueChange = { server = it },
                    placeholder = stringResource(R.string.iptv_address_hint),
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Text(
            text = stringResource(R.string.iptv_link_hint),
            style = MaterialTheme.typography.labelSmall,
            color = NuvioTheme.colors.TextSecondary
        )
        IptvField(label = stringResource(R.string.servers_username)) {
            InputField(
                value = username,
                onValueChange = { username = it },
                placeholder = stringResource(R.string.servers_username),
                imeAction = ImeAction.Next,
                modifier = Modifier.fillMaxWidth()
            )
        }
        IptvField(label = stringResource(R.string.servers_password)) {
            InputField(
                value = password,
                onValueChange = { password = it },
                placeholder = stringResource(R.string.servers_password),
                keyboardType = KeyboardType.Password,
                isPassword = true,
                imeAction = ImeAction.Done,
                onImeAction = connect,
                modifier = Modifier.fillMaxWidth()
            )
        }
        }

        Button(
            onClick = { phoneMode = !phoneMode },
            enabled = !state.connecting,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundElevated,
                contentColor = NuvioTheme.colors.TextPrimary
            )
        ) {
            Text(
                text = stringResource(if (phoneMode) R.string.seekr_phone_hide else R.string.seekr_phone_entry),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }

        if (phoneMode) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                phoneQr?.takeIf { phoneError == null }?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.seekr_phone_entry),
                        modifier = Modifier
                            .size(150.dp)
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
                    text = phoneError ?: stringResource(R.string.iptv_phone_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = NuvioTheme.colors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        state.error?.let { failure ->
            Text(
                text = failure.message(),
                style = MaterialTheme.typography.bodySmall,
                color = NuvioTheme.colors.Error
            )
        }
        SettingsDialogActionRow {
            SettingsDialogActionButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
                enabled = !state.connecting
            )
            SettingsDialogActionButton(
                text = stringResource(if (state.connecting) R.string.servers_connecting else R.string.servers_connect),
                onClick = connect,
                primary = true,
                enabled = canConnect
            )
        }
    }
}

@Composable
private fun IptvField(label: String, field: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NuvioTheme.colors.TextSecondary
        )
        field()
    }
}

@Composable
internal fun XtreamFailure.message(): String = when (this) {
    XtreamFailure.AUTH_FAILED -> stringResource(R.string.iptv_error_auth)
    XtreamFailure.EXPIRED -> stringResource(R.string.iptv_error_expired)
    XtreamFailure.UNREACHABLE -> stringResource(R.string.iptv_error_unreachable)
    XtreamFailure.BAD_RESPONSE -> stringResource(R.string.iptv_error_bad_response)
    XtreamFailure.INACTIVE -> stringResource(R.string.iptv_error_inactive)
    XtreamFailure.REFUSED -> stringResource(R.string.iptv_error_refused)
    XtreamFailure.NO_CHANNELS -> stringResource(R.string.iptv_error_no_channels)
}

private val mainHandler = Handler(Looper.getMainLooper())

/** The server without scheme, e.g. "example.com:8080"; the username stays off screen. */
private fun XtreamAccount.displayServer(): String = base().substringAfter("://")
