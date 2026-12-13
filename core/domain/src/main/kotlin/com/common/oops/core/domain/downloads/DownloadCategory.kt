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
package com.common.oops.core.domain.downloads

import com.common.oops.core.model.browser.DownloadRecord

/**
 * Filter categories for the Downloads manager.
 */
enum class DownloadCategory {
    ALL,
    DOCUMENTS,
    IMAGES,
    AUDIO,
    VIDEO,
    OTHER,
    ;

    companion object {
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

        fun fromRecord(record: DownloadRecord): DownloadCategory = fromRecord(mimeType = record.mimeType, fileName = record.fileName)

        fun fromRecord(mimeType: String?, fileName: String): DownloadCategory {
            val mime = mimeType?.lowercase().orEmpty()
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when {
                mime.startsWith("image/") || ext in ImageExtensions -> IMAGES

                mime.startsWith("audio/") || ext in AudioExtensions -> AUDIO

                mime.startsWith("video/") || ext in VideoExtensions -> VIDEO

                mime.startsWith("text/") ||
                    (mime.startsWith("application/") && ArchiveOrBinaryMimeTokens.none { it in mime }) ||
                    ext in DocumentExtensions -> DOCUMENTS

                else -> OTHER
            }
        }
    }
}
