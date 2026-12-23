// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb. Canlı TV modu için alındı.
// Takvim alınmadı: zil yalnızca imza olarak duruyor ve hiç gösterilmiyor.
package com.nuvio.tv.livetv.calendar

import androidx.compose.runtime.Composable
import com.nuvio.tv.livetv.model.EpgProgram
import com.nuvio.tv.livetv.model.LiveChannel

data class LiveBell(
    val on: Boolean,
    val label: String,
    val value: String,
    val isMovie: Boolean,
    val toggle: () -> Unit
)

/** Takvim olmadığı için zil yok. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun rememberLiveBell(program: EpgProgram?, channel: LiveChannel?): LiveBell? = null
