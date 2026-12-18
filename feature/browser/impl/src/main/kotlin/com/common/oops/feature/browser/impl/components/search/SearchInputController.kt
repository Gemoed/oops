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
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import com.common.oops.core.model.browser.UrlAutocompleteResult

/**
 * Owns the user-editable address/search text and the inline URL completion preview.
 *
 * Per `data-model.md` §6, [TextFieldState.text] always equals the user-owned input. The completion
 * suffix is exposed separately as a non-selected visual preview with a collapsed cursor at the end
 * of the input; it is never written into the editable buffer or selected programmatically.
 */
@Stable
internal class SearchInputController(
    val textFieldState: TextFieldState,
    private val onQueryChanged: (String) -> Unit = {},
    private val onClearQuery: () -> Unit = {},
    initialActiveBangKey: String? = null,
) {
    private var previousText: String = textFieldState.text.toString()
    private var previousSelection: TextRange = textFieldState.selection
    private var lastUserTypedLength: Int = textFieldState.text.length
    private var isDeleting: Boolean = false
    private var programmaticText: String? = textFieldState.text.toString()
    private var programmaticSelection: TextRange? = textFieldState.selection
    private var lastActiveBangKey: String? = initialActiveBangKey

    var completionInput: String by mutableStateOf("")
        private set
    var completionSuffix: String by mutableStateOf("")
        private set

    /** Display/completed text = user input + active non-selected completion suffix. */
    val displayText: String
        get() = textFieldState.text.toString() + completionSuffix

    /**
     * Resolves the text to navigate with on submit. When inline completion is active for [rawInput],
     * returns the completed URL; otherwise returns [rawInput] unchanged.
     */
    fun submissionText(rawInput: String = textFieldState.text.toString()): String {
        val current = textFieldState.text.toString()
        return if (
            completionSuffix.isNotEmpty() &&
            completionInput == current &&
            textFieldState.selection == TextRange(current.length) &&
            rawInput == current
        ) {
            rawInput + completionSuffix
        } else {
            rawInput
        }
    }

    fun onSnapshotChanged(
        text: String,
        selection: TextRange,
        enabled: Boolean,
        syncedQuery: String,
    ) {
        if (!enabled) {
            previousText = text
            previousSelection = selection
            return
        }
        if (text == programmaticText && selection == programmaticSelection) {
            programmaticText = null
            programmaticSelection = null
            previousText = text
            previousSelection = selection
            return
        }
        val deleted = text.length < lastUserTypedLength ||
            (text == syncedQuery && previousSelection.length > 0 && selection.length == 0)
        if (text != previousText) {
            isDeleting = deleted
            lastUserTypedLength = text.length
            if (completionSuffix.isNotEmpty() && completionInput != text) {
                clearCompletion()
            }
            if (text != syncedQuery) {
                onQueryChanged(text)
            }
        } else if (deleted) {
            isDeleting = true
            clearCompletion()
        }
        previousText = text
        previousSelection = selection
    }

    fun syncFromEnvironment(
        enabled: Boolean,
        syncedQuery: String,
        urlAutocomplete: UrlAutocompleteResult?,
        activeBangKey: String?,
    ) {
        if (!enabled) {
            clearCompletion()
            return
        }
        val bangChanged = activeBangKey != lastActiveBangKey
        lastActiveBangKey = activeBangKey
        if (bangChanged) {
            clearCompletion()
        }
        val currentText = textFieldState.text.toString()
        if (bangChanged && currentText != syncedQuery) {
            isDeleting = false
            lastUserTypedLength = syncedQuery.length
            replaceProgrammatic(syncedQuery, TextRange(syncedQuery.length))
        } else if (currentText != syncedQuery && !currentText.startsWith(syncedQuery)) {
            replaceProgrammatic(syncedQuery, TextRange(syncedQuery.length))
        }
        val updatedText = textFieldState.text.toString()
        val completion = urlAutocomplete
        val shouldShowCompletion = !isDeleting &&
            activeBangKey == null &&
            completion != null &&
            completion.input == syncedQuery &&
            syncedQuery.isNotEmpty() &&
            updatedText == syncedQuery
        if (shouldShowCompletion) {
            completionInput = syncedQuery
            completionSuffix = completion.completionSuffix
        } else {
            clearCompletion()
        }
    }

    fun resetText(text: String, selectAll: Boolean) {
        isDeleting = false
        lastUserTypedLength = text.length
        val targetSelection = if (selectAll) TextRange(0, text.length) else TextRange(text.length)
        clearCompletion()
        replaceProgrammatic(text, targetSelection)
    }

    fun clear() {
        isDeleting = false
        lastUserTypedLength = 0
        clearCompletion()
        programmaticText = ""
        programmaticSelection = TextRange.Zero
        textFieldState.clearText()
        onClearQuery()
    }

    private fun replaceProgrammatic(text: String, targetSelection: TextRange) {
        programmaticText = text
        programmaticSelection = targetSelection
        textFieldState.edit {
            replace(0, length, text)
            selection = targetSelection
        }
    }

    private fun clearCompletion() {
        completionInput = ""
        completionSuffix = ""
    }
}

@Composable
internal fun rememberSearchInputController(
    sessionKey: Any,
    initialQuery: String,
    selectAllOnInit: Boolean,
    syncedQuery: String,
    urlAutocomplete: UrlAutocompleteResult?,
    enabled: Boolean,
    onQueryChanged: (String) -> Unit,
    onClearQuery: () -> Unit,
    activeBangKey: String? = null,
): SearchInputController {
    val initialSelection = remember(sessionKey) {
        if (selectAllOnInit) {
            TextRange(0, initialQuery.length)
        } else {
            TextRange(initialQuery.length)
        }
    }
    val textFieldState = remember(sessionKey) {
        TextFieldState(initialText = initialQuery, initialSelection = initialSelection)
    }
    val latestQuery by rememberUpdatedState(syncedQuery)
    val latestEnabled by rememberUpdatedState(enabled)
    val onQueryChangedState = rememberUpdatedState(onQueryChanged)
    val onClearQueryState = rememberUpdatedState(onClearQuery)
    val controller = remember(sessionKey, textFieldState) {
        SearchInputController(
            textFieldState = textFieldState,
            onQueryChanged = { onQueryChangedState.value(it) },
            onClearQuery = { onClearQueryState.value() },
            initialActiveBangKey = activeBangKey,
        )
    }

    LaunchedEffect(sessionKey, controller) {
        snapshotFlow { textFieldState.text.toString() to textFieldState.selection }
            .collect { (text, selection) ->
                controller.onSnapshotChanged(
                    text = text,
                    selection = selection,
                    enabled = latestEnabled,
                    syncedQuery = latestQuery,
                )
            }
    }

    LaunchedEffect(enabled, syncedQuery, urlAutocomplete, activeBangKey, controller) {
        controller.syncFromEnvironment(
            enabled = enabled,
            syncedQuery = syncedQuery,
            urlAutocomplete = urlAutocomplete,
            activeBangKey = activeBangKey,
        )
    }

    return controller
}
