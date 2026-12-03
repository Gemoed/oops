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
package com.common.lore.feature.settings.impl.addressbar

import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AddressBarSettingsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `address bar suggestion, autocomplete, and keyboard toggles persist`() = runTest {
        val repository = TestUserDataRepository()
        val viewModel = AddressBarSettingsViewModel(repository)

        viewModel.onToggleSearchBrowsingHistory(true)
        viewModel.onToggleSearchBookmarks(false)
        viewModel.onToggleShowClipboardSuggestions(false)
        viewModel.onToggleAutocompleteUrls(false)
        viewModel.onToggleAutoOpenKeyboardOnLaunch(true)

        val updated = repository.userData.first()
        assertTrue(updated.searchBrowsingHistory)
        assertFalse(updated.searchBookmarks)
        assertFalse(updated.showClipboardSuggestions)
        assertFalse(updated.autocompleteUrls)
        assertTrue(updated.autoOpenKeyboardOnLaunch)
    }
}
