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
package com.common.lore.feature.settings.impl.appearance

import android.content.Intent
import com.common.lore.core.data.platform.DefaultBrowserStatusChecker
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.model.data.AppIconVariant
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppearanceSettingsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `theme, dynamic color, app icon, and gesture preferences persist`() = runTest {
        val repository = TestUserDataRepository()
        val checker = object : DefaultBrowserStatusChecker {
            override fun isDefaultBrowser(): Boolean = false
            override fun supportsDynamicColor(): Boolean = true
            override fun createRequestDefaultBrowserIntent(): Intent = Intent()
        }
        val viewModel = AppearanceSettingsViewModel(
            userDataRepository = repository,
            defaultBrowserChecker = checker,
            appIconManager = null,
        )

        assertTrue(viewModel.uiState.value.supportsDynamicColor)

        viewModel.onSelectDarkThemeConfig(DarkThemeConfig.DARK)
        viewModel.onToggleDynamicColor(true)
        viewModel.onSelectAppIcon(AppIconVariant.DARK)
        viewModel.onTogglePullToRefresh(false)
        viewModel.onToggleScrollToHideToolbar(false)
        viewModel.onToggleSwipeAddressBarToSwitchTabs(false)

        val updated = repository.userData.first()
        assertEquals(DarkThemeConfig.DARK, updated.darkThemeConfig)
        assertTrue(updated.useDynamicColor)
        assertEquals(AppIconVariant.DARK, updated.appIcon)
        assertFalse(updated.pullToRefreshEnabled)
        assertFalse(updated.scrollToHideToolbarEnabled)
        assertFalse(updated.swipeAddressBarToSwitchTabsEnabled)
    }
}
