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

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.common.lore.core.browser.ExtensionController
import com.common.lore.core.browser.ExtensionSurfaceHost
import com.common.lore.core.browser.internal.DownloadHandoffHandler
import com.common.lore.core.browser.internal.GeckoBrowserController
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAction
import com.common.lore.core.model.data.ExtensionCancellableInstall
import com.common.lore.core.model.data.ExtensionInstallMethod
import com.common.lore.core.model.data.ExtensionOptionsPageRequest
import com.common.lore.core.model.data.ExtensionPopupSession
import com.common.lore.core.model.data.ExtensionProcessState
import com.common.lore.core.model.data.ExtensionPromptRequest
import com.common.lore.core.model.data.ExtensionUpdateStatus
import com.common.lore.core.model.data.ExtensionUpdateStatusResult
import com.common.lore.core.model.data.PendingExtensionUpdate
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
internal class GeckoExtensionController @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val runtime: Lazy<GeckoRuntime>,
    private val browserController: Lazy<GeckoBrowserController>,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    private val downloadHandoffHandler: DownloadHandoffHandler,
) : ExtensionController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val initialized = AtomicBoolean(false)
    private val initDeferred = CompletableDeferred<Unit>()

    private val nativeExtensions = ConcurrentHashMap<String, WebExtension>()
    private val knownSessions = java.util.Collections.newSetFromMap(java.util.WeakHashMap<GeckoSession, Boolean>())
    private val promptCoordinator = ExtensionPromptCoordinator(
        appScope = appScope,
        ioDispatcher = ioDispatcher,
    )

    private val _installedExtensions = MutableStateFlow<List<Extension>>(emptyList())
    override val installedExtensions: StateFlow<List<Extension>> = _installedExtensions.asStateFlow()

    private val _activePopupSession = MutableStateFlow<ExtensionPopupSession?>(null)
    override val activePopupSession: StateFlow<ExtensionPopupSession?> = _activePopupSession.asStateFlow()

    private val _activeOptionsPageRequest = MutableStateFlow<ExtensionOptionsPageRequest?>(null)
    override val activeOptionsPageRequest: StateFlow<ExtensionOptionsPageRequest?> =
        _activeOptionsPageRequest.asStateFlow()

    private val processCoordinator = ExtensionProcessCoordinator(
        runOnMainThread = ::runOnMainThread,
        getWebExtensionController = { runtime.get().webExtensionController },
    )

    override val processState: StateFlow<ExtensionProcessState> = processCoordinator.processState

    override val pendingUpdates: StateFlow<Map<String, PendingExtensionUpdate>> =
        promptCoordinator.pendingUpdates

    private val pendingPopupSessions = ConcurrentHashMap<String, GeckoSession>()
    private val optionsPageSuppressed = AtomicBoolean(false)

    private val actionCoordinator = ExtensionActionCoordinator(
        appScope = appScope,
        ioDispatcher = ioDispatcher,
        runOnMainThread = ::runOnMainThread,
        getInstalledExtensions = { _installedExtensions.value },
        onPopupCreated = { extensionId, title, session ->
            pendingPopupSessions[extensionId] = session
            _activePopupSession.value = ExtensionPopupSession(extensionId = extensionId, title = title)
        },
    )

    override val activeTabActions: StateFlow<List<ExtensionAction>> = actionCoordinator.activeTabActions

    private val tabBridge = ExtensionTabBridge(
        browserController = browserController,
        runOnMainThread = ::runOnMainThread,
        isOptionsPageSuppressed = { optionsPageSuppressed.get() },
        onOptionsPageRequested = { instanceId, extensionId, title, url, openInTab ->
            _activeOptionsPageRequest.value = ExtensionOptionsPageRequest(
                instanceId = instanceId,
                extensionId = extensionId,
                title = title,
                url = url,
                openInTab = openInTab,
            )
        },
    )

    override val activePromptRequest: StateFlow<ExtensionPromptRequest?> = promptCoordinator.activePromptRequest

    private val popupHostImpl = ExtensionSurfaceHostImpl(
        appContext = appContext,
        runtime = runtime,
        appScope = appScope,
        ioDispatcher = ioDispatcher,
        downloadHandoffHandler = downloadHandoffHandler,
        runOnMainThread = ::runOnMainThread,
        onPopupSessionRequested = { extensionId -> pendingPopupSessions.remove(extensionId) },
        onCloseRequested = { extensionId -> closePopupSession(extensionId) },
    )
    override val popupSurfaceHost: ExtensionSurfaceHost = popupHostImpl

    private val optionsHostImpl = ExtensionSurfaceHostImpl(
        appContext = appContext,
        runtime = runtime,
        appScope = appScope,
        ioDispatcher = ioDispatcher,
        downloadHandoffHandler = downloadHandoffHandler,
        runOnMainThread = ::runOnMainThread,
    )
    override val optionsSurfaceHost: ExtensionSurfaceHost = optionsHostImpl

    override fun initialize() {
        if (!initialized.compareAndSet(false, true)) return
        runOnMainThread {
            val controller = runtime.get().webExtensionController
            controller.setPromptDelegate(promptDelegate)
            controller.setAddonManagerDelegate(addonManagerDelegate)
            controller.setExtensionProcessDelegate(processCoordinator.delegate)
            controller.setDebuggerDelegate(debuggerDelegate)
            refreshInstalledExtensions {
                initDeferred.complete(Unit)
            }
        }
    }

    override suspend fun awaitInitialized() {
        initialize()
        initDeferred.await()
    }

    override fun installExtension(
        url: String,
        method: ExtensionInstallMethod,
        name: String?,
        iconUrl: String?,
        onComplete: ((Result<Extension>) -> Unit)?,
    ): ExtensionCancellableInstall {
        initialize()
        val cancelled = AtomicBoolean(false)
        promptCoordinator.startDownloadPrompt(
            url = url,
            name = name,
            iconUrl = iconUrl,
            method = method,
        )
        runOnMainThread {
            val controller = runtime.get().webExtensionController
            controller.install(url, GeckoExtensionMapper.mapInstallMethod(method)).accept(
                { ext ->
                    if (cancelled.get()) return@accept
                    appScope.launch {
                        if (ext != null && GeckoExtensionMapper.isUserVisibleExtension(ext)) {
                            nativeExtensions[ext.id] = ext
                            val mapped = GeckoExtensionMapper.mapExtension(ext, ioDispatcher)
                            refreshInstalledExtensions()
                            onComplete?.invoke(Result.success(mapped))
                        } else {
                            promptCoordinator.handleGenericInstallFailure(null, name)
                            onComplete?.invoke(Result.failure(IllegalStateException("Extension install returned null")))
                        }
                    }
                },
                { throwable ->
                    if (!cancelled.get()) {
                        promptCoordinator.handleGenericInstallFailure(throwable, name)
                        onComplete?.invoke(Result.failure(throwable ?: IllegalStateException("Install failed")))
                    }
                },
            )
        }
        return object : ExtensionCancellableInstall {
            override fun cancel() {
                if (cancelled.compareAndSet(false, true)) {
                    promptCoordinator.cancelActiveDownload()
                }
            }
        }
    }

    override suspend fun uninstallExtension(extensionId: String): Result<Unit> {
        val native = nativeExtensions[extensionId]
            ?: return Result.failure(IllegalArgumentException("Extension $extensionId not installed"))
        if (!GeckoExtensionMapper.isUserVisibleExtension(native)) {
            return Result.failure(IllegalStateException("Cannot uninstall built-in extension"))
        }
        return suspendCancellableCoroutine { cont ->
            runOnMainThread {
                runtime.get().webExtensionController.uninstall(native).accept(
                    {
                        nativeExtensions.remove(extensionId)
                        refreshInstalledExtensions {
                            if (cont.isActive) cont.resume(Result.success(Unit))
                        }
                    },
                    { error ->
                        if (cont.isActive) {
                            cont.resume(Result.failure(error ?: IllegalStateException("Uninstall failed")))
                        }
                    },
                )
            }
        }
    }

    override suspend fun setExtensionEnabled(
        extensionId: String,
        enabled: Boolean,
        fromAppSupport: Boolean,
    ): Result<Extension> {
        val native = nativeExtensions[extensionId]
            ?: return Result.failure(IllegalArgumentException("Extension $extensionId not installed"))
        val source = if (fromAppSupport) {
            WebExtensionController.EnableSource.APP
        } else {
            WebExtensionController.EnableSource.USER
        }
        return suspendCancellableCoroutine { cont ->
            runOnMainThread {
                val controller = runtime.get().webExtensionController
                val result = if (enabled) controller.enable(native, source) else controller.disable(native, source)
                result.accept(
                    { updated ->
                        appScope.launch {
                            if (updated != null) {
                                nativeExtensions[updated.id] = updated
                                val mapped = GeckoExtensionMapper.mapExtension(updated, ioDispatcher)
                                refreshInstalledExtensions()
                                if (cont.isActive) cont.resume(Result.success(mapped))
                            } else if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Failed to toggle extension")))
                            }
                        }
                    },
                    { error ->
                        if (cont.isActive) {
                            cont.resume(Result.failure(error ?: IllegalStateException("Failed to toggle extension")))
                        }
                    },
                )
            }
        }
    }

    override suspend fun setAllowedInPrivateBrowsing(
        extensionId: String,
        allowed: Boolean,
    ): Result<Extension> {
        val native = nativeExtensions[extensionId]
            ?: return Result.failure(IllegalArgumentException("Extension $extensionId not installed"))
        return suspendCancellableCoroutine { cont ->
            runOnMainThread {
                runtime.get().webExtensionController.setAllowedInPrivateBrowsing(native, allowed).accept(
                    { updated ->
                        appScope.launch {
                            if (updated != null) {
                                nativeExtensions[updated.id] = updated
                                val mapped = GeckoExtensionMapper.mapExtension(updated, ioDispatcher)
                                refreshInstalledExtensions()
                                if (cont.isActive) cont.resume(Result.success(mapped))
                            } else if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Failed to update private mode")))
                            }
                        }
                    },
                    { error ->
                        if (cont.isActive) {
                            cont.resume(Result.failure(error ?: IllegalStateException("Failed to update private mode")))
                        }
                    },
                )
            }
        }
    }

    override suspend fun addOptionalPermissions(
        extensionId: String,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
    ): Result<Extension> = suspendCancellableCoroutine { cont ->
        runOnMainThread {
            runtime.get().webExtensionController.addOptionalPermissions(
                extensionId,
                permissions.toTypedArray(),
                origins.toTypedArray(),
                dataCollectionPermissions.toTypedArray(),
            ).accept(
                { updated ->
                    appScope.launch {
                        if (updated != null) {
                            nativeExtensions[updated.id] = updated
                            val mapped = GeckoExtensionMapper.mapExtension(updated, ioDispatcher)
                            refreshInstalledExtensions()
                            if (cont.isActive) cont.resume(Result.success(mapped))
                        } else if (cont.isActive) {
                            cont.resume(Result.failure(IllegalStateException("Failed to grant optional permissions")))
                        }
                    }
                },
                { error ->
                    if (cont.isActive) {
                        cont.resume(Result.failure(error ?: IllegalStateException("Failed to grant optional permissions")))
                    }
                },
            )
        }
    }

    override suspend fun removeOptionalPermissions(
        extensionId: String,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
    ): Result<Extension> = suspendCancellableCoroutine { cont ->
        runOnMainThread {
            runtime.get().webExtensionController.removeOptionalPermissions(
                extensionId,
                permissions.toTypedArray(),
                origins.toTypedArray(),
                dataCollectionPermissions.toTypedArray(),
            ).accept(
                { updated ->
                    appScope.launch {
                        if (updated != null) {
                            nativeExtensions[updated.id] = updated
                            val mapped = GeckoExtensionMapper.mapExtension(updated, ioDispatcher)
                            refreshInstalledExtensions()
                            if (cont.isActive) cont.resume(Result.success(mapped))
                        } else if (cont.isActive) {
                            cont.resume(Result.failure(IllegalStateException("Failed to revoke optional permissions")))
                        }
                    }
                },
                { error ->
                    if (cont.isActive) {
                        cont.resume(Result.failure(error ?: IllegalStateException("Failed to revoke optional permissions")))
                    }
                },
            )
        }
    }

    override suspend fun checkAndApplyUpdate(extensionId: String): ExtensionUpdateStatusResult {
        val native = nativeExtensions[extensionId]
            ?: return ExtensionUpdateStatusResult(ExtensionUpdateStatus.NOT_INSTALLED)
        if (!GeckoExtensionMapper.isUserVisibleExtension(native)) {
            return ExtensionUpdateStatusResult(ExtensionUpdateStatus.NO_UPDATE_AVAILABLE)
        }
        return suspendCancellableCoroutine { cont ->
            runOnMainThread {
                runtime.get().webExtensionController.update(native).accept(
                    { updated ->
                        appScope.launch {
                            if (updated != null) {
                                nativeExtensions[updated.id] = updated
                                refreshInstalledExtensions()
                                if (cont.isActive) {
                                    cont.resume(ExtensionUpdateStatusResult(ExtensionUpdateStatus.SUCCESSFULLY_UPDATED))
                                }
                            } else if (cont.isActive) {
                                cont.resume(ExtensionUpdateStatusResult(ExtensionUpdateStatus.NO_UPDATE_AVAILABLE))
                            }
                        }
                    },
                    { error ->
                        if (cont.isActive) {
                            cont.resume(
                                ExtensionUpdateStatusResult(
                                    status = ExtensionUpdateStatus.ERROR,
                                    errorMessage = error?.message,
                                ),
                            )
                        }
                    },
                )
            }
        }
    }

    override fun triggerAction(extensionId: String, isPageAction: Boolean) {
        actionCoordinator.triggerAction(extensionId, isPageAction)
    }

    override fun resolveInstallPermissions(
        instanceId: String,
        granted: Boolean,
        allowInPrivateBrowsing: Boolean,
        allowTechnicalAndInteractionData: Boolean,
    ) {
        promptCoordinator.resolveInstallPermissions(
            instanceId = instanceId,
            granted = granted,
            allowInPrivateBrowsing = allowInPrivateBrowsing,
            allowTechnicalAndInteractionData = allowTechnicalAndInteractionData,
        )
    }

    override fun resolveOptionalPermissions(instanceId: String, granted: Boolean) {
        promptCoordinator.resolveOptionalPermissions(instanceId, granted)
    }

    override fun reviewPendingUpdate(extensionId: String) {
        promptCoordinator.reviewPendingUpdate(extensionId)
    }

    override fun resolvePendingUpdate(instanceId: String, granted: Boolean) {
        promptCoordinator.resolvePendingUpdate(instanceId, granted)
    }

    override fun dismissPendingUpdate(extensionId: String) {
        promptCoordinator.dismissPendingUpdate(extensionId)
    }

    override fun dismissPrompt(instanceId: String?) {
        promptCoordinator.dismissPrompt(instanceId)
    }

    override fun closePopupSession(extensionId: String) {
        pendingPopupSessions.remove(extensionId)
        popupHostImpl.closeSessionForExtension(extensionId)
        if (_activePopupSession.value?.extensionId == extensionId) {
            _activePopupSession.value = null
        }
    }

    override fun consumeOptionsPageRequest(instanceId: String) {
        if (_activeOptionsPageRequest.value?.instanceId == instanceId) {
            _activeOptionsPageRequest.value = null
        }
    }

    override fun setOptionsPageSuppression(suppressed: Boolean) {
        optionsPageSuppressed.set(suppressed)
    }

    override fun retryExtensionProcessSpawning() {
        processCoordinator.retryExtensionProcessSpawning()
    }

    override fun continueWithExtensionsDisabled() {
        processCoordinator.continueWithExtensionsDisabled()
    }

    internal fun onSessionCreated(session: GeckoSession, isPrivate: Boolean, isActive: Boolean) {
        initialize()
        synchronized(knownSessions) { knownSessions.add(session) }
        val extensions = nativeExtensions.values.toList()
        actionCoordinator.registerSessionDelegates(session, extensions)
        tabBridge.registerSessionTabDelegates(session, extensions)
        runOnMainThread {
            if (isActive) {
                runtime.get().webExtensionController.setTabActive(session, true)
                actionCoordinator.onActiveSessionChanged(session, isPrivate)
            }
        }
    }

    internal fun onActiveSessionChanged(previous: GeckoSession?, current: GeckoSession?, isCurrentPrivate: Boolean) {
        initialize()
        runOnMainThread {
            val controller = runtime.get().webExtensionController
            previous?.let { controller.setTabActive(it, false) }
            current?.let { controller.setTabActive(it, true) }
            actionCoordinator.onActiveSessionChanged(current, isCurrentPrivate)
        }
    }

    internal fun onSessionClosed(session: GeckoSession) {
        synchronized(knownSessions) { knownSessions.remove(session) }
        actionCoordinator.onSessionClosed(session)
    }

    internal fun onTabsRestored() {
        appScope.launch {
            awaitInitialized()
            closeOrphanedExtensionTabs()
        }
    }

    private fun closeOrphanedExtensionTabs() {
        val activeBaseUrls = _installedExtensions.value
            .mapNotNull { it.installedState?.baseUrl?.takeIf { url -> url.isNotBlank() } }
            .toSet()
        tabBridge.closeOrphanedExtensionTabs(activeBaseUrls)
    }

    private fun refreshInstalledExtensions(onDone: (() -> Unit)? = null) {
        runOnMainThread {
            runtime.get().webExtensionController.list().accept(
                { list ->
                    appScope.launch {
                        val visible = list.orEmpty().filter(GeckoExtensionMapper::isUserVisibleExtension)
                        nativeExtensions.clear()
                        visible.forEach { ext ->
                            nativeExtensions[ext.id] = ext
                            registerExtensionDelegates(ext)
                        }
                        val sessionsCopy = synchronized(knownSessions) { knownSessions.toList() }
                        for (session in sessionsCopy) {
                            actionCoordinator.registerSessionDelegates(session, visible)
                            tabBridge.registerSessionTabDelegates(session, visible)
                        }
                        _installedExtensions.value = visible.map {
                            GeckoExtensionMapper.mapExtension(it, ioDispatcher)
                        }
                        actionCoordinator.recomputeActiveTabActions()
                        onDone?.invoke()
                    }
                },
                {
                    onDone?.invoke()
                },
            )
        }
    }

    private val debuggerDelegate = object : WebExtensionController.DebuggerDelegate {
        override fun onExtensionListUpdated() {
            refreshInstalledExtensions()
        }
    }

    private val promptDelegate = object : WebExtensionController.PromptDelegate {
        override fun onInstallPromptRequest(
            extension: WebExtension,
            permissions: Array<out String>,
            origins: Array<out String>,
            dataCollectionPermissions: Array<out String>,
        ): GeckoResult<WebExtension.PermissionPromptResponse> = if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) {
            GeckoResult.fromValue(WebExtension.PermissionPromptResponse(false, false, false))
        } else {
            promptCoordinator.handleInstallPromptRequest(
                nativeExtension = extension,
                permissions = permissions,
                origins = origins,
                dataCollectionPermissions = dataCollectionPermissions,
            )
        }

        override fun onOptionalPrompt(
            extension: WebExtension,
            permissions: Array<out String>,
            origins: Array<out String>,
            dataCollectionPermissions: Array<out String>,
        ): GeckoResult<AllowOrDeny> = if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) {
            GeckoResult.fromValue(AllowOrDeny.DENY)
        } else {
            promptCoordinator.handleOptionalPromptRequest(
                nativeExtension = extension,
                permissions = permissions,
                origins = origins,
                dataCollectionPermissions = dataCollectionPermissions,
            )
        }

        override fun onUpdatePrompt(
            extension: WebExtension,
            permissions: Array<out String>,
            origins: Array<out String>,
            dataCollectionPermissions: Array<out String>,
        ): GeckoResult<AllowOrDeny> = if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) {
            GeckoResult.fromValue(AllowOrDeny.DENY)
        } else {
            promptCoordinator.handleUpdatePromptRequest(
                nativeExtension = extension,
                newPermissions = permissions,
                newOrigins = origins,
                newDataCollectionPermissions = dataCollectionPermissions,
            )
        }
    }

    private val addonManagerDelegate = object : WebExtensionController.AddonManagerDelegate {
        override fun onInstalled(extension: WebExtension) {
            if (GeckoExtensionMapper.isUserVisibleExtension(extension)) {
                nativeExtensions[extension.id] = extension
                refreshInstalledExtensions()
                appScope.launch {
                    val mapped = GeckoExtensionMapper.mapExtension(extension, ioDispatcher)
                    promptCoordinator.handleInstallSuccess(mapped)
                }
            }
        }

        override fun onInstallationFailed(
            extension: WebExtension?,
            exception: WebExtension.InstallException,
        ) {
            promptCoordinator.handleInstallFailure(exception)
        }

        override fun onUninstalled(extension: WebExtension) {
            nativeExtensions.remove(extension.id)
            promptCoordinator.dismissPendingUpdate(extension.id)
            actionCoordinator.onExtensionRemoved(extension.id)
            closePopupSession(extension.id)
            optionsHostImpl.closeSessionForExtension(extension.id)
            refreshInstalledExtensions {
                closeOrphanedExtensionTabs()
            }
        }

        override fun onEnabled(extension: WebExtension) {
            if (GeckoExtensionMapper.isUserVisibleExtension(extension)) {
                nativeExtensions[extension.id] = extension
                refreshInstalledExtensions()
            }
        }

        override fun onDisabled(extension: WebExtension) {
            if (GeckoExtensionMapper.isUserVisibleExtension(extension)) {
                nativeExtensions[extension.id] = extension
                refreshInstalledExtensions()
            }
        }

        override fun onOptionalPermissionsChanged(extension: WebExtension) {
            if (GeckoExtensionMapper.isUserVisibleExtension(extension)) {
                nativeExtensions[extension.id] = extension
                refreshInstalledExtensions()
            }
        }

        override fun onReady(extension: WebExtension) {
            if (GeckoExtensionMapper.isUserVisibleExtension(extension)) {
                nativeExtensions[extension.id] = extension
                refreshInstalledExtensions()
            }
        }
    }

    private fun registerExtensionDelegates(extension: WebExtension) {
        actionCoordinator.registerGlobalDelegate(extension)
        runOnMainThread {
            extension.setTabDelegate(tabBridge.createTabDelegate())
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
