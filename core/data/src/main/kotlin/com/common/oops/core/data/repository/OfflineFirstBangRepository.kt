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
package com.common.oops.core.data.repository

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.model.data.BangCatalogSnapshot
import com.common.oops.core.model.data.BangCatalogSource
import com.common.oops.core.network.BangCatalogNetworkDataSource
import com.common.oops.core.network.model.BangCatalogParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlin.random.Random

/**
 * Offline-first [BangRepository] that immediately loads the `AtomicFile` cache or bundled seed,
 * syncs Helium's catalog anonymously with exponential backoff once onboarding completes, and halts
 * immediately when `UserData.bangsEnabled` is `false`.
 */
@Singleton
internal class OfflineFirstBangRepository internal constructor(
    private val userDataRepository: UserDataRepository,
    private val diskCache: BangCatalogDiskCache,
    private val parser: BangCatalogParser,
    private val fetchRemoteCatalogJson: suspend () -> Result<String>,
    private val appScope: CoroutineScope,
    private val defaultDispatcher: CoroutineDispatcher,
    private val jitterRandom: Random = Random.Default,
) : BangRepository {

    @Inject
    constructor(
        userDataRepository: UserDataRepository,
        diskCache: BangCatalogDiskCache,
        parser: BangCatalogParser,
        networkDataSource: BangCatalogNetworkDataSource,
        @ApplicationScope appScope: CoroutineScope,
        @Dispatcher(OopsDispatchers.Default) defaultDispatcher: CoroutineDispatcher,
    ) : this(
        userDataRepository = userDataRepository,
        diskCache = diskCache,
        parser = parser,
        fetchRemoteCatalogJson = { networkDataSource.fetchCatalogJson() },
        appScope = appScope,
        defaultDispatcher = defaultDispatcher,
    )

    private val _catalog = MutableStateFlow(BangCatalogSnapshot.EmptyDisabled)
    override val catalog: StateFlow<BangCatalogSnapshot> = _catalog.asStateFlow()

    private val stateMutex = Mutex()
    private var syncJob: Job? = null
    private var hasSyncedInSession = false
    private var isEnabled = false

    init {
        appScope.launch {
            userDataRepository.userData
                .map { it.bangsEnabled to it.hasCompletedOnboarding }
                .distinctUntilChanged()
                .collect { (enabled, onboardingCompleted) ->
                    handlePreferenceUpdate(enabled, onboardingCompleted)
                }
        }
    }

    override suspend fun refreshCatalog(force: Boolean) {
        val currentPrefs = userDataRepository.userData.first()
        if (!currentPrefs.bangsEnabled) {
            disableCatalog()
            return
        }
        ensureLocalCatalogLoaded()
        if (force || !hasSyncedInSession) {
            startSyncJob(force = force)
        }
    }

    private suspend fun handlePreferenceUpdate(
        bangsEnabled: Boolean,
        onboardingCompleted: Boolean,
    ) {
        if (!bangsEnabled) {
            disableCatalog()
            return
        }
        ensureLocalCatalogLoaded()
        if (onboardingCompleted && !hasSyncedInSession) {
            startSyncJob(force = false)
        }
    }

    private suspend fun disableCatalog() {
        stateMutex.withLock {
            isEnabled = false
            syncJob?.cancel()
            syncJob = null
            hasSyncedInSession = false
            _catalog.value = BangCatalogSnapshot.EmptyDisabled
        }
    }

    private suspend fun ensureLocalCatalogLoaded() {
        val shouldLoad = stateMutex.withLock {
            isEnabled = true
            val current = _catalog.value
            current.source == BangCatalogSource.DISABLED || current.shortcuts.isEmpty()
        }
        if (!shouldLoad) return

        val loadedSnapshot = diskCache.readCachedJson()?.let { raw ->
            withContext(defaultDispatcher) {
                parser.parseToSnapshot(raw, BangCatalogSource.CACHED)
            }
        } ?: diskCache.readBundledSeedJson()?.let { raw ->
            withContext(defaultDispatcher) {
                parser.parseToSnapshot(raw, BangCatalogSource.BUNDLED_SEED)
            }
        } ?: BangCatalogSnapshot(
            shortcuts = emptyList(),
            byTrigger = emptyMap(),
            source = BangCatalogSource.BUNDLED_SEED,
        )

        stateMutex.withLock {
            if (!isEnabled) return
            val current = _catalog.value
            if (current.source == BangCatalogSource.DISABLED || current.shortcuts.isEmpty()) {
                _catalog.value = loadedSnapshot
            }
        }
    }

    private suspend fun startSyncJob(force: Boolean) {
        stateMutex.withLock {
            if (syncJob?.isActive == true && !force) return
            syncJob?.cancel()
            syncJob = appScope.launch {
                runSyncWithBackoff()
            }
        }
    }

    private suspend fun runSyncWithBackoff() {
        var attemptDelayMs = INITIAL_BACKOFF_MS
        while (true) {
            val prefs = userDataRepository.userData.first()
            if (!prefs.bangsEnabled) return

            val fetchResult = fetchRemoteCatalogJson()
            val rawJson = fetchResult.getOrNull()
            if (rawJson != null) {
                val parsed = withContext(defaultDispatcher) {
                    parser.parseToSnapshot(rawJson, BangCatalogSource.REMOTE)
                }
                if (parsed != null) {
                    stateMutex.withLock {
                        if (isEnabled) {
                            diskCache.writeCachedJson(rawJson)
                            _catalog.value = parsed
                            hasSyncedInSession = true
                        }
                    }
                    return
                }
            }

            val jitterOffset = attemptDelayMs * BACKOFF_JITTER * (jitterRandom.nextDouble() * 2.0 - 1.0)
            val delayWithJitter = (attemptDelayMs + jitterOffset).toLong().coerceAtLeast(1_000L)
            try {
                delay(delayWithJitter)
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
            attemptDelayMs = min((attemptDelayMs * BACKOFF_MULTIPLIER).toLong(), MAX_BACKOFF_MS)
        }
    }

    companion object {
        const val INITIAL_BACKOFF_MS = 5_000L
        const val MAX_BACKOFF_MS = 300_000L
        const val BACKOFF_MULTIPLIER = 2.0
        const val BACKOFF_JITTER = 0.2
    }
}
