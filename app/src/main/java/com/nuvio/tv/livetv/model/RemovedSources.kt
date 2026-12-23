// NuvioPlusIPTV uyarlaması: alınmayan spor paketinin kaynak kimlikleri.
package com.nuvio.tv.livetv.model

/**
 * NuvioPlusIPTV'de spor videoları ve spor eklentisi kanalları bu kaynak kimlikleriyle gelir.
 * Spor paketi alınmadı; bizde hiçbir kanal bu kimlikleri taşımaz. Karşılaştırmalar
 * değişmeden kalsın diye yalnızca değerler burada tutuluyor.
 */
internal object RemovedSources {
    const val SPORTS_VIDEO = "sports:video"
    const val SPORTS_ADDON = "addon:sports"
}
