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
package com.common.lore.core.browser.internal.controller

import android.content.ComponentCallbacks2
import com.common.lore.core.browser.internal.engine.GeckoSessionAdapter
import com.common.lore.core.browser.internal.engine.GeckoSessionFactory
import com.common.lore.core.browser.internal.engine.GeckoTabSessionCoordinator
import com.common.lore.core.browser.internal.engine.MainThreadDispatcher
import com.common.lore.core.browser.internal.finder.FindInPageMapper
import com.common.lore.core.browser.internal.security.SiteSecurityMapper
import com.common.lore.core.browser.internal.state.ActiveTabProgressPublisher
import com.common.lore.core.browser.internal.state.GeckoSessionHolder
import com.common.lore.core.browser.internal.state.TabRecord
import com.common.lore.core.browser.internal.thumbnails.GeckoTabThumbnailHelper
import com.common.lore.core.browser.internal.thumbnails.TabThumbnailStore
import com.common.lore.core.model.browser.PersistedTab
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.mozilla.geckoview.GeckoSession
import kotlin.coroutines.resume

/**
 * Coordinates multi-tab lifecycle commands (open/select/close/undo/purge), memory-trim session
 * eviction, persistence snapshot restoration, and thumbnail captures.
 */
internal class GeckoTabOperationsCoordinator(
    private val stateHolder: GeckoTabStateHolder,
    private val sessionFactory: GeckoSessionFactory,
    private val navigationCoordinator: GeckoNavigationCoordinator,
    private val sessionCoordinator: GeckoTabSessionCoordinator,
    private val privacyCoordinator: GeckoPrivacyPolicyCoordinator,
    private val thumbnailHelper: GeckoTabThumbnailHelper,
    private val thumbnailStore: TabThumbnailStore,
    private val mainThreadDispatcher: MainThreadDispatcher,
) {
    private data class CloseTabResult(
        val removed: TabRecord,
        val session: GeckoSession?,
        val privateSessionEnded: Boolean,
        val nextSelectedId: String?,
    )

    private data class CloseTabsResult(
        val removed: List<TabRecord>,
        val sessions: List<GeckoSession>,
        val privateSessionEnded: Boolean,
        val nextSelectedId: String?,
    )

    fun openNewTab(
        url: String?,
        parentTabId: String?,
        select: Boolean,
        isPrivate: Boolean,
    ): String {
        val previousSelectedId = stateHolder.selectedTabId()
        if (select && previousSelectedId != null) {
            thumbnailHelper.capture(previousSelectedId)
        }

        val created = synchronized(stateHolder.stateLock) {
            val record = stateHolder.stateStore.openNewTab(
                url = url,
                parentTabId = parentTabId,
                select = select,
                isPrivate = isPrivate,
            )
            stateHolder.sessionHolders.getOrPut(record.id) {
                GeckoSessionHolder(isInitialLoad = url.isNullOrBlank())
            }
            if (select) {
                stateHolder.progressPublisher.onTabSelected(
                    tabId = record.id,
                    defaultHasPaintedFirstFrame = url.isNullOrBlank(),
                )
            }
            stateHolder.emitSnapshotsLocked()
            record
        }

        if (!url.isNullOrBlank() || select) {
            val session = sessionFactory.acquireOrCreateSession(
                tabId = created.id,
                skipFallbackLoad = !url.isNullOrBlank(),
            )
            if (!url.isNullOrBlank() && session != null) {
                mainThreadDispatcher.run { session.loadUri(url) }
            }
            if (select) {
                stateHolder.lifecycleCoordinator.onTabActivated(created.id, previousSelectedId)
            }
        }
        sessionCoordinator.syncAttachedView(stateHolder.selectedTabId())
        return created.id
    }

    fun openUrlInActiveOrNewTab(url: String) {
        if (url.isBlank()) return
        val hasSelected = stateHolder.selectedTabId() != null
        if (hasSelected) {
            navigationCoordinator.loadUrl(url)
        } else {
            openNewTab(url = url, parentTabId = null, select = true, isPrivate = false)
        }
    }

    fun selectTab(tabId: String) {
        val previousSelectedId = stateHolder.selectedTabId()
        if (previousSelectedId != null && previousSelectedId != tabId) {
            thumbnailHelper.capture(previousSelectedId)
            val prev = synchronized(stateHolder.stateLock) {
                stateHolder.stateStore.updateTab(previousSelectedId) { record ->
                    record.copy(
                        sessionState = record.sessionState.copy(
                            findInPage = FindInPageMapper.cleared(),
                        ),
                    )
                }
                stateHolder.sessionHolders[previousSelectedId]?.session
            }
            prev?.let { session ->
                mainThreadDispatcher.run { session.finder.clear() }
            }
        }

        val selectedRecord = synchronized(stateHolder.stateLock) {
            if (!stateHolder.stateStore.selectTab(tabId)) return
            val tab = stateHolder.stateStore.getTab(tabId)
            stateHolder.progressPublisher.onTabSelected(
                tabId = tabId,
                defaultHasPaintedFirstFrame = tab?.sessionState?.hasPaintedFirstFrame ?: true,
            )
            stateHolder.emitSnapshotsLocked()
            tab
        }
        if (selectedRecord != null) {
            privacyCoordinator.onTabSelected(tabId, SiteSecurityMapper.extractHost(selectedRecord.sessionState.currentUrl))
        }
        if (selectedRecord != null && !selectedRecord.isCrashed) {
            sessionFactory.acquireOrCreateSession(tabId)
            stateHolder.lifecycleCoordinator.onTabActivated(tabId, previousSelectedId)
        }
        sessionCoordinator.syncAttachedView(stateHolder.selectedTabId())
    }

    fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean {
        val (removed, sessionToClose, privateSessionEnded, nextSelectedId) = synchronized(stateHolder.stateLock) {
            val hadPrivate = stateHolder.stateStore.hasPrivateTabs()
            val closed = stateHolder.stateStore.closeTab(tabId, selectParentIfExists) ?: return false
            val holder = stateHolder.sessionHolders.remove(tabId)
            stateHolder.lifecycleCoordinator.removeTab(tabId)
            val nextId = stateHolder.stateStore.selectedTabId
            val nextHasPainted = nextId?.let { stateHolder.stateStore.getTab(it)?.sessionState?.hasPaintedFirstFrame } ?: true
            stateHolder.progressPublisher.removeTabs(
                tabIds = listOf(tabId),
                nextSelectedTabId = nextId,
                nextDefaultHasPaintedFirstFrame = nextHasPainted,
            )
            stateHolder.emitSnapshotsLocked()
            CloseTabResult(closed, holder?.session, hadPrivate && !stateHolder.stateStore.hasPrivateTabs(), nextId)
        }
        stateHolder.interactionQueue.cancelForTab(removed.id)
        sessionToClose?.let { sessionFactory.closeAndDetachSessions(listOf(it)) }
        privacyCoordinator.onTabClosed(removed.id)
        thumbnailStore.deleteThumbnails(listOf(removed.id))
        if (privateSessionEnded) {
            privacyCoordinator.onPrivateSessionEnded()
            stateHolder.privateSessionEndedEventsFlow.tryEmit(Unit)
        }
        nextSelectedId?.let { stateHolder.lifecycleCoordinator.onTabActivated(it, null) }
        sessionCoordinator.syncAttachedView(nextSelectedId)
        return true
    }

    fun closeTabs(tabIds: Set<String>): Int {
        val (removed, sessionsToClose, privateSessionEnded, nextSelectedId) = synchronized(stateHolder.stateLock) {
            val hadPrivate = stateHolder.stateStore.hasPrivateTabs()
            val closedList = stateHolder.stateStore.closeTabs(tabIds)
            if (closedList.isEmpty()) return 0
            val sessions = closedList.mapNotNull { stateHolder.sessionHolders.remove(it.id)?.session }
            closedList.forEach { stateHolder.lifecycleCoordinator.removeTab(it.id) }
            val nextId = stateHolder.stateStore.selectedTabId
            val nextHasPainted = nextId?.let { stateHolder.stateStore.getTab(it)?.sessionState?.hasPaintedFirstFrame } ?: true
            stateHolder.progressPublisher.removeTabs(
                tabIds = closedList.map { it.id },
                nextSelectedTabId = nextId,
                nextDefaultHasPaintedFirstFrame = nextHasPainted,
            )
            stateHolder.emitSnapshotsLocked()
            CloseTabsResult(closedList, sessions, hadPrivate && !stateHolder.stateStore.hasPrivateTabs(), nextId)
        }
        removed.forEach {
            stateHolder.interactionQueue.cancelForTab(it.id)
            privacyCoordinator.onTabClosed(it.id)
        }
        sessionFactory.closeAndDetachSessions(sessionsToClose)
        thumbnailStore.deleteThumbnails(removed.map { it.id })
        if (privateSessionEnded) {
            privacyCoordinator.onPrivateSessionEnded()
            stateHolder.privateSessionEndedEventsFlow.tryEmit(Unit)
        }
        nextSelectedId?.let { stateHolder.lifecycleCoordinator.onTabActivated(it, null) }
        sessionCoordinator.syncAttachedView(nextSelectedId)
        return removed.size
    }

    fun undoCloseTabs(): Boolean {
        val (restored, selectedId) = synchronized(stateHolder.stateLock) {
            val items = stateHolder.stateStore.undoCloseTabs()
            if (items.isEmpty()) return false
            val targetId = stateHolder.stateStore.selectedTabId
            val hasPainted = targetId?.let { stateHolder.stateStore.getTab(it)?.sessionState?.hasPaintedFirstFrame } ?: true
            stateHolder.progressPublisher.onTabSelected(targetId, defaultHasPaintedFirstFrame = hasPainted)
            stateHolder.emitSnapshotsLocked()
            items to targetId
        }
        if (selectedId != null) {
            sessionFactory.acquireOrCreateSession(selectedId)
        }
        if (restored.isNotEmpty()) {
            sessionCoordinator.syncAttachedView(stateHolder.selectedTabId())
        }
        return restored.isNotEmpty()
    }

    fun purgeExpiredTabs(tabIds: Set<String>) {
        val (removed, sessionsToClose) = synchronized(stateHolder.stateLock) {
            val purged = stateHolder.stateStore.purgeExpiredTabs(tabIds)
            if (purged.isEmpty()) return
            val sessions = purged.mapNotNull { stateHolder.sessionHolders.remove(it.id)?.session }
            purged.forEach { stateHolder.lifecycleCoordinator.removeTab(it.id) }
            val nextId = stateHolder.stateStore.selectedTabId
            stateHolder.progressPublisher.removeTabs(
                tabIds = purged.map { it.id },
                nextSelectedTabId = nextId,
            )
            stateHolder.emitSnapshotsLocked()
            purged to sessions
        }
        removed.forEach {
            stateHolder.interactionQueue.cancelForTab(it.id)
            privacyCoordinator.onTabClosed(it.id)
        }
        sessionFactory.closeAndDetachSessions(sessionsToClose)
        thumbnailStore.deleteThumbnails(removed.map { it.id })
    }

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        if (level != ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL &&
            level != ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        ) {
            return
        }
        sessionCoordinator.clearSpeculativeSession()
        val suspended = synchronized(stateHolder.stateLock) {
            val result = stateHolder.lifecycleCoordinator.suspendBackgroundSessionsForTrim(stateHolder.stateStore) { tabId ->
                stateHolder.sessionHolders[tabId]?.let {
                    it.session = null
                    it.awaitingExternalOpen = false
                }
            }
            if (result.isNotEmpty()) stateHolder.emitSnapshotsLocked()
            result
        }
        for (adapter in suspended) {
            (adapter as? GeckoSessionAdapter)?.session?.let { session ->
                sessionCoordinator.detachViewIfShowing(session)
            }
        }
    }

    fun flushActiveSessionState() {
        val session = stateHolder.activeLiveSession() ?: return
        mainThreadDispatcher.run {
            if (session.isOpen) {
                session.flushSessionState()
            }
        }
    }

    fun captureActiveThumbnail() {
        val selectedId = stateHolder.selectedTabId() ?: return
        mainThreadDispatcher.run {
            thumbnailHelper.capture(selectedId)
        }
    }

    suspend fun captureActiveThumbnailBeforeTransition(timeoutMs: Long) {
        val selectedId = stateHolder.selectedTabId() ?: return
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                mainThreadDispatcher.run {
                    thumbnailHelper.capture(selectedId, requireIdle = false) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            }
        }
    }

    fun restorePersistedSnapshot(tabs: List<PersistedTab>) {
        val (oldSessions, selectedTabId) = synchronized(stateHolder.stateLock) {
            val existing = stateHolder.sessionHolders.values.mapNotNull { it.session }
            stateHolder.sessionHolders.clear()
            stateHolder.lifecycleCoordinator.clearAll()
            stateHolder.stateStore.restorePersistedSnapshot(tabs)
            val initialProgress = stateHolder.stateStore.tabs.associate { tab ->
                tab.id to ActiveTabProgressPublisher.TabProgressSnapshot(
                    hasPaintedFirstFrame = tab.sessionState.hasPaintedFirstFrame,
                )
            }
            for (tab in stateHolder.stateStore.tabs) {
                if (!tab.serializedSessionState.isNullOrBlank()) {
                    stateHolder.sessionHolders[tab.id] = GeckoSessionHolder(
                        lastKnownSessionState = tab.serializedSessionState,
                    )
                }
            }
            stateHolder.progressPublisher.resetAll(initialProgress, stateHolder.stateStore.selectedTabId)
            stateHolder.emitSnapshotsLocked(notifyPersistence = false)
            existing to stateHolder.stateStore.selectedTabId
        }
        sessionFactory.closeAndDetachSessions(oldSessions)
        if (selectedTabId != null) {
            mainThreadDispatcher.run {
                if (sessionCoordinator.getAttachedView() != null) {
                    sessionCoordinator.syncAttachedView(stateHolder.selectedTabId())
                } else {
                    sessionFactory.acquireOrCreateSession(selectedTabId)
                }
            }
        } else {
            sessionCoordinator.syncAttachedView(null)
        }
    }

    fun currentPersistedSnapshot(): List<PersistedTab> = synchronized(stateHolder.stateLock) {
        stateHolder.buildPersistedSnapshotLocked()
    }
}
