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
package com.common.lore.core.browser.internal.extensions

import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionInstallError
import com.common.lore.core.model.data.ExtensionInstallMethod
import com.common.lore.core.model.data.ExtensionPromptRequest
import com.common.lore.core.model.data.PendingExtensionUpdate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.WebExtension
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal class ExtensionPromptCoordinator(
    private val appScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val _activePromptRequest = MutableStateFlow<ExtensionPromptRequest?>(null)
    val activePromptRequest: StateFlow<ExtensionPromptRequest?> = _activePromptRequest.asStateFlow()

    private val _pendingUpdates = MutableStateFlow<Map<String, PendingExtensionUpdate>>(emptyMap())
    val pendingUpdates: StateFlow<Map<String, PendingExtensionUpdate>> = _pendingUpdates.asStateFlow()

    private val pendingInstallPrompts = ConcurrentHashMap<String, GeckoResult<WebExtension.PermissionPromptResponse>>()
    private val pendingOptionalPrompts = ConcurrentHashMap<String, GeckoResult<AllowOrDeny>>()
    private val pendingUpdatePrompts = ConcurrentHashMap<String, GeckoResult<AllowOrDeny>>()
    private val pendingUpdateExtensions = ConcurrentHashMap<String, WebExtension>()

    @Volatile
    private var minDisplayJob: Job? = null
    private val activeDownloadCancelled = AtomicBoolean(false)

    @Volatile
    private var activeInstallUrl: String? = null

    fun startDownloadPrompt(
        url: String,
        name: String?,
        iconUrl: String?,
        method: ExtensionInstallMethod,
    ) {
        activeDownloadCancelled.set(false)
        activeInstallUrl = url
        minDisplayJob?.cancel()
        _activePromptRequest.value = ExtensionPromptRequest.InstallationRequested(
            url = url,
            name = name,
            iconUrl = iconUrl,
            method = method,
        )
        minDisplayJob = appScope.launch {
            delay(MIN_DOWNLOAD_DISPLAY_MS)
        }
    }

    fun cancelActiveDownload() {
        activeDownloadCancelled.set(true)
        minDisplayJob?.cancel()
        minDisplayJob = null
        if (_activePromptRequest.value is ExtensionPromptRequest.InstallationRequested) {
            _activePromptRequest.value = null
        }
    }

    fun handleInstallPromptRequest(
        nativeExtension: WebExtension,
        permissions: Array<out String>?,
        origins: Array<out String>?,
        dataCollectionPermissions: Array<out String>?,
    ): GeckoResult<WebExtension.PermissionPromptResponse> {
        val result = GeckoResult<WebExtension.PermissionPromptResponse>()
        if (activeDownloadCancelled.getAndSet(false)) {
            result.complete(WebExtension.PermissionPromptResponse(false, false, false))
            return result
        }

        val permissionList = permissions.orEmpty().toList()
        val originList = origins.orEmpty().toList()
        val dataList = dataCollectionPermissions.orEmpty().toList()

        if (originList.any { !isValidOriginPattern(it) }) {
            appScope.launch {
                minDisplayJob?.join()
                _activePromptRequest.value = ExtensionPromptRequest.InstallationFailed(
                    extensionId = nativeExtension.id,
                    extensionName = nativeExtension.metaData.name,
                    extensionVersion = nativeExtension.metaData.version,
                    error = ExtensionInstallError.CorruptFile,
                )
            }
            result.complete(WebExtension.PermissionPromptResponse(false, false, false))
            return result
        }

        val instanceId = UUID.randomUUID().toString()
        pendingInstallPrompts[instanceId] = result

        appScope.launch {
            minDisplayJob?.join()
            if (activeDownloadCancelled.getAndSet(false)) {
                pendingInstallPrompts.remove(instanceId)?.complete(
                    WebExtension.PermissionPromptResponse(false, false, false),
                )
                return@launch
            }
            val mapped = GeckoExtensionMapper.mapExtension(nativeExtension, ioDispatcher)
            _activePromptRequest.value = ExtensionPromptRequest.RequiredPermissions(
                instanceId = instanceId,
                extension = mapped,
                permissions = permissionList,
                origins = originList,
                dataCollectionPermissions = dataList,
            )
        }
        return result
    }

    fun handleInstallSuccess(extension: Extension) {
        if (activeDownloadCancelled.getAndSet(false)) return
        activeInstallUrl = null
        appScope.launch {
            minDisplayJob?.join()
            val current = _activePromptRequest.value
            if (current == null || current is ExtensionPromptRequest.InstallationRequested) {
                _activePromptRequest.value = ExtensionPromptRequest.PostInstallation(extension)
            } else {
                _activePromptRequest.value = ExtensionPromptRequest.PostInstallation(extension)
            }
        }
    }

    fun handleInstallFailure(exception: WebExtension.InstallException) {
        activeInstallUrl = null
        val mappedError = GeckoExtensionMapper.mapInstallError(exception)
        if (activeDownloadCancelled.getAndSet(false) || mappedError is ExtensionInstallError.UserCancelled) {
            minDisplayJob?.cancel()
            if (_activePromptRequest.value is ExtensionPromptRequest.InstallationRequested) {
                _activePromptRequest.value = null
            }
            return
        }
        appScope.launch {
            minDisplayJob?.join()
            _activePromptRequest.value = ExtensionPromptRequest.InstallationFailed(
                extensionId = exception.extensionId,
                extensionName = exception.extensionName,
                extensionVersion = exception.extensionVersion,
                error = mappedError,
            )
        }
    }

    fun handleGenericInstallFailure(throwable: Throwable?, name: String?) {
        activeInstallUrl = null
        if (throwable is WebExtension.InstallException) {
            handleInstallFailure(throwable)
            return
        }
        if (activeDownloadCancelled.getAndSet(false)) {
            minDisplayJob?.cancel()
            if (_activePromptRequest.value is ExtensionPromptRequest.InstallationRequested) {
                _activePromptRequest.value = null
            }
            return
        }
        appScope.launch {
            minDisplayJob?.join()
            _activePromptRequest.value = ExtensionPromptRequest.InstallationFailed(
                extensionId = null,
                extensionName = name,
                extensionVersion = null,
                error = ExtensionInstallError.Unknown(name),
            )
        }
    }

    fun resolveInstallPermissions(
        instanceId: String,
        granted: Boolean,
        allowInPrivateBrowsing: Boolean,
        allowTechnicalAndInteractionData: Boolean,
    ) {
        val pending = pendingInstallPrompts.remove(instanceId)
        pending?.complete(
            WebExtension.PermissionPromptResponse(
                granted,
                allowInPrivateBrowsing,
                allowTechnicalAndInteractionData,
            ),
        )
        val current = _activePromptRequest.value
        if (current is ExtensionPromptRequest.RequiredPermissions && current.instanceId == instanceId) {
            _activePromptRequest.value = null
        }
    }

    fun handleOptionalPromptRequest(
        nativeExtension: WebExtension,
        permissions: Array<out String>?,
        origins: Array<out String>?,
        dataCollectionPermissions: Array<out String>?,
    ): GeckoResult<AllowOrDeny> {
        val permissionList = permissions.orEmpty().toList()
        val originList = origins.orEmpty().toList()
        val dataList = dataCollectionPermissions.orEmpty().toList()

        val hasPromptable = hasPromptablePermissions(permissionList, originList, dataList)
        if (!hasPromptable) {
            return GeckoResult.fromValue(AllowOrDeny.ALLOW)
        }

        val result = GeckoResult<AllowOrDeny>()
        val instanceId = UUID.randomUUID().toString()
        pendingOptionalPrompts[instanceId] = result
        appScope.launch {
            val mapped = GeckoExtensionMapper.mapExtension(nativeExtension, ioDispatcher)
            _activePromptRequest.value = ExtensionPromptRequest.OptionalPermissions(
                instanceId = instanceId,
                extension = mapped,
                permissions = permissionList,
                origins = originList,
                dataCollectionPermissions = dataList,
            )
        }
        return result
    }

    fun hasPromptablePermissions(
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
    ): Boolean {
        val hasPromptableApi = permissions.any { it !in NON_PROMPTABLE_INTERNAL_PERMISSIONS }
        val hasPromptableOrigins = origins.any { it.isNotBlank() }
        val hasPromptableData = dataCollectionPermissions.any { !it.equals("none", ignoreCase = true) && it.isNotBlank() }
        return hasPromptableApi || hasPromptableOrigins || hasPromptableData
    }

    fun registerOptionalPrompt(
        instanceId: String,
        result: GeckoResult<AllowOrDeny>,
        request: ExtensionPromptRequest.OptionalPermissions,
    ) {
        pendingOptionalPrompts[instanceId] = result
        _activePromptRequest.value = request
    }

    fun resolveOptionalPermissions(instanceId: String, granted: Boolean) {
        val pending = pendingOptionalPrompts.remove(instanceId)
        pending?.complete(if (granted) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
        val current = _activePromptRequest.value
        if (current is ExtensionPromptRequest.OptionalPermissions && current.instanceId == instanceId) {
            _activePromptRequest.value = null
        }
    }

    fun registerUpdatePrompt(
        instanceId: String,
        result: GeckoResult<AllowOrDeny>,
    ) {
        pendingUpdatePrompts[instanceId] = result
    }

    fun showUpdatePrompt(request: ExtensionPromptRequest.UpdatePermissions) {
        _activePromptRequest.value = request
    }

    fun handleUpdatePromptRequest(
        nativeExtension: WebExtension,
        newPermissions: Array<out String>?,
        newOrigins: Array<out String>?,
        newDataCollectionPermissions: Array<out String>?,
    ): GeckoResult<AllowOrDeny> {
        val permList = newPermissions.orEmpty().toList()
        val originList = newOrigins.orEmpty().toList()
        val dataList = newDataCollectionPermissions.orEmpty().toList()

        val hasPromptable = hasPromptablePermissions(permList, originList, dataList)
        if (!hasPromptable) {
            return GeckoResult.fromValue(AllowOrDeny.ALLOW)
        }

        val result = GeckoResult<AllowOrDeny>()
        val instanceId = UUID.randomUUID().toString()
        pendingUpdatePrompts[instanceId] = result
        pendingUpdateExtensions[nativeExtension.id] = nativeExtension
        val pending = PendingExtensionUpdate(
            extensionId = nativeExtension.id,
            instanceId = instanceId,
            permissions = permList,
            origins = originList,
            dataCollectionPermissions = dataList,
            needsAttention = nativeExtension.metaData.enabled,
        )
        _pendingUpdates.value = _pendingUpdates.value + (nativeExtension.id to pending)
        return result
    }

    fun reviewPendingUpdate(extensionId: String) {
        val pending = _pendingUpdates.value[extensionId] ?: return
        val native = pendingUpdateExtensions[extensionId] ?: return
        appScope.launch {
            val mapped = GeckoExtensionMapper.mapExtension(native, ioDispatcher)
            _activePromptRequest.value = ExtensionPromptRequest.UpdatePermissions(
                instanceId = pending.instanceId,
                extension = mapped,
                newPermissions = pending.permissions,
                newOrigins = pending.origins,
                newDataCollectionPermissions = pending.dataCollectionPermissions,
            )
        }
    }

    fun resolvePendingUpdate(instanceId: String, granted: Boolean) {
        val entry = _pendingUpdates.value.entries.firstOrNull { it.value.instanceId == instanceId }
        if (entry != null) {
            _pendingUpdates.value = _pendingUpdates.value - entry.key
            pendingUpdateExtensions.remove(entry.key)
        }
        val pending = pendingUpdatePrompts.remove(instanceId)
        pending?.complete(if (granted) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
        val current = _activePromptRequest.value
        if (current is ExtensionPromptRequest.UpdatePermissions && current.instanceId == instanceId) {
            _activePromptRequest.value = null
        }
    }

    fun dismissPendingUpdate(extensionId: String) {
        val removed = _pendingUpdates.value[extensionId] ?: return
        _pendingUpdates.value = _pendingUpdates.value - extensionId
        pendingUpdateExtensions.remove(extensionId)
        cancelPendingUpdate(removed.instanceId)
    }

    fun cancelPendingUpdate(instanceId: String) {
        pendingUpdatePrompts.remove(instanceId)?.complete(AllowOrDeny.DENY)
        val current = _activePromptRequest.value
        if (current is ExtensionPromptRequest.UpdatePermissions && current.instanceId == instanceId) {
            _activePromptRequest.value = null
        }
    }

    fun dismissPrompt(instanceId: String?) {
        val current = _activePromptRequest.value ?: return
        when (current) {
            is ExtensionPromptRequest.RequiredPermissions -> {
                if (instanceId == null || current.instanceId == instanceId) {
                    resolveInstallPermissions(
                        instanceId = current.instanceId,
                        granted = false,
                        allowInPrivateBrowsing = false,
                        allowTechnicalAndInteractionData = false,
                    )
                }
            }

            is ExtensionPromptRequest.OptionalPermissions -> {
                if (instanceId == null || current.instanceId == instanceId) {
                    resolveOptionalPermissions(current.instanceId, granted = false)
                }
            }

            is ExtensionPromptRequest.UpdatePermissions -> {
                if (instanceId == null || current.instanceId == instanceId) {
                    _activePromptRequest.value = null
                }
            }

            is ExtensionPromptRequest.InstallationRequested -> cancelActiveDownload()

            is ExtensionPromptRequest.InstallationFailed,
            is ExtensionPromptRequest.PostInstallation,
            -> _activePromptRequest.value = null
        }
    }

    private fun isValidOriginPattern(pattern: String): Boolean {
        if (pattern.isBlank()) return false
        if (pattern == "<all_urls>") return true
        val schemeEnd = pattern.indexOf("://")
        if (schemeEnd <= 0) return false
        val afterScheme = pattern.substring(schemeEnd + 3)
        return afterScheme.isNotBlank()
    }

    companion object {
        const val MIN_DOWNLOAD_DISPLAY_MS = 1_500L
        private val NON_PROMPTABLE_INTERNAL_PERMISSIONS = setOf(
            "internal:privateBrowsingAllowed",
            "internal:svgContextPropertiesAllowed",
            "mozillaAddons",
            "geckoViewAddons",
            "activeTab",
            "contextMenus",
            "menus",
            "storage",
            "webRequestBlocking",
            "scripting",
        )
    }
}
