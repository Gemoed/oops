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
package com.common.oops.core.data.repository

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class AndroidClipboardRepositoryTest {

    @Test
    fun `getCopiedUrl returns null when ClipboardManager throws SecurityException`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val repo = AndroidClipboardRepository(
            context = context,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            primaryClipTextReader = { throw SecurityException("Clipboard access denied") },
        )

        assertNull(repo.getCopiedUrl())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `getCopiedUrl extracts valid URL from clipboard`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("url", "Check https://example.org/docs"))
        val repo = AndroidClipboardRepository(
            context = context,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        assertEquals("https://example.org/docs", repo.getCopiedUrl())
    }

    @Test
    fun `getCopiedUrl caches snapshot across repeated blank-query checks without redundant reads`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        var readCount = 0
        val repo = AndroidClipboardRepository(
            context = context,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            primaryClipTextReader = {
                readCount++
                "https://cached.example/page"
            },
            clipChangeListenerRegistrar = {},
        )

        assertEquals("https://cached.example/page", repo.getCopiedUrl())
        assertEquals("https://cached.example/page", repo.getCopiedUrl())
        assertEquals(1, readCount)
    }

    @Test
    fun `getCopiedUrl propagates CancellationException`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val repo = AndroidClipboardRepository(
            context = context,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            primaryClipTextReader = { throw CancellationException("cancelled") },
        )

        assertFailsWith<CancellationException> {
            repo.getCopiedUrl()
        }
    }
}
