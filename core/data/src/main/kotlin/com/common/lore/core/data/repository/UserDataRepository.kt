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

import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.ThemeBrand
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.flow.Flow

interface UserDataRepository {
    /**
     * Stream of [UserData].
     */
    val userData: Flow<UserData>

    /**
     * Sets the desired theme brand.
     */
    suspend fun setThemeBrand(themeBrand: ThemeBrand)

    /**
     * Sets the desired dark theme config.
     */
    suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig)

    /**
     * Sets the preferred dynamic color config.
     */
    suspend fun setDynamicColorPreference(useDynamicColor: Boolean)

    /**
     * Sets the preferred Enhanced Tracking Protection level.
     */
    suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel)

    /**
     * Sets the active search engine and optionally updates the custom URL template and name.
     */
    suspend fun setSearchEngine(
        searchEngineId: SearchEngineId,
        customUrlTemplate: String? = null,
        customName: String? = null,
    )

    /**
     * Sets the inactivity threshold for tab auto-archiving.
     */
    suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration)
}
