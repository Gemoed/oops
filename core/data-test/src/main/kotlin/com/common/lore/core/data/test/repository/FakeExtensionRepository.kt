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
package com.common.lore.core.data.test.repository

import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAction
import com.common.lore.core.model.data.ExtensionInstallMethod
import com.common.lore.core.model.data.ExtensionOptionsPageRequest
import com.common.lore.core.model.data.ExtensionPermission
import com.common.lore.core.model.data.ExtensionPopupSession
import com.common.lore.core.model.data.ExtensionProcessState
import com.common.lore.core.model.data.ExtensionPromptRequest
import com.common.lore.core.model.data.ExtensionUpdateAttempt
import com.common.lore.core.model.data.ExtensionUpdateStatus
import com.common.lore.core.model.data.PendingExtensionUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeExtensionRepository @Inject constructor() : ExtensionRepository {
    private val _extensions = MutableStateFlow<List<Extension>>(emptyList())
    override val extensions: Flow<List<Extension>> = _extensions.asStateFlow()

    private val _activeTabActions = MutableStateFlow<List<ExtensionAction>>(emptyList())
    override val activeTabActions: Flow<List<ExtensionAction>> = _activeTabActions.asStateFlow()

    private val _pendingUpdates = MutableStateFlow<Map<String, PendingExtensionUpdate>>(emptyMap())
    override val pendingUpdates: StateFlow<Map<String, PendingExtensionUpdate>> = _pendingUpdates.asStateFlow()

    private val _processState = MutableStateFlow(ExtensionProcessState())
    override val processState: StateFlow<ExtensionProcessState> = _processState.asStateFlow()

    private val _activePromptRequest = MutableStateFlow<ExtensionPromptRequest?>(null)
    override val activePromptRequest: StateFlow<ExtensionPromptRequest?> = _activePromptRequest.asStateFlow()

    private val _activePopupSession = MutableStateFlow<ExtensionPopupSession?>(null)
    override val activePopupSession: StateFlow<ExtensionPopupSession?> = _activePopupSession.asStateFlow()

    private val _activeOptionsPageRequest = MutableStateFlow<ExtensionOptionsPageRequest?>(null)
    override val activeOptionsPageRequest: StateFlow<ExtensionOptionsPageRequest?> =
        _activeOptionsPageRequest.asStateFlow()

    private val updateAttempts = MutableStateFlow<Map<String, ExtensionUpdateAttempt>>(emptyMap())

    fun sendExtensions(items: List<Extension>) {
        _extensions.value = items
    }

    fun sendActiveTabActions(actions: List<ExtensionAction>) {
        _activeTabActions.value = actions
    }

    fun sendPromptRequest(prompt: ExtensionPromptRequest?) {
        _activePromptRequest.value = prompt
    }

    fun sendProcessState(state: ExtensionProcessState) {
        _processState.value = state
    }

    fun sendPendingUpdates(updates: Map<String, PendingExtensionUpdate>) {
        _pendingUpdates.value = updates
    }

    override suspend fun getExtensions(allowCache: Boolean): Result<List<Extension>> = Result.success(_extensions.value)

    override suspend fun getExtensionById(extensionId: String): Extension? = _extensions.value.firstOrNull { it.id == extensionId }

    override fun startInstallFromCatalog(extension: Extension) = Unit

    override fun installFromUrl(
        url: String,
        name: String?,
        iconUrl: String?,
        method: ExtensionInstallMethod,
    ) = Unit

    override suspend fun installFromContentUri(uriString: String): Result<Unit> = Result.success(Unit)

    override fun cancelActiveInstall() {
        _activePromptRequest.value = null
    }

    override suspend fun uninstallExtension(extensionId: String): Result<Unit> {
        _extensions.update { list -> list.filterNot { it.id == extensionId && it.isInstalled } }
        _pendingUpdates.update { it - extensionId }
        return Result.success(Unit)
    }

    override suspend fun setExtensionEnabled(
        extensionId: String,
        enabled: Boolean,
        fromAppSupport: Boolean,
    ): Result<Extension> {
        var updated: Extension? = null
        _extensions.update { list ->
            list.map { ext ->
                if (ext.id == extensionId && ext.installedState != null) {
                    ext.copy(
                        installedState = ext.installedState!!.copy(enabled = enabled),
                    ).also { updated = it }
                } else {
                    ext
                }
            }
        }
        return updated?.let { Result.success(it) }
            ?: Result.failure(IllegalArgumentException("Extension $extensionId not found"))
    }

    override suspend fun setAllowedInPrivateBrowsing(extensionId: String, allowed: Boolean): Result<Extension> {
        var updated: Extension? = null
        _extensions.update { list ->
            list.map { ext ->
                if (ext.id == extensionId && ext.installedState != null) {
                    ext.copy(
                        installedState = ext.installedState!!.copy(allowedInPrivateBrowsing = allowed),
                    ).also { updated = it }
                } else {
                    ext
                }
            }
        }
        return updated?.let { Result.success(it) }
            ?: Result.failure(IllegalArgumentException("Extension $extensionId not found"))
    }

    override suspend fun addOptionalPermissions(
        extensionId: String,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
    ): Result<Extension> = updatePermissions(extensionId, permissions, origins, dataCollectionPermissions, granted = true)

    override suspend fun removeOptionalPermissions(
        extensionId: String,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
    ): Result<Extension> = updatePermissions(extensionId, permissions, origins, dataCollectionPermissions, granted = false)

    private fun updatePermissions(
        extensionId: String,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
        granted: Boolean,
    ): Result<Extension> {
        var updated: Extension? = null
        _extensions.update { list ->
            list.map { ext ->
                if (ext.id == extensionId) {
                    ext.copy(
                        optionalPermissions = ext.optionalPermissions.map {
                            if (it.name in permissions) ExtensionPermission(it.name, granted) else it
                        },
                        optionalOrigins = ext.optionalOrigins.map {
                            if (it.name in origins) ExtensionPermission(it.name, granted) else it
                        },
                        optionalDataCollectionPermissions = ext.optionalDataCollectionPermissions.map {
                            if (it.name in dataCollectionPermissions) ExtensionPermission(it.name, granted) else it
                        },
                    ).also { updated = it }
                } else {
                    ext
                }
            }
        }
        return updated?.let { Result.success(it) }
            ?: Result.failure(IllegalArgumentException("Extension $extensionId not found"))
    }

    override suspend fun checkAndApplyUpdate(extensionId: String): ExtensionUpdateAttempt {
        val attempt = ExtensionUpdateAttempt(
            extensionId = extensionId,
            attemptEpochMs = System.currentTimeMillis(),
            status = ExtensionUpdateStatus.NO_UPDATE_AVAILABLE,
        )
        updateAttempts.update { it + (extensionId to attempt) }
        return attempt
    }

    override suspend fun getLastUpdateAttempt(extensionId: String): ExtensionUpdateAttempt? = updateAttempts.value[extensionId]

    override fun observeLastUpdateAttempt(extensionId: String): Flow<ExtensionUpdateAttempt?> = updateAttempts.map { it[extensionId] }

    override fun triggerAction(extensionId: String, isPageAction: Boolean) = Unit

    override fun resolveInstallPermissions(
        instanceId: String,
        granted: Boolean,
        allowInPrivateBrowsing: Boolean,
        allowTechnicalAndInteractionData: Boolean,
    ) {
        _activePromptRequest.value = null
    }

    override fun resolveOptionalPermissions(instanceId: String, granted: Boolean) {
        _activePromptRequest.value = null
    }

    override fun reviewPendingUpdate(extensionId: String) = Unit

    override fun resolvePendingUpdate(instanceId: String, granted: Boolean) {
        _activePromptRequest.value = null
    }

    override fun dismissPendingUpdate(extensionId: String) {
        _pendingUpdates.update { it - extensionId }
    }

    override fun dismissPrompt(instanceId: String?) {
        _activePromptRequest.value = null
    }

    override fun closePopupSession(extensionId: String) {
        _activePopupSession.value = null
    }

    override fun consumeOptionsPageRequest(instanceId: String) {
        _activeOptionsPageRequest.value = null
    }

    override fun setOptionsPageSuppression(suppressed: Boolean) = Unit

    override fun retryExtensionProcessSpawning() {
        _processState.value = ExtensionProcessState(isProcessDisabled = false, shouldShowCrashPrompt = false)
    }

    override fun continueWithExtensionsDisabled() {
        _processState.value = _processState.value.copy(shouldShowCrashPrompt = false)
    }

    override suspend fun invalidateCatalogCache() = Unit
}
