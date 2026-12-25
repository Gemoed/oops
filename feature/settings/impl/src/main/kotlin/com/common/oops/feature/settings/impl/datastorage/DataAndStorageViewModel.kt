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
package com.common.oops.feature.settings.impl.datastorage

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.data.UserData
import com.common.oops.core.model.telemetry.SettingsPane
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
internal data class DataAndStorageSlice(
    val deleteDownloadedFilesFromDevice: Boolean = false,
)

@HiltViewModel
internal class DataAndStorageViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    init {
        telemetryRecorder.recordSettingsPaneOpened(SettingsPane.DATA_STORAGE)
    }

    val uiState: StateFlow<DataAndStorageSlice> = userDataRepository.userData
        .map { it.toSlice() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = (userDataRepository.cachedUserData ?: UserData()).toSlice(),
        )

    fun onToggleDeleteDownloadedFilesFromDevice(enabled: Boolean) {
        viewModelScope.launch { userDataRepository.setDeleteDownloadedFilesFromDevice(enabled) }
    }

    private fun UserData.toSlice(): DataAndStorageSlice = DataAndStorageSlice(
        deleteDownloadedFilesFromDevice = deleteDownloadedFilesFromDevice,
    )
}
