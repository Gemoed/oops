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
package com.common.oops.feature.settings.impl.privacy

import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrivacySettingsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `ad block, tracking protection, https only, cookie banners toggle, gpc, and private screenshots persist`() = runTest {
        val repository = TestUserDataRepository()
        val viewModel = PrivacySettingsViewModel(repository)

        val initial = repository.userData.first()
        assertTrue(initial.adBlockEnabled)
        assertFalse(initial.blockPrivateScreenshotsEnabled)
        assertEquals(CookieBannerMode.REJECT_ALL, initial.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.REJECT_ALL, initial.cookieBannerModePrivate)

        viewModel.onToggleAdBlock(false)
        viewModel.onSelectTrackingProtectionLevel(TrackingProtectionLevel.STANDARD)
        viewModel.onSelectHttpsOnlyMode(HttpsOnlyMode.PRIVATE_TABS)
        viewModel.onToggleCookieBanners(false)
        viewModel.onToggleGlobalPrivacyControl(false)
        viewModel.onToggleBlockPrivateScreenshots(true)

        val updated = repository.userData.first()
        assertFalse(updated.adBlockEnabled)
        assertEquals(TrackingProtectionLevel.STANDARD, updated.trackingProtectionLevel)
        assertEquals(HttpsOnlyMode.PRIVATE_TABS, updated.httpsOnlyMode)
        assertEquals(CookieBannerMode.DISABLED, updated.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.DISABLED, updated.cookieBannerModePrivate)
        assertFalse(updated.globalPrivacyControlEnabled)
        assertTrue(updated.blockPrivateScreenshotsEnabled)

        viewModel.onToggleCookieBanners(true)
        val reEnabled = repository.userData.first()
        assertEquals(CookieBannerMode.REJECT_ALL, reEnabled.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.REJECT_ALL, reEnabled.cookieBannerModePrivate)
    }
}
