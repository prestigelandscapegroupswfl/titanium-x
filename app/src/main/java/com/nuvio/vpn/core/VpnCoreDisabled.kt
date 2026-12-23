// NuvioPlusIPTV'nin VPN modülleri (vpn-android, vpn-core) alınmadı. Bu dosya Canlı TV kodunun
// kullandığı küçük kısmı "VPN kapalı" olarak karşılar: istekler doğrudan, ek yönlendirme olmadan gider.
// API adları NuvioPlusIPTV'den (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb.
@file:Suppress("UNUSED_PARAMETER", "unused")

package com.nuvio.vpn.core

enum class ProtectionMode { OFF, HTTP_ONLY, HTTP_HTTPS, APP_WIDE }

object StreamRoutePolicy {
    enum class Route { DIRECT, TUNNEL, BLOCK }
}
