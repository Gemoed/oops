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

import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadProgress
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.EnqueueDownloadRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Repository managing persistent normal downloads (Room) and ephemeral private-tab downloads
 * (in-memory only, purged on private session end while preserving completed files on disk).
 */
interface DownloadRepository {
    val downloads: Flow<List<DownloadRecord>>

    val downloadProgress: StateFlow<Map<String, DownloadProgress>>

    suspend fun getDownload(downloadId: String): DownloadRecord?

    suspend fun enqueueDownload(request: EnqueueDownloadRequest): Result<String>

    suspend fun recordDirectCompletion(
        id: String,
        fileName: String,
        url: String,
        mimeType: String?,
        destinationUri: String,
        bytesDownloaded: Long,
        isPrivate: Boolean,
    )

    suspend fun recordDirectFailure(
        id: String,
        fileName: String,
        url: String,
        mimeType: String?,
        reason: DownloadFailureReason,
        isPrivate: Boolean,
    )

    suspend fun updateTransferMetadata(
        downloadId: String,
        partialFilePath: String?,
        totalBytes: Long?,
        eTag: String?,
        supportsRanges: Boolean,
    )

    suspend fun updateProgress(
        downloadId: String,
        bytesDownloaded: Long,
        totalBytes: Long?,
    )

    suspend fun markCompleted(
        downloadId: String,
        destinationUri: String,
        bytesDownloaded: Long,
        totalBytes: Long?,
    )

    suspend fun markFailed(
        downloadId: String,
        reason: DownloadFailureReason,
    )

    suspend fun pauseDownload(downloadId: String)

    suspend fun resumeDownload(downloadId: String)

    suspend fun cancelDownload(downloadId: String)

    /**
     * Persists a pause transition triggered inside the download foreground service without
     * re-invoking [DownloadTransferPort].
     */
    suspend fun markPausedInStore(downloadId: String)

    /**
     * Persists a cancellation transition triggered inside the download foreground service without
     * re-invoking [DownloadTransferPort].
     */
    suspend fun markCancelledInStore(downloadId: String)

    /**
     * Transitions a paused or failed download back to [com.common.oops.core.model.browser.DownloadStatus.QUEUED]
     * without re-invoking [DownloadTransferPort].
     */
    suspend fun markQueuedInStore(downloadId: String): Boolean

    suspend fun retryDownload(downloadId: String)

    suspend fun removeDownload(downloadId: String, deleteFile: Boolean)

    suspend fun deleteDownloads(ids: Set<String>, deleteFile: Boolean)

    fun commitPendingDeletions(ids: Set<String>, deleteFile: Boolean)

    suspend fun pauseDownloads(ids: Set<String>)

    suspend fun resumeDownloads(ids: Set<String>)

    suspend fun renameDownload(downloadId: String, newFileName: String): Result<Unit>

    suspend fun clearCompleted()

    suspend fun onPrivateSessionEnded()
}
