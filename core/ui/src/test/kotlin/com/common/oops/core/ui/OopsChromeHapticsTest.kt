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
package com.common.oops.core.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import org.junit.Test
import kotlin.test.assertEquals

class OopsChromeHapticsTest {

    @Test
    fun `resolveChromeFallbackConstant differentiates primary CTA from tabs and secondary actions`() {
        assertEquals(
            HapticFeedbackConstants.VIRTUAL_KEY,
            resolveChromeFallbackConstant(ChromeHapticKind.PrimaryPlus),
        )
        assertEquals(
            HapticFeedbackConstants.CONTEXT_CLICK,
            resolveChromeFallbackConstant(ChromeHapticKind.TabsSwitcher),
        )
        assertEquals(
            HapticFeedbackConstants.CONTEXT_CLICK,
            resolveChromeFallbackConstant(ChromeHapticKind.SecondaryAction),
        )
    }

    @Test
    fun `resolveChromeFallbackConstant selects semantic constants across API levels for tab carousel and pin toggles`() {
        assertEquals(
            HapticFeedbackConstants.SEGMENT_TICK,
            resolveChromeFallbackConstant(ChromeHapticKind.TabScrollTick, Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals(
            HapticFeedbackConstants.CLOCK_TICK,
            resolveChromeFallbackConstant(ChromeHapticKind.TabScrollTick, Build.VERSION_CODES.R),
        )

        assertEquals(
            HapticFeedbackConstants.CONFIRM,
            resolveChromeFallbackConstant(ChromeHapticKind.TabExpand, Build.VERSION_CODES.R),
        )
        assertEquals(
            HapticFeedbackConstants.VIRTUAL_KEY,
            resolveChromeFallbackConstant(ChromeHapticKind.TabExpand, Build.VERSION_CODES.P),
        )

        assertEquals(
            HapticFeedbackConstants.TOGGLE_ON,
            resolveChromeFallbackConstant(ChromeHapticKind.PinWebsite, Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals(
            HapticFeedbackConstants.CONFIRM,
            resolveChromeFallbackConstant(ChromeHapticKind.PinWebsite, Build.VERSION_CODES.R),
        )
        assertEquals(
            HapticFeedbackConstants.TOGGLE_OFF,
            resolveChromeFallbackConstant(ChromeHapticKind.UnpinWebsite, Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals(
            HapticFeedbackConstants.CONTEXT_CLICK,
            resolveChromeFallbackConstant(ChromeHapticKind.UnpinWebsite, Build.VERSION_CODES.R),
        )
    }
}
