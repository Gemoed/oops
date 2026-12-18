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
import com.common.oops.core.model.data.CustomSearchEngine
import com.common.oops.core.model.data.SearchEngineId
import com.google.protobuf.CodedOutputStream
import kotlinx.coroutines.test.runTest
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

    @Test
    fun customSearchEnginesAndSelectedIdRoundTripThroughWireFormat() = runTest {
        val expected = UserPreferences.newBuilder()
            .setSearchEngineId(SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM)
            .setCustomSearchEngineUrl("https://second.example/search?q=%s")
            .setCustomSearchEngineName("Second")
            .addCustomSearchEngines(
                CustomSearchEngineProto.newBuilder()
                    .setId("first-id")
                    .setName("First")
                    .setUrlTemplate("https://first.example/search?q=%s"),
            )
            .addCustomSearchEngines(
                CustomSearchEngineProto.newBuilder()
                    .setId("second-id")
                    .setName("Second")
                    .setUrlTemplate("https://second.example/search?q=%s"),
            )
            .setSelectedCustomSearchEngineId("second-id")
            .build()

        val outputStream = ByteArrayOutputStream()
        userPreferencesSerializer.writeTo(expected, outputStream)
        val actual = userPreferencesSerializer.readFrom(
            ByteArrayInputStream(outputStream.toByteArray()),
        )

        assertEquals(expected, actual)
        val domain = actual.toUserData()
        assertEquals(
            listOf("first-id", "second-id"),
            domain.customSearchEngines.map { it.id },
        )
        assertEquals("second-id", domain.selectedCustomSearchEngineId)
        assertEquals("Second", domain.customSearchEngineName)
        assertEquals("https://second.example/search?q=%s", domain.customSearchEngineUrl)
    }

    @Test
    fun legacyCustomTagsDeserializeAndMigrateToCustomEngineEntry() = runTest {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        coded.writeEnum(5, SearchEngineIdProto.SEARCH_ENGINE_ID_CUSTOM.number)
        coded.writeString(6, "https://legacy.example/search?q=%s")
        coded.writeString(8, "Legacy")
        coded.flush()

        val parsed = userPreferencesSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))
        val domain = parsed.toUserData()

        assertEquals(SearchEngineId.CUSTOM, domain.searchEngineId)
        assertEquals(
            listOf(
                CustomSearchEngine(
                    id = "legacy-custom",
                    name = "Legacy",
                    urlTemplate = "https://legacy.example/search?q=%s",
                ),
            ),
            domain.customSearchEngines,
        )
        assertEquals("legacy-custom", domain.selectedCustomSearchEngineId)
    }

    @Test
    fun unknownFutureTagsAreToleratedWithoutCrashing() = runTest {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        coded.writeBool(3, true)
        coded.writeString(60, "future-value")
        coded.writeInt32(61, 42)
        coded.flush()

        val parsed = userPreferencesSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))
        val domain = parsed.toUserData()

        assertTrue(domain.useDynamicColor)
        assertEquals(SearchEngineId.GOOGLE, domain.searchEngineId)
        assertTrue(domain.customSearchEngines.isEmpty())
    }

    @Test
    fun legacyWirePayloadWithReservedTagsDeserializesSafelyAndPreservesActiveFields() = runTest {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        coded.writeBool(3, true)
        coded.writeBool(35, true)
        coded.writeString(36, "legacy-amo-user")
        coded.writeString(37, "legacy-amo-collection")
        coded.writeBool(41, false)
        coded.writeBool(42, false)
        coded.writeBool(43, true)
        coded.writeInt32(44, 2)
        coded.flush()

        val parsed = userPreferencesSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))
        val domain = parsed.toUserData()

        assertTrue(domain.useDynamicColor)
        assertFalse(domain.bangsEnabled)
        assertTrue(domain.hasCompletedOnboarding)
        assertEquals(2, domain.defaultBrowserPromptAttempts)
    }
}
