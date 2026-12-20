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
package com.common.oops

import androidx.lifecycle.SavedStateHandle
import com.common.oops.MainActivityUiState.Loading
import com.common.oops.MainActivityUiState.Success
import com.common.oops.core.browser.testing.FakeBrowserController
import com.common.oops.core.data.test.browser.TestTabSessionSynchronizer
import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.data.test.repository.emptyUserData
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MainActivityViewModelTest {
    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var userDataRepository: TestUserDataRepository
    private lateinit var tabSessionSynchronizer: TestTabSessionSynchronizer
    private lateinit var viewModel: MainActivityViewModel

    @Before
    fun setup() {
        userDataRepository = TestUserDataRepository()
        tabSessionSynchronizer = TestTabSessionSynchronizer()
        viewModel = MainActivityViewModel(userDataRepository, tabSessionSynchronizer)
    }

    @Test
    fun stateIsLoadingWhileRestorationPendingAndBecomesSuccessWhenSubscribed() = runTest {
        tabSessionSynchronizer.setRestored(false)
        val pendingViewModel = MainActivityViewModel(userDataRepository, tabSessionSynchronizer)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            pendingViewModel.uiState.collect()
        }

        assertEquals(Loading, pendingViewModel.uiState.value)
        assertTrue(pendingViewModel.uiState.value.shouldKeepSplashScreen())

        tabSessionSynchronizer.setRestored(true)
        assertEquals(Success(emptyUserData), pendingViewModel.uiState.value)
        assertFalse(pendingViewModel.uiState.value.shouldKeepSplashScreen())
    }

    @Test
    fun stateIsSuccessWhenSubscribedAndRestoredAndUserDataReady() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        assertEquals(Success(emptyUserData), viewModel.uiState.value)
        assertFalse(viewModel.uiState.value.shouldKeepSplashScreen())
    }

    @Test
    fun stateIsSuccessWhenUserDataEmits() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val updatedData = emptyUserData.copy(
            themeBrand = ThemeBrand.ANDROID,
            darkThemeConfig = DarkThemeConfig.DARK,
            useDynamicColor = true,
        )
        userDataRepository.sendUserData(updatedData)

        val state = viewModel.uiState.value
        assertEquals(Success(updatedData), state)
        assertFalse(state.shouldKeepSplashScreen())
        assertTrue(state.shouldUseAndroidTheme)
        assertFalse(state.shouldDisableDynamicTheming)
        assertTrue(state.shouldUseDarkTheme(isSystemDarkTheme = false))
    }

    @Test
    fun splashStaysActiveUntilTabsAreRestored() = runTest {
        tabSessionSynchronizer.setRestored(false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        userDataRepository.sendUserData(emptyUserData)
        assertEquals(Loading, viewModel.uiState.value)
        assertTrue(viewModel.uiState.value.shouldKeepSplashScreen())

        tabSessionSynchronizer.setRestored(true)
        assertEquals(Success(emptyUserData), viewModel.uiState.value)
        assertFalse(viewModel.uiState.value.shouldKeepSplashScreen())
    }

    @Test
    fun pendingExternalUrlIsHeldAndConsumedAtomically() {
        assertNull(viewModel.pendingExternalUrl.value)
        assertNull(viewModel.consumePendingExternalUrl())

        viewModel.setPendingExternalUrl("https://example.com/welcome")
        assertEquals("https://example.com/welcome", viewModel.pendingExternalUrl.value)

        assertEquals("https://example.com/welcome", viewModel.consumePendingExternalUrl())
        assertNull(viewModel.pendingExternalUrl.value)
        assertNull(viewModel.consumePendingExternalUrl())
    }

    @Test
    fun pendingExternalUrlSurvivesSavedStateHandleRecreation() {
        val handle = SavedStateHandle()
        val firstVm = MainActivityViewModel(
            userDataRepository = userDataRepository,
            tabSessionSynchronizer = tabSessionSynchronizer,
            savedStateHandle = handle,
        )
        firstVm.setPendingExternalUrl("https://example.com/restored")

        val recreatedVm = MainActivityViewModel(
            userDataRepository = userDataRepository,
            tabSessionSynchronizer = tabSessionSynchronizer,
            savedStateHandle = handle,
        )
        assertEquals("https://example.com/restored", recreatedVm.pendingExternalUrl.value)
        assertEquals("https://example.com/restored", recreatedVm.consumePendingExternalUrl())
        assertNull(recreatedVm.pendingExternalUrl.value)
    }

    @Test
    fun privateScreenshotBlockingReactsToTabAndSurfaceVisibilityTransitions() = runTest {
        val browserController = FakeBrowserController()
        val vm = MainActivityViewModel(
            userDataRepository = userDataRepository,
            tabSessionSynchronizer = tabSessionSynchronizer,
            browserController = browserController,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.isPrivateScreenshotBlockingActive.collect()
        }

        userDataRepository.sendUserData(emptyUserData.copy(blockPrivateScreenshotsEnabled = true))
        assertFalse(vm.isPrivateScreenshotBlockingActive.value)

        // Entering a private tab activates blocking
        browserController.mutableActiveNavigationState.value = ActiveTabNavigationState(isPrivate = true)
        assertTrue(vm.isPrivateScreenshotBlockingActive.value)

        // Switching back to normal tab disables blocking unless private surface is visible
        browserController.mutableActiveNavigationState.value = ActiveTabNavigationState(isPrivate = false)
        assertFalse(vm.isPrivateScreenshotBlockingActive.value)

        // Opening private sheet or tabs sheet with private tabs activates blocking
        vm.setPrivateSurfaceRouteVisible(true)
        assertTrue(vm.isPrivateScreenshotBlockingActive.value)

        // Disabling setting turns blocking off even while private surface is visible
        userDataRepository.sendUserData(emptyUserData.copy(blockPrivateScreenshotsEnabled = false))
        assertFalse(vm.isPrivateScreenshotBlockingActive.value)
    }

    @Test
    fun `private screenshot blocking stays effective for private page and switcher and restores after toggling`() = runTest {
        val browserController = FakeBrowserController()
        val vm = MainActivityViewModel(
            userDataRepository = userDataRepository,
            tabSessionSynchronizer = tabSessionSynchronizer,
            browserController = browserController,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.isPrivateScreenshotBlockingActive.collect()
        }

        userDataRepository.sendUserData(emptyUserData.copy(blockPrivateScreenshotsEnabled = true))
        browserController.mutableActiveNavigationState.value = ActiveTabNavigationState(isPrivate = true)
        assertTrue(vm.isPrivateScreenshotBlockingActive.value)

        // Private tab switcher over a normal active tab remains blocked while private surface is visible.
        browserController.mutableActiveNavigationState.value = ActiveTabNavigationState(isPrivate = false)
        assertFalse(vm.isPrivateScreenshotBlockingActive.value)
        vm.setPrivateSurfaceRouteVisible(true)
        assertTrue(vm.isPrivateScreenshotBlockingActive.value)

        // Toggling off then on restores protection without weakening isolation.
        userDataRepository.sendUserData(emptyUserData.copy(blockPrivateScreenshotsEnabled = false))
        assertFalse(vm.isPrivateScreenshotBlockingActive.value)
        userDataRepository.sendUserData(emptyUserData.copy(blockPrivateScreenshotsEnabled = true))
        assertTrue(vm.isPrivateScreenshotBlockingActive.value)

        // With route no longer visible and normal page active, blocking is off again.
        vm.setPrivateSurfaceRouteVisible(false)
        assertFalse(vm.isPrivateScreenshotBlockingActive.value)

        assertTrue(
            MainActivityViewModel.shouldBlockPrivateScreenshots(
                blockEnabled = true,
                isPrivateTabActive = false,
                isPrivateRouteVisible = false,
            ) == false,
        )
    }
}
