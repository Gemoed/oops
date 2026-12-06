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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import com.common.lore.core.model.data.ActiveBangSelection
import com.common.lore.core.ui.search.LorePageOptionsPillActions
import com.common.lore.core.ui.search.LoreSearchInputPill
import com.common.lore.feature.browser.impl.components.voice.VoicePillActionButton
import com.common.lore.feature.browser.impl.components.voice.VoicePillInputOverlay
import com.common.lore.feature.browser.impl.components.voice.VoiceSearchStatus
import kotlinx.coroutines.flow.StateFlow

/**
 * Navigation, copy, and reload actions displayed by [SearchInputPill] when resting inside
 * [PageOptionsBottomSheet] before the user taps the address text to edit.
 */
internal data class PageOptionsPillActions(
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val canCopyAndReload: Boolean,
    val isLoading: Boolean,
    val onGoBack: () -> Unit,
    val onGoForward: () -> Unit,
    val onCopyLink: () -> Unit,
    val onReloadOrStop: () -> Unit,
    val onEnterEditMode: () -> Unit,
)

/**
 * Pill-shaped search and address input bar backed by [LoreSearchInputPill].
 */
@Composable
internal fun SearchInputPill(
    state: TextFieldState,
    isPrivate: Boolean,
    canTogglePrivate: Boolean,
    focusRequester: FocusRequester,
    onClearQuery: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isEditing: Boolean = true,
    pageActions: PageOptionsPillActions? = null,
    onVoiceSearchClick: (() -> Unit)? = null,
    voiceStatus: VoiceSearchStatus = VoiceSearchStatus.IDLE,
    voiceRmsLevelFlow: StateFlow<Float>? = null,
    voiceHasPartialTranscript: Boolean = false,
    onStopVoiceSearch: () -> Unit = {},
    onCancelVoiceSearch: () -> Unit = {},
    activeBang: ActiveBangSelection? = null,
    onClearActiveBang: () -> Unit = {},
    containerColorOverride: Color? = null,
    trailingActionAlphaProvider: () -> Float = { 1f },
    pageActionsRevealAlphaProvider: () -> Float = { 1f },
) {
    val mappedPageActions = remember(pageActions) {
        pageActions?.let {
            LorePageOptionsPillActions(
                canGoBack = it.canGoBack,
                canGoForward = it.canGoForward,
                canCopyAndReload = it.canCopyAndReload,
                isLoading = it.isLoading,
                onGoBack = it.onGoBack,
                onGoForward = it.onGoForward,
                onCopyLink = it.onCopyLink,
                onReloadOrStop = it.onReloadOrStop,
                onEnterEditMode = it.onEnterEditMode,
            )
        }
    }
    val showPageActions = pageActions != null && !isEditing
    val isVoiceInPill = !showPageActions && voiceStatus.isPillVoiceActive

    LoreSearchInputPill(
        state = state,
        isPrivate = isPrivate,
        canTogglePrivate = canTogglePrivate,
        focusRequester = focusRequester,
        onClearQuery = onClearQuery,
        onTogglePrivateMode = onTogglePrivateMode,
        onSubmit = onSubmit,
        modifier = modifier,
        enabled = enabled,
        isEditing = isEditing,
        pageActions = mappedPageActions,
        isVoiceInPill = isVoiceInPill,
        isVoiceProcessing = voiceStatus == VoiceSearchStatus.PROCESSING,
        voiceActionButton = if (onVoiceSearchClick != null || isVoiceInPill) {
            {
                VoicePillActionButton(
                    voiceStatus = voiceStatus,
                    isPrivate = isPrivate,
                    hasPartialTranscript = voiceHasPartialTranscript,
                    onStartVoiceSearch = { onVoiceSearchClick?.invoke() },
                    onStopVoiceSearch = onStopVoiceSearch,
                    onCancelVoiceSearch = onCancelVoiceSearch,
                )
            }
        } else {
            null
        },
        voiceOverlay = {
            VoicePillInputOverlay(
                visible = isVoiceInPill,
                voiceStatus = voiceStatus,
                rmsLevelFlow = voiceRmsLevelFlow,
                modifier = Modifier.fillMaxSize(),
            )
        },
        activeBang = activeBang,
        onClearActiveBang = onClearActiveBang,
        containerColorOverride = containerColorOverride,
        trailingActionAlphaProvider = trailingActionAlphaProvider,
        pageActionsRevealAlphaProvider = pageActionsRevealAlphaProvider,
    )
}
