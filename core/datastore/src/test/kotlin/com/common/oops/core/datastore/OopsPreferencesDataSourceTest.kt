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
package com.common.oops.core.datastore

import com.common.oops.core.datastore.test.InMemoryDataStore
import com.common.oops.core.domain.CustomSearchValidationResult
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.CustomSearchEngine
import com.common.oops.core.model.data.CustomSearchEngineOperationResult
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OopsPreferencesDataSourceTest {
    private lateinit var subject: OopsPreferencesDataSource
    private lateinit var dataStore: InMemoryDataStore<UserPreferences>

    @Before
    fun setup() {
        dataStore = InMemoryDataStore(UserPreferences.getDefaultInstance())
        subject = OopsPreferencesDataSource(dataStore)
    }

    @Test
    fun shouldUseDynamicColorFalseByDefault() = runTest {
        val defaults = subject.userData.first()
        assertFalse(defaults.useDynamicColor)
        assertEquals(TrackingProtectionLevel.STRICT, defaults.trackingProtectionLevel)
        assertEquals(SearchEngineId.GOOGLE, defaults.searchEngineId)
        assertEquals("", defaults.customSearchEngineUrl)
        assertEquals(AutoArchiveDuration.HOURS_24, defaults.autoArchiveDuration)
        assertTrue(defaults.showSearchSuggestions)
        assertTrue(defaults.showRecentSearches)
        assertFalse(defaults.searchBrowsingHistory)
        assertTrue(defaults.autocompleteUrls)
        assertTrue(defaults.autoOpenKeyboardOnLaunch)
        assertTrue(defaults.pullToRefreshEnabled)
        assertTrue(defaults.scrollToHideToolbarEnabled)
        assertTrue(defaults.swipeAddressBarToSwitchTabsEnabled)
        assertTrue(defaults.globalPrivacyControlEnabled)
    }

    @Test
    fun userShouldUseDynamicColorIsTrueWhenSet() = runTest {
        subject.setDynamicColorPreference(true)
        assertTrue(subject.userData.first().useDynamicColor)
    }

    @Test
    fun themeBrandAndDarkThemeConfigPersist() = runTest {
        subject.setThemeBrand(ThemeBrand.ANDROID)
        subject.setDarkThemeConfig(DarkThemeConfig.DARK)

        val userData = subject.userData.first()
        assertEquals(ThemeBrand.ANDROID, userData.themeBrand)
        assertEquals(DarkThemeConfig.DARK, userData.darkThemeConfig)
    }

    @Test
    fun privacySearchAndArchivePreferencesPersist() = runTest {
        subject.setTrackingProtectionLevel(TrackingProtectionLevel.STRICT)
        subject.setSearchEngine(
            searchEngineId = SearchEngineId.CUSTOM,
            customUrlTemplate = "https://custom.test/search?q=%s",
        )
        subject.setAutoArchiveDuration(AutoArchiveDuration.NEVER)

        val userData = subject.userData.first()
        assertEquals(TrackingProtectionLevel.STRICT, userData.trackingProtectionLevel)
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals("https://custom.test/search?q=%s", userData.customSearchEngineUrl)
        assertEquals(AutoArchiveDuration.NEVER, userData.autoArchiveDuration)

        subject.setSearchEngine(SearchEngineId.DUCKDUCKGO)
        val builtInSelected = subject.userData.first()
        assertEquals(SearchEngineId.DUCKDUCKGO, builtInSelected.searchEngineId)
        assertEquals("", builtInSelected.customSearchEngineUrl)
        assertEquals(1, builtInSelected.customSearchEngines.size)
    }

    @Test
    fun legacySingleCustomEngineIsMigratedIntoDeterministicEntry() = runTest {
        val legacyStore = InMemoryDataStore(
            UserPreferences.newBuilder()
                .setSearchEngineId(SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM)
                .setCustomSearchEngineUrl("  HTTPS://legacy.example/search?q=%s  ")
                .setCustomSearchEngineName("  Legacy  ")
                .build(),
        )
        val legacySubject = OopsPreferencesDataSource(legacyStore)

        val userData = legacySubject.userData.first()
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals(
            listOf(
                CustomSearchEngine(
                    id = "legacy-custom",
                    name = "Legacy",
                    urlTemplate = "https://legacy.example/search?q=%s",
                ),
            ),
            userData.customSearchEngines,
        )
        assertEquals("legacy-custom", userData.selectedCustomSearchEngineId)
        assertEquals("Legacy", userData.customSearchEngineName)
        assertEquals("https://legacy.example/search?q=%s", userData.customSearchEngineUrl)
    }

    @Test
    fun legacyCustomEngineWithoutNameUsesCustomDefault() = runTest {
        val legacySubject = OopsPreferencesDataSource(
            InMemoryDataStore(
                UserPreferences.newBuilder()
                    .setSearchEngineId(SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM)
                    .setCustomSearchEngineUrl("https://legacy.example/search?q=%s")
                    .build(),
            ),
        )

        val userData = legacySubject.userData.first()
        assertEquals("Custom", userData.customSearchEngineName)
        assertEquals("legacy-custom", userData.selectedCustomSearchEngineId)
    }

    @Test
    fun invalidLegacyUrlRepairsCustomSelectionToGoogle() = runTest {
        val legacySubject = OopsPreferencesDataSource(
            InMemoryDataStore(
                UserPreferences.newBuilder()
                    .setSearchEngineId(SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM)
                    .setCustomSearchEngineUrl("not-a-template")
                    .setCustomSearchEngineName("Broken")
                    .build(),
            ),
        )

        val userData = legacySubject.userData.first()
        assertEquals(SearchEngineId.GOOGLE, userData.searchEngineId)
        assertTrue(userData.customSearchEngines.isEmpty())
        assertNull(userData.selectedCustomSearchEngineId)
        assertEquals("", userData.customSearchEngineUrl)
        assertEquals("", userData.customSearchEngineName)
    }

    @Test
    fun staleSelectedCustomIdRepairsToFirstValidCustomEngine() = runTest {
        val repairedSubject = OopsPreferencesDataSource(
            InMemoryDataStore(
                UserPreferences.newBuilder()
                    .setSearchEngineId(SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM)
                    .addCustomSearchEngines(
                        CustomSearchEngineProto.newBuilder()
                            .setId("first")
                            .setName("First")
                            .setUrlTemplate("https://first.example/search?q=%s")
                            .build(),
                    )
                    .addCustomSearchEngines(
                        CustomSearchEngineProto.newBuilder()
                            .setId("second")
                            .setName("Second")
                            .setUrlTemplate("https://second.example/search?q=%s")
                            .build(),
                    )
                    .setSelectedCustomSearchEngineId("stale-id")
                    .build(),
            ),
        )

        val userData = repairedSubject.userData.first()
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals("first", userData.selectedCustomSearchEngineId)
        assertEquals("First", userData.customSearchEngineName)
    }

    @Test
    fun multiCustomEngineAddUpdateDeleteAndFallbackPersistAtomically() = runTest {
        val firstResult = subject.addCustomSearchEngine(
            name = " First ",
            urlTemplate = " HTTPS://first.example/search?q=%s ",
        )
        val first = assertIs<CustomSearchEngineOperationResult.Success>(firstResult).engine
        assertEquals("First", first.name)
        assertEquals("https://first.example/search?q=%s", first.urlTemplate)

        val secondResult = subject.addCustomSearchEngine(
            name = "Second",
            urlTemplate = "https://second.example/search?q=%s",
        )
        val second = assertIs<CustomSearchEngineOperationResult.Success>(secondResult).engine
        assertTrue(first.id != second.id)

        var userData = subject.userData.first()
        assertEquals(listOf(first, second), userData.customSearchEngines)
        assertEquals(second.id, userData.selectedCustomSearchEngineId)
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals("Second", userData.customSearchEngineName)
        assertEquals("https://second.example/search?q=%s", userData.customSearchEngineUrl)

        // Update non-active entry preserves active selection.
        val updateFirst = subject.updateCustomSearchEngine(
            id = first.id,
            name = "First Updated",
            urlTemplate = "https://first.example/q?term=%s",
        )
        assertIs<CustomSearchEngineOperationResult.Success>(updateFirst)
        userData = subject.userData.first()
        assertEquals("First Updated", userData.customSearchEngines.first().name)
        assertEquals(second.id, userData.selectedCustomSearchEngineId)
        assertEquals("https://second.example/search?q=%s", userData.customSearchEngineUrl)

        // Selecting first makes its updated template active and syncs legacy fields.
        subject.selectSearchEngine(SearchEngineId.CUSTOM, first.id)
        userData = subject.userData.first()
        assertEquals(first.id, userData.selectedCustomSearchEngineId)
        assertEquals("https://first.example/q?term=%s", userData.customSearchEngineUrl)
        val rawAfterSelect = dataStore.data.first()
        assertEquals("First Updated", rawAfterSelect.customSearchEngineName)
        assertEquals("https://first.example/q?term=%s", rawAfterSelect.customSearchEngineUrl)
        assertEquals(first.id, rawAfterSelect.selectedCustomSearchEngineId)

        // Delete non-selected entry preserves selection.
        subject.deleteCustomSearchEngine(second.id)
        userData = subject.userData.first()
        assertEquals(listOf("First Updated"), userData.customSearchEngines.map { it.name })
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals(first.id, userData.selectedCustomSearchEngineId)

        // Delete active entry atomically falls back to Google and clears legacy fields.
        subject.deleteCustomSearchEngine(first.id)
        userData = subject.userData.first()
        assertTrue(userData.customSearchEngines.isEmpty())
        assertEquals(SearchEngineId.GOOGLE, userData.searchEngineId)
        assertNull(userData.selectedCustomSearchEngineId)
        assertEquals("", userData.customSearchEngineUrl)
        assertEquals("", userData.customSearchEngineName)
        val rawAfterDelete = dataStore.data.first()
        assertEquals("", rawAfterDelete.customSearchEngineUrl)
        assertEquals("", rawAfterDelete.customSearchEngineName)
        assertFalse(rawAfterDelete.hasSelectedCustomSearchEngineId())
    }

    @Test
    fun addAndUpdateCustomEngineRejectInvalidInputWithoutMutation() = runTest {
        val addBlankName = subject.addCustomSearchEngine(
            name = "   ",
            urlTemplate = "https://example.org/search?q=%s",
        )
        val blankNameError = assertIs<CustomSearchEngineOperationResult.ValidationError>(addBlankName)
        assertTrue(blankNameError.nameBlank)
        assertNull(blankNameError.urlError)
        assertTrue(subject.userData.first().customSearchEngines.isEmpty())

        val addInvalidUrl = subject.addCustomSearchEngine(
            name = "Broken",
            urlTemplate = "https://example.org/search?q=missing",
        )
        val urlError = assertIs<CustomSearchEngineOperationResult.ValidationError>(addInvalidUrl)
        assertFalse(urlError.nameBlank)
        assertEquals(CustomSearchValidationResult.MissingPlaceholder, urlError.urlError)
        assertTrue(subject.userData.first().customSearchEngines.isEmpty())

        val engine = assertIs<CustomSearchEngineOperationResult.Success>(
            subject.addCustomSearchEngine("Valid", "https://valid.example/search?q=%s"),
        ).engine
        val before = subject.userData.first()

        val updateInvalid = subject.updateCustomSearchEngine(
            id = engine.id,
            name = "Valid",
            urlTemplate = "ftp://valid.example/search?q=%s",
        )
        assertEquals(
            CustomSearchValidationResult.InvalidScheme,
            assertIs<CustomSearchEngineOperationResult.ValidationError>(updateInvalid).urlError,
        )
        assertEquals(before, subject.userData.first())

        val updateMissing = subject.updateCustomSearchEngine(
            id = "missing",
            name = "Missing",
            urlTemplate = "https://missing.example/search?q=%s",
        )
        assertEquals(CustomSearchEngineOperationResult.NotFound, updateMissing)
        assertEquals(before, subject.userData.first())
    }

    @Test
    fun selectingBuiltInClearsSelectedCustomIdAndLegacyFieldsButKeepsList() = runTest {
        val engine = assertIs<CustomSearchEngineOperationResult.Success>(
            subject.addCustomSearchEngine("Custom", "https://custom.example/search?q=%s"),
        ).engine

        subject.selectSearchEngine(SearchEngineId.BRAVE)

        val userData = subject.userData.first()
        assertEquals(SearchEngineId.BRAVE, userData.searchEngineId)
        assertEquals(listOf(engine), userData.customSearchEngines)
        assertNull(userData.selectedCustomSearchEngineId)
        assertEquals("", userData.customSearchEngineUrl)
        assertEquals("", userData.customSearchEngineName)
        val raw = dataStore.data.first()
        assertEquals("", raw.customSearchEngineUrl)
        assertEquals("", raw.customSearchEngineName)
        assertFalse(raw.hasSelectedCustomSearchEngineId())

        subject.selectSearchEngine(SearchEngineId.CUSTOM, engine.id)
        val reselected = subject.userData.first()
        assertEquals(SearchEngineId.CUSTOM, reselected.searchEngineId)
        assertEquals(engine.id, reselected.selectedCustomSearchEngineId)
        assertEquals("https://custom.example/search?q=%s", reselected.customSearchEngineUrl)
        val rawAfterReselect = dataStore.data.first()
        assertEquals(engine.id, rawAfterReselect.selectedCustomSearchEngineId)
        assertEquals("https://custom.example/search?q=%s", rawAfterReselect.customSearchEngineUrl)
        assertEquals("Custom", rawAfterReselect.customSearchEngineName)
    }

    @Test
    fun autoOpenKeyboardOnLaunchDefaultsTrueAndPersistsRoundTrip() = runTest {
        assertTrue(subject.userData.first().autoOpenKeyboardOnLaunch)

        subject.setAutoOpenKeyboardOnLaunch(false)
        assertFalse(subject.userData.first().autoOpenKeyboardOnLaunch)

        subject.setAutoOpenKeyboardOnLaunch(true)
        assertTrue(subject.userData.first().autoOpenKeyboardOnLaunch)
    }

    @Test
    fun adBlockAndForceDarkThemeDefaultsAndSiteOverridesPersist() = runTest {
        val defaults = subject.userData.first()
        assertTrue(defaults.adBlockEnabled)
        assertFalse(defaults.forceDarkThemeEnabled)
        assertTrue(defaults.adBlockAllowlistedHosts.isEmpty())
        assertTrue(defaults.adBlockEnabledHosts.isEmpty())

        subject.setAdBlockSiteEnabled("Example.COM", enabled = false)
        assertEquals(setOf("example.com"), subject.userData.first().adBlockAllowlistedHosts)
        assertFalse(subject.userData.first().adBlockerPolicy.isBlockingEnabledForHost("example.com"))

        subject.setAdBlockSiteEnabled("example.com", enabled = true)
        assertTrue(subject.userData.first().adBlockAllowlistedHosts.isEmpty())

        subject.setAdBlockEnabled(false)
        subject.setAdBlockSiteEnabled("Site.Org", enabled = true)
        val paused = subject.userData.first()
        assertFalse(paused.adBlockEnabled)
        assertEquals(setOf("site.org"), paused.adBlockEnabledHosts)
        assertTrue(paused.adBlockerPolicy.isBlockingEnabledForHost("site.org"))
        assertFalse(paused.adBlockerPolicy.isBlockingEnabledForHost("other.org"))

        subject.setForceDarkThemeEnabled(true)
        assertTrue(subject.userData.first().forceDarkThemeEnabled)
    }
}
