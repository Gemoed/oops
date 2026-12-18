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
package com.common.oops.feature.browser.impl.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.common.oops.core.model.data.ActiveBangSelection
import com.common.oops.core.ui.search.OopsPageOptionsPillActions
import com.common.oops.core.ui.search.OopsSearchInputPill

/**
 * Horizontal clearance from screen/sheet edges for editable URL pill text so selection handles
 * remain fully visible per `data-model.md` §6 (SRCH-02).
 */
internal val UrlEditSelectionHorizontalPadding = 36.dp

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
 * Pill-shaped search and address input bar backed by [OopsSearchInputPill].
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
    activeBang: ActiveBangSelection? = null,
    onClearActiveBang: () -> Unit = {},
    containerColorOverride: Color? = null,
    trailingActionAlphaProvider: () -> Float = { 1f },
    pageActionsRevealAlphaProvider: () -> Float = { 1f },
    completionInput: String = "",
    completionSuffix: String = "",
) {
    val mappedPageActions = remember(pageActions) {
        pageActions?.let {
            OopsPageOptionsPillActions(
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
    OopsSearchInputPill(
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
        activeBang = activeBang,
        onClearActiveBang = onClearActiveBang,
        containerColorOverride = containerColorOverride,
        trailingActionAlphaProvider = trailingActionAlphaProvider,
        pageActionsRevealAlphaProvider = pageActionsRevealAlphaProvider,
        completionInput = completionInput,
        completionSuffix = completionSuffix,
    )
}
