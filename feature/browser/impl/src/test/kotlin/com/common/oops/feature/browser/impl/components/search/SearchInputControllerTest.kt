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
package com.common.oops.feature.browser.impl.components.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.ui.text.TextRange
import com.common.oops.core.model.browser.UrlAutocompleteResult
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchInputControllerTest {

    private fun autocomplete(input: String, completedUrl: String, suffix: String) = UrlAutocompleteResult(
        input = input,
        completedUrl = completedUrl,
        completionSuffix = suffix,
    )

    private fun SearchInputController.typeUserText(text: String) {
        textFieldState.edit {
            replace(0, length, text)
            selection = TextRange(text.length)
        }
        onSnapshotChanged(
            text = text,
            selection = TextRange(text.length),
            enabled = true,
            syncedQuery = "",
        )
    }

    @Test
    fun `completion suffix stays out of editable text with collapsed cursor and resolves on submit`() {
        val state = TextFieldState(initialText = "", initialSelection = TextRange.Zero)
        val queries = mutableListOf<String>()
        val controller = SearchInputController(
            textFieldState = state,
            onQueryChanged = queries::add,
        )
        controller.onSnapshotChanged("", TextRange.Zero, enabled = true, syncedQuery = "")

        controller.typeUserText("goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )

        // User-owned text never contains the completion suffix, and selection stays collapsed.
        assertEquals("goo", state.text.toString())
        assertEquals(TextRange(3), state.selection)
        assertEquals("goo", controller.completionInput)
        assertEquals("gle.com", controller.completionSuffix)
        assertEquals("google.com", controller.displayText)
        assertEquals("google.com", controller.submissionText())
        assertEquals(listOf("goo"), queries)

        // Explicit selection/copy operates on user text only, never over a suffix.
        state.edit { selectAll() }
        assertEquals("goo", state.text.toString())
        assertEquals(TextRange(0, 3), state.selection)
        assertEquals("goo", controller.submissionText(rawInput = "goo"))
        assertEquals("https://other.example", controller.submissionText("https://other.example"))
    }

    @Test
    fun `backspace clears suffix and typing resumes completion`() {
        val state = TextFieldState(initialText = "", initialSelection = TextRange.Zero)
        val controller = SearchInputController(textFieldState = state)
        controller.onSnapshotChanged("", TextRange.Zero, enabled = true, syncedQuery = "")
        controller.typeUserText("goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )
        assertEquals("gle.com", controller.completionSuffix)

        state.edit {
            replace(0, length, "go")
            selection = TextRange(2)
        }
        controller.onSnapshotChanged("go", TextRange(2), enabled = true, syncedQuery = "goo")
        assertTrue(controller.completionSuffix.isEmpty())
        assertEquals("go", state.text.toString())
        assertEquals(TextRange(2), state.selection)

        // Even an autocomplete result arriving while deletion is flagged stays hidden.
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "go",
            urlAutocomplete = autocomplete("go", "google.com", "ogle.com"),
            activeBangKey = null,
        )
        assertTrue(controller.completionSuffix.isEmpty())
        assertEquals("go", state.text.toString())
        assertEquals("go", controller.submissionText())

        controller.typeUserText("goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )
        assertEquals("gle.com", controller.completionSuffix)
        assertEquals("google.com", controller.submissionText())
    }

    @Test
    fun `typing after deletion clears isDeleting and restores completion preview`() {
        val state = TextFieldState(initialText = "goo", initialSelection = TextRange(3))
        val controller = SearchInputController(textFieldState = state)
        controller.onSnapshotChanged("goo", TextRange(3), enabled = true, syncedQuery = "goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )
        assertEquals("gle.com", controller.completionSuffix)

        state.edit {
            replace(0, length, "go")
            selection = TextRange(2)
        }
        controller.onSnapshotChanged("go", TextRange(2), enabled = true, syncedQuery = "goo")
        assertTrue(controller.completionSuffix.isEmpty())

        // User types again back to a prefix matching an autocomplete result.
        state.edit {
            replace(0, length, "goo")
            selection = TextRange(3)
        }
        controller.onSnapshotChanged("goo", TextRange(3), enabled = true, syncedQuery = "goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )
        assertEquals("goo", state.text.toString())
        assertEquals("gle.com", controller.completionSuffix)
        assertEquals("google.com", controller.submissionText())
    }

    @Test
    fun `clear resets editable text completion suffix and notifies clear action`() {
        val state = TextFieldState(initialText = "", initialSelection = TextRange.Zero)
        var clearCalls = 0
        val controller = SearchInputController(
            textFieldState = state,
            onClearQuery = { clearCalls++ },
        )
        controller.onSnapshotChanged("", TextRange.Zero, enabled = true, syncedQuery = "")
        controller.typeUserText("goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )

        controller.clear()
        assertEquals("", state.text.toString())
        assertEquals(TextRange.Zero, state.selection)
        assertTrue(controller.completionSuffix.isEmpty())
        assertEquals("", controller.displayText)
        assertEquals("", controller.submissionText())
        assertEquals(1, clearCalls)

        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )
        assertTrue(controller.completionSuffix.isEmpty())
    }

    @Test
    fun `bang switch syncs text with collapsed cursor and clears completion`() {
        val state = TextFieldState(initialText = "", initialSelection = TextRange.Zero)
        val queries = mutableListOf<String>()
        val controller = SearchInputController(
            textFieldState = state,
            onQueryChanged = queries::add,
            initialActiveBangKey = null,
        )
        controller.onSnapshotChanged("", TextRange.Zero, enabled = true, syncedQuery = "")
        controller.typeUserText("goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )
        assertEquals("gle.com", controller.completionSuffix)
        queries.clear()

        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "kotlin",
            urlAutocomplete = autocomplete("kotlin", "kotlinlang.org", "lang.org"),
            activeBangKey = "g",
        )

        assertEquals("kotlin", state.text.toString())
        assertEquals(TextRange(6), state.selection)
        assertTrue(controller.completionSuffix.isEmpty())
        assertEquals("kotlin", controller.submissionText())
        assertTrue(queries.isEmpty())
    }

    @Test
    fun `reset text selects only user input and never includes completion suffix`() {
        val state = TextFieldState(initialText = "", initialSelection = TextRange.Zero)
        val controller = SearchInputController(textFieldState = state)
        controller.onSnapshotChanged("", TextRange.Zero, enabled = true, syncedQuery = "")
        controller.typeUserText("goo")
        controller.syncFromEnvironment(
            enabled = true,
            syncedQuery = "goo",
            urlAutocomplete = autocomplete("goo", "google.com", "gle.com"),
            activeBangKey = null,
        )

        controller.resetText("https://example.org", selectAll = true)
        assertEquals("https://example.org", state.text.toString())
        assertEquals(TextRange(0, "https://example.org".length), state.selection)
        assertTrue(controller.completionSuffix.isEmpty())
        assertEquals("https://example.org", controller.displayText)
    }
}
