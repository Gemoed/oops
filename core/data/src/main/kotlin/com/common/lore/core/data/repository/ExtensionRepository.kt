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
package com.common.lore.core.data.repository

import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAction
import com.common.lore.core.model.data.ExtensionInstallMethod
import com.common.lore.core.model.data.ExtensionOptionsPageRequest
import com.common.lore.core.model.data.ExtensionPopupSession
import com.common.lore.core.model.data.ExtensionProcessState
import com.common.lore.core.model.data.ExtensionPromptRequest
import com.common.lore.core.model.data.ExtensionUpdateAttempt
import com.common.lore.core.model.data.PendingExtensionUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ExtensionRepository {
    val extensions: Flow<List<Extension>>
    val activeTabActions: Flow<List<ExtensionAction>>
    val pendingUpdates: StateFlow<Map<String, PendingExtensionUpdate>>
    val processState: StateFlow<ExtensionProcessState>
    val activePromptRequest: StateFlow<ExtensionPromptRequest?>
    val activePopupSession: StateFlow<ExtensionPopupSession?>
    val activeOptionsPageRequest: StateFlow<ExtensionOptionsPageRequest?>

    suspend fun getExtensions(allowCache: Boolean = true): Result<List<Extension>>

    suspend fun getExtensionById(extensionId: String): Extension?

    fun startInstallFromCatalog(extension: Extension)

    fun installFromUrl(
        url: String,
        name: String? = null,
        iconUrl: String? = null,
        method: ExtensionInstallMethod,
    )

    suspend fun installFromContentUri(uriString: String): Result<Unit>

    fun cancelActiveInstall()

    suspend fun uninstallExtension(extensionId: String): Result<Unit>

    suspend fun setExtensionEnabled(
        extensionId: String,
        enabled: Boolean,
        fromAppSupport: Boolean = false,
    ): Result<Extension>

    suspend fun setAllowedInPrivateBrowsing(extensionId: String, allowed: Boolean): Result<Extension>

    suspend fun addOptionalPermissions(
        extensionId: String,
        permissions: List<String> = emptyList(),
        origins: List<String> = emptyList(),
        dataCollectionPermissions: List<String> = emptyList(),
    ): Result<Extension>

    suspend fun removeOptionalPermissions(
        extensionId: String,
        permissions: List<String> = emptyList(),
        origins: List<String> = emptyList(),
        dataCollectionPermissions: List<String> = emptyList(),
    ): Result<Extension>

    suspend fun checkAndApplyUpdate(extensionId: String): ExtensionUpdateAttempt

    suspend fun getLastUpdateAttempt(extensionId: String): ExtensionUpdateAttempt?

    fun observeLastUpdateAttempt(extensionId: String): Flow<ExtensionUpdateAttempt?>

    fun triggerAction(extensionId: String, isPageAction: Boolean)

    fun resolveInstallPermissions(
        instanceId: String,
        granted: Boolean,
        allowInPrivateBrowsing: Boolean,
        allowTechnicalAndInteractionData: Boolean,
    )

    fun resolveOptionalPermissions(instanceId: String, granted: Boolean)

    fun reviewPendingUpdate(extensionId: String)

    fun resolvePendingUpdate(instanceId: String, granted: Boolean)

    fun dismissPendingUpdate(extensionId: String)

    fun dismissPrompt(instanceId: String? = null)

    fun closePopupSession(extensionId: String)

    fun consumeOptionsPageRequest(instanceId: String)

    fun setOptionsPageSuppression(suppressed: Boolean)

    fun retryExtensionProcessSpawning()

    fun continueWithExtensionsDisabled()

    suspend fun invalidateCatalogCache()
}
