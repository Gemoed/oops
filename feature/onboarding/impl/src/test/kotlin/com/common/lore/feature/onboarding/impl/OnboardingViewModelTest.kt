/*
 * Copyright 2026 Lore Project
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
package com.common.lore.feature.onboarding.impl

import android.view.View
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.browser.EphemeralBrowserSessionHost
import com.common.lore.core.data.test.platform.FakeDefaultBrowserStatusChecker
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var userDataRepository: TestUserDataRepository
    private lateinit var defaultBrowserChecker: FakeDefaultBrowserStatusChecker
    private lateinit var ephemeralBrowserHost: FakeEphemeralBrowserSessionHost
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setup() {
        userDataRepository = TestUserDataRepository()
        defaultBrowserChecker = FakeDefaultBrowserStatusChecker()
        ephemeralBrowserHost = FakeEphemeralBrowserSessionHost()
        viewModel = OnboardingViewModel(
            userDataRepository = userDataRepository,
            defaultBrowserChecker = defaultBrowserChecker,
            ephemeralBrowserHost = ephemeralBrowserHost,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `step progression and backward navigation stay within bounds`() {
        assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.currentStep)
        assertFalse(viewModel.onNavigateBackStep())

        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.HIGHLIGHTS, viewModel.uiState.value.currentStep)

        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.BANGS_SHOWCASE, viewModel.uiState.value.currentStep)
        assertFalse(viewModel.uiState.value.isPrimaryCtaEnabled)

        // Cannot advance past BANGS_SHOWCASE until a !bang sample is tried
        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.BANGS_SHOWCASE, viewModel.uiState.value.currentStep)

        viewModel.onSelectDemoBang(OnboardingDemoCatalog.samples.first())
        assertTrue(viewModel.uiState.value.isPrimaryCtaEnabled)

        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.BLOCK_ADS, viewModel.uiState.value.currentStep)
        assertTrue(viewModel.uiState.value.isPrimaryCtaEnabled)

        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.SET_DEFAULT, viewModel.uiState.value.currentStep)

        // Advancing past Step 5 clamps safely
        viewModel.onAdvanceStep()
        assertEquals(OnboardingStep.SET_DEFAULT, viewModel.uiState.value.currentStep)

        assertTrue(viewModel.onNavigateBackStep())
        assertEquals(OnboardingStep.BLOCK_ADS, viewModel.uiState.value.currentStep)
    }

    @Test
    fun `step 3 demo bang selection and step 4 ad block switch update state and preferences`() = runTest {
        val sample = OnboardingDemoCatalog.samples.first()
        viewModel.onSelectDemoBang(sample)
        assertEquals(sample, viewModel.uiState.value.selectedDemoBang)
        assertTrue(ephemeralBrowserHost.loadedUrls.last().startsWith("https://en.wikipedia.org/"))

        viewModel.onSelectDemoBang(null)
        assertNull(viewModel.uiState.value.selectedDemoBang)
        assertEquals(1, ephemeralBrowserHost.closeCount)

        viewModel.onToggleBlockAds(false)
        assertFalse(viewModel.uiState.value.blockAdsEnabled)
        var userData = userDataRepository.userData.first()
        assertEquals(TrackingProtectionLevel.OFF, userData.trackingProtectionLevel)
        assertEquals(CookieBannerMode.DISABLED, userData.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.DISABLED, userData.cookieBannerModePrivate)

        viewModel.onToggleBlockAds(true)
        assertTrue(viewModel.uiState.value.blockAdsEnabled)
        userData = userDataRepository.userData.first()
        assertEquals(TrackingProtectionLevel.STRICT, userData.trackingProtectionLevel)
        assertEquals(CookieBannerMode.REJECT_ALL, userData.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.REJECT_ALL, userData.cookieBannerModePrivate)
    }

    @Test
    fun `set default launches prompt, remains on step 5 if cancelled, and completes when granted`() = runTest {
        viewModel.onStepSelected(OnboardingStep.SET_DEFAULT)
        var launchedCount = 0

        viewModel.onSetDefaultClicked { launchedCount++ }
        assertEquals(1, launchedCount)
        assertFalse(userDataRepository.userData.first().hasCompletedOnboarding)

        // Cancelled / user chose another browser
        defaultBrowserChecker.isDefault = false
        viewModel.onDefaultBrowserPromptReturned()
        assertFalse(userDataRepository.userData.first().hasCompletedOnboarding)
        assertEquals(OnboardingStep.SET_DEFAULT, viewModel.uiState.value.currentStep)

        // Retry and grant default role
        viewModel.onSetDefaultClicked { launchedCount++ }
        assertEquals(2, launchedCount)
        defaultBrowserChecker.isDefault = true
        viewModel.onDefaultBrowserPromptReturned()
        assertTrue(userDataRepository.userData.first().hasCompletedOnboarding)
    }

    @Test
    fun `skip onboarding marks completion immediately`() = runTest {
        viewModel.onStepSelected(OnboardingStep.SET_DEFAULT)
        viewModel.onSkipOnboarding()
        assertTrue(userDataRepository.userData.first().hasCompletedOnboarding)
        assertTrue(ephemeralBrowserHost.closeCount >= 1)
    }
}

private class FakeEphemeralBrowserSessionHost : EphemeralBrowserSessionHost {
    val loadedUrls = mutableListOf<String>()
    var reloadCount = 0
    var closeCount = 0

    override val surfaceHost: BrowserSurfaceHost = object : BrowserSurfaceHost {
        override fun attachView(view: View, selectedTabId: String?) = Unit
    }
    override val navigationState: StateFlow<ActiveTabNavigationState> = MutableStateFlow(ActiveTabNavigationState())
    override val progressState: StateFlow<ActiveTabProgressState> = MutableStateFlow(ActiveTabProgressState())

    override fun loadUrl(url: String) {
        loadedUrls += url
    }

    override fun reload() {
        reloadCount++
    }

    override fun goBack() = Unit

    override fun close() {
        closeCount++
    }
}
