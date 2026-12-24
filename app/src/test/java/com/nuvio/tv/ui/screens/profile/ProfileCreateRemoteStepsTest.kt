package com.nuvio.tv.ui.screens.profile

import androidx.lifecycle.viewModelScope
import com.nuvio.tv.MainDispatcherRule
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.core.sync.ProfileSyncService
import com.nuvio.tv.data.local.ProfileLockStateDataStore
import com.nuvio.tv.data.local.ThemeDataStore
import com.nuvio.tv.data.remote.supabase.ProfileBackgroundRepository
import com.nuvio.tv.data.repository.MemberAccessRepository
import com.nuvio.tv.domain.model.MemberAccess
import com.nuvio.tv.domain.model.UserProfile
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileCreateRemoteStepsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `a new profile reaches the account when its screen closes during the create`() =
        runTest(mainDispatcherRule.dispatcher) {
            val localCreateStarted = CompletableDeferred<Unit>()
            val finishLocalCreate = CompletableDeferred<Unit>()
            val profileManager = mockk<ProfileManager>(relaxed = true) {
                every { activeProfileId } returns MutableStateFlow(1)
                every { profiles } returns MutableStateFlow(listOf(UserProfile(1, "Profile 1", "#1E88E5")))
                coEvery { createProfile(any(), any(), any(), any(), any(), "account") } coAnswers {
                    localCreateStarted.complete(Unit)
                    finishLocalCreate.await()
                    UserProfile(2, "Test", "#1E88E5")
                }
            }
            val profileSyncService = mockk<ProfileSyncService>(relaxed = true) {
                every { accountId } returns "account"
                coEvery { pullProfileLockStates() } returns Result.success(emptyMap())
                coEvery { pushToRemote() } returns Result.success(Unit)
            }
            val viewModel = ProfileSelectionViewModel(
                profileManager, profileSyncService, mockk(relaxed = true), mockk(relaxed = true),
                mockk<ProfileBackgroundRepository>(relaxed = true) { every { catalog } returns MutableStateFlow(emptyList()) },
                mockk<MemberAccessRepository>(relaxed = true) { every { access } returns MutableStateFlow(MemberAccess.None) },
                mockk<ProfileLockStateDataStore>(relaxed = true) { every { pinEnabled } returns flowOf(emptyMap()) },
                mockk<ThemeDataStore>(relaxed = true) { every { observeThemeForProfile(any()) } returns flowOf(null) }
            )

            viewModel.createProfile(name = "Test", avatarColorHex = "#1E88E5")
            runCurrent()
            assertTrue("the local create is running", localCreateStarted.isCompleted)

            viewModel.viewModelScope.cancel()
            finishLocalCreate.complete(Unit)
            runCurrent()

            coVerify(exactly = 1) { profileSyncService.pushToRemote() }
        }
}
