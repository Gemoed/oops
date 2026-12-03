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
package com.common.lore.feature.settings.impl.privacy

import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.testing.util.TestDispatcherRule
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
    fun `tracking protection, gpc, private screenshots, and cookie banner modes persist`() = runTest {
        val repository = TestUserDataRepository()
        val viewModel = PrivacySettingsViewModel(repository)

        val initial = repository.userData.first()
        assertTrue(initial.blockPrivateScreenshotsEnabled)
        assertEquals(CookieBannerMode.REJECT_ALL, initial.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.REJECT_ALL, initial.cookieBannerModePrivate)

        viewModel.onSelectTrackingProtectionLevel(TrackingProtectionLevel.STANDARD)
        viewModel.onToggleGlobalPrivacyControl(false)
        viewModel.onToggleBlockPrivateScreenshots(false)
        viewModel.onSelectCookieBannerModes(
            normalMode = CookieBannerMode.REJECT_OR_ACCEPT,
            privateMode = CookieBannerMode.DISABLED,
        )

        val updated = repository.userData.first()
        assertEquals(TrackingProtectionLevel.STANDARD, updated.trackingProtectionLevel)
        assertFalse(updated.globalPrivacyControlEnabled)
        assertFalse(updated.blockPrivateScreenshotsEnabled)
        assertEquals(CookieBannerMode.REJECT_OR_ACCEPT, updated.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.DISABLED, updated.cookieBannerModePrivate)
    }
}
