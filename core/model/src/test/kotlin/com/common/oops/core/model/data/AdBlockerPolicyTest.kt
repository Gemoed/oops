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
package com.common.oops.core.model.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdBlockerPolicyTest {
    @Test
    fun `global enabled blocks by default except allowlisted hosts`() {
        val policy = AdBlockerPolicy(
            globalEnabled = true,
            allowlistedHosts = setOf("example.com"),
        )

        assertFalse(policy.isBlockingEnabledForHost("Example.COM"))
        assertFalse(policy.isBlockingEnabledForHost(" example.com "))
        assertTrue(policy.isBlockingEnabledForHost("other.org"))
        assertTrue(policy.isBlockingEnabledForHost(""))
    }

    @Test
    fun `global paused allows all by default except enabled override hosts`() {
        val policy = AdBlockerPolicy(
            globalEnabled = false,
            enabledOverrideHosts = setOf("ads.example"),
        )

        assertTrue(policy.isBlockingEnabledForHost("ADS.example"))
        assertFalse(policy.isBlockingEnabledForHost("clean.example"))
        assertFalse(policy.isBlockingEnabledForHost("   "))
    }

    @Test
    fun `withSiteEnabled updates allowlist when global enabled and override list when paused`() {
        val globalOn = AdBlockerPolicy(globalEnabled = true)
            .withSiteEnabled(" Example.COM ", enabled = false)
        assertEquals(setOf("example.com"), globalOn.allowlistedHosts)
        assertTrue(globalOn.enabledOverrideHosts.isEmpty())

        val restoredOn = globalOn.withSiteEnabled("example.com", enabled = true)
        assertTrue(restoredOn.allowlistedHosts.isEmpty())

        val globalPaused = AdBlockerPolicy(globalEnabled = false)
            .withSiteEnabled("Ads.Test", enabled = true)
        assertEquals(setOf("ads.test"), globalPaused.enabledOverrideHosts)
        assertTrue(globalPaused.allowlistedHosts.isEmpty())

        val restoredPaused = globalPaused.withSiteEnabled("ads.test", enabled = false)
        assertTrue(restoredPaused.enabledOverrideHosts.isEmpty())
    }
}
