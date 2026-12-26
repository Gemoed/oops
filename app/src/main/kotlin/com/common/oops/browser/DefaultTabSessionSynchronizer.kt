/*
 * Copyright 2026 Oops Project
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
package com.common.oops.browser

import com.common.oops.core.browser.BrowserController
import com.common.oops.core.browser.BrowserThumbnailCache
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.data.browser.TabSessionSynchronizer
import com.common.oops.core.data.downloads.DownloadRepository
import com.common.oops.core.data.repository.HistoryRepository
import com.common.oops.core.data.repository.TabRepository
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.model.browser.BrowserDownloadEvent
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.TabLifecycleRules
import com.common.oops.core.model.browser.TabPersistenceDiff
import com.common.oops.core.model.data.DohProviderId
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates cold-start Room restoration (including 30-day expired tab cleanup), Fenix-style
 * coalesced diff-based `AutoSave`, background lifecycle flushing, memory-trim forwarding,
 * consolidated policy sync, and normal-mode browsing history recording.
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
    private val prewarmThumbnail: suspend (tabId: String, thumbnailPath: String?) -> Unit = { _, _ -> },
    private val downloadRepository: DownloadRepository? = null,
) : TabSessionSynchronizer {

    @Inject
    constructor(
        browserController: BrowserController,
        tabRepository: TabRepository,
        userDataRepository: UserDataRepository,
        historyRepository: HistoryRepository,
        downloadRepository: DownloadRepository,
        thumbnailCache: BrowserThumbnailCache,
        @ApplicationScope appScope: CoroutineScope,
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        browserController = browserController,
        tabRepository = tabRepository,
        userDataRepository = userDataRepository,
        historyRepository = historyRepository,
        appScope = appScope,
        ioDispatcher = ioDispatcher,
        autoSaveDebounceMs = DEFAULT_AUTOSAVE_MIN_INTERVAL_MS,
        clock = System::currentTimeMillis,
        prewarmThumbnail = thumbnailCache::prewarmFromDisk,
        downloadRepository = downloadRepository,
    )

    private val _isRestored = MutableStateFlow(false)
    override val isRestored: StateFlow<Boolean> = _isRestored.asStateFlow()

    private val restoreMutex = Mutex()
    private val saveMutex = Mutex()
    private val saveSchedulingLock = Any()
    private val observingStarted = AtomicBoolean(false)

    @Volatile
    private var lastSavedSnapshot: List<PersistedTab>? = null

    @Volatile
    private var lastSavedById: Map<String, PersistedTab> = emptyMap()

    private val lastSavedSessionStateSignatures = HashMap<String, Long>()

    @Volatile
    private var pendingSnapshot: List<PersistedTab>? = null

    private var isBackgroundFlushPending: Boolean = false
    private var backgroundedAtMs: Long = 0L

    private var pendingSaveJob: Job? = null

    override suspend fun ensureRestored() {
        if (_isRestored.value) return
        restoreMutex.withLock {
            if (_isRestored.value) return
            browserController.setSessionStateLoader { tabId -> tabRepository.getSerializedSessionState(tabId) }
            val normalized = withContext(ioDispatcher) {
                val (loaded, activeTab) = coroutineScope {
                    val metadataDeferred = async {
                        try {
                            tabRepository.loadSnapshot()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            emptyList()
                        }
                    }
                    val activeTabDeferred = async {
                        try {
                            tabRepository.loadActiveTabSnapshot()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    metadataDeferred.await() to activeTabDeferred.await()
                }
                val now = clock()
                val expiredIds = mutableSetOf<String>()
                val surviving = mutableListOf<PersistedTab>()

                for (tab in loaded) {
                    val isExpired = TabLifecycleRules.isExpired(
                        createdAtEpochMs = tab.createdAtEpochMs,
                        lastAccessedAtEpochMs = tab.lastAccessedAtEpochMs,
                        isSelected = tab.isSelected,
                        nowEpochMs = now,
                    )
                    if (isExpired) {
                        expiredIds += tab.id
                    } else {
                        surviving += tab
                    }
                }

                if (expiredIds.isNotEmpty()) {
                    try {
                        tabRepository.deleteTabs(expiredIds)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        // Non-fatal cleanup failure during restoration.
                    }
                }

                val normalizedBase = normalizeSnapshot(surviving)
                val normalized = if (activeTab != null && activeTab.serializedSessionState != null) {
                    normalizedBase.map { tab ->
                        if (tab.id == activeTab.id && tab.serializedSessionState == null) {
                            tab.copy(
                                serializedSessionState = activeTab.serializedSessionState,
                                thumbnailPath = activeTab.thumbnailPath ?: tab.thumbnailPath,
                            )
                        } else {
                            tab
                        }
                    }
                } else {
                    normalizedBase
                }
                val selected = normalized.firstOrNull { it.isSelected }
                val mostRecentBackground = normalized
                    .asSequence()
                    .filter { it.id != selected?.id && !it.thumbnailPath.isNullOrBlank() }
                    .maxByOrNull { TabLifecycleRules.lastActiveTime(it.createdAtEpochMs, it.lastAccessedAtEpochMs) }
                val previewTabsToPrewarm = listOfNotNull(selected, mostRecentBackground)
                    .filter { !it.thumbnailPath.isNullOrBlank() }
                val metadataOnly = normalized.map { it.withoutSessionState() }
                lastSavedSnapshot = metadataOnly
                lastSavedById = metadataOnly.associateBy { it.id }
                lastSavedSessionStateSignatures.clear()
                for (tab in normalized) {
                    val sig = tab.serializedSessionState?.let(::sessionStateSignature)
                    if (sig != null) {
                        lastSavedSessionStateSignatures[tab.id] = sig
                    }
                }
                // Start active/top thumbnail prewarm in parallel with session restore (never
                // blocked on the isRestored flag or waiting for the engine session).
                if (previewTabsToPrewarm.isNotEmpty()) {
                    appScope.launch(ioDispatcher) {
                        for (previewTab in previewTabsToPrewarm) {
                            launch {
                                prewarmThumbnail(previewTab.id, previewTab.thumbnailPath)
                            }
                        }
                    }
                }
                browserController.restorePersistedSnapshot(normalized)
                normalized
            }
            _isRestored.value = true
        }
    }

    override fun startObserving() {
        if (!observingStarted.compareAndSet(false, true)) return
        browserController.setSessionStateLoader { tabId -> tabRepository.getSerializedSessionState(tabId) }
        appScope.launch {
            ensureRestored()
            browserController.persistedSnapshot
                .distinctUntilChanged()
                .collect { snapshot ->
                    scheduleAutoSave(snapshot)
                }
        }
        userDataRepository?.let { repo ->
            appScope.launch {
                var previous: UserData? = null
                repo.userData.collect { userData ->
                    val prev = previous
                    if (prev == null || prev.trackingProtectionLevel != userData.trackingProtectionLevel) {
                        browserController.setTrackingProtectionLevel(userData.trackingProtectionLevel)
                    }
                    if (prev == null || prev.httpsOnlyMode != userData.httpsOnlyMode) {
                        browserController.setHttpsOnlyMode(userData.httpsOnlyMode)
                    }
                    val dohUri = dohUriFor(userData)
                    val prevDohUri = prev?.let(::dohUriFor)
                    if (prev == null ||
                        prev.dohProtectionLevel != userData.dohProtectionLevel ||
                        prevDohUri != dohUri
                    ) {
                        browserController.setDohSettings(userData.dohProtectionLevel, dohUri)
                    }
                    if (prev == null || prev.globalPrivacyControlEnabled != userData.globalPrivacyControlEnabled) {
                        browserController.setGlobalPrivacyControlEnabled(userData.globalPrivacyControlEnabled)
                    }
                    if (prev == null || prev.sitePermissions != userData.sitePermissions) {
                        browserController.setSitePermissionSettings(userData.sitePermissions)
                    }
                    if (prev == null ||
                        prev.cookieBannerModeNormal != userData.cookieBannerModeNormal ||
                        prev.cookieBannerModePrivate != userData.cookieBannerModePrivate
                    ) {
                        browserController.setCookieBannerMode(
                            normalMode = userData.cookieBannerModeNormal,
                            privateMode = userData.cookieBannerModePrivate,
                        )
                    }
                    if (prev == null || prev.darkThemeConfig != userData.darkThemeConfig) {
                        browserController.setPreferredColorScheme(userData.darkThemeConfig)
                    }
                    if (prev == null || prev.adBlockerPolicy != userData.adBlockerPolicy) {
                        browserController.setAdBlockerPolicy(userData.adBlockerPolicy)
                    }
                    if (prev == null || prev.forceDarkThemeEnabled != userData.forceDarkThemeEnabled) {
                        browserController.setForceDarkThemeEnabled(userData.forceDarkThemeEnabled)
                    }
                    previous = userData
                }
            }
        }
        historyRepository?.let { repo ->
            appScope.launch(ioDispatcher) {
                browserController.visitedPages.collect { event ->
                    try {
                        repo.recordVisit(
                            url = event.url,
                            title = event.title,
                            visitedAtEpochMs = event.visitedAtEpochMs,
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        // Ignore transient history persistence errors.
                    }
                }
            }
        }
        downloadRepository?.let { repo ->
            appScope.launch(ioDispatcher) {
                browserController.downloadEvents.collect { event ->
                    when (event) {
                        is BrowserDownloadEvent.Enqueue -> repo.enqueueDownload(event.request)

                        is BrowserDownloadEvent.DirectCompleted -> repo.recordDirectCompletion(
                            id = event.id,
                            fileName = event.fileName,
                            url = event.url,
                            mimeType = event.mimeType,
                            destinationUri = event.destinationUri,
                            bytesDownloaded = event.bytesDownloaded,
                            isPrivate = event.isPrivate,
                        )

                        is BrowserDownloadEvent.DirectFailed -> repo.recordDirectFailure(
                            id = event.id,
                            fileName = event.fileName,
                            url = event.url,
                            mimeType = event.mimeType,
                            reason = event.reason,
                            isPrivate = event.isPrivate,
                        )
                    }
                }
            }
            appScope.launch(ioDispatcher) {
                browserController.privateSessionEndedEvents.collect {
                    repo.onPrivateSessionEnded()
                }
            }
        }
    }

    override fun onAppPaused() {
        browserController.captureActiveThumbnail()
    }

    override fun onAppBackgrounded() {
        browserController.flushActiveSessionState()
        val syncSnapshot = if (_isRestored.value) {
            browserController.currentPersistedSnapshot()
        } else {
            null
        }
        synchronized(saveSchedulingLock) {
            isBackgroundFlushPending = true
            backgroundedAtMs = clock()
            pendingSaveJob?.cancel()
            pendingSaveJob = null
        }
        appScope.launch(ioDispatcher) {
            if (syncSnapshot != null) {
                persistSnapshot(syncSnapshot)
            } else {
                ensureRestored()
                val snapshot = browserController.currentPersistedSnapshot()
                persistSnapshot(snapshot)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        browserController.trimMemory(level)
    }

    private fun scheduleAutoSave(snapshot: List<PersistedTab>) {
        val isStructural = hasStructuralChange(lastSavedSnapshot, snapshot)
        synchronized(saveSchedulingLock) {
            pendingSnapshot = snapshot
            val backgroundFlushActive = isBackgroundFlushPending &&
                (clock() - backgroundedAtMs) <= BACKGROUND_FLUSH_WINDOW_MS
            if (isStructural || backgroundFlushActive) {
                isBackgroundFlushPending = false
                pendingSaveJob?.cancel()
                pendingSaveJob = appScope.launch {
                    val latest = synchronized(saveSchedulingLock) { pendingSnapshot } ?: return@launch
                    persistSnapshot(latest)
                }
            } else {
                isBackgroundFlushPending = false
                if (pendingSaveJob?.isActive != true) {
                    pendingSaveJob = appScope.launch {
                        delay(autoSaveDebounceMs)
                        val latest = synchronized(saveSchedulingLock) { pendingSnapshot } ?: return@launch
                        persistSnapshot(latest)
                    }
                }
            }
        }
    }

    private suspend fun persistSnapshot(snapshot: List<PersistedTab>) {
        saveMutex.withLock {
            val normalized = normalizeSnapshot(snapshot)
            val diff = computeDiff(lastSavedById, normalized)
            if (diff.changedOrAdded.isEmpty() && diff.removedIds.isEmpty()) {
                lastSavedSnapshot = normalized.map { it.withoutSessionState() }
                return
            }
            withContext(ioDispatcher) {
                try {
                    tabRepository.applyDiff(diff)
                    val metadataOnly = normalized.map { it.withoutSessionState() }
                    lastSavedSnapshot = metadataOnly
                    lastSavedById = metadataOnly.associateBy { it.id }
                    for (removedId in diff.removedIds) {
                        lastSavedSessionStateSignatures.remove(removedId)
                    }
                    val persistedSignatures = mutableMapOf<String, Long>()
                    for (tab in diff.changedOrAdded) {
                        val rawState = tab.serializedSessionState ?: continue
                        val sig = sessionStateSignature(rawState)
                        lastSavedSessionStateSignatures[tab.id] = sig
                        persistedSignatures[tab.id] = sig
                    }
                    if (persistedSignatures.isNotEmpty()) {
                        browserController.markSessionStatesPersisted(persistedSignatures)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Retry on next structural or debounced save.
                }
            }
        }
    }

    private fun normalizeSnapshot(tabs: List<PersistedTab>): List<PersistedTab> {
        val selectedId = tabs.firstOrNull { it.isSelected }?.id
        return tabs.mapIndexed { index, tab ->
            val targetSelected = tab.id == selectedId
            if (tab.orderIndex == index && tab.isSelected == targetSelected) {
                tab
            } else {
                tab.copy(orderIndex = index, isSelected = targetSelected)
            }
        }
    }

    private fun computeDiff(
        previousById: Map<String, PersistedTab>,
        current: List<PersistedTab>,
    ): TabPersistenceDiff {
        val currentIds = HashSet<String>(current.size)
        val changedOrAdded = mutableListOf<PersistedTab>()
        for (tab in current) {
            currentIds += tab.id
            val metadataOnly = tab.withoutSessionState()
            val metadataChanged = previousById[tab.id] != metadataOnly
            val blobSignature = tab.serializedSessionState?.let(::sessionStateSignature)
            val blobChanged = blobSignature != null &&
                blobSignature != lastSavedSessionStateSignatures[tab.id]
            if (metadataChanged || blobChanged) {
                changedOrAdded += if (blobChanged) tab else metadataOnly
            }
        }
        val removedIds = previousById.keys.filter { it !in currentIds }
        return TabPersistenceDiff(
            changedOrAdded = changedOrAdded,
            removedIds = removedIds,
        )
    }

    private fun PersistedTab.withoutSessionState(): PersistedTab = if (serializedSessionState == null) this else copy(serializedSessionState = null)

    private fun sessionStateSignature(serializedState: String): Long = (serializedState.length.toLong() shl 32) or (serializedState.hashCode().toLong() and 0xffffffffL)

    private fun dohUriFor(userData: UserData): String = if (userData.dohProviderId == DohProviderId.CUSTOM) {
        userData.dohCustomProviderUrl
    } else {
        userData.dohProviderId.defaultUri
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
        const val DEFAULT_AUTOSAVE_MIN_INTERVAL_MS = 2_000L
        const val BACKGROUND_FLUSH_WINDOW_MS = 5_000L
    }
}
