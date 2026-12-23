package com.nuvio.tv.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.data.iptv.XtreamAccount
import com.nuvio.tv.data.iptv.XtreamAccountInfo
import com.nuvio.tv.data.iptv.XtreamException
import com.nuvio.tv.data.iptv.XtreamFailure
import com.nuvio.tv.data.iptv.IptvChannelPreferences
import com.nuvio.tv.data.iptv.IptvChannelChoices
import com.nuvio.tv.data.iptv.VodPosition
import com.nuvio.tv.data.iptv.VodStatus
import com.nuvio.tv.data.iptv.XtreamVodRepository
import com.nuvio.tv.data.iptv.XtreamRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IptvSignInState(
    val connecting: Boolean = false,
    val error: XtreamFailure? = null
)

data class IptvAccountStatus(
    val checking: Boolean = false,
    val info: XtreamAccountInfo? = null,
    val error: XtreamFailure? = null
)

@HiltViewModel
class IptvSettingsViewModel @Inject constructor(
    private val repository: XtreamRepository,
    private val channelChoices: IptvChannelPreferences,
    private val vod: XtreamVodRepository
) : ViewModel() {

    val vodStatus: StateFlow<VodStatus> = vod.status
    val choices: StateFlow<IptvChannelChoices> = channelChoices.choices

    fun setVodInStreams(on: Boolean) = channelChoices.setVodInStreams(on)

    /** First → after the first addon → last → first. */
    fun cycleVodPosition() {
        val next = when (channelChoices.choices.value.vodPosition) {
            VodPosition.FIRST -> VodPosition.AFTER_FIRST
            VodPosition.AFTER_FIRST -> VodPosition.LAST
            else -> VodPosition.FIRST
        }
        channelChoices.setVodPosition(next)
    }

    fun refreshVod() = vod.refreshNow()

    val accounts: StateFlow<List<XtreamAccount>> = repository.accounts

    private val _signIn = MutableStateFlow(IptvSignInState())
    val signIn: StateFlow<IptvSignInState> = _signIn.asStateFlow()

    /** Status of the login whose dialog is open. */
    private val _status = MutableStateFlow(IptvAccountStatus())
    val status: StateFlow<IptvAccountStatus> = _status.asStateFlow()

    fun resetSignIn() {
        _signIn.value = IptvSignInState()
    }

    fun connect(server: String, username: String, password: String, onConnected: () -> Unit) {
        if (_signIn.value.connecting) return
        _signIn.value = IptvSignInState(connecting = true)
        viewModelScope.launch {
            repository.addAccount(server, username, password)
                .onSuccess {
                    _signIn.value = IptvSignInState()
                    onConnected()
                }
                .onFailure { error -> _signIn.value = IptvSignInState(error = error.failure()) }
        }
    }

    fun checkStatus(accountId: String) {
        _status.value = IptvAccountStatus(checking = true)
        viewModelScope.launch {
            repository.accountInfo(accountId)
                .onSuccess { info -> _status.value = IptvAccountStatus(info = info) }
                .onFailure { error -> _status.value = IptvAccountStatus(error = error.failure()) }
        }
    }

    fun setEnabled(accountId: String, enabled: Boolean) {
        viewModelScope.launch { repository.setEnabled(accountId, enabled) }
    }

    fun rename(accountId: String, name: String) {
        viewModelScope.launch { repository.rename(accountId, name) }
    }

    fun setStreamFormat(accountId: String, format: String) {
        viewModelScope.launch { repository.setStreamFormat(accountId, format) }
    }

    fun remove(accountId: String) {
        viewModelScope.launch { repository.removeAccount(accountId) }
    }

    private fun Throwable.failure(): XtreamFailure =
        (this as? XtreamException)?.failure ?: XtreamFailure.UNREACHABLE
}
