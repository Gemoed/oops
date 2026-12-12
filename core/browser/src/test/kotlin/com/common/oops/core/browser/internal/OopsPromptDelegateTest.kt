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
package com.common.oops.core.browser.internal

import android.content.Context
import android.net.Uri
import com.common.oops.core.browser.internal.delegates.OopsPromptDelegate
import com.common.oops.core.browser.internal.delegates.UploadTempFileCopier
import com.common.oops.core.browser.internal.state.PendingInteraction
import com.common.oops.core.browser.internal.state.TabScopedInteractionQueue
import com.common.oops.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PromptDelegate.ChoicePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.ColorPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.DateTimePrompt
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class OopsPromptDelegateTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val session = GeckoSession()

    @Test
    fun `UploadTempFileCopier rejects non-content URIs and cleans up stale cache uploads`() {
        assertNull(UploadTempFileCopier.toFileUri(context, Uri.parse("file:///etc/passwd")))
        assertNull(UploadTempFileCopier.toFileUri(context, Uri.parse("https://example.com/file.txt")))

        val uploadDir = File(context.cacheDir, "uploads").apply { mkdirs() }
        val staleFile = File(uploadDir, "old.txt").apply {
            writeText("stale")
            setLastModified(1_000L)
        }
        val freshFile = File(uploadDir, "fresh.txt").apply {
            writeText("fresh")
            setLastModified(100_000L)
        }

        UploadTempFileCopier.cleanupStaleUploads(context, nowMs = 95_000L, maxAgeMs = 10_000L)
        assertFalse(staleFile.exists())
        assertTrue(freshFile.exists())
        freshFile.delete()
    }

    @Test
    fun `onChoicePrompt, onDateTimePrompt, and onColorPrompt enqueue and resolve cleanly`() = runTest {
        val queue = TabScopedInteractionQueue()
        val scope = TestScope(testScheduler)
        val delegate = OopsPromptDelegate(
            appContext = context,
            appScope = scope,
            ioDispatcher = kotlin.coroutines.EmptyCoroutineContext.let { kotlinx.coroutines.Dispatchers.Unconfined },
            interactionQueue = queue,
            tabId = "tab-1",
            originProvider = { "https://example.com/form" },
        )

        val choiceCtor = ChoicePrompt::class.java.declaredConstructors.first { it.parameterCount == 6 }
        choiceCtor.isAccessible = true
        val choice = ChoicePrompt.Choice::class.java.declaredConstructors.first { it.parameterCount == 0 }.apply {
            isAccessible = true
        }.newInstance() as ChoicePrompt.Choice
        ChoicePrompt.Choice::class.java.getDeclaredField("id").apply {
            isAccessible = true
            set(choice, "opt-1")
        }
        ChoicePrompt.Choice::class.java.getDeclaredField("label").apply {
            isAccessible = true
            set(choice, "Option 1")
        }

        val choicePrompt = choiceCtor.newInstance(
            "c1",
            "Choose",
            "Pick one",
            ChoicePrompt.Type.SINGLE,
            arrayOf(choice),
            null,
        ) as ChoicePrompt
        val choiceResult = delegate.onChoicePrompt(session, choicePrompt)
        val choiceReq = assertIs<BrowserInteractionRequest.ChoicePrompt>(queue.current.value)
        assertEquals("opt-1", choiceReq.choices.single().id)
        queue.takeIfMatches<PendingInteraction.ChoicePrompt>(choiceReq.requestId) { it.resolve(listOf("opt-1")) }
        assertTrue(choiceResult.poll(100) != null)

        val colorCtor = ColorPrompt::class.java.declaredConstructors.first { it.parameterCount == 5 }
        colorCtor.isAccessible = true
        val colorPrompt = colorCtor.newInstance("col1", "Pick color", "#0C4BF2", arrayOf("#FFFFFF"), null) as ColorPrompt
        val colorResult = delegate.onColorPrompt(session, colorPrompt)
        val colorReq = assertIs<BrowserInteractionRequest.ColorPrompt>(queue.current.value)
        assertEquals("#0C4BF2", colorReq.defaultValue)
        queue.takeIfMatches<PendingInteraction.ColorPrompt>(colorReq.requestId) { it.resolve("#FF0000") }
        assertTrue(colorResult.poll(100) != null)

        val dateCtor = DateTimePrompt::class.java.declaredConstructors.first { it.parameterCount == 8 }
        dateCtor.isAccessible = true
        val datePrompt = dateCtor.newInstance(
            "dt1",
            "Pick date",
            DateTimePrompt.Type.DATE,
            "2026-12-12",
            "2026-01-01",
            "2026-12-31",
            "1",
            null,
        ) as DateTimePrompt
        val dateResult = delegate.onDateTimePrompt(session, datePrompt)
        val dateReq = assertIs<BrowserInteractionRequest.DateTimePrompt>(queue.current.value)
        assertEquals("2026-12-12", dateReq.defaultValue)
        queue.takeIfMatches<PendingInteraction.DateTimePrompt>(dateReq.requestId) { it.resolve("2026-12-20") }
        assertTrue(dateResult.poll(100) != null)
    }
}
