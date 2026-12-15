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
package com.common.oops.core.data.downloads

import com.common.oops.core.database.model.DownloadEntity
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus

internal fun DownloadEntity.toDomain(): DownloadRecord = DownloadRecord(
    id = id,
    fileName = fileName,
    url = url,
    mimeType = mimeType,
    destinationUri = destinationUri,
    partialFilePath = partialFilePath,
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    eTag = eTag,
    supportsRanges = supportsRanges,
    status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED),
    failureReason = failureReason?.let { runCatching { DownloadFailureReason.valueOf(it) }.getOrNull() },
    isPrivate = false,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

internal fun DownloadRecord.toEntity(): DownloadEntity = DownloadEntity(
    id = id,
    fileName = fileName,
    url = url,
    mimeType = mimeType,
    destinationUri = destinationUri,
    partialFilePath = partialFilePath,
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    eTag = eTag,
    supportsRanges = supportsRanges,
    status = status.name,
    failureReason = failureReason?.name,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

internal fun DownloadRecord.isStructurallyEqualTo(other: DownloadRecord): Boolean {
    if (this === other) return true
    if (status == DownloadStatus.DOWNLOADING && other.status == DownloadStatus.DOWNLOADING) {
        return id == other.id &&
            fileName == other.fileName &&
            url == other.url &&
            mimeType == other.mimeType &&
            destinationUri == other.destinationUri &&
            partialFilePath == other.partialFilePath &&
            eTag == other.eTag &&
            supportsRanges == other.supportsRanges &&
            failureReason == other.failureReason &&
            isPrivate == other.isPrivate &&
            createdAtEpochMs == other.createdAtEpochMs
    }
    return this == other
}
