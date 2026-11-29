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
package com.common.lore.core.browser

import android.graphics.Bitmap
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame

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
}
