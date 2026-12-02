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
package com.common.lore.core.domain.extensions

import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class PageOptionsExtensionActionItem(
    val extensionId: String,
    val extensionName: String,
    val actionTitle: String,
    val isPageAction: Boolean,
    val enabled: Boolean,
    val iconBytes: ByteArray?,
    val badgeText: String?,
    val badgeTextColor: Int?,
    val badgeBackgroundColor: Int?,
    val hasPendingUpdateAttention: Boolean,
)

data class PageOptionsExtensionsState(
    val isProcessDisabled: Boolean = false,
    val hasInstalledExtensions: Boolean = false,
    val pendingUpdateExtensionNames: List<String> = emptyList(),
    val activeActions: List<PageOptionsExtensionActionItem> = emptyList(),
    val recommendedExtensions: List<Extension> = emptyList(),
)

class ObservePageOptionsExtensionsUseCase @Inject constructor(
    private val extensionRepository: ExtensionRepository,
) {
    operator fun invoke(isPrivateTabFlow: Flow<Boolean>): Flow<PageOptionsExtensionsState> = combine(
        extensionRepository.extensions,
        extensionRepository.activeTabActions,
        extensionRepository.pendingUpdates,
        extensionRepository.processState,
        isPrivateTabFlow,
    ) { allExtensions, actions, pendingUpdates, processState, isPrivateTab ->
        val visibleExtensions = allExtensions.filter { it.installedState?.isBuiltIn != true }
        val installed = visibleExtensions.filter { it.isInstalled }
        val installedById = installed.associateBy { it.id }

        val pendingNames = pendingUpdates.values
            .filter { it.needsAttention }
            .mapNotNull { pending -> installedById[pending.extensionId]?.displayName() }
            .distinct()

        val activeItems = actions
            .mapNotNull { action ->
                val ext = installedById[action.extensionId] ?: return@mapNotNull null
                val state = ext.installedState ?: return@mapNotNull null
                if (!action.isVisibleForTab(state, isPrivateTab)) return@mapNotNull null
                val resolvedTitle = action.title?.takeIf { it.isNotBlank() } ?: ext.displayName()
                PageOptionsExtensionActionItem(
                    extensionId = ext.id,
                    extensionName = ext.displayName(),
                    actionTitle = resolvedTitle,
                    isPageAction = action.isPageAction,
                    enabled = action.enabled ?: true,
                    iconBytes = action.iconBytes ?: state.iconBytes,
                    badgeText = action.badgeText,
                    badgeTextColor = action.badgeTextColor,
                    badgeBackgroundColor = action.badgeBackgroundColor,
                    hasPendingUpdateAttention = pendingUpdates[ext.id]?.needsAttention == true,
                )
            }
            .sortedBy { it.actionTitle.lowercase() }

        val recommended = if (installed.isEmpty()) {
            visibleExtensions
                .filter { !it.isInstalled }
                .shuffled()
                .take(MAX_RECOMMENDED_MENU_ITEMS)
        } else {
            emptyList()
        }

        PageOptionsExtensionsState(
            isProcessDisabled = processState.isProcessDisabled,
            hasInstalledExtensions = installed.isNotEmpty(),
            pendingUpdateExtensionNames = pendingNames,
            activeActions = activeItems,
            recommendedExtensions = recommended,
        )
    }

    fun triggerAction(extensionId: String, isPageAction: Boolean) {
        extensionRepository.triggerAction(extensionId, isPageAction)
    }

    private companion object {
        const val MAX_RECOMMENDED_MENU_ITEMS = 3
    }
}
