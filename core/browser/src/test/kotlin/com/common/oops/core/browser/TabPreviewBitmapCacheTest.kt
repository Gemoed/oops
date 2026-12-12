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
package com.common.oops.core.browser

import android.graphics.Bitmap
import android.graphics.Color
import com.common.oops.core.browser.internal.thumbnails.BitmapCaptureValidator
import com.common.oops.core.browser.internal.thumbnails.LruTabThumbnailCache
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class TabPreviewBitmapCacheTest {

    private val createdTabIds = mutableListOf<String>()

    @After
    fun tearDown() {
        TabPreviewBitmapCache.removeAll(createdTabIds)
        createdTabIds.clear()
    }

    @Test
    fun `putPreallocated keeps synchronous cache availability across thumbnail refreshes`() {
        val tabId = "preview-tab-1"
        createdTabIds += tabId

        val initialBitmap = Bitmap.createBitmap(32, 48, Bitmap.Config.ARGB_8888)
        TabPreviewBitmapCache.putPreallocated(tabId, initialBitmap)

        val firstCached = TabPreviewBitmapCache.get(tabId)
        assertNotNull(firstCached)
        assertEquals(32, firstCached.width)
        assertEquals(48, firstCached.height)

        // Simulates prepareTabsTransition() / onPageStop refreshing the same tab's preview
        val refreshedBitmap = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888)
        TabPreviewBitmapCache.putPreallocated(tabId, refreshedBitmap)

        val secondCached = TabPreviewBitmapCache.get(tabId)
        assertNotNull(secondCached)
        assertNotSame(firstCached, secondCached)
        assertEquals(40, secondCached.width)
        assertEquals(60, secondCached.height)
    }

    @Test
    fun `observeThumbnail emits updates only for the modified tabId slot`() = runTest {
        val tabA = "isolated-tab-a"
        val tabB = "isolated-tab-b"
        createdTabIds += tabA
        createdTabIds += tabB

        val emissionsA = mutableListOf<Bitmap?>()
        val emissionsB = mutableListOf<Bitmap?>()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val jobA = backgroundScope.launch(dispatcher) {
            TabPreviewBitmapCache.observeThumbnail(tabA).collect { emissionsA.add(it) }
        }
        val jobB = backgroundScope.launch(dispatcher) {
            TabPreviewBitmapCache.observeThumbnail(tabB).collect { emissionsB.add(it) }
        }

        assertEquals(1, emissionsA.size)
        assertNull(emissionsA.single())
        assertEquals(1, emissionsB.size)
        assertNull(emissionsB.single())

        val bitmapA1 = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        TabPreviewBitmapCache.putPreallocated(tabA, bitmapA1)
        val bitmapA2 = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        TabPreviewBitmapCache.putPreallocated(tabA, bitmapA2)

        assertEquals(3, emissionsA.size)
        assertNotNull(emissionsA.last())
        assertEquals(1, emissionsB.size)

        jobA.cancel()
        jobB.cancel()
    }

    @Test
    fun `isValidNonBlackCapture rejects solid black and transparent bitmaps`() {
        val transparent = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        assertFalse(BitmapCaptureValidator.isValidNonBlackCapture(transparent))

        val solidBlack = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }
        assertFalse(BitmapCaptureValidator.isValidNonBlackCapture(solidBlack))

        val validPage = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(18, 18, 18))
        }
        assertTrue(BitmapCaptureValidator.isValidNonBlackCapture(validPage))
    }

    @Test
    fun `LruTabThumbnailCache entryRemoved clears evicted bitmapFlow and isolates unrelated tabs`() = runTest {
        // 32x32 ARGB_8888 = 4096 bytes = 4 KB; capacity 6 KB fits 1 entry and evicts on 2nd insert.
        val cache = LruTabThumbnailCache(maxMemoryKb = 6)
        val emissionsA = mutableListOf<Bitmap?>()
        val emissionsB = mutableListOf<Bitmap?>()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)

        val jobA = backgroundScope.launch(dispatcher) {
            cache.observeThumbnail("tab-a").collect { emissionsA.add(it) }
        }
        val jobB = backgroundScope.launch(dispatcher) {
            cache.observeThumbnail("tab-b").collect { emissionsB.add(it) }
        }

        val bitmapA = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        cache.putPreallocated("tab-a", bitmapA)
        assertNotNull(cache.get("tab-a"))
        assertNotNull(emissionsA.last())
        assertEquals(1, emissionsB.size)

        val bitmapB = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        cache.putPreallocated("tab-b", bitmapB)

        // Evicting tab-a clears both LruCache and tab-a's StateFlow so bitmapA is not retained.
        assertNull(cache.get("tab-a"))
        assertNull(emissionsA.last())
        assertNotNull(cache.get("tab-b"))
        assertNotNull(emissionsB.last())

        jobA.cancel()
        jobB.cancel()
    }
}
