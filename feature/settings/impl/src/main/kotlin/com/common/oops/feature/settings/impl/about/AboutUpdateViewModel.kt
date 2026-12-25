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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.data.update.AppUpdateRepository
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.core.model.update.UpdateStage
import com.common.oops.core.model.update.UpdateState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class AboutUpdateViewModel @Inject constructor(
    private val updateRepository: AppUpdateRepository,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    val state: StateFlow<UpdateState> = updateRepository.state

    init {
        telemetryRecorder.recordSettingsPaneOpened(SettingsPane.ABOUT)
    }

    fun onUpdateRowClick() {
        when (val current = state.value) {
            UpdateState.Idle,
            UpdateState.UpToDate,
            UpdateState.NoCompatibleUpdate,
            -> updateRepository.checkForUpdates(manual = true)

            is UpdateState.Available -> updateRepository.downloadUpdate()

            is UpdateState.Downloading -> updateRepository.cancelDownload()

            is UpdateState.NeedsPermission -> Unit

            is UpdateState.Failed -> when (current.stage) {
                UpdateStage.CHECK -> updateRepository.checkForUpdates(manual = true)

                UpdateStage.DOWNLOAD,
                UpdateStage.VERIFY,
                -> updateRepository.downloadUpdate()

                UpdateStage.PERMISSION,
                UpdateStage.INSTALL,
                -> updateRepository.installUpdate()
            }

            UpdateState.Checking,
            is UpdateState.Verifying,
            is UpdateState.Installing,
            UpdateState.NotOffered,
            -> Unit
        }
    }

    fun refreshDownloadProgress() {
        viewModelScope.launch {
            updateRepository.refreshDownloadProgress()
        }
    }
}
