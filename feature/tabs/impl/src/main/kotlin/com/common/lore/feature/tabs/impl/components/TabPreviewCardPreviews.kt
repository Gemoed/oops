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
package com.common.lore.feature.tabs.impl.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.calculateOverviewTabCardMetrics

@ThemePreviews
@Composable
private fun TabPreviewCardNormalPreview() {
    LoreTheme {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 412.dp,
            availableHeight = 760.dp,
            viewportWidth = 412.dp,
            viewportHeight = 915.dp,
        )
        Box(modifier = Modifier.padding(24.dp)) {
            LoreAtmosphericBackdrop(modifier = Modifier.matchParentSize())
            TabPreviewCard(
                tab = TabSummary(
                    id = "1",
                    url = "https://developer.android.com/jetpack/compose",
                    title = "Jetpack Compose — Android Developers",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
                isSelected = true,
                metrics = metrics,
                onClick = {},
                onClose = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun TabPreviewCardPrivatePreview() {
    LoreTheme {
        val metrics = calculateOverviewTabCardMetrics(
            availableWidth = 412.dp,
            availableHeight = 760.dp,
            viewportWidth = 412.dp,
            viewportHeight = 915.dp,
        )
        Box(modifier = Modifier.padding(24.dp)) {
            LoreAtmosphericBackdrop(modifier = Modifier.matchParentSize())
            TabPreviewCard(
                tab = TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo Private",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                    isPrivate = true,
                ),
                isSelected = true,
                metrics = metrics,
                isLoading = true,
                onClick = {},
                onClose = {},
            )
        }
    }
}
