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
package com.common.oops.feature.browser.impl

import com.common.oops.core.browser.testing.FakeBrowserController
import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.ConnectionSecurityState
import com.common.oops.core.model.browser.CookieBannerPageStatus
import com.common.oops.core.model.browser.SiteSecurityInfo
import com.common.oops.core.model.data.AdBlockerPolicy
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SiteSecurityActionCoordinatorTest {

    @Test
    fun `openSiteSettings switches mode in place without dismissing page options`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            val controller = FakeBrowserController()
            val userDataRepo = TestUserDataRepository()
            var dismissedCount = 0
            val coordinator = SiteSecurityActionCoordinator(
                controller = controller,
                navigationController = controller,
                privacyController = controller,
                tabController = controller,
                userDataRepository = userDataRepo,
                scope = scope,
                onDismissPageOptions = { dismissedCount++ },
            )

            coordinator.openSiteSettings()
            advanceUntilIdle()

            assertTrue(coordinator.isSiteSettingsOpen.value)
            assertEquals(0, dismissedCount)

            coordinator.closeSiteSettings()
            assertFalse(coordinator.isSiteSettingsOpen.value)
            assertEquals(0, dismissedCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `toggleBlockAds updates allowlist when global enabled and override list when paused with immediate reload`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            val controller = FakeBrowserController().apply {
                mutableActiveNavigationState.value = ActiveTabNavigationState(
                    url = "https://news.example/article",
                    title = "News Example",
                    isSecure = true,
                )
                mutableActiveSiteSecurityState.value = SiteSecurityInfo(
                    origin = "https://news.example",
                    host = "news.example",
                    baseDomain = "news.example",
                    securityState = ConnectionSecurityState.SECURE_VERIFIED,
                    certificateIssuer = "Let's Encrypt",
                    blockedTrackerCount = 3,
                    cookieBannerStatus = CookieBannerPageStatus.HANDLED,
                )
            }
            val userDataRepo = TestUserDataRepository()
            val coordinator = SiteSecurityActionCoordinator(
                controller = controller,
                navigationController = controller,
                privacyController = controller,
                tabController = controller,
                userDataRepository = userDataRepo,
                scope = scope,
                onDismissPageOptions = {},
            )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                coordinator.siteSettingsState.collect {}
            }
            advanceUntilIdle()

            assertTrue(coordinator.siteSettingsState.value.isBlockAdsEnabled)
            assertTrue(coordinator.siteSettingsState.value.isGlobalAdBlockEnabled)

            coordinator.toggleBlockAds(enabled = false)
            advanceUntilIdle()

            assertFalse(coordinator.siteSettingsState.value.isBlockAdsEnabled)
            assertEquals(setOf("news.example"), userDataRepo.userData.first().adBlockAllowlistedHosts)
            assertEquals(
                AdBlockerPolicy(globalEnabled = true, allowlistedHosts = setOf("news.example")),
                controller.adBlockerPolicyHistory.last(),
            )
            assertEquals(1, controller.reloadCount)

            // Pause global ad blocking and selectively enable for this site
            userDataRepo.sendUserData(UserData(adBlockEnabled = false))
            advanceUntilIdle()
            assertFalse(coordinator.siteSettingsState.value.isBlockAdsEnabled)
            assertFalse(coordinator.siteSettingsState.value.isGlobalAdBlockEnabled)

            coordinator.toggleBlockAds(enabled = true)
            advanceUntilIdle()
            assertTrue(coordinator.siteSettingsState.value.isBlockAdsEnabled)
            assertEquals(setOf("news.example"), userDataRepo.userData.first().adBlockEnabledHosts)
            assertEquals(
                AdBlockerPolicy(globalEnabled = false, enabledOverrideHosts = setOf("news.example")),
                controller.adBlockerPolicyHistory.last(),
            )
            assertEquals(2, controller.reloadCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `etp, cookie banner, and force dark toggles reload active page immediately`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            val controller = FakeBrowserController().apply {
                mutableActiveSiteSecurityState.value = SiteSecurityInfo(
                    origin = "https://example.org",
                    host = "example.org",
                    baseDomain = "example.org",
                    securityState = ConnectionSecurityState.SECURE_VERIFIED,
                )
            }
            val userDataRepo = TestUserDataRepository()
            val coordinator = SiteSecurityActionCoordinator(
                controller = controller,
                navigationController = controller,
                privacyController = controller,
                tabController = controller,
                userDataRepository = userDataRepo,
                scope = scope,
                onDismissPageOptions = {},
            )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                coordinator.siteSettingsState.collect {}
            }
            advanceUntilIdle()

            coordinator.toggleTrackingProtection(exempt = true)
            advanceUntilIdle()
            assertEquals(1, controller.reloadCount)

            coordinator.toggleCookieBannerException(exempt = true)
            advanceUntilIdle()
            assertEquals(2, controller.reloadCount)

            coordinator.toggleForceDarkTheme(enabled = true)
            advanceUntilIdle()
            assertTrue(userDataRepo.userData.first().forceDarkThemeEnabled)
            assertTrue(coordinator.siteSettingsState.value.isForceDarkThemeEnabled)
            assertEquals(listOf(true), controller.forceDarkThemeHistory)
            assertEquals(3, controller.reloadCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `clearSiteData closes site settings and dismisses page options`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            val controller = FakeBrowserController().apply {
                mutableActiveSiteSecurityState.value = SiteSecurityInfo(
                    origin = "https://example.org",
                    host = "example.org",
                    baseDomain = "example.org",
                    securityState = ConnectionSecurityState.SECURE_VERIFIED,
                )
            }
            val userDataRepo = TestUserDataRepository()
            var dismissed = false
            var cleared = false
            val coordinator = SiteSecurityActionCoordinator(
                controller = controller,
                navigationController = controller,
                privacyController = controller,
                tabController = controller,
                userDataRepository = userDataRepo,
                scope = scope,
                onDismissPageOptions = { dismissed = true },
            )

            coordinator.openSiteSettings()
            coordinator.clearSiteData { cleared = true }
            advanceUntilIdle()

            assertFalse(coordinator.isSiteSettingsOpen.value)
            assertTrue(dismissed)
            assertTrue(cleared)
        } finally {
            scope.cancel()
        }
    }
}
