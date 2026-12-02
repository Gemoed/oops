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
import com.common.lore.core.model.data.ExtensionDisabledReason
import com.common.lore.core.model.data.ExtensionUpdateAttempt
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ExtensionManagementUseCases @Inject constructor(
    private val extensionRepository: ExtensionRepository,
) {
    suspend fun getExtensionById(extensionId: String): Extension? = extensionRepository.getExtensionById(extensionId)

    suspend fun setEnabled(extension: Extension, enabled: Boolean): Result<Extension> {
        val disabledReason = extension.installedState?.disabledReason
        if (enabled && disabledReason == ExtensionDisabledReason.UNSUPPORTED) {
            val clearedApp = extensionRepository.setExtensionEnabled(
                extensionId = extension.id,
                enabled = true,
                fromAppSupport = true,
            )
            if (clearedApp.isFailure) return clearedApp
        }
        return extensionRepository.setExtensionEnabled(
            extensionId = extension.id,
            enabled = enabled,
            fromAppSupport = false,
        )
    }

    suspend fun setAllowedInPrivateBrowsing(extensionId: String, allowed: Boolean): Result<Extension> = extensionRepository.setAllowedInPrivateBrowsing(extensionId, allowed)

    suspend fun setOptionalPermissions(
        extensionId: String,
        granted: Boolean,
        permissions: List<String> = emptyList(),
        origins: List<String> = emptyList(),
        dataCollectionPermissions: List<String> = emptyList(),
    ): Result<Extension> = if (granted) {
        extensionRepository.addOptionalPermissions(
            extensionId = extensionId,
            permissions = permissions,
            origins = origins,
            dataCollectionPermissions = dataCollectionPermissions,
        )
    } else {
        extensionRepository.removeOptionalPermissions(
            extensionId = extensionId,
            permissions = permissions,
            origins = origins,
            dataCollectionPermissions = dataCollectionPermissions,
        )
    }

    suspend fun uninstall(extensionId: String): Result<Unit> = extensionRepository.uninstallExtension(extensionId)

    fun reviewPendingUpdate(extensionId: String) {
        extensionRepository.reviewPendingUpdate(extensionId)
    }

    fun dismissPendingUpdate(extensionId: String) {
        extensionRepository.dismissPendingUpdate(extensionId)
    }

    fun retryExtensionProcessSpawning() {
        extensionRepository.retryExtensionProcessSpawning()
    }

    fun observeLastUpdateAttempt(extensionId: String): Flow<ExtensionUpdateAttempt?> = extensionRepository.observeLastUpdateAttempt(extensionId)
}
