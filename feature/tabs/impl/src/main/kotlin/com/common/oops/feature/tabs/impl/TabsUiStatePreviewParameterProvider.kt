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
package com.common.oops.feature.tabs.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.ui.DevicePreviews
import com.common.oops.feature.tabs.impl.components.TabGatherGestureState

internal class TabsUiStatePreviewParameterProvider : PreviewParameterProvider<TabsUiState> {
    private val now = 1_700_000_000_000L

    override val values: Sequence<TabsUiState> = sequenceOf(
        TabsUiState.Ready(
            tabs = listOf(
                TabSummary(
                    id = "2",
                    url = "https://developer.android.com/compose",
                    title = "Jetpack Compose",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
                ),
                TabSummary(
                    id = "3",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo — Private Search",
                    createdAtEpochMs = now - 30_000L,
                    lastAccessedAtEpochMs = now - 30_000L,
                    isPrivate = true,
                ),
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin Programming Language",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                ),
            ),
            selectedTabId = "1",
        ),
        TabsUiState.Ready(
            tabs = listOf(
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin Programming Language",
                    createdAtEpochMs = now - 60_000L,
                    lastAccessedAtEpochMs = now - 60_000L,
                ),
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo — Private Search",
                    createdAtEpochMs = now,
                    lastAccessedAtEpochMs = now,
                    isPrivate = true,
                ),
            ),
            selectedTabId = "p1",
        ),
        TabsUiState.Ready(
            tabs = emptyList(),
            selectedTabId = null,
        ),
    )
}

@ThemePreviews
@Composable
private fun TabsSheetScreenPreview(
    @PreviewParameter(TabsUiStatePreviewParameterProvider::class)
    uiState: TabsUiState,
) {
    OopsTheme {
        TabsSheetScreen(
            uiState = uiState,
            onDismiss = {},
            onTabClick = {},
            onCloseTab = {},
            onClearAllTabs = {},
        )
    }
}

@ThemePreviews
@Composable
private fun TabsSheetScreenGatheredPreview() {
    val sampleState = TabsUiStatePreviewParameterProvider().values.first() as TabsUiState.Ready
    OopsTheme {
        TabsSheetScreen(
            uiState = sampleState,
            onDismiss = {},
            onTabClick = {},
            onCloseTab = {},
            onClearAllTabs = {},
            initialGatherState = TabGatherGestureState.Gathered(
                anchorTabId = sampleState.selectedTabId.orEmpty(),
            ),
        )
    }
}

@DevicePreviews
@Composable
private fun TabsSheetScreenDevicePreview() {
    OopsTheme {
        TabsSheetScreen(
            uiState = TabsUiStatePreviewParameterProvider().values.first(),
            onDismiss = {},
            onTabClick = {},
            onCloseTab = {},
            onClearAllTabs = {},
        )
    }
}
