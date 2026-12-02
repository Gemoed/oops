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

import com.common.lore.core.model.data.CookieBannerMode
import com.common.lore.core.model.data.UserData
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.mozilla.geckoview.ContentBlocking

class RuntimeSettingsMapperTest {

    @Test
    fun `mapCookieBannerMode maps all modes to GeckoView CookieBannerMode`() {
        assertThat(RuntimeSettingsMapper.mapCookieBannerMode(CookieBannerMode.DISABLED))
            .isEqualTo(ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_DISABLED)
        assertThat(RuntimeSettingsMapper.mapCookieBannerMode(CookieBannerMode.REJECT_ALL))
            .isEqualTo(ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_REJECT)
        assertThat(RuntimeSettingsMapper.mapCookieBannerMode(CookieBannerMode.REJECT_OR_ACCEPT))
            .isEqualTo(ContentBlocking.CookieBannerMode.COOKIE_BANNER_MODE_REJECT_OR_ACCEPT)
    }

    @Test
    fun `UserData defaults to REJECT_ALL cookie banner modes and private screenshot blocking enabled`() {
        val defaults = UserData()
        assertThat(defaults.cookieBannerModeNormal).isEqualTo(CookieBannerMode.REJECT_ALL)
        assertThat(defaults.cookieBannerModePrivate).isEqualTo(CookieBannerMode.REJECT_ALL)
        assertThat(defaults.blockPrivateScreenshotsEnabled).isTrue()
        assertThat(defaults.translationOfferPopupEnabled).isTrue()
    }
}
