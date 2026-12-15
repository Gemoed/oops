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
package com.common.oops.core.browser

import com.common.oops.core.browser.internal.security.GeckoStorageCleaner
import com.common.oops.core.browser.internal.security.TrackingProtectionMapper
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.TrackingProtectionLevel
import org.junit.Test
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.StorageController
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrackingProtectionMapperTest {

    @Test
    fun `standard level enables strict ETP level and tracking protection for normal and private tabs`() {
        val spec = TrackingProtectionMapper.specFor(TrackingProtectionLevel.STANDARD)

        assertEquals(ContentBlocking.EtpLevel.STRICT, spec.etpLevel)
        assertEquals(ContentBlocking.EtpCategory.STANDARD, spec.etpCategory)
        assertEquals(
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS,
            spec.cookieBehavior,
        )
        assertTrue(spec.cookiePurging)
        assertFalse(spec.strictSocialTrackingProtection)
        assertTrue(spec.useTrackingProtection)
        assertTrue(TrackingProtectionMapper.useTrackingProtectionForSession(TrackingProtectionLevel.STANDARD, isPrivate = false))
        assertTrue(TrackingProtectionMapper.useTrackingProtectionForSession(TrackingProtectionLevel.STANDARD, isPrivate = true))
        assertTrue(TrackingProtectionMapper.useTrackingProtectionForSession(TrackingProtectionLevel.STRICT, isPrivate = false))
        assertTrue(TrackingProtectionMapper.useTrackingProtectionForSession(TrackingProtectionLevel.STRICT, isPrivate = true))
        assertFalse(TrackingProtectionMapper.useTrackingProtectionForSession(TrackingProtectionLevel.OFF, isPrivate = true))
        assertTrue(spec.antiTracking and ContentBlocking.AntiTracking.AD != 0)
        assertTrue(spec.antiTracking and ContentBlocking.AntiTracking.FINGERPRINTING != 0)
        assertEquals(0, spec.antiTracking and ContentBlocking.AntiTracking.EMAIL)
        assertEquals(ContentBlocking.SafeBrowsing.DEFAULT, spec.safeBrowsingPolicy)
        assertFalse(spec.queryParameterStrippingEnabled)
        assertTrue(spec.queryParameterStrippingPrivateBrowsingEnabled)
    }

    @Test
    fun `strict level enables strict ETP, email tracker blocking, and session tracking protection`() {
        val spec = TrackingProtectionMapper.specFor(TrackingProtectionLevel.STRICT)

        assertEquals(ContentBlocking.EtpLevel.STRICT, spec.etpLevel)
        assertEquals(ContentBlocking.EtpCategory.STRICT, spec.etpCategory)
        assertTrue(spec.cookiePurging)
        assertTrue(spec.strictSocialTrackingProtection)
        assertTrue(spec.useTrackingProtection)
        assertTrue(spec.antiTracking and ContentBlocking.AntiTracking.EMAIL != 0)
        assertEquals(ContentBlocking.SafeBrowsing.DEFAULT, spec.safeBrowsingPolicy)
        assertTrue(spec.queryParameterStrippingEnabled)
        assertTrue(spec.queryParameterStrippingPrivateBrowsingEnabled)
    }

    @Test
    fun `off level disables ETP and accepts all cookies`() {
        val spec = TrackingProtectionMapper.specFor(TrackingProtectionLevel.OFF)

        assertEquals(ContentBlocking.EtpLevel.NONE, spec.etpLevel)
        assertEquals(ContentBlocking.EtpCategory.CUSTOM, spec.etpCategory)
        assertEquals(ContentBlocking.AntiTracking.NONE, spec.antiTracking)
        assertEquals(ContentBlocking.CookieBehavior.ACCEPT_ALL, spec.cookieBehavior)
        assertFalse(spec.cookiePurging)
        assertFalse(spec.strictSocialTrackingProtection)
        assertFalse(spec.useTrackingProtection)
        assertEquals(ContentBlocking.SafeBrowsing.DEFAULT, spec.safeBrowsingPolicy)
        assertFalse(spec.queryParameterStrippingEnabled)
        assertFalse(spec.queryParameterStrippingPrivateBrowsingEnabled)
    }

    @Test
    fun `storage cleaner maps each browsing data category to expected gecko flags`() {
        assertEquals(0L, GeckoStorageCleaner.clearFlagsFor(setOf(BrowsingDataCategory.OPEN_TABS)))
        assertEquals(0L, GeckoStorageCleaner.clearFlagsFor(setOf(BrowsingDataCategory.HISTORY)))
        assertEquals(
            StorageController.ClearFlags.COOKIES or
                StorageController.ClearFlags.AUTH_SESSIONS or
                StorageController.ClearFlags.DOM_STORAGES,
            GeckoStorageCleaner.clearFlagsFor(setOf(BrowsingDataCategory.COOKIES_AND_SITE_DATA)),
        )
        assertEquals(
            StorageController.ClearFlags.ALL_CACHES,
            GeckoStorageCleaner.clearFlagsFor(setOf(BrowsingDataCategory.CACHE)),
        )
        assertEquals(
            StorageController.ClearFlags.SITE_SETTINGS or StorageController.ClearFlags.PERMISSIONS,
            GeckoStorageCleaner.clearFlagsFor(setOf(BrowsingDataCategory.SITE_PERMISSIONS)),
        )
    }
}
