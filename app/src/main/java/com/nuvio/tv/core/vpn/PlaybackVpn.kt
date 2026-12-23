// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb, core/vpn/PlaybackVpn.kt.
// NuvioTV fork: VPN alınmadı; Canlı TV doğrudan bağlanır, bu yüzden yalnızca geçiş katmanı kaldı.
package com.nuvio.tv.core.vpn

/** Without the VPN, a channel's requests go straight through [upstream] as they are. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun protectHttpFactory(
    upstream: androidx.media3.datasource.HttpDataSource.Factory,
    @Suppress("UNUSED_PARAMETER") headers: Map<String, String>,
    @Suppress("UNUSED_PARAMETER") userAgent: String,
): androidx.media3.datasource.HttpDataSource.Factory = upstream
