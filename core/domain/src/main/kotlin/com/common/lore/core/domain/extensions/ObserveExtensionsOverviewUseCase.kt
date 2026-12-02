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
import com.common.lore.core.model.data.ExtensionProcessState
import com.common.lore.core.model.data.PendingExtensionUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class ExtensionsOverview(
    val enabled: List<Extension> = emptyList(),
    val disabled: List<Extension> = emptyList(),
    val recommended: List<Extension> = emptyList(),
    val pendingUpdates: Map<String, PendingExtensionUpdate> = emptyMap(),
    val processState: ExtensionProcessState = ExtensionProcessState(),
)

class ObserveExtensionsOverviewUseCase @Inject constructor(
    private val extensionRepository: ExtensionRepository,
) {
    operator fun invoke(): Flow<ExtensionsOverview> = combine(
        extensionRepository.extensions,
        extensionRepository.pendingUpdates,
        extensionRepository.processState,
    ) { allExtensions, pendingUpdates, processState ->
        val visibleExtensions = allExtensions.filter { it.installedState?.isBuiltIn != true }
        val enabled = visibleExtensions
            .filter { it.isInstalled && it.isEnabled }
            .sortedBy { it.displayName().lowercase() }
        val disabled = visibleExtensions
            .filter { it.isInstalled && !it.isEnabled }
            .sortedBy { it.displayName().lowercase() }
        val recommended = visibleExtensions
            .filter { !it.isInstalled }
        ExtensionsOverview(
            enabled = enabled,
            disabled = disabled,
            recommended = recommended,
            pendingUpdates = pendingUpdates,
            processState = processState,
        )
    }

    suspend fun refreshCatalog(allowCache: Boolean = true): Result<List<Extension>> = extensionRepository.getExtensions(allowCache = allowCache)
}
