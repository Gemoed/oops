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
package com.common.lore.feature.browser.impl

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.model.browser.TabTranslationState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates on-device page translation sheet state and actions for [BrowserViewModel].
 */
internal class TranslationActionCoordinator(
    private val controller: BrowserController,
    private val onDismissPageOptions: () -> Unit,
) {
    private val _isSheetOpen = MutableStateFlow(false)
    val isSheetOpen: StateFlow<Boolean> = _isSheetOpen.asStateFlow()

    val activeTranslationState: StateFlow<TabTranslationState> = controller.activeTranslationState

    fun openSheet() {
        onDismissPageOptions()
        _isSheetOpen.value = true
    }

    fun dismissSheet() {
        _isSheetOpen.value = false
    }

    fun translate(fromLanguage: String, toLanguage: String) = controller.translateActivePage(fromLanguage, toLanguage)

    fun restoreOriginal() = controller.restoreActivePageOriginal()

    fun setNeverTranslateSite(neverTranslate: Boolean) = controller.setNeverTranslateActiveSite(neverTranslate)
}
