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
package com.common.lore.core.data.test.repository

import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.model.data.AutoArchiveDuration
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.ThemeBrand
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject
import javax.inject.Singleton

val emptyUserData = UserData(
    themeBrand = ThemeBrand.DEFAULT,
    darkThemeConfig = DarkThemeConfig.FOLLOW_SYSTEM,
    useDynamicColor = false,
)

@Singleton
class TestUserDataRepository @Inject constructor() : UserDataRepository {
    private val _userData = MutableSharedFlow<UserData>(
        replay = 1,
        onBufferOverflow = DROP_OLDEST,
    )

    private val currentUserData
        get() = _userData.replayCache.firstOrNull() ?: emptyUserData

    override val userData: Flow<UserData> = _userData.filterNotNull()

    init {
        _userData.tryEmit(emptyUserData)
    }

    override suspend fun setThemeBrand(themeBrand: ThemeBrand) {
        _userData.tryEmit(currentUserData.copy(themeBrand = themeBrand))
    }

    override suspend fun setDarkThemeConfig(darkThemeConfig: DarkThemeConfig) {
        _userData.tryEmit(currentUserData.copy(darkThemeConfig = darkThemeConfig))
    }

    override suspend fun setDynamicColorPreference(useDynamicColor: Boolean) {
        _userData.tryEmit(currentUserData.copy(useDynamicColor = useDynamicColor))
    }

    override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        _userData.tryEmit(currentUserData.copy(trackingProtectionLevel = level))
    }

    override suspend fun setSearchEngine(
        searchEngineId: SearchEngineId,
        customUrlTemplate: String?,
        customName: String?,
    ) {
        _userData.tryEmit(
            currentUserData.copy(
                searchEngineId = searchEngineId,
                customSearchEngineUrl = customUrlTemplate ?: currentUserData.customSearchEngineUrl,
                customSearchEngineName = customName ?: currentUserData.customSearchEngineName,
            ),
        )
    }

    override suspend fun setAutoArchiveDuration(duration: AutoArchiveDuration) {
        _userData.tryEmit(currentUserData.copy(autoArchiveDuration = duration))
    }

    /**
     * A test-only API to emit specific [UserData] states.
     */
    fun sendUserData(userData: UserData) {
        _userData.tryEmit(userData)
    }
}
