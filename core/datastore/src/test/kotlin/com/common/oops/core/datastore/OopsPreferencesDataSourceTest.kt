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

import androidx.datastore.core.CorruptionException
import com.common.oops.core.datastore.test.InMemoryDataStore
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.SearchEngineId
import com.common.oops.core.model.data.ThemeBrand
import com.common.oops.core.model.data.TrackingProtectionLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserPreferencesSerializerTest {
    private val userPreferencesSerializer = UserPreferencesSerializer()

    @Test
    fun defaultUserPreferences_isEmpty() {
        assertEquals(
            UserPreferences.getDefaultInstance(),
            userPreferencesSerializer.defaultValue,
        )
    }

    @Test
    fun writingAndReadingUserPreferences_outputsCorrectValue() = runTest {
        val expectedUserPreferences = userPreferences {
            themeBrand = ThemeBrandProto.THEME_BRAND_ANDROID
            darkThemeConfig = DarkThemeConfigProto.DARK_THEME_CONFIG_DARK
            useDynamicColor = true
            trackingProtectionLevel = TrackingProtectionLevelProto.TRACKING_PROTECTION_LEVEL_STRICT
            searchEngineId = SearchEngineIdProto.SEARCH_ENGINE_ID_KAGI
            customSearchEngineUrl = "https://search.example.com/?q=%s"
            autoArchiveDuration = AutoArchiveDurationProto.AUTO_ARCHIVE_DURATION_DAYS_7
        }

        val outputStream = ByteArrayOutputStream()
        userPreferencesSerializer.writeTo(expectedUserPreferences, outputStream)
        val inputStream = ByteArrayInputStream(outputStream.toByteArray())
        val actualUserPreferences = userPreferencesSerializer.readFrom(inputStream)

        assertEquals(expectedUserPreferences, actualUserPreferences)
    }

    @Test(expected = CorruptionException::class)
    fun readingInvalidUserPreferences_throwsCorruptionException() = runTest {
        userPreferencesSerializer.readFrom(ByteArrayInputStream(byteArrayOf(0)))
    }
}

class OopsPreferencesDataSourceTest {
    private lateinit var subject: OopsPreferencesDataSource

    @Before
    fun setup() {
        subject = OopsPreferencesDataSource(
            InMemoryDataStore(UserPreferences.getDefaultInstance()),
        )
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
        assertEquals(SearchEngineId.DUCKDUCKGO, subject.userData.first().searchEngineId)
        assertEquals("https://custom.test/search?q=%s", subject.userData.first().customSearchEngineUrl)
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
