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
package com.common.lore.feature.browser.impl.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.feature.browser.impl.components.chrome.FloatingBrowserBottomBar
import com.common.lore.feature.browser.impl.components.chrome.FloatingSheetAnchorOrigin
import kotlinx.coroutines.flow.StateFlow

/** Maximum height of the compact browser bottom bar (`<= 64.dp`). */
val BrowserBottomBarHeight = 64.dp

/**
 * Resting visual configurations of the persistent floating bottom bar.
 */
enum class FloatingBottomChromeMode {
    BROWSER,
    TWO_BUTTON_OVERVIEW,
}

/**
 * Shared state driving [com.common.lore.feature.browser.impl.components.chrome.PersistentBrowserBottomChrome] across `BrowserNavKey` and `TabsNavKey`.
 */
@Immutable
data class BrowserChromeVisibilityState(
    val isVisible: Boolean = false,
    val hasOpenTabs: Boolean = false,
    val isTabSwitcherOpen: Boolean = false,
    val isPrivate: Boolean = false,
    val activeTabCount: Int = 0,
    val tabPreviews: List<TabSummary> = emptyList(),
    val currentUrl: String = "",
    val addressBarDisplayText: String = "",
    val addressBarFaviconUrl: String? = null,
    val addressBarSearchEngineId: SearchEngineId? = null,
    val isAddressBarSearchQuery: Boolean = false,
) {
    val mode: FloatingBottomChromeMode
        get() = if (isTabSwitcherOpen || !hasOpenTabs) {
            FloatingBottomChromeMode.TWO_BUTTON_OVERVIEW
        } else {
            FloatingBottomChromeMode.BROWSER
        }

    val isTwoButtonMode: Boolean
        get() = mode == FloatingBottomChromeMode.TWO_BUTTON_OVERVIEW
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserBottomBar(
    activeTabCount: Int,
    tabPreviews: List<TabSummary>,
    currentUrl: String = "",
    isPrivate: Boolean = false,
    addressBarDisplayText: String = "",
    addressBarFaviconUrl: String? = null,
    addressBarSearchEngineId: SearchEngineId? = null,
    isAddressBarSearchQuery: Boolean = false,
    progressStateFlow: StateFlow<ActiveTabProgressState>? = null,
    onEditCurrentUrl: () -> Unit = {},
    onOpenTabs: () -> Unit,
    onOpenNewTabSearch: () -> Unit,
    onOpenPageOptions: () -> Unit,
    onSwipeToAdjacentTab: ((Boolean) -> Unit)? = null,
    activeSheetOriginProvider: () -> FloatingSheetAnchorOrigin? = { null },
    sheetMorphProgressProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    scrollBehavior: BottomAppBarScrollBehavior? = null,
) {
    val displayHost = remember(addressBarDisplayText, currentUrl) {
        when {
            addressBarDisplayText.isNotBlank() -> addressBarDisplayText
            currentUrl.isBlank() -> ""
            else -> LoreUrlUtils.extractDisplayHost(currentUrl)
        }
    }
    val resolvedFaviconUrl = remember(addressBarFaviconUrl, currentUrl) {
        addressBarFaviconUrl?.takeIf { it.isNotBlank() }
            ?: currentUrl.takeIf { it.isNotBlank() }?.let(LoreUrlUtils::deriveDefaultFaviconUrl)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BrowserBottomBarHeight)
            .onSizeChanged { size ->
                scrollBehavior?.state?.heightOffsetLimit = -size.height.toFloat()
            }
            .graphicsLayer {
                translationY = -(scrollBehavior?.state?.heightOffset ?: 0f)
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        FloatingBrowserBottomBar(
            displayHost = displayHost,
            tabPreviews = tabPreviews,
            activeTabCount = activeTabCount,
            isPrivate = isPrivate,
            isTwoButtonMode = false,
            morphProgressProvider = { 0f },
            faviconUrl = resolvedFaviconUrl,
            searchEngineId = addressBarSearchEngineId,
            isSearchQuery = isAddressBarSearchQuery,
            progressStateFlow = progressStateFlow,
            activeSheetOriginProvider = activeSheetOriginProvider,
            sheetMorphProgressProvider = sheetMorphProgressProvider,
            onEditCurrentUrl = onEditCurrentUrl,
            onOpenPageOptions = onOpenPageOptions,
            onOpenTabs = onOpenTabs,
            onOpenNewTabSearch = onOpenNewTabSearch,
            onOpenSettings = {},
            onSwipeToAdjacentTab = onSwipeToAdjacentTab,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarEmptyPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 0,
            tabPreviews = emptyList(),
            currentUrl = "",
            isPrivate = false,
            onEditCurrentUrl = {},
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarSingleTabPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 1,
            tabPreviews = listOf(
                TabSummary(
                    id = "t1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
            ),
            currentUrl = "https://kotlinlang.org/docs/home.html",
            isPrivate = false,
            onEditCurrentUrl = {},
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarMultipleTabsPreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 2,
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
                    url = "https://developer.android.com/compose",
                    title = "Compose",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                ),
            ),
            currentUrl = "https://developer.android.com/compose",
            isPrivate = false,
            onEditCurrentUrl = {},
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun BrowserBottomBarPrivatePreview() {
    LoreTheme {
        BrowserBottomBar(
            activeTabCount = 2,
            tabPreviews = listOf(
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                    isPrivate = true,
                ),
                TabSummary(
                    id = "p2",
                    url = "https://wikipedia.org",
                    title = "Wikipedia",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                    isPrivate = true,
                ),
            ),
            currentUrl = "https://wikipedia.org/wiki/Mozilla",
            isPrivate = true,
            onEditCurrentUrl = {},
            onOpenTabs = {},
            onOpenNewTabSearch = {},
            onOpenPageOptions = {},
        )
    }
}
