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
package com.common.lore.core.browser

import com.common.lore.core.browser.internal.SessionPermissionStore
import com.common.lore.core.model.browser.PermissionDecision
import com.common.lore.core.model.browser.SitePermissionType
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionPermissionStoreTest {

    @Test
    fun `undecided origin returns null`() {
        val store = SessionPermissionStore()
        assertNull(store.getGroupDecision("https://example.com", setOf(SitePermissionType.LOCATION)))
    }

    @Test
    fun `allow decision is remembered per origin and type`() {
        val store = SessionPermissionStore()
        store.setDecisions(
            origin = "https://example.com",
            types = setOf(SitePermissionType.CAMERA, SitePermissionType.MICROPHONE),
            decision = PermissionDecision.ALLOW,
        )

        assertEquals(
            PermissionDecision.ALLOW,
            store.getGroupDecision("https://example.com", setOf(SitePermissionType.CAMERA)),
        )
        assertEquals(
            PermissionDecision.ALLOW,
            store.getGroupDecision(
                "https://example.com",
                setOf(SitePermissionType.CAMERA, SitePermissionType.MICROPHONE),
            ),
        )
        assertNull(
            store.getGroupDecision("https://other.org", setOf(SitePermissionType.CAMERA)),
        )
    }

    @Test
    fun `any denied permission in group yields DENY`() {
        val store = SessionPermissionStore()
        store.setDecisions("https://example.com", setOf(SitePermissionType.CAMERA), PermissionDecision.ALLOW)
        store.setDecisions("https://example.com", setOf(SitePermissionType.MICROPHONE), PermissionDecision.DENY)

        assertEquals(
            PermissionDecision.DENY,
            store.getGroupDecision(
                "https://example.com",
                setOf(SitePermissionType.CAMERA, SitePermissionType.MICROPHONE),
            ),
        )
    }

    @Test
    fun `partial group decision prompts again until all types decided`() {
        val store = SessionPermissionStore()
        store.setDecisions("https://example.com", setOf(SitePermissionType.CAMERA), PermissionDecision.ALLOW)

        assertNull(
            store.getGroupDecision(
                "https://example.com",
                setOf(SitePermissionType.CAMERA, SitePermissionType.MICROPHONE),
            ),
        )
    }

    @Test
    fun `extractOrigin strips path query and preserves port`() {
        assertEquals(
            "https://example.com",
            SessionPermissionStore.extractOrigin("https://example.com/map?q=1#top"),
        )
        assertEquals(
            "http://localhost:8080",
            SessionPermissionStore.extractOrigin("http://localhost:8080/cam"),
        )
    }
}
