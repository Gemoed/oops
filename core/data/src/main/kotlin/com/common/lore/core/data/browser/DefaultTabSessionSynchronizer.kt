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
package com.common.lore.core.data.browser

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.data.repository.TabRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.data.DohProviderId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates cold-start Room restoration (including 30-day expired tab cleanup), debounced
 * snapshot auto-save, background lifecycle flushing, memory-trim forwarding, ETP policy sync,
 * and normal-mode browsing history recording.
 */
@Singleton
internal class DefaultTabSessionSynchronizer internal constructor(
    private val browserController: BrowserController,
    private val tabRepository: TabRepository,
    private val userDataRepository: UserDataRepository?,
    private val historyRepository: HistoryRepository?,
    private val appScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val autoSaveDebounceMs: Long,
    private val clock: () -> Long,
    private val prewarmThumbnail: suspend (tabId: String, thumbnailPath: String?) -> Unit =
        TabPreviewBitmapCache::prewarmFromDisk,
) : TabSessionSynchronizer {

    @Inject
    constructor(
        browserController: BrowserController,
        tabRepository: TabRepository,
        userDataRepository: UserDataRepository,
        historyRepository: HistoryRepository,
        @ApplicationScope appScope: CoroutineScope,
        @Dispatcher(LoreDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        browserController = browserController,
        tabRepository = tabRepository,
        userDataRepository = userDataRepository,
        historyRepository = historyRepository,
        appScope = appScope,
        ioDispatcher = ioDispatcher,
        autoSaveDebounceMs = DEFAULT_AUTOSAVE_DEBOUNCE_MS,
        clock = System::currentTimeMillis,
    )

    private val _isRestored = MutableStateFlow(false)
    override val isRestored: StateFlow<Boolean> = _isRestored.asStateFlow()

    private val restoreMutex = Mutex()
    private val saveMutex = Mutex()
    private val observingStarted = AtomicBoolean(false)

    @Volatile
    private var lastSavedSnapshot: List<PersistedTab>? = null

    override suspend fun ensureRestored() {
        if (_isRestored.value) return
        restoreMutex.withLock {
            if (_isRestored.value) return
            withContext(ioDispatcher) {
                val loaded = runCatching { tabRepository.loadSnapshot() }.getOrDefault(emptyList())
                val now = clock()
                val expiredIds = mutableSetOf<String>()
                val surviving = mutableListOf<PersistedTab>()

                for (tab in loaded) {
                    val lastActive = maxOf(tab.lastAccessedAtEpochMs, tab.createdAtEpochMs)
                    val isExpired = !tab.isSelected && now - lastActive > ARCHIVED_EXPIRATION_MS
                    if (isExpired) {
                        expiredIds += tab.id
                    } else {
                        surviving += tab
                    }
                }

                if (expiredIds.isNotEmpty()) {
                    runCatching { tabRepository.deleteTabs(expiredIds) }
                }

                val normalized = surviving.mapIndexed { index, tab ->
                    tab.copy(orderIndex = index)
                }
                val selected = normalized.firstOrNull { it.isSelected }
                val mostRecentBackground = normalized
                    .asSequence()
                    .filter { it.id != selected?.id && !it.thumbnailPath.isNullOrBlank() }
                    .maxByOrNull { maxOf(it.lastAccessedAtEpochMs, it.createdAtEpochMs) }
                val previewTabsToPrewarm = listOfNotNull(selected, mostRecentBackground)
                    .filter { !it.thumbnailPath.isNullOrBlank() }
                lastSavedSnapshot = normalized
                coroutineScope {
                    for (previewTab in previewTabsToPrewarm) {
                        launch {
                            prewarmThumbnail(previewTab.id, previewTab.thumbnailPath)
                        }
                    }
                    launch {
                        browserController.restorePersistedSnapshot(normalized)
                    }
                }
            }
            _isRestored.value = true
        }
    }

    @OptIn(FlowPreview::class)
    override fun startObserving() {
        if (!observingStarted.compareAndSet(false, true)) return
        appScope.launch {
            ensureRestored()
            browserController.persistedSnapshot
                .distinctUntilChanged()
                .debounce { snapshot ->
                    if (hasStructuralChange(lastSavedSnapshot, snapshot)) {
                        0L
                    } else {
                        autoSaveDebounceMs
                    }
                }
                .collect { snapshot ->
                    persistSnapshot(snapshot)
                }
        }
        userDataRepository?.let { repo ->
            appScope.launch {
                repo.userData
                    .map { it.trackingProtectionLevel }
                    .distinctUntilChanged()
                    .collect { level ->
                        browserController.setTrackingProtectionLevel(level)
                    }
            }
            appScope.launch {
                repo.userData
                    .map { it.httpsOnlyMode }
                    .distinctUntilChanged()
                    .collect { mode ->
                        browserController.setHttpsOnlyMode(mode)
                    }
            }
            appScope.launch {
                repo.userData
                    .map { userData ->
                        val uri = if (userData.dohProviderId == DohProviderId.CUSTOM) {
                            userData.dohCustomProviderUrl
                        } else {
                            userData.dohProviderId.defaultUri
                        }
                        userData.dohProtectionLevel to uri
                    }
                    .distinctUntilChanged()
                    .collect { (level, uri) ->
                        browserController.setDohSettings(level, uri)
                    }
            }
            appScope.launch {
                repo.userData
                    .map { it.globalPrivacyControlEnabled }
                    .distinctUntilChanged()
                    .collect { enabled ->
                        browserController.setGlobalPrivacyControlEnabled(enabled)
                    }
            }
            appScope.launch {
                repo.userData
                    .map { it.sitePermissions }
                    .distinctUntilChanged()
                    .collect { settings ->
                        browserController.setSitePermissionSettings(settings)
                    }
            }
        }
        historyRepository?.let { repo ->
            appScope.launch(ioDispatcher) {
                browserController.visitedPages.collect { event ->
                    runCatching {
                        repo.recordVisit(
                            url = event.url,
                            title = event.title,
                            visitedAtEpochMs = event.visitedAtEpochMs,
                        )
                    }
                }
            }
        }
    }

    override fun onAppBackgrounded() {
        browserController.flushActiveSessionState()
        browserController.captureActiveThumbnail()
        appScope.launch(ioDispatcher) {
            ensureRestored()
            val snapshot = browserController.currentPersistedSnapshot()
            persistSnapshot(snapshot)
        }
    }

    override fun onTrimMemory(level: Int) {
        browserController.trimMemory(level)
    }

    private suspend fun persistSnapshot(snapshot: List<PersistedTab>) {
        saveMutex.withLock {
            if (lastSavedSnapshot == snapshot) return
            withContext(ioDispatcher) {
                runCatching {
                    tabRepository.saveSnapshot(snapshot)
                    lastSavedSnapshot = snapshot
                }
            }
        }
    }

    private fun hasStructuralChange(
        previous: List<PersistedTab>?,
        current: List<PersistedTab>,
    ): Boolean {
        if (previous == null) return true
        if (previous.size != current.size) return true
        for (i in current.indices) {
            if (previous[i].id != current[i].id ||
                previous[i].isSelected != current[i].isSelected ||
                previous[i].thumbnailPath != current[i].thumbnailPath
            ) {
                return true
            }
        }
        return false
    }

    private companion object {
        const val DEFAULT_AUTOSAVE_DEBOUNCE_MS = 1_000L
        const val ARCHIVED_EXPIRATION_MS = 2_592_000_000L
    }
}
