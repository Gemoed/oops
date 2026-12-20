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

import com.common.oops.core.model.data.AppIconVariant
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.AutoplayPolicy
import com.common.oops.core.model.data.BangCatalogSource
import com.common.oops.core.model.data.ConfigurableSitePermission
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.DohProviderId
import com.common.oops.core.model.data.GlobalPermissionPolicy
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import com.common.oops.core.network.model.BangCatalogParser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineFirstBangRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val parser = BangCatalogParser(Json { ignoreUnknownKeys = true })

    private val seedJson = """
        [{"s":"Wikipedia","ts":["w"],"u":"https://en.wikipedia.org/w/index.php?search={searchTerms}"}]
    """.trimIndent()

    private val remoteJson = """
        [
          {"s":"Wikipedia","ts":["w"],"u":"https://en.wikipedia.org/w/index.php?search={searchTerms}"},
          {"s":"GitHub","ts":["gh"],"u":"https://github.com/search?q={searchTerms}"}
        ]
    """.trimIndent()

    @Test
    fun `loads bundled seed immediately then syncs remote after onboarding completes with backoff retry`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repoScope = TestScope(dispatcher)
        val userDataRepository = FakeBangUserDataRepository()
        val diskCache = BangCatalogDiskCache(
            cacheDirectory = tempFolder.newFolder("bangs_cache"),
            ioDispatcher = dispatcher,
            bundledSeedJson = seedJson,
        )

        var fetchAttempts = 0
        val repository = OfflineFirstBangRepository(
            userDataRepository = userDataRepository,
            diskCache = diskCache,
            parser = parser,
            fetchRemoteCatalogJson = {
                fetchAttempts++
                if (fetchAttempts < 2) {
                    Result.failure(IOException("offline"))
                } else {
                    Result.success(remoteJson)
                }
            },
            appScope = repoScope.backgroundScope,
            defaultDispatcher = dispatcher,
            jitterRandom = Random(0),
        )

        repoScope.runCurrent()
        assertEquals(BangCatalogSource.BUNDLED_SEED, repository.catalog.value.source)
        assertEquals(0, fetchAttempts)

        // Completing onboarding triggers background sync; first attempt fails, retries after backoff
        userDataRepository.setHasCompletedOnboarding(true)
        repoScope.runCurrent()
        assertEquals(1, fetchAttempts)
        assertEquals(BangCatalogSource.BUNDLED_SEED, repository.catalog.value.source)

        repoScope.advanceTimeBy(10_000L)
        repoScope.runCurrent()
        assertEquals(2, fetchAttempts)
        assertEquals(BangCatalogSource.REMOTE, repository.catalog.value.source)
        assertNotNull(repository.catalog.value.byTrigger["gh"])
        assertEquals(remoteJson, diskCache.readCachedJson())
    }

    @Test
    fun `disabling bangs clears catalog immediately and halts pending retries`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repoScope = TestScope(dispatcher)
        val userDataRepository = FakeBangUserDataRepository().apply {
            setHasCompletedOnboarding(true)
        }
        val diskCache = BangCatalogDiskCache(
            cacheDirectory = tempFolder.newFolder("bangs_disable_cache"),
            ioDispatcher = dispatcher,
            bundledSeedJson = seedJson,
        )

        var fetchAttempts = 0
        val repository = OfflineFirstBangRepository(
            userDataRepository = userDataRepository,
            diskCache = diskCache,
            parser = parser,
            fetchRemoteCatalogJson = {
                fetchAttempts++
                Result.failure(IOException("transient"))
            },
            appScope = repoScope.backgroundScope,
            defaultDispatcher = dispatcher,
            jitterRandom = Random(0),
        )

        repoScope.runCurrent()
        assertEquals(1, fetchAttempts)
        assertEquals(BangCatalogSource.BUNDLED_SEED, repository.catalog.value.source)

        userDataRepository.setBangsEnabled(false)
        repoScope.runCurrent()
        assertEquals(BangCatalogSource.DISABLED, repository.catalog.value.source)
        assertTrue(repository.catalog.value.shortcuts.isEmpty())

        // Advancing time should not trigger any additional fetches while disabled
        repoScope.advanceTimeBy(60_000L)
        repoScope.runCurrent()
        assertEquals(1, fetchAttempts)
    }

    @Test
    fun `sync retries are bounded and trimMemory clears in-memory snapshot on critical pressure`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repoScope = TestScope(dispatcher)
        val userDataRepository = FakeBangUserDataRepository().apply {
            setHasCompletedOnboarding(true)
        }
        val diskCache = BangCatalogDiskCache(
            cacheDirectory = tempFolder.newFolder("bangs_bounded_cache"),
            ioDispatcher = dispatcher,
            bundledSeedJson = seedJson,
        )
        var fetchAttempts = 0
        val repository = OfflineFirstBangRepository(
            userDataRepository = userDataRepository,
            diskCache = diskCache,
            parser = parser,
            fetchRemoteCatalogJson = {
                fetchAttempts++
                Result.failure(IOException("offline"))
            },
            appScope = repoScope.backgroundScope,
            defaultDispatcher = dispatcher,
            jitterRandom = Random(0),
        )
        repoScope.runCurrent()
        assertEquals(1, fetchAttempts)
        assertEquals(BangCatalogSource.BUNDLED_SEED, repository.catalog.value.source)

        repoScope.advanceTimeBy(1_000_000L)
        repoScope.runCurrent()
        assertEquals(OfflineFirstBangRepository.MAX_RETRY_ATTEMPTS, fetchAttempts)

        repository.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        assertEquals(BangCatalogSource.DISABLED, repository.catalog.value.source)
        assertTrue(repository.catalog.value.shortcuts.isEmpty())
    }

    private class FakeBangUserDataRepository : UserDataRepository {
        private val state = MutableStateFlow(UserData())
        override val userData: Flow<UserData> = state.asStateFlow()

        override suspend fun setBangsEnabled(enabled: Boolean) {
            state.update { it.copy(bangsEnabled = enabled) }
        }

        override suspend fun setHasCompletedOnboarding(completed: Boolean) {
            state.update { it.copy(hasCompletedOnboarding = completed) }
        }

        override suspend fun setThemeBrand(themeBrand: ThemeBrand) = Unit
        override suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig) = Unit
        override suspend fun setDynamicColorPreference(useDynamicColor: Boolean) = Unit
        override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) = Unit
        override suspend fun setSearchEngine(searchEngineId: SearchEngineId, customUrlTemplate: String?, customName: String?) = Unit
        override suspend fun addCustomSearchEngine(name: String, urlTemplate: String) = com.common.oops.core.model.data.CustomSearchEngineOperationResult.NotFound
        override suspend fun updateCustomSearchEngine(id: String, name: String, urlTemplate: String) = com.common.oops.core.model.data.CustomSearchEngineOperationResult.NotFound
        override suspend fun deleteCustomSearchEngine(id: String) = Unit
        override suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration) = Unit
        override suspend fun setShowSearchSuggestions(enabled: Boolean) = Unit
        override suspend fun setShowRecentSearches(enabled: Boolean) = Unit
        override suspend fun setSearchBrowsingHistory(enabled: Boolean) = Unit
        override suspend fun setSearchBookmarks(enabled: Boolean) = Unit
        override suspend fun setShowClipboardSuggestions(enabled: Boolean) = Unit
        override suspend fun setAutocompleteUrls(enabled: Boolean) = Unit
        override suspend fun setAutoOpenKeyboardOnLaunch(enabled: Boolean) = Unit
        override suspend fun setAppIcon(variant: AppIconVariant) = Unit
        override suspend fun setPullToRefreshEnabled(enabled: Boolean) = Unit
        override suspend fun setScrollToHideToolbarEnabled(enabled: Boolean) = Unit
        override suspend fun setSwipeAddressBarToSwitchTabsEnabled(enabled: Boolean) = Unit
        override suspend fun setHttpsOnlyMode(mode: HttpsOnlyMode) = Unit
        override suspend fun setDohProtectionLevel(level: DohProtectionLevel) = Unit
        override suspend fun setDohProvider(providerId: DohProviderId, customUrl: String) = Unit
        override suspend fun setGlobalPrivacyControlEnabled(enabled: Boolean) = Unit
        override suspend fun setOpenLinksInAppsMode(mode: OpenLinksInAppsMode) = Unit
        override suspend fun setAutoplayPolicy(policy: AutoplayPolicy) = Unit
        override suspend fun setSitePermissionPolicy(permission: ConfigurableSitePermission, policy: GlobalPermissionPolicy) = Unit
        override suspend fun setBlockPrivateScreenshotsEnabled(enabled: Boolean) = Unit
        override suspend fun setCookieBannerModes(normalMode: CookieBannerMode, privateMode: CookieBannerMode) = Unit
        override suspend fun incrementDefaultBrowserPromptAttempts() = Unit
        override suspend fun setAdBlockEnabled(enabled: Boolean) = Unit
        override suspend fun setForceDarkThemeEnabled(enabled: Boolean) = Unit
        override suspend fun setAdBlockSiteEnabled(host: String, enabled: Boolean) = Unit
    }
}
