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
package com.common.oops.feature.settings.impl.root

import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.data.platform.DefaultBrowserStatusChecker
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.telemetry.SettingsPane
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Immutable
internal data class SettingsRootUiState(
    val isDefaultBrowser: Boolean = false,
    val supportsDynamicColor: Boolean = false,
)

@HiltViewModel
internal class SettingsRootViewModel @Inject constructor(
    private val defaultBrowserChecker: DefaultBrowserStatusChecker,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    init {
        telemetryRecorder.recordSettingsPaneOpened(SettingsPane.ROOT)
    }

    private val supportsDynamicColor: Boolean = defaultBrowserChecker.supportsDynamicColor()

    private val _uiState = MutableStateFlow(
        SettingsRootUiState(
            isDefaultBrowser = false,
            supportsDynamicColor = supportsDynamicColor,
        ),
    )
    val uiState: StateFlow<SettingsRootUiState> = _uiState.asStateFlow()

    init {
        onRefreshDefaultBrowserStatus()
    }

    fun onRefreshDefaultBrowserStatus() {
        viewModelScope.launch {
            val isDefault = withContext(ioDispatcher) {
                defaultBrowserChecker.isDefaultBrowser()
            }
            _uiState.update { current ->
                if (current.isDefaultBrowser == isDefault) current else current.copy(isDefaultBrowser = isDefault)
            }
        }
    }

    suspend fun createDefaultBrowserIntent(): Intent = withContext(ioDispatcher) {
        defaultBrowserChecker.createRequestDefaultBrowserIntent()
    }
}
