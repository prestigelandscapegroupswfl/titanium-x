// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb. Canlı TV modu için alındı.
package com.nuvio.tv.livetv.ui

import androidx.compose.runtime.Composable
import com.nuvio.tv.livetv.model.LiveChannel

/**
 * Yedek kopyaların yayın kontrolü (NuvioPlusIPTV'de spor paketindeki probe) alınmadı.
 * Sonuç her zaman boştur; çağıran yerler değişmeden kalsın diye tip ve imza korunuyor.
 */
internal class FeedCheck private constructor()

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun stationChecks(
    viewModel: LiveTvViewModel, key: String?, feeds: List<LiveChannel>, showResults: Boolean = false
): Map<String, FeedCheck> = emptyMap()

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun FeedCheckStatusLine(check: FeedCheck, now: Long) = Unit
