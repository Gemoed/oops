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
package com.common.oops.core.browser.internal.engine

import com.common.oops.core.model.browser.SpeculativeIntent
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpeculativeConnectPolicyTest {
    private val intent = SpeculativeIntent.SearchSuggestion("https://Example.com/search?q=oops")

    @Test
    fun `normal mode accepts valid single top candidate and private mode drops it`() {
        val policy = SpeculativeConnectPolicy()
        assertTrue(policy.evaluate(intent, isPrivate = false).allowed)
        val privateDecision = policy.evaluate(intent, isPrivate = true)
        assertFalse(privateDecision.allowed)
        assertTrue(privateDecision.reason.contains("private"))
        assertFalse(policy.allow(intent, isPrivate = true))
    }

    @Test
    fun `non-http and non-https schemes are rejected`() {
        val policy = SpeculativeConnectPolicy()
        for (url in listOf("javascript:alert(1)", "file:///etc/passwd", "ftp://example.com/a", "about:blank", "", "https://")) {
            val decision = policy.evaluate(SpeculativeIntent.SearchSuggestion(url), isPrivate = false)
            assertFalse(decision.allowed, url)
            assertNull(decision.targetUrl)
        }
    }

    @Test
    fun `origin deduplication cooldown blocks repeated connects then allows after window`() {
        var now = 1_000L
        val policy = SpeculativeConnectPolicy(cooldownMs = 2_000L, clockMs = { now })
        val first = policy.accept(intent, isPrivate = false)
        assertTrue(first.allowed)
        assertEquals("https://example.com", first.origin)
        // Different path/query, same origin -> deduped inside cooldown.
        val duplicate = policy.accept(
            SpeculativeIntent.InlineAutocomplete("https://example.com/other?q=2"),
            isPrivate = false,
        )
        assertFalse(duplicate.allowed)
        assertTrue(duplicate.reason.contains("cooldown"))
        now += 2_000L
        assertTrue(policy.accept(SpeculativeIntent.SearchSuggestion("https://example.com/again"), isPrivate = false).allowed)
    }

    @Test
    fun `different origins remain independently accepted in normal mode`() {
        val policy = SpeculativeConnectPolicy(clockMs = { 5_000L })
        assertTrue(policy.accept(intent, isPrivate = false).allowed)
        assertTrue(policy.accept(SpeculativeIntent.BookmarkOrHistoryTopHit("https://mozilla.org/"), isPrivate = false).allowed)
    }

    @Test
    fun `policy change invalidates cooldown state and in-flight decisions`() {
        var now = 100L
        val policy = SpeculativeConnectPolicy(cooldownMs = 5_000L, clockMs = { now })
        assertTrue(policy.accept(intent, isPrivate = false).allowed)
        assertFalse(policy.accept(intent, isPrivate = false).allowed)
        val generation = policy.currentGeneration()
        policy.onPolicyChanged()
        assertEquals(generation + 1L, policy.currentGeneration())
        assertTrue(policy.accept(intent, isPrivate = false).allowed)
    }

    @Test
    fun `prewarm session intent requires exact mode match`() {
        val policy = SpeculativeConnectPolicy()
        val prewarm = SpeculativeIntent.PrewarmSession(isPrivate = false, isDesktopMode = false)
        assertTrue(policy.evaluate(prewarm, isPrivate = false, isDesktopMode = false).allowed)
        assertFalse(policy.evaluate(prewarm, isPrivate = true, isDesktopMode = false).allowed)
        assertFalse(policy.evaluate(prewarm, isPrivate = false, isDesktopMode = true).allowed)
    }

    @Test
    fun `clipboard relaunch autocomplete and top hit intents are accepted only in normal mode`() {
        val policy = SpeculativeConnectPolicy(clockMs = { 1_000L })
        val intents = listOf(
            SpeculativeIntent.RelaunchOrigin("https://relaunch.example/"),
            SpeculativeIntent.ClipboardUrl("https://clip.example/x"),
            SpeculativeIntent.InlineAutocomplete("https://auto.example/"),
            SpeculativeIntent.BookmarkOrHistoryTopHit("https://book.example/"),
        )
        for (candidate in intents) {
            assertFalse(policy.evaluate(candidate, isPrivate = true).allowed)
            assertTrue(policy.evaluate(candidate, isPrivate = false).allowed)
        }
    }
}
