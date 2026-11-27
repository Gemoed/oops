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
package com.common.lore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.MainActivityUiState.Loading
import com.common.lore.MainActivityUiState.Success
import com.common.lore.core.data.browser.TabSessionSynchronizer
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.model.data.DarkThemeConfig
import com.common.lore.core.model.data.ThemeBrand
import com.common.lore.core.model.data.UserData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainActivityViewModel @Inject constructor(
    userDataRepository: UserDataRepository,
    tabSessionSynchronizer: TabSessionSynchronizer,
) : ViewModel() {
    val uiState: StateFlow<MainActivityUiState> = combine(
        userDataRepository.userData,
        tabSessionSynchronizer.isRestored,
    ) { userData, isRestored ->
        if (isRestored) Success(userData) else Loading
    }
        .stateIn(
            scope = viewModelScope,
            initialValue = Loading,
            started = SharingStarted.WhileSubscribed(5_000),
        )
}

sealed interface MainActivityUiState {
    data object Loading : MainActivityUiState

    data class Success(val userData: UserData) : MainActivityUiState {
        override val shouldDisableDynamicTheming: Boolean
            get() = !userData.useDynamicColor

        override val shouldUseAndroidTheme: Boolean
            get() = when (userData.themeBrand) {
                ThemeBrand.DEFAULT -> false
                ThemeBrand.ANDROID -> true
            }

        override fun shouldUseDarkTheme(isSystemDarkTheme: Boolean): Boolean = when (userData.darkThemeConfig) {
            DarkThemeConfig.FOLLOW_SYSTEM -> isSystemDarkTheme
            DarkThemeConfig.LIGHT -> false
            DarkThemeConfig.DARK -> true
        }
    }

    /**
     * Returns `true` if the state wasn't loaded yet and the splash screen should remain visible.
     */
    fun shouldKeepSplashScreen(): Boolean = this is Loading

    /**
     * Returns `true` if dynamic theming should be disabled.
     */
    val shouldDisableDynamicTheming: Boolean
        get() = true

    /**
     * Returns `true` if the Android theme palette should be used.
     */
    val shouldUseAndroidTheme: Boolean
        get() = false

    /**
     * Returns `true` if dark theme should be used.
     */
    fun shouldUseDarkTheme(isSystemDarkTheme: Boolean): Boolean = isSystemDarkTheme
}
