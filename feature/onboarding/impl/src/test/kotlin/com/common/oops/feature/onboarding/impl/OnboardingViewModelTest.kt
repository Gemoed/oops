/*
 * Copyright 2026 Oops Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.common.oops.feature.onboarding.impl

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.data.test.platform.FakeDefaultBrowserStatusChecker
import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.domain.ApplyOnboardingProtectionPreferenceUseCase
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OnboardingViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var delegateRepository: TestUserDataRepository
    private lateinit var spyRepository: SpyUserDataRepository
    private lateinit var defaultBrowserChecker: FakeDefaultBrowserStatusChecker
    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setup() {
        delegateRepository = TestUserDataRepository()
        spyRepository = SpyUserDataRepository(delegateRepository)
        defaultBrowserChecker = FakeDefaultBrowserStatusChecker()
        savedStateHandle = SavedStateHandle()
        viewModel = createViewModel(savedStateHandle)
    }

    private fun createViewModel(handle: SavedStateHandle): OnboardingViewModel = OnboardingViewModel(
        savedStateHandle = handle,
        userDataRepository = spyRepository,
        applyOnboardingProtectionPreference = ApplyOnboardingProtectionPreferenceUseCase(spyRepository),
        defaultBrowserChecker = defaultBrowserChecker,
        ioDispatcher = UnconfinedTestDispatcher(),
    )

    @Test
    fun `step progression and backward navigation stay within bounds`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val initialState = assertIs<OnboardingUiState.Ready>(viewModel.uiState.value)
        assertEquals(OnboardingStep.WELCOME, initialState.currentStep)
        assertFalse(initialState.isBackNavigationEnabled)
        assertFalse(viewModel.onNavigateBackStep())

        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.HIGHLIGHTS, assertIs<OnboardingUiState.Ready>(viewModel.uiState.value).currentStep)

        viewModel.onAdvanceStep()
        val blockAdsState = assertIs<OnboardingUiState.Ready>(viewModel.uiState.value)
        assertEquals(OnboardingStep.BLOCK_ADS, blockAdsState.currentStep)
        assertTrue(blockAdsState.isPrimaryCtaEnabled)

        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.SET_DEFAULT, assertIs<OnboardingUiState.Ready>(viewModel.uiState.value).currentStep)

        // Advancing past Step 4 clamps safely
        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.SET_DEFAULT, assertIs<OnboardingUiState.Ready>(viewModel.uiState.value).currentStep)

        assertTrue(viewModel.onNavigateBackStep())
        assertEquals(OnboardingStep.BLOCK_ADS, assertIs<OnboardingUiState.Ready>(viewModel.uiState.value).currentStep)
    }

    @Test
    fun `savedStateHandle preserves step and ad-block choice across process recreation`() = runTest {
        viewModel.onStepSelected(OnboardingStep.BLOCK_ADS)
        viewModel.onToggleBlockAds(false)

        val recreated = createViewModel(savedStateHandle)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            recreated.uiState.collect()
        }

        val restoredState = assertIs<OnboardingUiState.Ready>(recreated.uiState.value)
        assertEquals(OnboardingStep.BLOCK_ADS, restoredState.currentStep)
        assertFalse(restoredState.blockAdsEnabled)
    }

    @Test
    fun `ad block toggle defers writes until completion and skips when matching default`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        // Toggle OFF and back ON before completing: zero DataStore writes occur mid-flow
        viewModel.onToggleBlockAds(false)
        assertFalse(assertIs<OnboardingUiState.Ready>(viewModel.uiState.value).blockAdsEnabled)
        assertEquals(0, spyRepository.trackingProtectionWrites)
        assertEquals(0, spyRepository.cookieBannerWrites)

        viewModel.onToggleBlockAds(true)
        assertTrue(assertIs<OnboardingUiState.Ready>(viewModel.uiState.value).blockAdsEnabled)
        assertEquals(0, spyRepository.trackingProtectionWrites)

        // Skip with default ON -> skips redundant tracking/cookie writes
        viewModel.onSkipOnboarding()
        assertTrue(delegateRepository.userData.first().hasCompletedOnboarding)
        assertEquals(0, spyRepository.trackingProtectionWrites)
        assertEquals(0, spyRepository.cookieBannerWrites)
    }

    @Test
    fun `toggling ad block off commits OFF and DISABLED atomically on completion`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onToggleBlockAds(false)
        assertEquals(0, spyRepository.trackingProtectionWrites)

        viewModel.onSkipOnboarding()
        val updated = delegateRepository.userData.first()
        assertTrue(updated.hasCompletedOnboarding)
        assertEquals(TrackingProtectionLevel.OFF, updated.trackingProtectionLevel)
        assertEquals(CookieBannerMode.DISABLED, updated.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.DISABLED, updated.cookieBannerModePrivate)
        assertEquals(1, spyRepository.trackingProtectionWrites)
        assertEquals(1, spyRepository.cookieBannerWrites)
    }

    @Test
    fun `set default completes immediately when already default without launching prompt`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        defaultBrowserChecker.isDefault = true
        viewModel.onStepSelected(OnboardingStep.SET_DEFAULT)

        viewModel.effects.test {
            viewModel.onSetDefaultClicked()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        val userData = delegateRepository.userData.first()
        assertTrue(userData.hasCompletedOnboarding)
        assertEquals(0, userData.defaultBrowserPromptAttempts)
    }

    @Test
    fun `two declined role prompts trigger settings fallback on third attempt`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        viewModel.onStepSelected(OnboardingStep.SET_DEFAULT)

        viewModel.effects.test {
            // Attempt 1 -> RoleManager
            viewModel.onSetDefaultClicked()
            assertEquals(OnboardingEffect.LaunchDefaultBrowserPrompt(useRolePrompt = true), awaitItem())
            assertEquals(1, delegateRepository.userData.first().defaultBrowserPromptAttempts)
            viewModel.onDefaultBrowserPromptReturned()
            assertFalse(delegateRepository.userData.first().hasCompletedOnboarding)

            // Attempt 2 -> RoleManager
            viewModel.onSetDefaultClicked()
            assertEquals(OnboardingEffect.LaunchDefaultBrowserPrompt(useRolePrompt = true), awaitItem())
            assertEquals(2, delegateRepository.userData.first().defaultBrowserPromptAttempts)
            viewModel.onDefaultBrowserPromptReturned()
            assertFalse(delegateRepository.userData.first().hasCompletedOnboarding)

            // Attempt 3 -> Settings fallback (count stays at 2)
            viewModel.onSetDefaultClicked()
            assertEquals(OnboardingEffect.LaunchDefaultBrowserPrompt(useRolePrompt = false), awaitItem())
            assertEquals(2, delegateRepository.userData.first().defaultBrowserPromptAttempts)

            // Granting in Settings completes on resume/return
            defaultBrowserChecker.isDefault = true
            viewModel.onRefreshDefaultBrowserStatus()
            assertTrue(delegateRepository.userData.first().hasCompletedOnboarding)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `completion is idempotent and locks back navigation`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        viewModel.onStepSelected(OnboardingStep.SET_DEFAULT)

        viewModel.onSkipOnboarding()
        viewModel.onSkipOnboarding()

        val state = assertIs<OnboardingUiState.Ready>(viewModel.uiState.value)
        assertTrue(state.isCompleting)
        assertFalse(state.isBackNavigationEnabled)
        assertFalse(viewModel.onNavigateBackStep())
        assertEquals(1, spyRepository.completionWrites)
    }

    private class SpyUserDataRepository(
        private val delegate: TestUserDataRepository,
    ) : UserDataRepository by delegate {
        var trackingProtectionWrites: Int = 0
        var cookieBannerWrites: Int = 0
        var completionWrites: Int = 0

        override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
            trackingProtectionWrites++
            delegate.setTrackingProtectionLevel(level)
        }

        override suspend fun setCookieBannerModes(
            normalMode: CookieBannerMode,
            privateMode: CookieBannerMode,
        ) {
            cookieBannerWrites++
            delegate.setCookieBannerModes(normalMode, privateMode)
        }

        override suspend fun setHasCompletedOnboarding(completed: Boolean) {
            completionWrites++
            delegate.setHasCompletedOnboarding(completed)
        }
    }
}
