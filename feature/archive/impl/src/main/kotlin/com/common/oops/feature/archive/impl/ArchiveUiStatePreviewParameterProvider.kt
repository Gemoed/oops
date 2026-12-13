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

internal class ArchiveUiStatePreviewParameterProvider : PreviewParameterProvider<ArchiveUiState> {
    override val values: Sequence<ArchiveUiState> = sequenceOf(
        ArchiveUiState.Ready(
            query = "",
            hasAnyArchivedTabs = true,
            sections = listOf(
                ArchiveTimeGroupSection(
                    group = ArchiveTimeGroup.YESTERDAY,
                    tabs = listOf(
                        TabSummary(
                            id = "1",
                            url = "https://www.theverge.com/2026/11/28/android-material-3",
                            title = "Material 3 Expressive arrives on Android",
                            createdAtEpochMs = 1L,
                            lastAccessedAtEpochMs = 1L,
                        ),
                    ),
                ),
                ArchiveTimeGroupSection(
                    group = ArchiveTimeGroup.THIS_WEEK,
                    tabs = listOf(
                        TabSummary(
                            id = "2",
                            url = "https://developer.android.com/jetpack/compose",
                            title = "Jetpack Compose Documentation",
                            createdAtEpochMs = 2L,
                            lastAccessedAtEpochMs = 2L,
                        ),
                    ),
                ),
            ),
        ),
        ArchiveUiState.Ready(
            query = "nonexistent",
            hasAnyArchivedTabs = true,
            sections = emptyList(),
        ),
        ArchiveUiState.Ready(
            query = "",
            hasAnyArchivedTabs = false,
            sections = emptyList(),
        ),
    )
}
