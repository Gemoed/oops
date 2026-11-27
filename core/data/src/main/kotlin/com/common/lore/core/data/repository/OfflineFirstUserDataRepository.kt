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
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.ThemeBrand
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

internal class OfflineFirstUserDataRepository @Inject constructor(
    private val lorePreferencesDataSource: LorePreferencesDataSource,
) : UserDataRepository {
    override val userData: Flow<UserData> = lorePreferencesDataSource.userData

    override suspend fun setThemeBrand(themeBrand: ThemeBrand) {
        lorePreferencesDataSource.setThemeBrand(themeBrand)
    }

    override suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig) {
        lorePreferencesDataSource.setDarkThemeConfig(darkThemeConfig)
    }

    override suspend fun setDynamicColorPreference(useDynamicColor: Boolean) {
        lorePreferencesDataSource.setDynamicColorPreference(useDynamicColor)
    }

    override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        lorePreferencesDataSource.setTrackingProtectionLevel(level)
    }

    override suspend fun setSearchEngine(
        searchEngineId: SearchEngineId,
        customUrlTemplate: String?,
        customName: String?,
    ) {
        lorePreferencesDataSource.setSearchEngine(searchEngineId, customUrlTemplate, customName)
    }

    override suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration) {
        lorePreferencesDataSource.setAutoArchiveDuration(duration)
    }
}
