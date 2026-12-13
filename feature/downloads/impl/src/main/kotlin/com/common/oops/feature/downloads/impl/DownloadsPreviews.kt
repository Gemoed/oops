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
package com.common.oops.feature.downloads.impl

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.domain.downloads.DownloadDateBucket
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.feature.downloads.impl.components.DownloadDetailsBottomSheetContent

@ThemePreviews
@Composable
private fun DownloadsScreenEmptyPreview() {
    OopsTheme {
        Surface {
            DownloadsScreen(
                uiState = DownloadsUiState.Content(downloads = emptyList()),
                onNavigateBack = {},
                onPause = {},
                onResume = {},
                onCancel = {},
                onRetry = {},
                onDeleteDownloads = { _, _ -> },
                onRenameDownload = { _, _ -> },
                onFilterSelected = {},
                onStartSelection = {},
                onToggleSelection = {},
                onSelectAll = {},
                onClearSelection = {},
                onPauseAllActive = {},
                onResumeAllPaused = {},
                onClearCompleted = {},
                onCopyLinks = {},
                onOpenFile = {},
                onShareFiles = {},
                onOpenSourcePage = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadsScreenContentPreview() {
    val sample = listOf(
        DownloadRecord(
            id = "1",
            fileName = "Q4-Product-Roadmap.pdf",
            url = "https://arc.net/files/Q4-Product-Roadmap.pdf",
            mimeType = "application/pdf",
            destinationUri = "content://downloads/1",
            bytesDownloaded = 2_400_000L,
            totalBytes = 2_400_000L,
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = 1_700_000_000_000L,
            updatedAtEpochMs = 1_700_000_000_000L,
        ),
        DownloadRecord(
            id = "2",
            fileName = "ambient-focus-mix.mp3",
            url = "https://soundcloud.com/ambient-focus-mix.mp3",
            mimeType = "audio/mpeg",
            bytesDownloaded = 450_000L,
            totalBytes = 1_000_000L,
            status = DownloadStatus.DOWNLOADING,
            createdAtEpochMs = 1_700_000_000_000L,
        ),
    )
    OopsTheme {
        Surface {
            DownloadsScreen(
                uiState = DownloadsUiState.Content(
                    downloads = sample,
                    sections = listOf(
                        DownloadDateSection(
                            key = "today",
                            bucket = DownloadDateBucket.Today,
                            records = sample,
                        ),
                    ),
                    totalDownloadsCount = sample.size,
                    availableFilters = listOf(
                        DownloadFilterCategory.ALL,
                        DownloadFilterCategory.DOCUMENTS,
                        DownloadFilterCategory.AUDIO,
                    ),
                    showFilterChips = true,
                ),
                onNavigateBack = {},
                onPause = {},
                onResume = {},
                onCancel = {},
                onRetry = {},
                onDeleteDownloads = { _, _ -> },
                onRenameDownload = { _, _ -> },
                onFilterSelected = {},
                onStartSelection = {},
                onToggleSelection = {},
                onSelectAll = {},
                onClearSelection = {},
                onPauseAllActive = {},
                onResumeAllPaused = {},
                onClearCompleted = {},
                onCopyLinks = {},
                onOpenFile = {},
                onShareFiles = {},
                onOpenSourcePage = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetContentPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "1",
                    fileName = "Q4-Product-Roadmap.pdf",
                    url = "https://arc.net/files/Q4-Product-Roadmap.pdf",
                    mimeType = "application/pdf",
                    destinationUri = "content://downloads/1",
                    bytesDownloaded = 2_400_000L,
                    totalBytes = 2_400_000L,
                    status = DownloadStatus.COMPLETED,
                    createdAtEpochMs = 1_700_000_000_000L,
                    updatedAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetDownloadingPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "2",
                    fileName = "ambient-focus-mix.mp3",
                    url = "https://soundcloud.com/ambient-focus-mix.mp3",
                    mimeType = "audio/mpeg",
                    bytesDownloaded = 450_000L,
                    totalBytes = 1_000_000L,
                    status = DownloadStatus.DOWNLOADING,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetPausedPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "3",
                    fileName = "design-tokens-2026.zip",
                    url = "https://cdn.example.org/design-tokens-2026.zip",
                    mimeType = "application/zip",
                    bytesDownloaded = 48_200_000L,
                    totalBytes = 120_000_000L,
                    status = DownloadStatus.PAUSED,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetFailedPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "4",
                    fileName = "oops-browser-release.apk",
                    url = "https://github.com/oops-browser-release.apk",
                    mimeType = "application/vnd.android.package-archive",
                    bytesDownloaded = 12_000_000L,
                    totalBytes = 42_000_000L,
                    status = DownloadStatus.FAILED,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
