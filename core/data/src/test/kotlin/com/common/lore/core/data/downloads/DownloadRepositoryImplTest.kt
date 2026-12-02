/*
 * Copyright 2026 Lore Project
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
package com.common.lore.core.data.downloads

import com.common.lore.core.database.dao.DownloadDao
import com.common.lore.core.database.model.DownloadEntity
import com.common.lore.core.model.browser.DownloadFailureReason
import com.common.lore.core.model.browser.DownloadStatus
import com.common.lore.core.model.browser.EnqueueDownloadRequest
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

        override fun observeDownloads(): Flow<List<DownloadEntity>> = store.map { map ->
            map.values.sortedByDescending { it.createdAtEpochMs }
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
}
