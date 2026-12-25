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

import android.content.Context
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.database.dao.DownloadDao
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadProgress
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.core.model.browser.EnqueueDownloadRequest
import com.common.oops.core.model.telemetry.NoOpTelemetryRecorder
import com.common.oops.core.model.telemetry.TelemetryMetric
import com.common.oops.core.model.telemetry.TelemetryRecorder
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Merges persistent Room [DownloadDao] records (normal tabs) with ephemeral in-memory records
 * (Private Browsing tabs), ensuring private download metadata never touches SQLite and is
 * stripped automatically on [onPrivateSessionEnded] while completed files stay on disk.
 */
@Singleton
internal class DownloadRepositoryImpl internal constructor(
    private val downloadDao: DownloadDao,
    private val transferPort: Lazy<Optional<DownloadTransferPort>>,
    private val ioDispatcher: CoroutineDispatcher,
    private val deleteDestinationUri: (String?) -> Unit,
    private val renameDestinationUri: (String?, String) -> String? = { uri, _ -> uri },
    private val clock: () -> Long,
    private val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : DownloadRepository {

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        downloadDao: DownloadDao,
        transferPort: Lazy<Optional<DownloadTransferPort>>,
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
        @ApplicationScope applicationScope: CoroutineScope,
        telemetryRecorder: TelemetryRecorder,
    ) : this(
        downloadDao = downloadDao,
        transferPort = transferPort,
        ioDispatcher = ioDispatcher,
        deleteDestinationUri = { uriStr ->
            DownloadMediaStoreFileOps.deleteLocalDownloadUri(appContext, uriStr)
        },
        renameDestinationUri = { uriStr, newName ->
            DownloadMediaStoreFileOps.renameLocalDownloadUri(appContext, uriStr, newName)
        },
        clock = System::currentTimeMillis,
        applicationScope = applicationScope,
        telemetryRecorder = telemetryRecorder,
    )

    private val privateDownloads = MutableStateFlow<Map<String, DownloadRecord>>(emptyMap())
    private val _downloadProgress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    private val lastDbProgressCheckpointMs = ConcurrentHashMap<String, Long>()
    override val downloadProgress: StateFlow<Map<String, DownloadProgress>> = _downloadProgress.asStateFlow()

    override val downloads: Flow<List<DownloadRecord>> = combine(
        downloadDao.observeDownloads(),
        privateDownloads,
    ) { entities, privates ->
        (entities.map { it.toDomain() } + privates.values)
            .sortedByDescending { it.createdAtEpochMs }
    }.distinctUntilChanged { old, new ->
        old.size == new.size && old.indices.all { i -> old[i].isStructurallyEqualTo(new[i]) }
    }

    override suspend fun getDownload(downloadId: String): DownloadRecord? = privateDownloads.value[downloadId] ?: withContext(ioDispatcher) {
        downloadDao.getById(downloadId)?.toDomain()
    }

    override suspend fun enqueueDownload(request: EnqueueDownloadRequest): Result<String> = runCatching {
        val now = clock()
        val record = DownloadRecord(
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
        if (request.isPrivate) {
            privateDownloads.update { it + (record.id to record) }
        } else {
            withContext(ioDispatcher) {
                downloadDao.upsert(record.toEntity())
            }
        }
        portOrNull()?.startTransfer(record.id, request.headers)
        record.id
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
        val now = clock()
        val record = DownloadRecord(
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
        if (isPrivate) {
            privateDownloads.update { it + (id to record) }
        } else {
            withContext(ioDispatcher) {
                downloadDao.upsert(record.toEntity())
            }
            telemetryRecorder.recordUsage(TelemetryMetric.DownloadsSaved)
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
        val now = clock()
        val record = DownloadRecord(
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
        if (isPrivate) {
            privateDownloads.update { it + (id to record) }
        } else {
            withContext(ioDispatcher) {
                downloadDao.upsert(record.toEntity())
            }
            telemetryRecorder.recordUsage(TelemetryMetric.DownloadsFailed)
        }
    }

    override suspend fun updateTransferMetadata(
        downloadId: String,
        partialFilePath: String?,
        totalBytes: Long?,
        eTag: String?,
        supportsRanges: Boolean,
    ) {
        val now = clock()
        val priv = privateDownloads.value[downloadId]
        if (priv != null) {
            privateDownloads.update { map ->
                val cur = map[downloadId] ?: return@update map
                map + (
                    downloadId to cur.copy(
                        partialFilePath = partialFilePath ?: cur.partialFilePath,
                        totalBytes = totalBytes ?: cur.totalBytes,
                        eTag = eTag ?: cur.eTag,
                        supportsRanges = supportsRanges,
                        status = DownloadStatus.DOWNLOADING,
                        failureReason = null,
                        updatedAtEpochMs = now,
                    )
                    )
            }
            return
        }
        withContext(ioDispatcher) {
            val entity = downloadDao.getById(downloadId) ?: return@withContext
            downloadDao.upsert(
                entity.copy(
                    partialFilePath = partialFilePath ?: entity.partialFilePath,
                    totalBytes = totalBytes ?: entity.totalBytes,
                    eTag = eTag ?: entity.eTag,
                    supportsRanges = supportsRanges,
                    status = DownloadStatus.DOWNLOADING.name,
                    failureReason = null,
                    updatedAtEpochMs = now,
                ),
            )
        }
    }

    override suspend fun updateProgress(
        downloadId: String,
        bytesDownloaded: Long,
        totalBytes: Long?,
    ) {
        _downloadProgress.update { map ->
            val resolvedTotal = totalBytes ?: map[downloadId]?.totalBytes
            map + (downloadId to DownloadProgress(bytesDownloaded = bytesDownloaded, totalBytes = resolvedTotal))
        }
        val now = clock()
        val lastCheckpoint = lastDbProgressCheckpointMs[downloadId]
        val shouldPersistCheckpoint = lastCheckpoint == null ||
            now - lastCheckpoint >= PROGRESS_DB_CHECKPOINT_INTERVAL_MS
        if (!shouldPersistCheckpoint) return
        lastDbProgressCheckpointMs[downloadId] = now

        if (privateDownloads.value.containsKey(downloadId)) {
            privateDownloads.update { map ->
                val cur = map[downloadId] ?: return@update map
                map + (
                    downloadId to cur.copy(
                        bytesDownloaded = bytesDownloaded,
                        totalBytes = totalBytes ?: cur.totalBytes,
                        updatedAtEpochMs = now,
                    )
                    )
            }
            return
        }
        withContext(ioDispatcher) {
            downloadDao.updateProgress(downloadId, bytesDownloaded, totalBytes, now)
        }
    }

    override suspend fun markCompleted(
        downloadId: String,
        destinationUri: String,
        bytesDownloaded: Long,
        totalBytes: Long?,
    ) {
        _downloadProgress.update { it - downloadId }
        lastDbProgressCheckpointMs.remove(downloadId)
        val now = clock()
        if (privateDownloads.value.containsKey(downloadId)) {
            privateDownloads.update { map ->
                val cur = map[downloadId] ?: return@update map
                map + (
                    downloadId to cur.copy(
                        destinationUri = destinationUri,
                        partialFilePath = null,
                        bytesDownloaded = bytesDownloaded,
                        totalBytes = totalBytes ?: bytesDownloaded,
                        status = DownloadStatus.COMPLETED,
                        failureReason = null,
                        updatedAtEpochMs = now,
                    )
                    )
            }
            return
        }
        withContext(ioDispatcher) {
            val entity = downloadDao.getById(downloadId) ?: return@withContext
            downloadDao.upsert(
                entity.copy(
                    destinationUri = destinationUri,
                    partialFilePath = null,
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = totalBytes ?: bytesDownloaded,
                    status = DownloadStatus.COMPLETED.name,
                    failureReason = null,
                    updatedAtEpochMs = now,
                ),
            )
            telemetryRecorder.recordUsage(TelemetryMetric.DownloadsSaved)
        }
    }

    override suspend fun markFailed(
        downloadId: String,
        reason: DownloadFailureReason,
    ) {
        flushPendingProgressCheckpoint(downloadId)
        val isPrivate = privateDownloads.value.containsKey(downloadId)
        updateRecordStatus(downloadId, DownloadStatus.FAILED, reason)
        if (!isPrivate) {
            telemetryRecorder.recordUsage(TelemetryMetric.DownloadsFailed)
        }
    }

    override suspend fun pauseDownload(downloadId: String) {
        portOrNull()?.pauseTransfer(downloadId)
        markPausedInStore(downloadId)
    }

    override suspend fun resumeDownload(downloadId: String) {
        if (markQueuedInStore(downloadId)) {
            portOrNull()?.startTransfer(downloadId)
        }
    }

    override suspend fun cancelDownload(downloadId: String) {
        portOrNull()?.cancelTransfer(downloadId)
        markCancelledInStore(downloadId)
    }

    override suspend fun markPausedInStore(downloadId: String) {
        flushPendingProgressCheckpoint(downloadId)
        updateRecordStatus(downloadId, DownloadStatus.PAUSED, null)
    }

    override suspend fun markCancelledInStore(downloadId: String) {
        _downloadProgress.update { it - downloadId }
        lastDbProgressCheckpointMs.remove(downloadId)
        val current = getDownload(downloadId)
        val isPrivate = current?.isPrivate ?: privateDownloads.value.containsKey(downloadId)
        deletePartialFile(current?.partialFilePath)
        updateRecordStatus(downloadId, DownloadStatus.CANCELLED, null)
        if (!isPrivate) {
            telemetryRecorder.recordUsage(TelemetryMetric.DownloadsCancelled)
        }
    }

    override suspend fun markQueuedInStore(downloadId: String): Boolean {
        val current = getDownload(downloadId) ?: return false
        if (current.status != DownloadStatus.PAUSED && current.status != DownloadStatus.FAILED) {
            return false
        }
        updateRecordStatus(downloadId, DownloadStatus.QUEUED, null)
        return true
    }

    override suspend fun retryDownload(downloadId: String) {
        val current = getDownload(downloadId) ?: return
        if (current.status != DownloadStatus.FAILED && current.status != DownloadStatus.CANCELLED) return
        if (current.status == DownloadStatus.CANCELLED) {
            deletePartialFile(current.partialFilePath)
        }
        updateRecordStatus(downloadId, DownloadStatus.QUEUED, null)
        portOrNull()?.startTransfer(downloadId)
    }

    override suspend fun removeDownload(downloadId: String, deleteFile: Boolean) {
        _downloadProgress.update { it - downloadId }
        lastDbProgressCheckpointMs.remove(downloadId)
        portOrNull()?.cancelTransfer(downloadId)
        val current = getDownload(downloadId)
        deletePartialFile(current?.partialFilePath)
        if (deleteFile) {
            withContext(ioDispatcher) {
                deleteDestinationUri(current?.destinationUri)
            }
        }
        if (privateDownloads.value.containsKey(downloadId)) {
            privateDownloads.update { it - downloadId }
        } else {
            withContext(ioDispatcher) {
                downloadDao.deleteById(downloadId)
            }
        }
    }

    override suspend fun deleteDownloads(ids: Set<String>, deleteFile: Boolean) {
        if (ids.isEmpty()) return
        coroutineScope {
            ids.map { id ->
                async { removeDownload(id, deleteFile) }
            }.awaitAll()
        }
    }

    override fun commitPendingDeletions(ids: Set<String>, deleteFile: Boolean) {
        if (ids.isEmpty()) return
        applicationScope.launch {
            deleteDownloads(ids, deleteFile)
        }
    }

    override suspend fun pauseDownloads(ids: Set<String>) {
        if (ids.isEmpty()) return
        coroutineScope {
            ids.map { id ->
                async { pauseDownload(id) }
            }.awaitAll()
        }
    }

    override suspend fun resumeDownloads(ids: Set<String>) {
        if (ids.isEmpty()) return
        coroutineScope {
            ids.map { id ->
                async { resumeDownload(id) }
            }.awaitAll()
        }
    }

    override suspend fun renameDownload(downloadId: String, newFileName: String): Result<Unit> {
        val sanitized = newFileName.trim()
        if (sanitized.isEmpty() || sanitized.contains('/') || sanitized.contains('\\')) {
            return Result.failure(IllegalArgumentException("Invalid file name"))
        }
        val current = getDownload(downloadId)
            ?: return Result.failure(IllegalStateException("Download not found: $downloadId"))
        if (current.fileName == sanitized) {
            return Result.success(Unit)
        }
        val updatedUri = withContext(ioDispatcher) {
            renameDestinationUri(current.destinationUri, sanitized)
        }
        if (privateDownloads.value.containsKey(downloadId)) {
            privateDownloads.update { map ->
                val cur = map[downloadId] ?: return@update map
                map + (downloadId to cur.copy(fileName = sanitized, destinationUri = updatedUri))
            }
        } else {
            withContext(ioDispatcher) {
                downloadDao.updateFileName(
                    id = downloadId,
                    fileName = sanitized,
                    destinationUri = updatedUri,
                )
            }
        }
        return Result.success(Unit)
    }

    override suspend fun clearCompleted() {
        privateDownloads.update { map ->
            map.filterValues { it.status != DownloadStatus.COMPLETED }
        }
        withContext(ioDispatcher) {
            downloadDao.deleteCompleted()
        }
    }

    override suspend fun onPrivateSessionEnded() {
        val snapshot = privateDownloads.value
        if (snapshot.isEmpty()) return
        privateDownloads.value = emptyMap()
        val port = portOrNull()
        snapshot.values.forEach { record ->
            if (record.status == DownloadStatus.QUEUED ||
                record.status == DownloadStatus.DOWNLOADING ||
                record.status == DownloadStatus.PAUSED
            ) {
                port?.cancelTransfer(record.id)
                deletePartialFile(record.partialFilePath)
            }
            // Note: COMPLETED private download files on device storage are intentionally preserved (Fenix parity).
        }
    }

    private suspend fun flushPendingProgressCheckpoint(downloadId: String) {
        lastDbProgressCheckpointMs.remove(downloadId)
        val latest = _downloadProgress.value[downloadId] ?: return
        val now = clock()
        if (privateDownloads.value.containsKey(downloadId)) {
            privateDownloads.update { map ->
                val cur = map[downloadId] ?: return@update map
                map + (
                    downloadId to cur.copy(
                        bytesDownloaded = latest.bytesDownloaded,
                        totalBytes = latest.totalBytes ?: cur.totalBytes,
                        updatedAtEpochMs = now,
                    )
                    )
            }
        } else {
            withContext(ioDispatcher) {
                downloadDao.updateProgress(downloadId, latest.bytesDownloaded, latest.totalBytes, now)
            }
        }
    }

    private suspend fun updateRecordStatus(
        downloadId: String,
        status: DownloadStatus,
        reason: DownloadFailureReason?,
    ) {
        val now = clock()
        if (privateDownloads.value.containsKey(downloadId)) {
            privateDownloads.update { map ->
                val cur = map[downloadId] ?: return@update map
                map + (
                    downloadId to cur.copy(
                        status = status,
                        failureReason = reason,
                        updatedAtEpochMs = now,
                    )
                    )
            }
            return
        }
        withContext(ioDispatcher) {
            downloadDao.updateStatus(downloadId, status.name, reason?.name, now)
        }
    }

    private suspend fun deletePartialFile(partialPath: String?) {
        if (partialPath.isNullOrBlank()) return
        withContext(ioDispatcher) {
            runCatching { File(partialPath).delete() }
        }
    }

    private fun portOrNull(): DownloadTransferPort? = runCatching { transferPort.get().orElse(null) }.getOrNull()

    private companion object {
        const val PROGRESS_DB_CHECKPOINT_INTERVAL_MS = 5_000L
    }
}
