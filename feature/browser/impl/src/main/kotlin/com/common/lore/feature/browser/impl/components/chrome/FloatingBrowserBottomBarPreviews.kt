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
package com.common.lore.feature.browser.impl.components.chrome

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.data.SearchEngineId
import kotlinx.coroutines.flow.MutableStateFlow

@ThemePreviews
@Composable
private fun FloatingBrowserBottomBarRestingPreview() {
    LoreTheme {
        Column {
            FloatingBrowserBottomBar(
                displayHost = "kotlinlang.org",
                tabPreviews = listOf(
                    TabSummary(
                        id = "t1",
                        url = "https://example.org",
                        title = "Example",
                        createdAtEpochMs = 1_700_000_000_000L,
                        lastAccessedAtEpochMs = 1_700_000_000_000L,
                    ),
                    TabSummary(
                        id = "t2",
                        url = "https://kotlinlang.org",
                        title = "Kotlin",
                        createdAtEpochMs = 1_700_000_001_000L,
                        lastAccessedAtEpochMs = 1_700_000_001_000L,
                    ),
                ),
                activeTabCount = 2,
                isPrivate = false,
                isTwoButtonMode = false,
                morphProgressProvider = { 0f },
                onEditCurrentUrl = {},
                onOpenPageOptions = {},
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenSettings = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun FloatingBrowserBottomBarSearchQueryLoadingPreview() {
    LoreTheme {
        FloatingBrowserBottomBar(
            displayHost = "hg full form",
            tabPreviews = emptyList(),
            activeTabCount = 1,
            isPrivate = false,
            isTwoButtonMode = false,
            morphProgressProvider = { 0f },
            searchEngineId = SearchEngineId.GOOGLE,
            isSearchQuery = true,
            progressStateFlow = MutableStateFlow(ActiveTabProgressState(isLoading = true, progress = 45)),
            onEditCurrentUrl = {},
            onOpenPageOptions = {},
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenSettings = {},
        )
    }
}

@ThemePreviews
@Composable
private fun FloatingBrowserBottomBarMidMorphPreview() {
    LoreTheme {
        FloatingBrowserBottomBar(
            displayHost = "kotlinlang.org",
            tabPreviews = emptyList(),
            activeTabCount = 2,
            isPrivate = false,
            isTwoButtonMode = true,
            morphProgressProvider = { 0.5f },
            onEditCurrentUrl = {},
            onOpenPageOptions = {},
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenSettings = {},
        )
    }
}

@ThemePreviews
@Composable
private fun FloatingBrowserBottomBarOverviewPreview() {
    LoreTheme {
        FloatingBrowserBottomBar(
            displayHost = "",
            tabPreviews = emptyList(),
            activeTabCount = 0,
            isPrivate = false,
            isTwoButtonMode = true,
            morphProgressProvider = { 1f },
            onEditCurrentUrl = {},
            onOpenPageOptions = {},
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenSettings = {},
        )
    }
}
