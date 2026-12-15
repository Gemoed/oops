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
package com.common.oops.service

import android.content.Intent
import com.common.oops.core.data.downloads.DownloadRepository
import com.common.oops.core.data.downloads.DownloadTransferRunner
import com.common.oops.core.data.test.repository.FakeDownloadRepository
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import kotlinx.coroutines.Dispatchers
import okhttp3.Call
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DownloadForegroundServiceTest {

    @Test
    fun `notificationIdFor never collides with foreground service notification id`() {
        val foregroundId = 4_102
        val sampleIds = listOf("", "0", "dl-1", "dl-2", "download-4102", Int.MIN_VALUE.toString())
        for (id in sampleIds) {
            assertNotEquals(foregroundId, DownloadForegroundService.notificationIdFor(id))
            assertTrue(DownloadForegroundService.notificationIdFor(id) >= 10_000)
        }
    }

    @Test
    fun `pause and cancel intents update store without triggering transfer port recursion`() {
        val fakeDelegate = FakeDownloadRepository()
        val sampleRecord = DownloadRecord(
            id = "dl-1",
            url = "https://example.org/file.zip",
            fileName = "file.zip",
            status = DownloadStatus.DOWNLOADING,
            createdAtEpochMs = 1_000L,
            updatedAtEpochMs = 1_000L,
        )
        val latch = CountDownLatch(2)
        val storePauseCalls = AtomicInteger(0)
        val publicPauseCalls = AtomicInteger(0)
        val storeCancelCalls = AtomicInteger(0)
        val publicCancelCalls = AtomicInteger(0)

        val trackingRepo = object : DownloadRepository by fakeDelegate {
            override suspend fun getDownload(downloadId: String): DownloadRecord? = sampleRecord.takeIf { it.id == downloadId }

            override suspend fun pauseDownload(downloadId: String) {
                publicPauseCalls.incrementAndGet()
            }

            override suspend fun markPausedInStore(downloadId: String) {
                storePauseCalls.incrementAndGet()
                latch.countDown()
            }

            override suspend fun cancelDownload(downloadId: String) {
                publicCancelCalls.incrementAndGet()
            }

            override suspend fun markCancelledInStore(downloadId: String) {
                storeCancelCalls.incrementAndGet()
                latch.countDown()
            }
        }

        val controller = Robolectric.buildService(DownloadForegroundService::class.java).create()
        val service = controller.get()
        service.downloadRepository = trackingRepo
        service.transferRunner = DownloadTransferRunner(
            appContext = service.applicationContext,
            callFactory = Call.Factory { error("Unused in pause/cancel test: $it") },
            downloadRepository = trackingRepo,
            ioDispatcher = Dispatchers.Unconfined,
        )

        service.onStartCommand(
            Intent(service, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_PAUSE
                putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, "dl-1")
            },
            0,
            1,
        )
        service.onStartCommand(
            Intent(service, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_CANCEL
                putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, "dl-1")
            },
            0,
            2,
        )
        assertTrue(latch.await(3, TimeUnit.SECONDS))
        Shadows.shadowOf(service.mainLooper).idle()

        assertEquals(1, storePauseCalls.get())
        assertEquals(1, storeCancelCalls.get())
        assertEquals(0, publicPauseCalls.get())
        assertEquals(0, publicCancelCalls.get())
    }
}
