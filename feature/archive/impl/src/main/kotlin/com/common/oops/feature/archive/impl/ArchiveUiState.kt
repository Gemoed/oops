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

import androidx.compose.runtime.Immutable

/**
 * UI state for the archived tabs screen.
 */
@Immutable
sealed interface ArchiveUiState {
    data object Loading : ArchiveUiState

    @Immutable
    data class Ready(
        val query: String = "",
        val isSearchActive: Boolean = false,
        val hasAnyArchivedTabs: Boolean = false,
        val sections: List<ArchiveTimeGroupSection> = emptyList(),
        val allArchivedTabIds: Set<String> = emptySet(),
        val selectedIds: Set<String> = emptySet(),
    ) : ArchiveUiState
}

/**
 * One-shot events emitted by [ArchiveViewModel].
 */
sealed interface ArchiveEvent {
    data object OpenRestoredTab : ArchiveEvent
    data class ShowDeletedUndo(val itemLabel: String, val count: Int = 1) : ArchiveEvent
    data object ShowCleared : ArchiveEvent
}
