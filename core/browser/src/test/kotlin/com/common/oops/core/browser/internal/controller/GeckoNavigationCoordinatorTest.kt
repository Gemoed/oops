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
package com.common.oops.core.browser.internal.controller

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class GeckoNavigationCoordinatorTest {

    @Test
    fun `stripMobileSubdomain strips leading m or mobile prefix and leaves others untouched`() {
        assertEquals(
            "https://en.wikipedia.org/wiki/Firefox",
            GeckoNavigationCoordinator.stripMobileSubdomain("https://m.en.wikipedia.org/wiki/Firefox"),
        )
        assertEquals(
            "https://twitter.com/explore?lang=en",
            GeckoNavigationCoordinator.stripMobileSubdomain("https://mobile.twitter.com/explore?lang=en"),
        )
        assertNull(GeckoNavigationCoordinator.stripMobileSubdomain("https://www.example.org/home"))
        assertNull(GeckoNavigationCoordinator.stripMobileSubdomain("https://example.org/m.path"))
    }
}
