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
package com.common.lore.feature.settings.impl

import android.content.Intent
import app.cash.turbine.test
import com.common.lore.core.data.platform.DefaultBrowserStatusChecker
import com.common.lore.core.data.test.browser.TestBrowsingDataCleanupPort
import com.common.lore.core.data.test.repository.TestHistoryRepository
import com.common.lore.core.data.test.repository.TestRecentSearchRepository
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.domain.ClearBrowsingDataUseCase
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.HttpsOnlyMode
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SettingsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var userDataRepository: TestUserDataRepository
    private lateinit var historyRepository: TestHistoryRepository
    private lateinit var cleanupPort: TestBrowsingDataCleanupPort
    private lateinit var defaultBrowserChecker: FakeDefaultBrowserChecker
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setup() {
        userDataRepository = TestUserDataRepository()
        historyRepository = TestHistoryRepository()
        cleanupPort = TestBrowsingDataCleanupPort()
        defaultBrowserChecker = FakeDefaultBrowserChecker()
        viewModel = SettingsViewModel(
            userDataRepository = userDataRepository,
            recentSearchRepository = TestRecentSearchRepository(),
            clearBrowsingData = ClearBrowsingDataUseCase(historyRepository, cleanupPort),
            defaultBrowserChecker = defaultBrowserChecker,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `uiState emits Success immediately on construction without blocking on default browser IPC`() = runTest {
        val pausedIoDispatcher = StandardTestDispatcher(testScheduler)
        var ipcCallCount = 0
        val countingChecker = object : DefaultBrowserStatusChecker {
            override fun isDefaultBrowser(): Boolean {
                ipcCallCount++
                return true
            }

            override fun supportsDynamicColor(): Boolean = true
            override fun createRequestDefaultBrowserIntent(): Intent = Intent()
        }

        val immediateVm = SettingsViewModel(
            userDataRepository = userDataRepository,
            recentSearchRepository = TestRecentSearchRepository(),
            clearBrowsingData = ClearBrowsingDataUseCase(historyRepository, cleanupPort),
            defaultBrowserChecker = countingChecker,
            ioDispatcher = pausedIoDispatcher,
        )

        val initial = assertIs<SettingsUiState.Success>(immediateVm.uiState.value)
        assertFalse(initial.isDefaultBrowser)
        assertEquals(0, ipcCallCount)

        pausedIoDispatcher.scheduler.advanceUntilIdle()
        val updated = assertIs<SettingsUiState.Success>(immediateVm.uiState.value)
        assertTrue(updated.isDefaultBrowser)
        assertEquals(1, ipcCallCount)
    }

    @Test
    fun `search engine preset and valid custom engine persist while invalid name or url shows error`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onSelectSearchEngine(SearchEngineId.KAGI)
        assertEquals(SearchEngineId.KAGI, userDataRepository.userData.first().searchEngineId)

        viewModel.onOpenAddSearchEngineDialog()
        assertTrue(assertIs<SettingsUiState.Success>(viewModel.uiState.value).isAddSearchEngineDialogOpen)

        viewModel.onAddCustomSearchEngine(name = "   ", url = "https://invalid.example/search")
        val invalidState = assertIs<SettingsUiState.Success>(viewModel.uiState.value)
        assertTrue(invalidState.isAddSearchEngineDialogOpen)
        assertTrue(invalidState.addSearchEngineNameError)
        assertEquals(CustomSearchUrlError.MISSING_PLACEHOLDER, invalidState.addSearchEngineUrlError)
        assertEquals(SearchEngineId.KAGI, userDataRepository.userData.first().searchEngineId)

        viewModel.onAddCustomSearchEngine(
            name = " Startpage ",
            url = "https://www.startpage.com/sp/search?q=%s",
        )
        val validState = assertIs<SettingsUiState.Success>(viewModel.uiState.value)
        assertFalse(validState.isAddSearchEngineDialogOpen)
        assertFalse(validState.addSearchEngineNameError)
        assertEquals(null, validState.addSearchEngineUrlError)

        val userData = userDataRepository.userData.first()
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals("Startpage", userData.customSearchEngineName)
        assertEquals("https://www.startpage.com/sp/search?q=%s", userData.customSearchEngineUrl)

        viewModel.onOpenAddSearchEngineDialog()
        viewModel.onDismissAddSearchEngineDialog()
        assertFalse(assertIs<SettingsUiState.Success>(viewModel.uiState.value).isAddSearchEngineDialogOpen)
    }

    @Test
    fun `theme, dynamic color, tracking protection, and auto-archive persist`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onSelectDarkThemeConfig(DarkThemeConfig.DARK)
        viewModel.onToggleDynamicColor(true)
        viewModel.onSelectTrackingProtectionLevel(TrackingProtectionLevel.STRICT)
        viewModel.onSelectAutoArchiveDuration(AutoArchiveDuration.DAYS_7)

        val userData = userDataRepository.userData.first()
        assertEquals(DarkThemeConfig.DARK, userData.darkThemeConfig)
        assertTrue(userData.useDynamicColor)
        assertEquals(TrackingProtectionLevel.STRICT, userData.trackingProtectionLevel)
        assertEquals(AutoArchiveDuration.DAYS_7, userData.autoArchiveDuration)
    }

    @Test
    fun `clear browsing data clears selected categories and emits result event`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.events.test {
            viewModel.onOpenClearDataDialog()
            assertTrue(assertIs<SettingsUiState.Success>(viewModel.uiState.value).isClearDataDialogOpen)

            viewModel.onConfirmClearData(
                setOf(BrowsingDataCategory.HISTORY, BrowsingDataCategory.CACHE),
            )
            assertEquals(SettingsEvent.ShowClearDataResult(success = true), awaitItem())
            assertFalse(assertIs<SettingsUiState.Success>(viewModel.uiState.value).isClearDataDialogOpen)
            assertEquals(1, historyRepository.clearAllCallCount)
            assertEquals(listOf(setOf(BrowsingDataCategory.CACHE)), cleanupPort.clearedBatches)
        }
    }

    @Test
    fun `refreshDefaultBrowserStatus reflects updated role check`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertFalse(assertIs<SettingsUiState.Success>(viewModel.uiState.value).isDefaultBrowser)
        defaultBrowserChecker.isDefault = true
        viewModel.onRefreshDefaultBrowserStatus()
        assertTrue(assertIs<SettingsUiState.Success>(viewModel.uiState.value).isDefaultBrowser)
    }

    @Test
    fun `firefox parity settings persist across search, customize, privacy, site, and system`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onToggleShowSearchSuggestions(false)
        viewModel.onToggleShowRecentSearches(false)
        viewModel.onToggleSearchBrowsingHistory(false)
        viewModel.onToggleSearchBookmarks(false)
        viewModel.onToggleShowClipboardSuggestions(false)
        viewModel.onToggleAutocompleteUrls(false)
        viewModel.onToggleAutoOpenKeyboardOnLaunch(false)
        viewModel.onSelectAppIcon(com.common.lore.core.model.data.AppIconVariant.DARK)
        viewModel.onTogglePullToRefresh(false)
        viewModel.onToggleScrollToHideToolbar(false)
        viewModel.onToggleSwipeAddressBarToSwitchTabs(false)
        viewModel.onSelectHttpsOnlyMode(HttpsOnlyMode.PRIVATE_TABS)
        viewModel.onSelectDohProtectionLevel(DohProtectionLevel.MAX)
        viewModel.onSelectDohProvider(
            com.common.lore.core.model.data.DohProviderId.CUSTOM,
            "https://dns.example.com/dns-query",
        )
        viewModel.onToggleGlobalPrivacyControl(false)
        viewModel.onSelectOpenLinksInAppsMode(com.common.lore.core.model.data.OpenLinksInAppsMode.ALWAYS)
        viewModel.onSelectAutoplayPolicy(com.common.lore.core.model.data.AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO)
        viewModel.onSelectSitePermissionPolicy(
            com.common.lore.core.model.data.ConfigurableSitePermission.LOCATION,
            com.common.lore.core.model.data.GlobalPermissionPolicy.BLOCKED,
        )

        val updated = userDataRepository.userData.first()
        assertFalse(updated.showSearchSuggestions)
        assertFalse(updated.showRecentSearches)
        assertFalse(updated.searchBrowsingHistory)
        assertFalse(updated.searchBookmarks)
        assertFalse(updated.showClipboardSuggestions)
        assertFalse(updated.autocompleteUrls)
        assertFalse(updated.autoOpenKeyboardOnLaunch)
        assertEquals(com.common.lore.core.model.data.AppIconVariant.DARK, updated.appIcon)
        assertFalse(updated.pullToRefreshEnabled)
        assertFalse(updated.scrollToHideToolbarEnabled)
        assertFalse(updated.swipeAddressBarToSwitchTabsEnabled)
        assertEquals(HttpsOnlyMode.PRIVATE_TABS, updated.httpsOnlyMode)
        assertEquals(DohProtectionLevel.MAX, updated.dohProtectionLevel)
        assertEquals(com.common.lore.core.model.data.DohProviderId.CUSTOM, updated.dohProviderId)
        assertEquals("https://dns.example.com/dns-query", updated.dohCustomProviderUrl)
        assertFalse(updated.globalPrivacyControlEnabled)
        assertEquals(com.common.lore.core.model.data.OpenLinksInAppsMode.ALWAYS, updated.openLinksInAppsMode)
        assertEquals(
            com.common.lore.core.model.data.AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO,
            updated.sitePermissions.autoplay,
        )
        assertEquals(
            com.common.lore.core.model.data.GlobalPermissionPolicy.BLOCKED,
            updated.sitePermissions.location,
        )
    }

    @Test
    fun `private screenshot blocking defaults on and cookie banner modes persist`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val initial = userDataRepository.userData.first()
        assertTrue(initial.blockPrivateScreenshotsEnabled)
        assertEquals(
            com.common.lore.core.model.data.CookieBannerMode.REJECT_ALL,
            initial.cookieBannerModeNormal,
        )
        assertEquals(
            com.common.lore.core.model.data.CookieBannerMode.REJECT_ALL,
            initial.cookieBannerModePrivate,
        )

        viewModel.onToggleBlockPrivateScreenshots(false)
        viewModel.onSelectCookieBannerModes(
            normalMode = com.common.lore.core.model.data.CookieBannerMode.REJECT_OR_ACCEPT,
            privateMode = com.common.lore.core.model.data.CookieBannerMode.DISABLED,
        )

        val updated = userDataRepository.userData.first()
        assertFalse(updated.blockPrivateScreenshotsEnabled)
        assertEquals(
            com.common.lore.core.model.data.CookieBannerMode.REJECT_OR_ACCEPT,
            updated.cookieBannerModeNormal,
        )
        assertEquals(
            com.common.lore.core.model.data.CookieBannerMode.DISABLED,
            updated.cookieBannerModePrivate,
        )
    }
}

private class FakeDefaultBrowserChecker : DefaultBrowserStatusChecker {
    var isDefault = false
    override fun isDefaultBrowser(): Boolean = isDefault
    override fun supportsDynamicColor(): Boolean = true
    override fun createRequestDefaultBrowserIntent(): Intent = Intent()
}
