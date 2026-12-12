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
import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

class ApplyOnboardingProtectionPreferenceUseCaseTest {

    @Test
    fun `skips repository writes when enabled matches stored defaults`() = runTest {
        val delegate = TestUserDataRepository()
        val spyRepository = CountingUserDataRepository(delegate)
        val useCase = ApplyOnboardingProtectionPreferenceUseCase(spyRepository)

        useCase(blockAdsEnabled = true)

        assertEquals(0, spyRepository.trackingProtectionWrites)
        assertEquals(0, spyRepository.cookieBannerWrites)
    }

    @Test
    fun `commits disabled protection and cookie modes when toggled off`() = runTest {
        val delegate = TestUserDataRepository()
        val spyRepository = CountingUserDataRepository(delegate)
        val useCase = ApplyOnboardingProtectionPreferenceUseCase(spyRepository)

        useCase(blockAdsEnabled = false)

        assertEquals(1, spyRepository.trackingProtectionWrites)
        assertEquals(1, spyRepository.cookieBannerWrites)
        val updated = delegate.userData.first()
        assertEquals(TrackingProtectionLevel.OFF, updated.trackingProtectionLevel)
        assertEquals(CookieBannerMode.DISABLED, updated.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.DISABLED, updated.cookieBannerModePrivate)
    }

    @Test
    fun `commits strict protection and reject-all cookies when toggled back on from off`() = runTest {
        val delegate = TestUserDataRepository().apply {
            sendUserData(
                UserData(
                    trackingProtectionLevel = TrackingProtectionLevel.OFF,
                    cookieBannerModeNormal = CookieBannerMode.DISABLED,
                    cookieBannerModePrivate = CookieBannerMode.DISABLED,
                ),
            )
        }
        val spyRepository = CountingUserDataRepository(delegate)
        val useCase = ApplyOnboardingProtectionPreferenceUseCase(spyRepository)

        useCase(blockAdsEnabled = true)

        assertEquals(1, spyRepository.trackingProtectionWrites)
        assertEquals(1, spyRepository.cookieBannerWrites)
        val updated = delegate.userData.first()
        assertEquals(TrackingProtectionLevel.STRICT, updated.trackingProtectionLevel)
        assertEquals(CookieBannerMode.REJECT_ALL, updated.cookieBannerModeNormal)
        assertEquals(CookieBannerMode.REJECT_ALL, updated.cookieBannerModePrivate)
    }

    @Test
    fun `skips writes when disabled matches already stored off state`() = runTest {
        val delegate = TestUserDataRepository().apply {
            sendUserData(
                UserData(
                    trackingProtectionLevel = TrackingProtectionLevel.OFF,
                    cookieBannerModeNormal = CookieBannerMode.DISABLED,
                    cookieBannerModePrivate = CookieBannerMode.DISABLED,
                ),
            )
        }
        val spyRepository = CountingUserDataRepository(delegate)
        val useCase = ApplyOnboardingProtectionPreferenceUseCase(spyRepository)

        useCase(blockAdsEnabled = false)

        assertEquals(0, spyRepository.trackingProtectionWrites)
        assertEquals(0, spyRepository.cookieBannerWrites)
    }

    private class CountingUserDataRepository(
        private val delegate: TestUserDataRepository,
    ) : UserDataRepository by delegate {
        var trackingProtectionWrites: Int = 0
        var cookieBannerWrites: Int = 0

        override suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
            trackingProtectionWrites++
            delegate.setTrackingProtectionLevel(level)
        }

        override suspend fun setCookieBannerModes(
            normalMode: CookieBannerMode,
            privateMode: CookieBannerMode,
        ) {
            cookieBannerWrites++
            delegate.setCookieBannerModes(normalMode, privateMode)
        }
    }
}
