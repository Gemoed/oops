/*
 * Copyright 2026 Lore Project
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
package com.common.lore.core.browser.internal

import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.HttpsOnlyMode
import org.junit.Test
import org.mozilla.geckoview.GeckoRuntimeSettings
import kotlin.test.assertEquals

class RuntimeSettingsMapperTest {

    @Test
    fun `mapHttpsOnlyMode maps all modes to GeckoRuntimeSettings constants`() {
        assertEquals(GeckoRuntimeSettings.ALLOW_ALL, RuntimeSettingsMapper.mapHttpsOnlyMode(HttpsOnlyMode.OFF))
        assertEquals(GeckoRuntimeSettings.HTTPS_ONLY, RuntimeSettingsMapper.mapHttpsOnlyMode(HttpsOnlyMode.ALL_TABS))
        assertEquals(
            GeckoRuntimeSettings.HTTPS_ONLY_PRIVATE,
            RuntimeSettingsMapper.mapHttpsOnlyMode(HttpsOnlyMode.PRIVATE_TABS),
        )
    }

    @Test
    fun `mapDohMode maps all protection levels to GeckoRuntimeSettings TRR constants`() {
        assertEquals(GeckoRuntimeSettings.TRR_MODE_OFF, RuntimeSettingsMapper.mapDohMode(DohProtectionLevel.DEFAULT))
        assertEquals(
            GeckoRuntimeSettings.TRR_MODE_FIRST,
            RuntimeSettingsMapper.mapDohMode(DohProtectionLevel.INCREASED),
        )
        assertEquals(GeckoRuntimeSettings.TRR_MODE_ONLY, RuntimeSettingsMapper.mapDohMode(DohProtectionLevel.MAX))
        assertEquals(GeckoRuntimeSettings.TRR_MODE_DISABLED, RuntimeSettingsMapper.mapDohMode(DohProtectionLevel.OFF))
    }
}
