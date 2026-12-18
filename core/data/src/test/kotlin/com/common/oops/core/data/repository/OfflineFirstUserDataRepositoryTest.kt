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

import com.common.oops.core.datastore.OopsPreferencesDataSource
import com.common.oops.core.datastore.UserPreferences
import com.common.oops.core.datastore.test.InMemoryDataStore
import com.common.oops.core.domain.CustomSearchValidationResult
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.CustomSearchEngineOperationResult
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfflineFirstUserDataRepositoryTest {
    private lateinit var subject: OfflineFirstUserDataRepository
    private lateinit var oopsPreferencesDataSource: OopsPreferencesDataSource

    @Before
    fun setup() {
        oopsPreferencesDataSource = OopsPreferencesDataSource(
            InMemoryDataStore(UserPreferences.getDefaultInstance()),
        )
        subject = OfflineFirstUserDataRepository(
            oopsPreferencesDataSource = oopsPreferencesDataSource,
        )
    }

    @Test
    fun offlineFirstUserDataRepository_default_user_data_is_correct() = runTest {
        assertEquals(
            UserData(
                themeBrand = ThemeBrand.DEFAULT,
                darkThemeConfig = DarkThemeConfig.FOLLOW_SYSTEM,
                useDynamicColor = false,
            ),
            subject.userData.first(),
        )
    }

    @Test
    fun offlineFirstUserDataRepository_set_theme_brand_delegates_to_preferences() = runTest {
        subject.setThemeBrand(ThemeBrand.ANDROID)

        assertEquals(
            ThemeBrand.ANDROID,
            subject.userData.first().themeBrand,
        )
        assertEquals(
            ThemeBrand.ANDROID,
            oopsPreferencesDataSource.userData.first().themeBrand,
        )
    }

    @Test
    fun offlineFirstUserDataRepository_set_dark_theme_config_delegates_to_preferences() = runTest {
        subject.setDarkThemeConfig(DarkThemeConfig.DARK)

        assertEquals(
            DarkThemeConfig.DARK,
            subject.userData.first().darkThemeConfig,
        )
    }

    @Test
    fun offlineFirstUserDataRepository_set_dynamic_color_delegates_to_preferences() = runTest {
        subject.setDynamicColorPreference(true)

        assertEquals(
            true,
            subject.userData.first().useDynamicColor,
        )
    }

    @Test
    fun offlineFirstUserDataRepository_privacy_search_and_archive_delegate_to_preferences() = runTest {
        subject.setTrackingProtectionLevel(TrackingProtectionLevel.STRICT)
        subject.setSearchEngine(SearchEngineId.BRAVE)
        subject.setAutoArchiveDuration(AutoArchiveDuration.DAYS_30)

        val userData = subject.userData.first()
        assertEquals(TrackingProtectionLevel.STRICT, userData.trackingProtectionLevel)
        assertEquals(SearchEngineId.BRAVE, userData.searchEngineId)
        assertEquals("", userData.customSearchEngineUrl)
        assertEquals(AutoArchiveDuration.DAYS_30, userData.autoArchiveDuration)
    }

    @Test
    fun offlineFirstUserDataRepository_multi_custom_engine_lifecycle_delegates_to_preferences() = runTest {
        val first = assertIs<CustomSearchEngineOperationResult.Success>(
            subject.addCustomSearchEngine("First", "https://first.example/search?q=%s"),
        ).engine
        val second = assertIs<CustomSearchEngineOperationResult.Success>(
            subject.addCustomSearchEngine("Second", "https://second.example/search?q=%s"),
        ).engine

        var userData = subject.userData.first()
        assertEquals(listOf(first, second), userData.customSearchEngines)
        assertEquals(second.id, userData.selectedCustomSearchEngineId)
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals("https://second.example/search?q=%s", userData.customSearchEngineUrl)
        assertEquals("Second", userData.customSearchEngineName)

        val updated = assertIs<CustomSearchEngineOperationResult.Success>(
            subject.updateCustomSearchEngine(
                id = first.id,
                name = "First Updated",
                urlTemplate = "https://first.example/search?term=%s",
            ),
        ).engine
        assertEquals("First Updated", updated.name)
        assertEquals(second.id, subject.userData.first().selectedCustomSearchEngineId)

        subject.selectSearchEngine(SearchEngineId.CUSTOM, first.id)
        userData = subject.userData.first()
        assertEquals(first.id, userData.selectedCustomSearchEngineId)
        assertEquals("First Updated", userData.customSearchEngineName)
        assertEquals("https://first.example/search?term=%s", userData.customSearchEngineUrl)

        subject.deleteCustomSearchEngine(second.id)
        userData = subject.userData.first()
        assertEquals(listOf("First Updated"), userData.customSearchEngines.map { it.name })
        assertEquals(SearchEngineId.CUSTOM, userData.searchEngineId)
        assertEquals(first.id, userData.selectedCustomSearchEngineId)

        subject.deleteCustomSearchEngine(first.id)
        userData = subject.userData.first()
        assertTrue(userData.customSearchEngines.isEmpty())
        assertEquals(SearchEngineId.GOOGLE, userData.searchEngineId)
        assertNull(userData.selectedCustomSearchEngineId)
        assertEquals("", userData.customSearchEngineUrl)
    }

    @Test
    fun offlineFirstUserDataRepository_custom_engine_validation_and_not_found_results() = runTest {
        val blankName = subject.addCustomSearchEngine(" ", "https://valid.example/search?q=%s")
        assertTrue(assertIs<CustomSearchEngineOperationResult.ValidationError>(blankName).nameBlank)

        val invalidUrl = subject.addCustomSearchEngine("Engine", "https://valid.example/search")
        assertEquals(
            CustomSearchValidationResult.MissingPlaceholder,
            assertIs<CustomSearchEngineOperationResult.ValidationError>(invalidUrl).urlError,
        )
        assertTrue(subject.userData.first().customSearchEngines.isEmpty())

        val updateMissing = subject.updateCustomSearchEngine(
            id = "missing",
            name = "Engine",
            urlTemplate = "https://valid.example/search?q=%s",
        )
        assertEquals(CustomSearchEngineOperationResult.NotFound, updateMissing)
    }
}
