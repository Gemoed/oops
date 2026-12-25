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
package com.common.oops.feature.settings.impl.privacy

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.domain.port.NoOpTelemetryRecorder
import com.common.oops.core.domain.port.TelemetryRecorder
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import com.common.oops.core.model.telemetry.ProtectionSetting
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.core.model.telemetry.TelemetryMetric
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
internal data class PrivacySlice(
    val adBlockEnabled: Boolean = true,
    val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
    val httpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS,
    val rejectCookieBannersEnabled: Boolean = true,
    val globalPrivacyControlEnabled: Boolean = true,
    val blockPrivateScreenshotsEnabled: Boolean = false,
)

@HiltViewModel
internal class PrivacySettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val telemetryRecorder: TelemetryRecorder = NoOpTelemetryRecorder,
) : ViewModel() {

    val uiState: StateFlow<PrivacySlice> = userDataRepository.userData
        .map { it.toSlice() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = (userDataRepository.cachedUserData ?: UserData()).toSlice(),
        )

    fun onPaneOpened(pane: SettingsPane) {
        telemetryRecorder.recordSettingsPaneOpened(pane)
    }

    fun onToggleAdBlock(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setAdBlockEnabled(enabled)
            telemetryRecorder.recordUsage(
                TelemetryMetric.ProtectionSettingChanged(ProtectionSetting.AD_BLOCK),
            )
        }
    }

    fun onSelectTrackingProtectionLevel(level: TrackingProtectionLevel) {
        viewModelScope.launch {
            userDataRepository.setTrackingProtectionLevel(level)
            telemetryRecorder.recordUsage(
                TelemetryMetric.ProtectionSettingChanged(ProtectionSetting.TRACKING_PROTECTION),
            )
        }
    }

    fun onSelectHttpsOnlyMode(mode: HttpsOnlyMode) {
        viewModelScope.launch {
            userDataRepository.setHttpsOnlyMode(mode)
            telemetryRecorder.recordUsage(
                TelemetryMetric.ProtectionSettingChanged(ProtectionSetting.HTTPS_ONLY),
            )
        }
    }

    fun onToggleCookieBanners(enabled: Boolean) {
        val mode = if (enabled) CookieBannerMode.REJECT_ALL else CookieBannerMode.DISABLED
        viewModelScope.launch {
            userDataRepository.setCookieBannerModes(mode, mode)
            telemetryRecorder.recordUsage(
                TelemetryMetric.ProtectionSettingChanged(ProtectionSetting.COOKIE_BANNERS),
            )
        }
    }

    fun onToggleGlobalPrivacyControl(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setGlobalPrivacyControlEnabled(enabled)
            telemetryRecorder.recordUsage(
                TelemetryMetric.ProtectionSettingChanged(ProtectionSetting.GPC),
            )
        }
    }

    fun onToggleBlockPrivateScreenshots(enabled: Boolean) {
        viewModelScope.launch {
            userDataRepository.setBlockPrivateScreenshotsEnabled(enabled)
            telemetryRecorder.recordUsage(
                TelemetryMetric.ProtectionSettingChanged(ProtectionSetting.BLOCK_PRIVATE_SCREENSHOTS),
            )
        }
    }

    private fun UserData.toSlice(): PrivacySlice = PrivacySlice(
        adBlockEnabled = adBlockEnabled,
        trackingProtectionLevel = trackingProtectionLevel,
        httpsOnlyMode = httpsOnlyMode,
        rejectCookieBannersEnabled = cookieBannerModeNormal != CookieBannerMode.DISABLED,
        globalPrivacyControlEnabled = globalPrivacyControlEnabled,
        blockPrivateScreenshotsEnabled = blockPrivateScreenshotsEnabled,
    )
}
