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

import com.common.oops.core.database.dao.DownloadDao
import com.common.oops.core.database.model.DownloadEntity
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.core.model.browser.EnqueueDownloadRequest
import com.common.oops.core.model.telemetry.TelemetryMetric
import dagger.Lazy
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadRepositoryImplTest {

    private class FakeDownloadDao : DownloadDao {
        private val store = MutableStateFlow<Map<String, DownloadEntity>>(emptyMap())
        var updateProgressCallCount = 0
            private set

        override fun observeDownloads(limit: Int): Flow<List<DownloadEntity>> = store.map { map ->
            map.values.sortedByDescending { it.createdAtEpochMs }.take(limit)
        }

        override suspend fun getById(id: String): DownloadEntity? = store.value[id]

        override suspend fun upsert(entity: DownloadEntity) {
            store.update { it + (entity.id to entity) }
        }

        override suspend fun updateProgress(
            id: String,
            bytesDownloaded: Long,
            totalBytes: Long?,
            updatedAtEpochMs: Long,
        ) {
            updateProgressCallCount++
            store.update { map ->
                val cur = map[id] ?: return@update map
                map + (id to cur.copy(bytesDownloaded = bytesDownloaded, totalBytes = totalBytes, updatedAtEpochMs = updatedAtEpochMs))
            }
        }

        override suspend fun updateStatus(
            id: String,
            status: String,
            failureReason: String?,
            updatedAtEpochMs: Long,
        ) {
            store.update { map ->
                val cur = map[id] ?: return@update map
                map + (id to cur.copy(status = status, failureReason = failureReason, updatedAtEpochMs = updatedAtEpochMs))
            }
        }

        override suspend fun updateFileName(
            id: String,
            fileName: String,
            destinationUri: String?,
        ) {
            store.update { map ->
                val cur = map[id] ?: return@update map
                map + (id to cur.copy(fileName = fileName, destinationUri = destinationUri))
            }
        }

        override suspend fun deleteById(id: String) {
            store.update { it - id }
        }

        override suspend fun deleteCompleted() {
            store.update { map -> map.filterValues { it.status != DownloadStatus.COMPLETED.name } }
        }
    }

    private class RecordingTransferPort : DownloadTransferPort {
        val started = mutableListOf<String>()
        val paused = mutableListOf<String>()
        val cancelled = mutableListOf<String>()

        override fun startTransfer(downloadId: String, headers: Map<String, String>) {
            started += downloadId
        }

        override fun pauseTransfer(downloadId: String) {
            paused += downloadId
        }

        override fun cancelTransfer(downloadId: String) {
            cancelled += downloadId
        }
    }

    @Test
    fun `normal downloads persist in DAO and support pause, resume, fail, retry`() = runTest {
        val dao = FakeDownloadDao()
        val port = RecordingTransferPort()
        var now = 1_000L
        val repo = DownloadRepositoryImpl(
            downloadDao = dao,
            transferPort = Lazy { Optional.of(port) },
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            deleteDestinationUri = {},
            clock = { ++now },
        )

        repo.enqueueDownload(
            EnqueueDownloadRequest(
                id = "d1",
                fileName = "archive.zip",
                url = "https://example.org/archive.zip",
                totalBytes = 5000L,
                isPrivate = false,
            ),
        )
        assertEquals(listOf("d1"), port.started)
        assertEquals(DownloadStatus.QUEUED, repo.getDownload("d1")?.status)

        repo.pauseDownload("d1")
        assertEquals(listOf("d1"), port.paused)
        assertEquals(DownloadStatus.PAUSED, repo.getDownload("d1")?.status)

        repo.resumeDownload("d1")
        assertEquals(listOf("d1", "d1"), port.started)
        assertEquals(DownloadStatus.QUEUED, repo.getDownload("d1")?.status)

        repo.markFailed("d1", DownloadFailureReason.NETWORK_ERROR)
        assertEquals(DownloadFailureReason.NETWORK_ERROR, repo.getDownload("d1")?.failureReason)

        repo.retryDownload("d1")
        assertEquals(DownloadStatus.QUEUED, repo.getDownload("d1")?.status)
    }

    @Test
    fun `private downloads stay out of DAO and purge on private session end while preserving disk files`() = runTest {
        val dao = FakeDownloadDao()
        val port = RecordingTransferPort()
        val deletedUris = mutableListOf<String?>()
        var now = 10_000L
        val repo = DownloadRepositoryImpl(
            downloadDao = dao,
            transferPort = Lazy { Optional.of(port) },
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            deleteDestinationUri = { deletedUris += it },
            clock = {
                now += 100L
                now
            },
        )

        repo.enqueueDownload(
            EnqueueDownloadRequest(
                id = "priv-active",
                fileName = "secret.pdf",
                url = "https://private.test/secret.pdf",
                isPrivate = true,
            ),
        )
        repo.recordDirectCompletion(
            id = "priv-done",
            fileName = "photo.jpg",
            url = "https://private.test/photo.jpg",
            mimeType = "image/jpeg",
            destinationUri = "content://downloads/public/12",
            bytesDownloaded = 2048L,
            isPrivate = true,
        )
        repo.enqueueDownload(
            EnqueueDownloadRequest(
                id = "norm-1",
                fileName = "normal.pdf",
                url = "https://example.org/normal.pdf",
                isPrivate = false,
            ),
        )

        assertNull(dao.getById("priv-active"))
        assertNull(dao.getById("priv-done"))
        assertEquals(listOf("norm-1", "priv-done", "priv-active"), repo.downloads.first().map { it.id })

        repo.onPrivateSessionEnded()

        assertEquals(listOf("priv-active"), port.cancelled)
        assertTrue(deletedUris.isEmpty())
        assertEquals(listOf("norm-1"), repo.downloads.first().map { it.id })
    }

    @Test
    fun `renameDownload updates file name and destination uri for normal and private downloads`() = runTest {
        val dao = FakeDownloadDao()
        val port = RecordingTransferPort()
        var now = 5_000L
        val repo = DownloadRepositoryImpl(
            downloadDao = dao,
            transferPort = Lazy { Optional.of(port) },
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            deleteDestinationUri = {},
            renameDestinationUri = { _, newName -> "file:///downloads/$newName" },
            clock = { ++now },
        )

        repo.recordDirectCompletion(
            id = "norm-1",
            fileName = "report.pdf",
            url = "https://example.org/report.pdf",
            mimeType = "application/pdf",
            destinationUri = "file:///downloads/report.pdf",
            bytesDownloaded = 1024L,
            isPrivate = false,
        )
        repo.recordDirectCompletion(
            id = "priv-1",
            fileName = "secret.txt",
            url = "https://example.org/secret.txt",
            mimeType = "text/plain",
            destinationUri = "file:///downloads/secret.txt",
            bytesDownloaded = 512L,
            isPrivate = true,
        )

        assertTrue(repo.renameDownload("norm-1", "Q4-report.pdf").isSuccess)
        assertEquals("Q4-report.pdf", repo.getDownload("norm-1")?.fileName)
        assertEquals("file:///downloads/Q4-report.pdf", repo.getDownload("norm-1")?.destinationUri)

        assertTrue(repo.renameDownload("priv-1", "renamed.txt").isSuccess)
        assertEquals("renamed.txt", repo.getDownload("priv-1")?.fileName)
        assertTrue(repo.renameDownload("norm-1", "bad/name.pdf").isFailure)
    }

    @Test
    fun `updateProgress emits live progress every tick while checkpointing Room every 5 seconds`() = runTest {
        val dao = FakeDownloadDao()
        val port = RecordingTransferPort()
        var now = 1_000L
        val repo = DownloadRepositoryImpl(
            downloadDao = dao,
            transferPort = Lazy { Optional.of(port) },
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            deleteDestinationUri = {},
            clock = { now },
        )

        repo.enqueueDownload(
            EnqueueDownloadRequest(
                id = "dl-progress",
                fileName = "archive.zip",
                url = "https://example.org/archive.zip",
                totalBytes = 10_000L,
            ),
        )
        assertEquals(0, dao.updateProgressCallCount)

        // First progress tick records an immediate baseline checkpoint.
        now = 1_250L
        repo.updateProgress("dl-progress", bytesDownloaded = 1_000L, totalBytes = 10_000L)
        assertEquals(1, dao.updateProgressCallCount)
        assertEquals(1_000L, repo.downloadProgress.value["dl-progress"]?.bytesDownloaded)

        // Sub-5s ticks update the in-memory progress stream without hitting Room DAO.
        now = 1_500L
        repo.updateProgress("dl-progress", bytesDownloaded = 2_000L, totalBytes = 10_000L)
        now = 1_750L
        repo.updateProgress("dl-progress", bytesDownloaded = 3_000L, totalBytes = 10_000L)
        now = 6_249L
        repo.updateProgress("dl-progress", bytesDownloaded = 4_000L, totalBytes = 10_000L)
        assertEquals(1, dao.updateProgressCallCount)
        assertEquals(4_000L, repo.downloadProgress.value["dl-progress"]?.bytesDownloaded)

        // At >= 5,000ms since last checkpoint, Room DAO receives the checkpoint.
        now = 6_250L
        repo.updateProgress("dl-progress", bytesDownloaded = 5_000L, totalBytes = 10_000L)
        assertEquals(2, dao.updateProgressCallCount)
        assertEquals(5_000L, dao.getById("dl-progress")?.bytesDownloaded)

        // Pausing immediately flushes pending in-memory progress bytes to Room.
        now = 6_500L
        repo.updateProgress("dl-progress", bytesDownloaded = 5_500L, totalBytes = 10_000L)
        assertEquals(2, dao.updateProgressCallCount)
        repo.pauseDownload("dl-progress")
        assertEquals(3, dao.updateProgressCallCount)
        assertEquals(5_500L, dao.getById("dl-progress")?.bytesDownloaded)
    }

    @Test
    fun `download terminal transitions record counters only for non-private downloads`() = runTest {
        val dao = FakeDownloadDao()
        val metrics = mutableListOf<TelemetryMetric>()
        val recorder = object : com.common.oops.core.model.telemetry.TelemetryRecorder {
            override fun recordUsage(metric: TelemetryMetric) {
                metrics += metric
            }
        }
        val repo = DownloadRepositoryImpl(
            downloadDao = dao,
            transferPort = Lazy { Optional.empty() },
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            deleteDestinationUri = {},
            clock = { 1_000L },
            telemetryRecorder = recorder,
        )

        repo.recordDirectCompletion(
            id = "normal-saved",
            fileName = "a.pdf",
            url = "https://example.org/a.pdf",
            mimeType = "application/pdf",
            destinationUri = "file:///a.pdf",
            bytesDownloaded = 1L,
            isPrivate = false,
        )
        repo.recordDirectCompletion(
            id = "private-saved",
            fileName = "b.pdf",
            url = "https://example.org/b.pdf",
            mimeType = "application/pdf",
            destinationUri = "file:///b.pdf",
            bytesDownloaded = 1L,
            isPrivate = true,
        )
        repo.recordDirectFailure(
            id = "normal-failed",
            fileName = "c.pdf",
            url = "https://example.org/c.pdf",
            mimeType = "application/pdf",
            reason = DownloadFailureReason.NETWORK_ERROR,
            isPrivate = false,
        )
        repo.recordDirectFailure(
            id = "private-failed",
            fileName = "d.pdf",
            url = "https://example.org/d.pdf",
            mimeType = "application/pdf",
            reason = DownloadFailureReason.NETWORK_ERROR,
            isPrivate = true,
        )
        repo.enqueueDownload(
            EnqueueDownloadRequest(
                id = "normal-cancel",
                fileName = "e.pdf",
                url = "https://example.org/e.pdf",
                isPrivate = false,
            ),
        )
        repo.cancelDownload("normal-cancel")
        repo.enqueueDownload(
            EnqueueDownloadRequest(
                id = "private-cancel",
                fileName = "f.pdf",
                url = "https://example.org/f.pdf",
                isPrivate = true,
            ),
        )
        repo.cancelDownload("private-cancel")
        repo.enqueueDownload(
            EnqueueDownloadRequest(
                id = "normal-mark-complete",
                fileName = "g.pdf",
                url = "https://example.org/g.pdf",
                isPrivate = false,
            ),
        )
        repo.markCompleted("normal-mark-complete", "file:///g.pdf", 10L, 10L)

        assertEquals(
            listOf(
                TelemetryMetric.DownloadsSaved,
                TelemetryMetric.DownloadsFailed,
                TelemetryMetric.DownloadsCancelled,
                TelemetryMetric.DownloadsSaved,
            ),
            metrics,
        )
    }
}
