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
import com.common.lore.core.model.data.ExtensionAction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension
import java.util.concurrent.ConcurrentHashMap

internal class ExtensionActionCoordinator(
    private val appScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val runOnMainThread: (() -> Unit) -> Unit,
    private val getInstalledExtensions: () -> List<Extension>,
    private val onPopupCreated: (extensionId: String, title: String, session: GeckoSession) -> Unit,
) {
    private data class ActionSlot(
        val model: ExtensionAction,
        val native: WebExtension.Action,
    )

    private val globalBrowserActions = ConcurrentHashMap<String, ActionSlot>()
    private val globalPageActions = ConcurrentHashMap<String, ActionSlot>()
    private val tabBrowserActions = ConcurrentHashMap<GeckoSession, ConcurrentHashMap<String, ActionSlot>>()
    private val tabPageActions = ConcurrentHashMap<GeckoSession, ConcurrentHashMap<String, ActionSlot>>()

    @Volatile
    private var activeSession: GeckoSession? = null

    @Volatile
    private var isActiveSessionPrivate: Boolean = false

    private val _activeTabActions = MutableStateFlow<List<ExtensionAction>>(emptyList())
    val activeTabActions: StateFlow<List<ExtensionAction>> = _activeTabActions.asStateFlow()

    fun registerGlobalDelegate(extension: WebExtension) {
        if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) return
        runOnMainThread {
            extension.setActionDelegate(createActionDelegate(session = null))
        }
    }

    fun registerSessionDelegates(
        session: GeckoSession,
        extensions: Collection<WebExtension>,
    ) {
        runOnMainThread {
            val controller = session.webExtensionController
            val delegate = createActionDelegate(session = session)
            for (ext in extensions) {
                if (GeckoExtensionMapper.isUserVisibleExtension(ext)) {
                    controller.setActionDelegate(ext, delegate)
                }
            }
        }
    }

    fun onActiveSessionChanged(session: GeckoSession?, isPrivate: Boolean) {
        activeSession = session
        isActiveSessionPrivate = isPrivate
        recomputeActiveTabActions()
    }

    fun onSessionClosed(session: GeckoSession) {
        tabBrowserActions.remove(session)
        tabPageActions.remove(session)
        if (activeSession === session) {
            activeSession = null
            isActiveSessionPrivate = false
            recomputeActiveTabActions()
        }
    }

    fun onExtensionRemoved(extensionId: String) {
        globalBrowserActions.remove(extensionId)
        globalPageActions.remove(extensionId)
        tabBrowserActions.values.forEach { it.remove(extensionId) }
        tabPageActions.values.forEach { it.remove(extensionId) }
        recomputeActiveTabActions()
    }

    fun recomputeActiveTabActions() {
        val installed = getInstalledExtensions()
        val session = activeSession
        val isPrivate = isActiveSessionPrivate
        val tabBrowser = session?.let { tabBrowserActions[it] }.orEmpty()
        val tabPage = session?.let { tabPageActions[it] }.orEmpty()

        val resolved = buildList {
            for (ext in installed) {
                val state = ext.installedState ?: continue
                if (state.isBuiltIn || !state.enabled) continue

                val globalBrowser = globalBrowserActions[ext.id]?.model
                val overrideBrowser = tabBrowser[ext.id]?.model
                val mergedBrowser = mergeAction(globalBrowser, overrideBrowser)
                if (mergedBrowser != null && mergedBrowser.isVisibleForTab(state, isPrivate)) {
                    add(mergedBrowser)
                }

                val globalPage = globalPageActions[ext.id]?.model
                val overridePage = tabPage[ext.id]?.model
                val mergedPage = mergeAction(globalPage, overridePage)
                if (mergedPage != null && mergedPage.isVisibleForTab(state, isPrivate)) {
                    add(mergedPage)
                }
            }
        }
        _activeTabActions.value = resolved
    }

    fun triggerAction(extensionId: String, isPageAction: Boolean) {
        val session = activeSession
        val slot = if (isPageAction) {
            session?.let { tabPageActions[it]?.get(extensionId) } ?: globalPageActions[extensionId]
        } else {
            session?.let { tabBrowserActions[it]?.get(extensionId) } ?: globalBrowserActions[extensionId]
        } ?: return

        runOnMainThread {
            slot.native.click()
        }
    }

    private fun createActionDelegate(session: GeckoSession?): WebExtension.ActionDelegate = object : WebExtension.ActionDelegate {
        override fun onBrowserAction(
            extension: WebExtension,
            targetSession: GeckoSession?,
            action: WebExtension.Action,
        ) {
            if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) return
            appScope.launch {
                val mapped = GeckoExtensionMapper.mapAction(
                    extensionId = extension.id,
                    isPageAction = false,
                    action = action,
                    ioDispatcher = ioDispatcher,
                )
                val slot = ActionSlot(mapped, action)
                val resolvedSession = targetSession ?: session
                if (resolvedSession != null) {
                    tabBrowserActions.getOrPut(resolvedSession) { ConcurrentHashMap() }[extension.id] = slot
                } else {
                    globalBrowserActions[extension.id] = slot
                }
                recomputeActiveTabActions()
            }
        }

        override fun onPageAction(
            extension: WebExtension,
            targetSession: GeckoSession?,
            action: WebExtension.Action,
        ) {
            if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) return
            appScope.launch {
                val mapped = GeckoExtensionMapper.mapAction(
                    extensionId = extension.id,
                    isPageAction = true,
                    action = action,
                    ioDispatcher = ioDispatcher,
                )
                val slot = ActionSlot(mapped, action)
                val resolvedSession = targetSession ?: session
                if (resolvedSession != null) {
                    tabPageActions.getOrPut(resolvedSession) { ConcurrentHashMap() }[extension.id] = slot
                } else {
                    globalPageActions[extension.id] = slot
                }
                recomputeActiveTabActions()
            }
        }

        override fun onTogglePopup(
            extension: WebExtension,
            action: WebExtension.Action,
        ): GeckoResult<GeckoSession> = openPopupSession(extension, action)

        override fun onOpenPopup(
            extension: WebExtension,
            action: WebExtension.Action,
        ): GeckoResult<GeckoSession> = openPopupSession(extension, action)
    }

    private fun openPopupSession(
        extension: WebExtension,
        action: WebExtension.Action,
    ): GeckoResult<GeckoSession> {
        if (!GeckoExtensionMapper.isUserVisibleExtension(extension)) {
            return GeckoResult.fromValue(null)
        }
        val popupSession = GeckoSession(
            GeckoSessionSettings.Builder()
                .usePrivateMode(false)
                .build(),
        )
        val title = action.title?.takeIf { it.isNotBlank() }
            ?: extension.metaData.name?.takeIf { it.isNotBlank() }
            ?: extension.id
        onPopupCreated(extension.id, title, popupSession)
        return GeckoResult.fromValue(popupSession)
    }

    private fun mergeAction(
        global: ExtensionAction?,
        override: ExtensionAction?,
    ): ExtensionAction? = when {
        global != null && override != null -> global.copyWithOverride(override)
        override != null -> override
        else -> global
    }
}
