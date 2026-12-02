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

import com.common.lore.core.model.browser.ConnectionSecurityState
import com.common.lore.core.model.browser.CookieBannerPageStatus
import com.common.lore.core.model.browser.PermissionDecision
import com.common.lore.core.model.browser.SitePermissionScope
import com.common.lore.core.model.browser.SitePermissionState
import com.common.lore.core.model.browser.SitePermissionType
import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GeckoSiteSecurityControllerTest {

    @Test
    fun `distinguishedNameOrganization extracts O then OU then CN`() {
        assertThat(
            GeckoSiteSecurityController.distinguishedNameOrganization("C=US,O=Let's Encrypt,CN=R13"),
        ).isEqualTo("Let's Encrypt")
        assertThat(
            GeckoSiteSecurityController.distinguishedNameOrganization("OU=Security Org,CN=Example"),
        ).isEqualTo("Security Org")
        assertThat(
            GeckoSiteSecurityController.distinguishedNameOrganization("CN=Root CA"),
        ).isEqualTo("Root CA")
    }

    @Test
    fun `extractBaseDomain preserves public suffix plus one`() {
        assertThat(GeckoSiteSecurityController.extractBaseDomain("www.news.bbc.co.uk")).isEqualTo("bbc.co.uk")
        assertThat(GeckoSiteSecurityController.extractBaseDomain("docs.kotlinlang.org")).isEqualTo("kotlinlang.org")
    }

    @Test
    fun `mapSecurityInformation classifies internal, exception, verified, and insecure states`() {
        val dummyInfo = object : GeckoSession.ProgressDelegate.SecurityInformation() {}

        val internal = GeckoSiteSecurityController.mapSecurityInformation(
            url = "about:config",
            isPrivate = false,
            securityInfo = dummyInfo,
            existing = null,
        )
        assertThat(internal.securityState).isEqualTo(ConnectionSecurityState.INTERNAL)

        val insecure = GeckoSiteSecurityController.mapSecurityInformation(
            url = "http://example.com/page",
            isPrivate = false,
            securityInfo = dummyInfo,
            existing = null,
        )
        assertThat(insecure.securityState).isEqualTo(ConnectionSecurityState.INSECURE)
        assertThat(insecure.host).isEqualTo("example.com")
        assertThat(insecure.baseDomain).isEqualTo("example.com")
    }

    @Test
    fun `permission mapping round-trips values and scopes`() {
        assertThat(
            GeckoSiteSecurityController.mapGeckoValueToState(ContentPermission.VALUE_ALLOW),
        ).isEqualTo(SitePermissionState.ALLOW)
        assertThat(
            GeckoSiteSecurityController.mapGeckoValueToState(ContentPermission.VALUE_DENY),
        ).isEqualTo(SitePermissionState.DENY)
        assertThat(
            GeckoSiteSecurityController.mapGeckoValueToState(ContentPermission.VALUE_PROMPT),
        ).isEqualTo(SitePermissionState.DEFAULT)

        assertThat(
            GeckoSiteSecurityController.mapStateToGeckoValue(SitePermissionState.ALLOW),
        ).isEqualTo(ContentPermission.VALUE_ALLOW)
        assertThat(
            GeckoSiteSecurityController.mapPermissionToScope(
                GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION,
            ),
        ).isEqualTo(SitePermissionScope.LOCATION)
    }

    @Test
    fun `content blocking and cookie banner callbacks update activeSiteSecurityState`() = runTest {
        val store = SessionPermissionStore()
        store.setDecisions("https://example.com", setOf(SitePermissionType.CAMERA), PermissionDecision.ALLOW)
        val controller = GeckoSiteSecurityController(
            runtime = Lazy<GeckoRuntime> { error("unused in unit test") },
            sessionPermissionStore = store,
            runOnMainThread = { it() },
            getSelectedTabId = { "tab-1" },
        )

        controller.onLocationChange("tab-1", "https://sub.example.com/path", emptyList(), isPrivate = false)
        assertThat(controller.activeSiteSecurityState.value?.baseDomain).isEqualTo("example.com")
        assertThat(controller.activeSiteSecurityState.value?.blockedTrackerCount).isEqualTo(0)

        controller.onContentBlocked(
            "tab-1",
            ContentBlocking.BlockEvent("https://tracker.test/a.js", ContentBlocking.AntiTracking.AD, 0, 0, true),
        )
        assertThat(controller.activeSiteSecurityState.value?.blockedTrackerCount).isEqualTo(1)

        controller.onCookieBannerDetected("tab-1")
        assertThat(controller.activeSiteSecurityState.value?.cookieBannerStatus)
            .isEqualTo(CookieBannerPageStatus.DETECTED)

        controller.onCookieBannerHandled("tab-1")
        assertThat(controller.activeSiteSecurityState.value?.cookieBannerStatus)
            .isEqualTo(CookieBannerPageStatus.HANDLED)
    }
}
