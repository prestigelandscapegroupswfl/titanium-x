package com.nuvio.tv.livetv.backup

import android.content.Context
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.livetv.data.LiveTvPreferences
import com.nuvio.tv.livetv.model.EpgSource
import com.nuvio.tv.livetv.model.LiveTvSettings
import com.nuvio.tv.livetv.model.PlaylistSource
import io.mockk.every
import io.mockk.mockk
import java.lang.reflect.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** A backup restored on an empty TV must give back the setup it was made from. */
class LiveTvBackupRoundTripTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun newTv(): LiveTvPreferences {
        val dir = folder.newFolder()
        val context = mockk<Context>(relaxed = true)
        every { context.applicationContext } returns context
        every { context.filesDir } returns dir
        val profiles = mockk<ProfileManager>(relaxed = true)
        every { profiles.activeProfileId } returns MutableStateFlow(1)
        every { profiles.activeProfileReady } returns MutableStateFlow(true)
        every { profiles.activeProfile } returns null
        return LiveTvPreferences(context, profiles)
    }

    /** Through the real file format, as a phone would carry it. */
    private suspend fun LiveTvPreferences.backUpTo(other: LiveTvPreferences): Set<String> {
        val bytes = LiveTvBackupFile.encode(JSONObject().put(LiveTvBackupFile.KEY_LIVE_TV, exportForBackup()))
        val read = LiveTvBackupFile.decode(bytes)
        assertNotNull("the app must read its own file", read)
        return other.importFromBackup(read!!.data.getJSONObject(LiveTvBackupFile.KEY_LIVE_TV))
    }

    private fun fields(settings: LiveTvSettings): Map<String, Any?> = LiveTvSettings::class.java.declaredFields
        .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
        .associate { it.isAccessible = true; it.name to it.get(settings) }

    /** Every on/off setting the other way round, so one that a backup drops falls back and shows. */
    private fun flipSwitches(settings: LiveTvSettings): LiveTvSettings = settings.copy().also { copy ->
        LiveTvSettings::class.java.declaredFields
            .filter { !Modifier.isStatic(it.modifiers) && it.type == Boolean::class.javaPrimitiveType }
            .forEach { it.isAccessible = true; it.setBoolean(copy, !it.getBoolean(copy)) }
    }

    @Test
    fun settingsComeBack() = runBlocking {
        val from = newTv()
        val to = newTv()
        val untouched = fields(to.currentSettings())
        from.updateSettings {
            flipSwitches(it).copy(
                infoBannerSeconds = 9, epgPastHours = 48, epgFutureDays = 5, clockOpacity = 55,
                parentalPin = "0420", nameRemovals = "TR:\n|HD|", searchOrder = "catalog,live,ondemand",
                homeRowTitle = "Türkçe başlık ğüşiöç İı", homeRowLimit = 12, backupSourceOrder = "b,a"
            )
        }
        val saved = fields(from.currentSettings())
        val changed = saved.keys.filter { saved[it] != untouched[it] }
        assertTrue("too few settings changed for a useful check: $changed", changed.size > 60)

        from.backUpTo(to)
        val restored = fields(to.currentSettings())
        assertEquals(emptyList<String>(), saved.keys.filter { saved[it] != restored[it] && it !in KEPT_PER_TV })
        // These depend on the TV: a backup from another one must not change them.
        assertEquals(emptyList<String>(), KEPT_PER_TV.filter { restored[it] != untouched[it] })
    }

    @Test
    fun playlistsAndGuidesComeBackWithoutDownloadStatus() = runBlocking {
        val from = newTv()
        val to = newTv()
        val playlist = PlaylistSource(
            id = PLAYLIST, name = "Örnek Liste", url = "http://example.test/get.php?a=1&b=2", enabled = false,
            userAgent = "Player/1.0", useEmbeddedEpg = false, xtreamServer = "http://example.test:8080",
            xtreamUsername = "user", xtreamPassword = "p\"a\\ss ğ", importVod = false, streamFormat = "ts",
            catchupTimezone = "Europe/Istanbul"
        )
        val guide = EpgSource(id = "guide-1", name = "Rehber", url = "http://example.test/epg.xml", shiftMinutes = -90, userAgent = "X")
        from.updatePlaylists { listOf(playlist.copy(lastUpdatedMs = 5L, lastError = "timeout", channelCount = 700)) }
        from.updateEpgSources { listOf(guide.copy(lastUpdatedMs = 5L, lastError = "timeout", programCount = 900)) }

        assertEquals(setOf(PLAYLIST), from.backUpTo(to))
        assertEquals(listOf(playlist), to.currentPlaylists())
        assertEquals(listOf(guide), to.currentEpgSources())
    }

    @Test
    fun channelChoicesComeBack() = runBlocking {
        val from = newTv()
        val to = newTv()
        val a = "$PLAYLIST|trt1"
        val b = "$PLAYLIST|show"
        val group = from.createCustomGroup("Akşam")
        from.addToCustomGroup(group, a)
        from.setFavoritesOrder(listOf(b, a))
        from.setChannelName(a, "TRT 1 İstanbul")
        from.setChannelNumber(b, 42)
        from.setChannelLogo(b, "http://example.test/logo.png")
        from.setGroupName("$PLAYLIST::Ulusal", "Ulusal Kanallar")
        from.setGroupLocked("$PLAYLIST::Yetişkin", true)
        from.setChannelOrder("$PLAYLIST::Ulusal", listOf(b, a))
        val saved = from.userState.first()
        assertEquals("TRT 1 İstanbul", saved.channelNames[a])
        assertEquals(1, saved.customGroups.single().channelKeys.size)

        from.backUpTo(to)
        assertEquals(saved, to.userState.first())
    }

    @Test
    fun restoringReplacesTheOldSetup() = runBlocking {
        val from = newTv()
        val to = newTv()
        from.updatePlaylists { listOf(PlaylistSource(PLAYLIST, "Yeni", "http://example.test/new.m3u")) }
        to.updatePlaylists { listOf(PlaylistSource("old", "Eski", "http://example.test/old.m3u")) }
        to.setChannelName("old|x", "Eski ad")
        from.backUpTo(to)
        assertEquals(listOf("Yeni"), to.currentPlaylists().map { it.name })
        assertEquals(emptyMap<String, String>(), to.userState.first().channelNames)
    }

    @Test
    fun otherFilesAreRefused() {
        assertNull(LiveTvBackupFile.decode("not json".toByteArray()))
        assertNull(LiveTvBackupFile.decode("""{"format":"something-else","version":1,"data":{"liveTv":{}}}""".toByteArray()))
        val ours = JSONObject(String(LiveTvBackupFile.encode(JSONObject().put(LiveTvBackupFile.KEY_LIVE_TV, JSONObject())), Charsets.UTF_8))
        assertNotNull(LiveTvBackupFile.decode(ours.toString().toByteArray()))
        assertNull("a newer app's file", LiveTvBackupFile.decode(ours.put("version", 99).toString().toByteArray()))
    }

    private companion object {
        const val PLAYLIST = "11111111-2222-3333-4444-555555555555"
        /** LiveTvPreferences.SYNC_EXCLUDED, as settings. */
        val KEPT_PER_TV = setOf(
            "developerTools", "recordingStorage", "detectCommercials", "recordingOptimization",
            "audioPassthrough", "bufferSize", "adaptiveLiveBufferEnabled", "frameRateMode", "aspectMode"
        )
    }
}
