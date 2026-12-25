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
package com.common.oops.feature.settings.impl.about

import androidx.annotation.RawRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.telemetry.SettingsPane
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

internal data class OpenSourceLicensesUiState(
    val isLoading: Boolean = true,
    val hasLibraryMetadata: Boolean = true,
    val libraries: List<LicenseLibraryItem> = emptyList(),
)

@HiltViewModel
internal class OpenSourceLicensesViewModel @Inject constructor(
    private val repository: OpenSourceLicensesRepository,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    init {
        telemetryRecorder.recordSettingsPaneOpened(SettingsPane.OPEN_SOURCE_LICENSES)
    }

    private var loadedResId: Int? = null

    private val _uiState = MutableStateFlow(OpenSourceLicensesUiState())
    val uiState: StateFlow<OpenSourceLicensesUiState> = _uiState.asStateFlow()

    fun load(@RawRes aboutLibrariesResId: Int) {
        if (aboutLibrariesResId == 0) {
            _uiState.value = OpenSourceLicensesUiState(
                isLoading = false,
                hasLibraryMetadata = false,
                libraries = emptyList(),
            )
            return
        }
        if (loadedResId == aboutLibrariesResId && !_uiState.value.isLoading) return
        loadedResId = aboutLibrariesResId
        viewModelScope.launch {
            val bundle = repository.getLicenses(aboutLibrariesResId)
            _uiState.value = OpenSourceLicensesUiState(
                isLoading = false,
                hasLibraryMetadata = true,
                libraries = bundle.items,
            )
        }
    }

    suspend fun getDetail(
        @RawRes aboutLibrariesResId: Int,
        uniqueId: String,
    ): OpenSourceLicenseDetail? = repository.getLicenseDetail(aboutLibrariesResId, uniqueId)
}
