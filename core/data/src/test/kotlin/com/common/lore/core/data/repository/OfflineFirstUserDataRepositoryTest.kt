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
package com.common.lore.core.data.repository

import com.common.lore.core.datastore.LorePreferencesDataSource
import com.common.lore.core.datastore.UserPreferences
import com.common.lore.core.datastore.test.InMemoryDataStore
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.ThemeBrand
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals

class OfflineFirstUserDataRepositoryTest {
    private lateinit var subject: OfflineFirstUserDataRepository
    private lateinit var lorePreferencesDataSource: LorePreferencesDataSource

    @Before
    fun setup() {
        lorePreferencesDataSource = LorePreferencesDataSource(
            InMemoryDataStore(UserPreferences.getDefaultInstance()),
        )
        subject = OfflineFirstUserDataRepository(
            lorePreferencesDataSource = lorePreferencesDataSource,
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
            lorePreferencesDataSource.userData.first().themeBrand,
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
        subject.setSearchEngine(SearchEngineId.BRAVE, "https://custom.example/?q=%s")
        subject.setAutoArchiveDuration(AutoArchiveDuration.DAYS_30)

        val userData = subject.userData.first()
        assertEquals(TrackingProtectionLevel.STRICT, userData.trackingProtectionLevel)
        assertEquals(SearchEngineId.BRAVE, userData.searchEngineId)
        assertEquals("https://custom.example/?q=%s", userData.customSearchEngineUrl)
        assertEquals(AutoArchiveDuration.DAYS_30, userData.autoArchiveDuration)
    }
}
