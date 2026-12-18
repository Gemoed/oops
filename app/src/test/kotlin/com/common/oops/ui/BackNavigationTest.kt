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
package com.common.oops.ui

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.common.oops.core.navigation.NavigationState
import com.common.oops.core.navigation.Navigator
import com.common.oops.feature.archive.api.ArchiveNavKey
import com.common.oops.feature.browser.api.BrowserNavKey
import com.common.oops.feature.downloads.api.DownloadsNavKey
import com.common.oops.feature.settings.api.AboutSettingsNavKey
import com.common.oops.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.oops.feature.settings.api.OpenSourceLicensesNavKey
import com.common.oops.feature.settings.api.PrivacySettingsNavKey
import com.common.oops.feature.settings.api.SettingsNavKey
import com.common.oops.feature.tabs.api.TabsNavKey
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Verifies that system Back pops app-owned overlays/subpages one step at a time and preserves the
 * underlying browser/navigation state. Platform OS text-selection toolbar behavior is outside app
 * ownership and documented in `specs/033-e2e-audit-remediation/verification-results.md`.
 */
class BackNavigationTest {

    private fun newNavigator(): Pair<NavigationState, Navigator> {
        val browserStack = NavBackStack<NavKey>(BrowserNavKey)
        val state = NavigationState(
            startKey = BrowserNavKey,
            topLevelStack = NavBackStack(BrowserNavKey),
            subStacks = mapOf(BrowserNavKey to browserStack),
        )
        return state to Navigator(state)
    }

    @Test
    fun `settings nested subpages pop exactly one step back to browser`() {
        val (state, navigator) = newNavigator()

        navigator.navigate(SettingsNavKey)
        navigator.navigate(PrivacySettingsNavKey)
        navigator.navigate(ClearBrowsingDataSettingsNavKey)
        assertEquals(ClearBrowsingDataSettingsNavKey, state.currentKey)

        navigator.goBack()
        assertEquals(PrivacySettingsNavKey, state.currentKey)
        navigator.goBack()
        assertEquals(SettingsNavKey, state.currentKey)
        navigator.goBack()
        assertEquals(BrowserNavKey, state.currentKey)
        assertEquals(listOf(BrowserNavKey), state.currentSubStack.toList())
    }

    @Test
    fun `about nested licenses pop back to about then settings then browser`() {
        val (state, navigator) = newNavigator()

        navigator.navigate(SettingsNavKey)
        navigator.navigate(AboutSettingsNavKey)
        navigator.navigate(OpenSourceLicensesNavKey)

        navigator.goBack()
        assertEquals(AboutSettingsNavKey, state.currentKey)
        navigator.goBack()
        assertEquals(SettingsNavKey, state.currentKey)
        navigator.goBack()
        assertEquals(BrowserNavKey, state.currentKey)
    }

    @Test
    fun `tabs archive and downloads overlays pop back to browser preserving stack`() {
        val (state, navigator) = newNavigator()

        navigator.navigate(TabsNavKey)
        navigator.goBack()
        assertEquals(BrowserNavKey, state.currentKey)

        navigator.navigate(ArchiveNavKey)
        navigator.goBack()
        assertEquals(BrowserNavKey, state.currentKey)

        navigator.navigate(DownloadsNavKey)
        navigator.goBack()
        assertEquals(BrowserNavKey, state.currentKey)
        assertEquals(listOf(BrowserNavKey), state.currentSubStack.toList())
    }

    @Test
    fun `reopening settings after back preserves a clean single-step stack`() {
        val (state, navigator) = newNavigator()

        navigator.navigate(SettingsNavKey)
        navigator.navigate(PrivacySettingsNavKey)
        navigator.goBack()
        navigator.goBack()
        assertEquals(BrowserNavKey, state.currentKey)

        navigator.navigate(SettingsNavKey)
        navigator.goBack()
        assertEquals(BrowserNavKey, state.currentKey)
        assertTrue(state.currentSubStack.size == 1)
    }
}
