// NuvioPlusIPTV'nin VPN modülleri alınmadı; Canlı TV kodunun kullandığı kısım "VPN kapalı" olarak.
// API adları NuvioPlusIPTV'den (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb.
@file:Suppress("UNUSED_PARAMETER", "unused")

package com.nuvio.vpn.android

import com.nuvio.vpn.core.ProtectionMode
import com.nuvio.vpn.core.StreamRoutePolicy
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

object VpnHttpClient {
    fun wrap(baseline: OkHttpClient): OkHttpClient = baseline

    fun wrapForRefresh(baseline: OkHttpClient): OkHttpClient = baseline

    /** Yönlendirme (ör. Xtream yedek adresleri) VPN olmadan da ilk sırada çalışır. */
    fun wrapForRefresh(baseline: OkHttpClient, requestRouting: Interceptor): OkHttpClient =
        baseline.newBuilder().apply { interceptors().add(0, requestRouting) }.build()

    fun openConnection(address: URL): HttpURLConnection = address.openConnection() as HttpURLConnection

    /**
     * NuvioPlusIPTV burada [client]'ın kendi DNS ayarıyla bağlanan bir köprü kullanıyor (VPN
     * modülünün parçası). O köprü alınmadığı için sistemin bağlantısı kullanılır.
     */
    fun openConnectionWith(address: URL, client: OkHttpClient): HttpURLConnection = openConnection(address)
}

object VpnPlaybackProtection {
    @Volatile private var activeProfile = 0

    fun isOn(): Boolean = false
    fun reportLine(): String? = null
    fun activeUserProfile(): Int = activeProfile
    fun initializeActiveUserProfile(id: Int) { if (activeProfile <= 0) activeProfile = id }
    fun requireUniformHttpRouting(): String = "${ProtectionMode.OFF.name}:"
    fun setPlaybackActive(active: Boolean) = Unit
    fun beforeRequest(source: String) = Unit
    fun beforeRequest(source: String, cancelled: () -> Boolean) = Unit
    fun observeSettings(listener: () -> Unit): AutoCloseable = AutoCloseable { }
    fun playbackRoute(target: URI, mode: ProtectionMode): StreamRoutePolicy.Route = StreamRoutePolicy.Route.DIRECT
}
