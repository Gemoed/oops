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
package com.common.oops.ui

import com.common.oops.core.model.data.UserData
import com.common.oops.feature.browser.api.PostSplashEntryMode
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OopsAppColdLaunchTest {

    @Test
    fun `shouldShowOnboarding gates first-run launch and bypasses returning launch`() {
        assertFalse(shouldShowOnboarding(null))
        assertTrue(shouldShowOnboarding(UserData(hasCompletedOnboarding = false)))
        assertFalse(shouldShowOnboarding(UserData(hasCompletedOnboarding = true)))
    }

    @Test
    fun `returning launch resolves PostSplashEntryMode without onboarding`() {
        val returningUser = UserData(
            hasCompletedOnboarding = true,
            autoOpenKeyboardOnLaunch = true,
        )
        assertFalse(shouldShowOnboarding(returningUser))
        assertEquals(
            PostSplashEntryMode.AUTO_OPEN_SEARCH,
            resolveColdLaunchEntryMode(
                hasConsumedColdLaunch = false,
                hasExternalViewIntentOnLaunch = false,
                startupUserData = returningUser,
            ),
        )
    }
}
