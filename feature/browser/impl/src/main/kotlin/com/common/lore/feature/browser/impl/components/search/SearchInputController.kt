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
package com.common.lore.feature.browser.impl.components.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import com.common.lore.core.model.browser.UrlAutocompleteResult

@Stable
internal class SearchInputController(
    val textFieldState: TextFieldState,
    private val onResetText: (text: String, selectAll: Boolean) -> Unit,
    private val onClearAction: () -> Unit,
) {
    fun resetText(text: String, selectAll: Boolean) = onResetText(text, selectAll)

    fun clear() = onClearAction()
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
    var lastUserTypedLength by remember(sessionKey) { mutableIntStateOf(initialQuery.length) }
    var isDeleting by remember(sessionKey) { mutableStateOf(false) }
    var programmaticText by remember(sessionKey) { mutableStateOf<String?>(initialQuery) }
    var programmaticSelection by remember(sessionKey) { mutableStateOf<TextRange?>(initialSelection) }
    var lastActiveBangKey by remember(sessionKey) { mutableStateOf(activeBangKey) }
    val latestQuery by rememberUpdatedState(syncedQuery)
    val latestEnabled by rememberUpdatedState(enabled)

    LaunchedEffect(sessionKey) {
        var previousText = initialQuery
        var previousSelection = initialSelection
        snapshotFlow { textFieldState.text.toString() to textFieldState.selection }
            .collect { (text, selection) ->
                if (!latestEnabled) {
                    previousText = text
                    previousSelection = selection
                    return@collect
                }
                if (text == programmaticText && selection == programmaticSelection) {
                    programmaticText = null
                    programmaticSelection = null
                    previousText = text
                    previousSelection = selection
                    return@collect
                }
                val deleted = text.length < lastUserTypedLength ||
                    (text == latestQuery && previousSelection.length > 0 && selection.length == 0)
                if (text != previousText) {
                    isDeleting = deleted
                    lastUserTypedLength = text.length
                    if (text != latestQuery) {
                        onQueryChanged(text)
                    }
                } else if (deleted) {
                    isDeleting = true
                }
                previousText = text
                previousSelection = selection
            }
    }

    LaunchedEffect(enabled, syncedQuery, urlAutocomplete, activeBangKey) {
        if (!enabled) return@LaunchedEffect
        val bangChanged = activeBangKey != lastActiveBangKey
        lastActiveBangKey = activeBangKey
        val autocomplete = urlAutocomplete
        val currentText = textFieldState.text.toString()
        val currentSelection = textFieldState.selection
        if (bangChanged && currentText != syncedQuery) {
            isDeleting = false
            lastUserTypedLength = syncedQuery.length
            val targetSelection = TextRange(syncedQuery.length)
            programmaticText = syncedQuery
            programmaticSelection = targetSelection
            textFieldState.edit {
                replace(0, length, syncedQuery)
                selection = targetSelection
            }
        } else if (!isDeleting &&
            autocomplete != null &&
            autocomplete.input == syncedQuery &&
            syncedQuery.isNotEmpty()
        ) {
            val fullText = autocomplete.input + autocomplete.completionSuffix
            val targetSelection = TextRange(autocomplete.input.length, fullText.length)
            if (currentText != fullText || currentSelection != targetSelection) {
                programmaticText = fullText
                programmaticSelection = targetSelection
                textFieldState.edit {
                    replace(0, length, fullText)
                    selection = targetSelection
                }
            }
        } else if (currentText != syncedQuery && !currentText.startsWith(syncedQuery)) {
            val targetSelection = TextRange(syncedQuery.length)
            programmaticText = syncedQuery
            programmaticSelection = targetSelection
            textFieldState.edit {
                replace(0, length, syncedQuery)
                selection = targetSelection
            }
        }
    }

    return remember(sessionKey, textFieldState) {
        SearchInputController(
            textFieldState = textFieldState,
            onResetText = { text, selectAll ->
                isDeleting = false
                lastUserTypedLength = text.length
                val targetSelection = if (selectAll) TextRange(0, text.length) else TextRange(text.length)
                programmaticText = text
                programmaticSelection = targetSelection
                textFieldState.edit {
                    replace(0, length, text)
                    selection = targetSelection
                }
            },
            onClearAction = {
                isDeleting = false
                lastUserTypedLength = 0
                programmaticText = ""
                programmaticSelection = TextRange.Zero
                textFieldState.clearText()
                onClearQuery()
            },
        )
    }
}
