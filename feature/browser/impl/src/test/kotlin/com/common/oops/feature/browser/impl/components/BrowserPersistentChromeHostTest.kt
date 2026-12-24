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
package com.common.oops.feature.browser.impl.components

import com.common.oops.feature.browser.impl.components.chrome.shouldShowUnobstructedLoadingOverlay
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BrowserPersistentChromeHostTest {

    @Test
    fun `fullscreen or host hidden chrome exposes unobstructed loading indicator only while revealing`() {
        assertTrue(
            shouldShowUnobstructedLoadingOverlay(
                revealBottomBar = true,
                chromeVisible = false,
                twoButtonMode = false,
            ),
        )
        assertTrue(
            shouldShowUnobstructedLoadingOverlay(
                revealBottomBar = true,
                chromeVisible = true,
                twoButtonMode = true,
            ),
        )
        assertFalse(
            shouldShowUnobstructedLoadingOverlay(
                revealBottomBar = false,
                chromeVisible = false,
                twoButtonMode = false,
            ),
        )
        assertFalse(
            shouldShowUnobstructedLoadingOverlay(
                revealBottomBar = true,
                chromeVisible = true,
                twoButtonMode = false,
            ),
        )
    }

    @Test
    fun `scroll hidden bar restores action when policy stops revealing`() {
        // When navigation completes/errors/cancels the policy sets revealBottomBar = false, so the
        // host overlay disappears and the prior scroll-hidden state remains authoritative.
        assertFalse(
            shouldShowUnobstructedLoadingOverlay(
                revealBottomBar = false,
                chromeVisible = true,
                twoButtonMode = true,
            ),
        )
    }
}
