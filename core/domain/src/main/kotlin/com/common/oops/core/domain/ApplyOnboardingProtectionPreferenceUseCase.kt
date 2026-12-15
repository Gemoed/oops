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
package com.common.oops.core.domain

import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.TrackingProtectionLevel
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Commits the user's onboarding ad-blocking and cookie-banner selection atomically on completion
 * or skip, skipping persistence writes when the active stored values already match the targets
 * (DuckDuckGo `OnboardingAdBlockingPreferencePluginImpl` parity).
 */
class ApplyOnboardingProtectionPreferenceUseCase @Inject constructor(
    private val userDataRepository: UserDataRepository,
) {
    suspend operator fun invoke(blockAdsEnabled: Boolean) {
        val current = userDataRepository.cachedUserData ?: userDataRepository.userData.first()
        val targetLevel = if (blockAdsEnabled) {
            TrackingProtectionLevel.STRICT
        } else {
            TrackingProtectionLevel.OFF
        }
        val targetBannerMode = if (blockAdsEnabled) {
            CookieBannerMode.REJECT_ALL
        } else {
            CookieBannerMode.DISABLED
        }
        if (current.trackingProtectionLevel != targetLevel) {
            userDataRepository.setTrackingProtectionLevel(targetLevel)
        }
        if (
            current.cookieBannerModeNormal != targetBannerMode ||
            current.cookieBannerModePrivate != targetBannerMode
        ) {
            userDataRepository.setCookieBannerModes(
                normalMode = targetBannerMode,
                privateMode = targetBannerMode,
            )
        }
        if (current.adBlockEnabled != blockAdsEnabled) {
            userDataRepository.setAdBlockEnabled(blockAdsEnabled)
        }
    }
}
