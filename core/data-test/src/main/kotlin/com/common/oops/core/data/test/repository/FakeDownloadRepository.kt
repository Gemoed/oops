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
package com.common.oops.core.data.test.repository

import com.common.oops.core.data.downloads.DownloadRepository
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadProgress
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.core.model.browser.EnqueueDownloadRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeDownloadRepository @Inject constructor() : DownloadRepository {
    private val records = MutableStateFlow<Map<String, DownloadRecord>>(emptyMap())
    private val _downloadProgress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())

    override val downloadProgress: StateFlow<Map<String, DownloadProgress>> = _downloadProgress.asStateFlow()

    override val downloads: Flow<List<DownloadRecord>> = records.map { map ->
        map.values.sortedByDescending { it.createdAtEpochMs }
    }

    fun emitDownloads(items: List<DownloadRecord>) {
        records.value = items.associateBy { it.id }
    }

    override suspend fun getDownload(downloadId: String): DownloadRecord? = records.value[downloadId]

    override suspend fun enqueueDownload(request: EnqueueDownloadRequest): Result<String> {
        val now = System.currentTimeMillis()
        records.update {
            it + (
                request.id to DownloadRecord(
                    id = request.id,
                    fileName = request.fileName,
                    url = request.url,
                    mimeType = request.mimeType,
                    totalBytes = request.totalBytes,
                    status = DownloadStatus.QUEUED,
                    isPrivate = request.isPrivate,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )
                )
        }
        return Result.success(request.id)
    }

    override suspend fun recordDirectCompletion(
        id: String,
        fileName: String,
        url: String,
        mimeType: String?,
        destinationUri: String,
        bytesDownloaded: Long,
        isPrivate: Boolean,
    ) {
        val now = System.currentTimeMillis()
        records.update {
            it + (
                id to DownloadRecord(
                    id = id,
                    fileName = fileName,
                    url = url,
                    mimeType = mimeType,
                    destinationUri = destinationUri,
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = bytesDownloaded,
                    status = DownloadStatus.COMPLETED,
                    isPrivate = isPrivate,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )
                )
        }
    }

    override suspend fun recordDirectFailure(
        id: String,
        fileName: String,
        url: String,
        mimeType: String?,
        reason: DownloadFailureReason,
        isPrivate: Boolean,
    ) {
        val now = System.currentTimeMillis()
        records.update {
            it + (
                id to DownloadRecord(
                    id = id,
                    fileName = fileName,
                    url = url,
                    mimeType = mimeType,
                    status = DownloadStatus.FAILED,
                    failureReason = reason,
                    isPrivate = isPrivate,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )
                )
        }
    }

    override suspend fun updateTransferMetadata(
        downloadId: String,
        partialFilePath: String?,
        totalBytes: Long?,
        eTag: String?,
        supportsRanges: Boolean,
    ) {
        records.update { map ->
            val cur = map[downloadId] ?: return@update map
            map + (
                downloadId to cur.copy(
                    partialFilePath = partialFilePath ?: cur.partialFilePath,
                    totalBytes = totalBytes ?: cur.totalBytes,
                    eTag = eTag ?: cur.eTag,
                    supportsRanges = supportsRanges,
                    status = DownloadStatus.DOWNLOADING,
                )
                )
        }
    }

    override suspend fun updateProgress(downloadId: String, bytesDownloaded: Long, totalBytes: Long?) {
        _downloadProgress.update { map ->
            val resolvedTotal = totalBytes ?: map[downloadId]?.totalBytes ?: records.value[downloadId]?.totalBytes
            map + (downloadId to DownloadProgress(bytesDownloaded = bytesDownloaded, totalBytes = resolvedTotal))
        }
    }

    override suspend fun markCompleted(
        downloadId: String,
        destinationUri: String,
        bytesDownloaded: Long,
        totalBytes: Long?,
    ) {
        records.update { map ->
            val cur = map[downloadId] ?: return@update map
            map + (
                downloadId to cur.copy(
                    destinationUri = destinationUri,
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = totalBytes ?: bytesDownloaded,
                    status = DownloadStatus.COMPLETED,
                )
                )
        }
    }

    override suspend fun markFailed(downloadId: String, reason: DownloadFailureReason) {
        records.update { map ->
            val cur = map[downloadId] ?: return@update map
            map + (downloadId to cur.copy(status = DownloadStatus.FAILED, failureReason = reason))
        }
    }

    override suspend fun pauseDownload(downloadId: String) {
        markPausedInStore(downloadId)
    }

    override suspend fun resumeDownload(downloadId: String) {
        markQueuedInStore(downloadId)
    }

    override suspend fun cancelDownload(downloadId: String) {
        markCancelledInStore(downloadId)
    }

    override suspend fun markPausedInStore(downloadId: String) {
        records.update { map ->
            val cur = map[downloadId] ?: return@update map
            map + (downloadId to cur.copy(status = DownloadStatus.PAUSED))
        }
    }

    override suspend fun markCancelledInStore(downloadId: String) {
        _downloadProgress.update { it - downloadId }
        records.update { map ->
            val cur = map[downloadId] ?: return@update map
            map + (downloadId to cur.copy(status = DownloadStatus.CANCELLED))
        }
    }

    override suspend fun markQueuedInStore(downloadId: String): Boolean {
        val cur = records.value[downloadId] ?: return false
        if (cur.status != DownloadStatus.PAUSED && cur.status != DownloadStatus.FAILED) return false
        records.update { map ->
            val latest = map[downloadId] ?: return@update map
            map + (downloadId to latest.copy(status = DownloadStatus.QUEUED))
        }
        return true
    }

    override suspend fun retryDownload(downloadId: String) {
        records.update { map ->
            val cur = map[downloadId] ?: return@update map
            map + (downloadId to cur.copy(status = DownloadStatus.QUEUED, failureReason = null))
        }
    }

    override suspend fun removeDownload(downloadId: String, deleteFile: Boolean) {
        _downloadProgress.update { it - downloadId }
        records.update { it - downloadId }
    }

    override suspend fun deleteDownloads(ids: Set<String>, deleteFile: Boolean) {
        _downloadProgress.update { it - ids }
        records.update { it - ids }
    }

    override fun commitPendingDeletions(ids: Set<String>, deleteFile: Boolean) {
        _downloadProgress.update { it - ids }
        records.update { it - ids }
    }

    override suspend fun pauseDownloads(ids: Set<String>) {
        records.update { map ->
            map.mapValues { (id, record) ->
                if (id in ids) record.copy(status = DownloadStatus.PAUSED) else record
            }
        }
    }

    override suspend fun resumeDownloads(ids: Set<String>) {
        records.update { map ->
            map.mapValues { (id, record) ->
                if (id in ids) record.copy(status = DownloadStatus.QUEUED) else record
            }
        }
    }

    override suspend fun renameDownload(downloadId: String, newFileName: String): Result<Unit> {
        val sanitized = newFileName.trim()
        if (sanitized.isEmpty() || sanitized.contains('/') || sanitized.contains('\\')) {
            return Result.failure(IllegalArgumentException("Invalid file name"))
        }
        val existing = records.value[downloadId]
            ?: return Result.failure(IllegalStateException("Download not found: $downloadId"))
        records.update { map ->
            map + (downloadId to existing.copy(fileName = sanitized))
        }
        return Result.success(Unit)
    }

    override suspend fun clearCompleted() {
        records.update { map -> map.filterValues { it.status != DownloadStatus.COMPLETED } }
    }

    override suspend fun onPrivateSessionEnded() {
        records.update { map -> map.filterValues { !it.isPrivate } }
    }
}
