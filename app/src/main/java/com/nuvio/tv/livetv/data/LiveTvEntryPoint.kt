// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb. Canlı TV modu için alındı.
// startup/LiveTvStartup.kt içindeki giriş noktasının yalnızca Canlı TV'nin kullandığı kısmı.
package com.nuvio.tv.livetv.data

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface LiveTvEntryPoint {
    fun liveTvPreferences(): LiveTvPreferences
    fun profileManager(): com.nuvio.tv.core.profile.ProfileManager
    fun liveTvRecorder(): com.nuvio.tv.livetv.record.LiveTvRecorder
}
