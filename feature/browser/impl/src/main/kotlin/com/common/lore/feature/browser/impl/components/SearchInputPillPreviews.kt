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
package com.common.lore.feature.browser.impl.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.core.model.data.BangCategory
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchStatus
import kotlinx.coroutines.flow.MutableStateFlow

internal data class SearchInputPillPreviewState(
    val query: String,
    val isPrivate: Boolean,
    val canTogglePrivate: Boolean,
    val isEditing: Boolean = true,
    val showPageActions: Boolean = false,
    val activeBang: ActiveBangSelection? = null,
    val voiceStatus: VoiceSearchStatus = VoiceSearchStatus.IDLE,
    val voiceRms: Float = 0f,
)

internal class SearchInputPillPreviewParameterProvider : PreviewParameterProvider<SearchInputPillPreviewState> {
    override val values: Sequence<SearchInputPillPreviewState> = sequenceOf(
        SearchInputPillPreviewState(
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
        ),
        SearchInputPillPreviewState(
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
            voiceStatus = VoiceSearchStatus.LISTENING,
            voiceRms = 0.65f,
        ),
        SearchInputPillPreviewState(
            query = "",
            isPrivate = false,
            canTogglePrivate = true,
            voiceStatus = VoiceSearchStatus.PROCESSING,
        ),
        SearchInputPillPreviewState(
            query = "kotlin coroutines",
            isPrivate = false,
            canTogglePrivate = false,
            activeBang = ActiveBangSelection(
                trigger = "w",
                siteName = "Wikipedia",
                templateUrl = "https://en.wikipedia.org/w/index.php?search={searchTerms}",
                category = BangCategory.SEARCH,
            ),
        ),
        SearchInputPillPreviewState(
            query = "",
            isPrivate = false,
            canTogglePrivate = false,
            activeBang = ActiveBangSelection(
                trigger = "chatgpt",
                siteName = "ChatGPT",
                templateUrl = "https://chatgpt.com/?q={searchTerms}",
                category = BangCategory.AI,
            ),
        ),
        SearchInputPillPreviewState(
            query = "developer.android.com",
            isPrivate = false,
            canTogglePrivate = false,
            isEditing = false,
            showPageActions = true,
        ),
        SearchInputPillPreviewState(
            query = "private search",
            isPrivate = true,
            canTogglePrivate = true,
        ),
        SearchInputPillPreviewState(
            query = "",
            isPrivate = true,
            canTogglePrivate = true,
            voiceStatus = VoiceSearchStatus.LISTENING,
            voiceRms = 0.55f,
        ),
    )
}

@ThemePreviews
@Composable
private fun SearchInputPillPreview(
    @PreviewParameter(SearchInputPillPreviewParameterProvider::class)
    previewState: SearchInputPillPreviewState,
) {
    val textFieldState = rememberTextFieldState(initialText = previewState.query)
    val focusRequester = remember { FocusRequester() }
    val rmsFlow = remember(previewState.voiceRms) { MutableStateFlow(previewState.voiceRms) }
    val pageActions = if (previewState.showPageActions) {
        PageOptionsPillActions(
            canGoBack = true,
            canGoForward = false,
            canCopyAndReload = true,
            isLoading = false,
            onGoBack = {},
            onGoForward = {},
            onCopyLink = {},
            onReloadOrStop = {},
            onEnterEditMode = {},
        )
    } else {
        null
    }
    LoreTheme {
        Surface(
            color = if (previewState.isPrivate) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchInputPill(
                    state = textFieldState,
                    isPrivate = previewState.isPrivate,
                    canTogglePrivate = previewState.canTogglePrivate,
                    focusRequester = focusRequester,
                    onClearQuery = {},
                    onTogglePrivateMode = {},
                    onSubmit = {},
                    isEditing = previewState.isEditing,
                    pageActions = pageActions,
                    onVoiceSearchClick = {},
                    voiceStatus = previewState.voiceStatus,
                    voiceRmsLevelFlow = rmsFlow,
                    activeBang = previewState.activeBang,
                )
            }
        }
    }
}
