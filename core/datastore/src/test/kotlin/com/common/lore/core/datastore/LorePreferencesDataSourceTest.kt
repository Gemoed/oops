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
package com.common.lore.core.datastore

import androidx.datastore.core.CorruptionException
import com.common.lore.core.datastore.test.InMemoryDataStore
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.ThemeBrand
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

class LorePreferencesDataSourceTest {
    private lateinit var subject: LorePreferencesDataSource

    @Before
    fun setup() {
        subject = LorePreferencesDataSource(
            InMemoryDataStore(UserPreferences.getDefaultInstance()),
        )
    }

    @Test
    fun shouldUseDynamicColorFalseByDefault() = runTest {
        assertFalse(subject.userData.first().useDynamicColor)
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
}
