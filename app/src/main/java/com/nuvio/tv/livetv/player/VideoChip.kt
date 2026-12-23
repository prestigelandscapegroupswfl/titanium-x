// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb. Canlı TV modu için alındı.
// multiview/MultiviewVideoWindows.kt içinden yalnızca çip algılaması (çoklu ekran özelliği alınmadı).
package com.nuvio.tv.livetv.player

import android.media.MediaCodecList
import android.os.Build

internal object VideoChip {
    private fun chipNamed(vararg names: String): Boolean {
        fun named(text: String?) = text != null && text.lowercase().let { t -> names.any { it in t } }
        if (Build.VERSION.SDK_INT >= 31 && named(Build.SOC_MANUFACTURER)) return true
        if (named(Build.HARDWARE) || named(Build.BOARD)) return true
        return try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { !it.isEncoder && named(it.name) }
        } catch (_: Exception) {
            false
        }
    }

    /** An Amlogic chip, whatever box it is in. */
    val isAmlogic: Boolean by lazy { chipNamed("amlogic") }
}
