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
package com.common.oops.feature.archive.impl

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.oops.core.model.browser.TabSummary

private val sampleYesterdayTabs = listOf(
    TabSummary(
        id = "1",
        url = "https://www.theverge.com/2026/11/28/android-material-3",
        title = "Material 3 Expressive arrives on Android",
        createdAtEpochMs = 1L,
        lastAccessedAtEpochMs = 1L,
    ),
)

private val sampleThisWeekTabs = listOf(
    TabSummary(
        id = "2",
        url = "https://developer.android.com/jetpack/compose",
        title = "Jetpack Compose Documentation",
        createdAtEpochMs = 2L,
        lastAccessedAtEpochMs = 2L,
    ),
)

private val sampleSections = listOf(
    ArchiveTimeGroupSection(
        group = ArchiveTimeGroup.YESTERDAY,
        tabs = sampleYesterdayTabs,
    ),
    ArchiveTimeGroupSection(
        group = ArchiveTimeGroup.THIS_WEEK,
        tabs = sampleThisWeekTabs,
    ),
)

internal class ArchiveUiStatePreviewParameterProvider : PreviewParameterProvider<ArchiveUiState> {
    override val values: Sequence<ArchiveUiState> = sequenceOf(
        ArchiveUiState.Loading,
        ArchiveUiState.Ready(
            query = "",
            isSearchActive = false,
            hasAnyArchivedTabs = true,
            sections = sampleSections,
            allArchivedTabIds = setOf("1", "2"),
        ),
        ArchiveUiState.Ready(
            query = "compose",
            isSearchActive = true,
            hasAnyArchivedTabs = true,
            sections = listOf(
                ArchiveTimeGroupSection(
                    group = ArchiveTimeGroup.THIS_WEEK,
                    tabs = sampleThisWeekTabs,
                ),
            ),
            allArchivedTabIds = setOf("1", "2"),
        ),
        ArchiveUiState.Ready(
            query = "nonexistent",
            isSearchActive = true,
            hasAnyArchivedTabs = true,
            sections = emptyList(),
            allArchivedTabIds = setOf("1", "2"),
        ),
        ArchiveUiState.Ready(
            query = "",
            isSearchActive = false,
            hasAnyArchivedTabs = true,
            sections = sampleSections,
            allArchivedTabIds = setOf("1", "2"),
            selectedIds = setOf("1"),
        ),
        ArchiveUiState.Ready(
            query = "",
            isSearchActive = false,
            hasAnyArchivedTabs = false,
            sections = emptyList(),
        ),
    )
}
