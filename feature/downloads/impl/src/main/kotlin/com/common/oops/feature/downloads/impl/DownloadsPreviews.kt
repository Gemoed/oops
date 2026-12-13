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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.feature.downloads.impl.components.DeleteDownloadsDialog
import com.common.oops.feature.downloads.impl.components.DownloadDetailsBottomSheetContent
import com.common.oops.feature.downloads.impl.components.DownloadsOverflowMenuContent

@Composable
private fun DownloadsScreenPreviewHost(
    uiState: DownloadsUiState,
) {
    OopsTheme {
        OopsBackground {
            DownloadsScreen(
                uiState = uiState,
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
                onDeleteAll = {},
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
private fun DownloadsScreenLoadingPreview() {
    DownloadsScreenPreviewHost(uiState = DownloadsUiState.Loading)
}

@ThemePreviews
@Composable
private fun DownloadsScreenEmptyPreview() {
    DownloadsScreenPreviewHost(
        uiState = DownloadsUiState.Content(downloads = emptyList()),
    )
}

@ThemePreviews
@Composable
private fun DownloadsScreenActiveAndCompletedPreview() {
    val items = listOf(
        DownloadRecord(
            id = "1",
            fileName = "Q4-Product-Roadmap.pdf",
            url = "https://arc.net/Q4-Product-Roadmap.pdf",
            mimeType = "application/pdf",
            destinationUri = "content://downloads/1",
            bytesDownloaded = 2_400_000L,
            totalBytes = 2_400_000L,
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = 1_700_000_300_000L,
            updatedAtEpochMs = 1_700_000_300_000L,
        ),
        DownloadRecord(
            id = "2",
            fileName = "IMG_8492_sunset.png",
            url = "https://unsplash.com/IMG_8492_sunset.png",
            mimeType = "image/png",
            destinationUri = "content://downloads/2",
            bytesDownloaded = 8_100_000L,
            totalBytes = 8_100_000L,
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = 1_700_000_200_000L,
            updatedAtEpochMs = 1_700_000_200_000L,
        ),
        DownloadRecord(
            id = "3",
            fileName = "ambient-focus-mix.mp3",
            url = "https://soundcloud.com/ambient-focus-mix.mp3",
            mimeType = "audio/mpeg",
            bytesDownloaded = 450_000L,
            totalBytes = 1_000_000L,
            status = DownloadStatus.DOWNLOADING,
            createdAtEpochMs = 1_700_000_100_000L,
        ),
    )
    DownloadsScreenPreviewHost(
        uiState = DownloadsUiState.Content(
            downloads = items,
            sections = groupDownloadsByCompletionDate(items),
            totalDownloadsCount = items.size,
            availableFilters = listOf(
                DownloadFilterCategory.ALL,
                DownloadFilterCategory.DOCUMENTS,
                DownloadFilterCategory.IMAGES,
                DownloadFilterCategory.AUDIO,
            ),
            showFilterChips = true,
        ),
    )
}

@ThemePreviews
@Composable
private fun DownloadsScreenSelectionModePreview() {
    val items = listOf(
        DownloadRecord(
            id = "1",
            fileName = "Q4-Product-Roadmap.pdf",
            url = "https://arc.net/Q4-Product-Roadmap.pdf",
            mimeType = "application/pdf",
            destinationUri = "content://downloads/1",
            bytesDownloaded = 2_400_000L,
            totalBytes = 2_400_000L,
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = 1_700_000_300_000L,
            updatedAtEpochMs = 1_700_000_300_000L,
        ),
        DownloadRecord(
            id = "2",
            fileName = "IMG_8492_sunset.png",
            url = "https://unsplash.com/IMG_8492_sunset.png",
            mimeType = "image/png",
            destinationUri = "content://downloads/2",
            bytesDownloaded = 8_100_000L,
            totalBytes = 8_100_000L,
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = 1_700_000_200_000L,
            updatedAtEpochMs = 1_700_000_200_000L,
        ),
    )
    DownloadsScreenPreviewHost(
        uiState = DownloadsUiState.Content(
            downloads = items,
            sections = groupDownloadsByCompletionDate(items),
            totalDownloadsCount = items.size,
            selectedIds = setOf("1"),
        ),
    )
}

@ThemePreviews
@Composable
private fun DownloadsScreenPausedAndFailedPreview() {
    val items = listOf(
        DownloadRecord(
            id = "1",
            fileName = "podcast.mp3",
            url = "https://example.org/podcast.mp3",
            mimeType = "audio/mpeg",
            bytesDownloaded = 320_000L,
            totalBytes = 800_000L,
            status = DownloadStatus.PAUSED,
            createdAtEpochMs = 300L,
        ),
        DownloadRecord(
            id = "2",
            fileName = "installer.apk",
            url = "https://example.org/installer.apk",
            mimeType = "application/vnd.android.package-archive",
            bytesDownloaded = 120_000L,
            totalBytes = 2_400_000L,
            status = DownloadStatus.FAILED,
            failureReason = DownloadFailureReason.NETWORK_ERROR,
            createdAtEpochMs = 200L,
        ),
    )
    DownloadsScreenPreviewHost(
        uiState = DownloadsUiState.Content(
            downloads = items,
            sections = groupDownloadsByCompletionDate(items),
            totalDownloadsCount = items.size,
            availableFilters = listOf(
                DownloadFilterCategory.ALL,
                DownloadFilterCategory.DOCUMENTS,
                DownloadFilterCategory.IMAGES,
                DownloadFilterCategory.AUDIO,
            ),
            showFilterChips = true,
        ),
    )
}

@Composable
private fun DownloadsOverflowMenuPreviewHost(
    hasActive: Boolean,
    hasPaused: Boolean,
    hasCompleted: Boolean,
) {
    OopsTheme {
        OopsBackground {
            Box(modifier = Modifier.padding(16.dp)) {
                DownloadsOverflowMenuContent(
                    hasActive = hasActive,
                    hasPaused = hasPaused,
                    hasCompleted = hasCompleted,
                    onPauseAllActive = {},
                    onResumeAllPaused = {},
                    onClearCompleted = {},
                    onDeleteAll = {},
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadsOverflowMenuActiveAndCompletedPreview() {
    DownloadsOverflowMenuPreviewHost(
        hasActive = true,
        hasPaused = false,
        hasCompleted = true,
    )
}

@ThemePreviews
@Composable
private fun DownloadsOverflowMenuPausedPreview() {
    DownloadsOverflowMenuPreviewHost(
        hasActive = false,
        hasPaused = true,
        hasCompleted = true,
    )
}

@ThemePreviews
@Composable
private fun DownloadsScreenSearchActivePreview() {
    val items = listOf(
        DownloadRecord(
            id = "1",
            fileName = "Q4-Product-Roadmap.pdf",
            url = "https://arc.net/Q4-Product-Roadmap.pdf",
            mimeType = "application/pdf",
            destinationUri = "content://downloads/1",
            bytesDownloaded = 2_400_000L,
            totalBytes = 2_400_000L,
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = 1_700_000_300_000L,
            updatedAtEpochMs = 1_700_000_300_000L,
        ),
    )
    DownloadsScreenPreviewHost(
        uiState = DownloadsUiState.Content(
            downloads = items,
            sections = groupDownloadsByCompletionDate(items),
            totalDownloadsCount = items.size,
            searchQuery = "roadmap",
            isSearchActive = true,
        ),
    )
}

@ThemePreviews
@Composable
private fun DownloadsScreenDeleteDialogPreview() {
    val items = listOf(
        DownloadRecord(
            id = "1",
            fileName = "Q4-Product-Roadmap.pdf",
            url = "https://arc.net/Q4-Product-Roadmap.pdf",
            mimeType = "application/pdf",
            destinationUri = "content://downloads/1",
            bytesDownloaded = 2_400_000L,
            totalBytes = 2_400_000L,
            status = DownloadStatus.COMPLETED,
            createdAtEpochMs = 1_700_000_300_000L,
            updatedAtEpochMs = 1_700_000_300_000L,
        ),
    )
    OopsTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            DownloadsScreenPreviewHost(
                uiState = DownloadsUiState.Content(
                    downloads = items,
                    sections = groupDownloadsByCompletionDate(items),
                    totalDownloadsCount = items.size,
                ),
            )
            DeleteDownloadsDialog(
                targetCount = 1,
                singleFileName = "Q4-Product-Roadmap.pdf",
                onConfirmDelete = {},
                onDismiss = {},
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun DownloadsScreenBottomSheetPreview() {
    val record = DownloadRecord(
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
    )
    OopsTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            DownloadsScreenPreviewHost(
                uiState = DownloadsUiState.Content(
                    downloads = listOf(record),
                    sections = groupDownloadsByCompletionDate(listOf(record)),
                    totalDownloadsCount = 1,
                ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Box(modifier = Modifier.padding(top = 12.dp)) {
                    BottomSheetDefaults.DragHandle(
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                    DownloadDetailsBottomSheetContent(
                        record = record,
                        onOpen = {},
                        onShare = {},
                        onDelete = {},
                        onCopyLink = {},
                        onRename = {},
                        onOpenSourcePage = {},
                        onShowFileLocation = {},
                        modifier = Modifier.padding(top = 28.dp),
                    )
                }
            }
        }
    }
}
