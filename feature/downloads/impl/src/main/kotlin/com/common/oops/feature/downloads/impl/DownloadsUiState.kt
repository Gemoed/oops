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

import com.common.oops.core.model.browser.DownloadRecord

enum class DownloadFilterCategory {
    ALL,
    DOCUMENTS,
    IMAGES,
    AUDIO,
    VIDEO,
    OTHER,
}

sealed interface DownloadDateBucket {
    data object Today : DownloadDateBucket
    data object Yesterday : DownloadDateBucket
    data class Date(val dayStartEpochMs: Long, val formattedLabel: String) : DownloadDateBucket
}

data class DownloadDateSection(
    val key: String,
    val bucket: DownloadDateBucket,
    val records: List<DownloadRecord>,
)

sealed interface DownloadsUiState {
    data object Loading : DownloadsUiState
    data class Content(
        val downloads: List<DownloadRecord>,
        val sections: List<DownloadDateSection> = emptyList(),
        val totalDownloadsCount: Int = downloads.size,
        val selectedFilter: DownloadFilterCategory = DownloadFilterCategory.ALL,
        val availableFilters: List<DownloadFilterCategory> = emptyList(),
        val showFilterChips: Boolean = false,
        val searchQuery: String = "",
        val isSearchActive: Boolean = false,
        val selectedIds: Set<String> = emptySet(),
    ) : DownloadsUiState {
        val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    }
}

sealed interface DownloadsEvent {
    data class ShowDeleteAllUndo(val ids: Set<String>) : DownloadsEvent
}

private val DocumentExtensions = setOf(
    "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx",
    "txt", "csv", "rtf", "odt", "odp", "ods", "epub", "md",
)
private val ImageExtensions = setOf(
    "png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "heic", "avif", "ico",
)
private val AudioExtensions = setOf(
    "mp3",
    "wav",
    "aac",
    "flac",
    "ogg",
    "m4a",
    "opus",
    "wma",
)
private val VideoExtensions = setOf(
    "mp4",
    "mkv",
    "webm",
    "mov",
    "avi",
    "m4v",
    "3gp",
)
private val ArchiveOrBinaryMimeTokens = listOf(
    "zip",
    "rar",
    "7z",
    "tar",
    "freearc",
    "gzip",
    "octet-stream",
    "vnd.android.package-archive",
)

internal fun DownloadRecord.filterCategory(): DownloadFilterCategory {
    val mime = mimeType?.lowercase().orEmpty()
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when {
        mime.startsWith("image/") || ext in ImageExtensions -> DownloadFilterCategory.IMAGES

        mime.startsWith("audio/") || ext in AudioExtensions -> DownloadFilterCategory.AUDIO

        mime.startsWith("video/") || ext in VideoExtensions -> DownloadFilterCategory.VIDEO

        mime.startsWith("text/") ||
            (mime.startsWith("application/") && ArchiveOrBinaryMimeTokens.none { it in mime }) ||
            ext in DocumentExtensions -> DownloadFilterCategory.DOCUMENTS

        else -> DownloadFilterCategory.OTHER
    }
}

internal fun filterDownloadsByCategory(
    downloads: List<DownloadRecord>,
    category: DownloadFilterCategory,
): List<DownloadRecord> = if (category == DownloadFilterCategory.ALL) {
    downloads
} else {
    downloads.filter { it.filterCategory() == category }
}
