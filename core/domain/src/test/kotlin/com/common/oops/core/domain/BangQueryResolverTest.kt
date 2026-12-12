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
package com.common.oops.core.domain

import com.common.oops.core.model.browser.NavigationInput
import com.common.oops.core.model.data.BangCatalogSnapshot
import com.common.oops.core.model.data.BangCatalogSource
import com.common.oops.core.model.data.BangCategory
import com.common.oops.core.model.data.BangShortcut
import com.common.oops.core.model.data.toActiveSelection
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BangQueryResolverTest {

    private val shortcuts = listOf(
        BangShortcut(0, "w", "Wikipedia", "https://en.wikipedia.org/w/index.php?search={searchTerms}", BangCategory.SEARCH),
        BangShortcut(1, "wiki", "Wikipedia", "https://en.wikipedia.org/w/index.php?search={searchTerms}", BangCategory.SEARCH),
        BangShortcut(2, "yt", "YouTube", "https://www.youtube.com/results?search_query={searchTerms}", BangCategory.SEARCH),
        BangShortcut(3, "gh", "GitHub", "https://github.com/search?q={searchTerms}", BangCategory.SEARCH),
        BangShortcut(4, "ddg", "DuckDuckGo", "https://duckduckgo.com/?q={searchTerms}", BangCategory.SEARCH),
        BangShortcut(5, "chatgpt", "ChatGPT", "https://chatgpt.com/?q={searchTerms}", BangCategory.AI),
        BangShortcut(6, "claude", "Claude", "https://claude.ai/new?q={searchTerms}", BangCategory.AI),
    )

    private val catalog = BangCatalogSnapshot(
        shortcuts = shortcuts,
        byTrigger = shortcuts.associateBy { it.trigger },
        source = BangCatalogSource.REMOTE,
    )

    private val resolveUseCase = ResolveNavigationInputUseCase()

    @Test
    fun `extractBang resolves leading, middle, trailing, and empty-query tokens`() {
        val leading = BangQueryResolver.extractBang("!w quantum mechanics", catalog)
        assertEquals("w", leading?.shortcut?.trigger)
        assertEquals("quantum mechanics", leading?.remainingQuery)

        val middle = BangQueryResolver.extractBang("what is !gh oops", catalog)
        assertEquals("gh", middle?.shortcut?.trigger)
        assertEquals("what is oops", middle?.remainingQuery)

        val trailing = BangQueryResolver.extractBang("rust async !gh", catalog)
        assertEquals("gh", trailing?.shortcut?.trigger)
        assertEquals("rust async", trailing?.remainingQuery)

        val empty = BangQueryResolver.extractBang("!yt", catalog)
        assertEquals("yt", empty?.shortcut?.trigger)
        assertEquals("", empty?.remainingQuery)
    }

    @Test
    fun `extractBang preserves unmatched tokens and ignores non-whitespace-preceded bangs`() {
        val midWord = BangQueryResolver.extractBang("hello!w world", catalog)
        assertNull(midWord)

        val secondKnown = BangQueryResolver.extractBang("!unknown !w kotlin", catalog)
        assertEquals("w", secondKnown?.shortcut?.trigger)
        assertEquals("!unknown kotlin", secondKnown?.remainingQuery)

        val multipleKnown = BangQueryResolver.extractBang("!w something !yt", catalog)
        assertEquals("w", multipleKnown?.shortcut?.trigger)
        assertEquals("something !yt", multipleKnown?.remainingQuery)
    }

    @Test
    fun `buildTargetUrl substitutes query and falls back to origin on empty query`() {
        val wiki = catalog.byTrigger.getValue("w")
        assertEquals(
            "https://en.wikipedia.org/w/index.php?search=kotlin%20coroutines",
            BangQueryResolver.buildTargetUrl(wiki, "kotlin coroutines"),
        )
        assertEquals(
            "https://en.wikipedia.org/",
            BangQueryResolver.buildTargetUrl(wiki, "   "),
        )
    }

    @Test
    fun `suggestBangs ranks exact, trigger prefix, and site name matches and distinguishes AI`() {
        val bareSuggestions = BangQueryResolver.suggestBangs("!", catalog)
        assertTrue(bareSuggestions.any { it.trigger == "w" && it.category == BangCategory.SEARCH })
        assertTrue(bareSuggestions.any { it.trigger == "chatgpt" && it.category == BangCategory.AI })

        val wSuggestions = BangQueryResolver.suggestBangs("!w", catalog)
        assertEquals(listOf("w", "wiki"), wSuggestions.map { it.trigger })

        val claudeByName = BangQueryResolver.suggestBangs("!cla", catalog)
        assertEquals("claude", claudeByName.first().trigger)
        assertEquals(BangCategory.AI, claudeByName.first().category)
    }

    @Test
    fun `resolveNavigationInput supports active bang chip and disabled catalog fallback`() {
        val activeSelection = catalog.byTrigger.getValue("claude").toActiveSelection()
        val resolvedChip = assertIs<NavigationInput.Bang>(
            resolveUseCase(
                rawInput = "explain channels",
                activeBang = activeSelection,
                bangCatalog = catalog,
            ),
        )
        assertEquals("claude", resolvedChip.trigger)
        assertEquals("https://claude.ai/new?q=explain%20channels", resolvedChip.resolvedUrl)
        assertEquals(false, resolvedChip.isEmptyQuery)

        val disabledResult = assertIs<NavigationInput.Search>(
            resolveUseCase(
                rawInput = "!w kotlin",
                activeBang = null,
                bangCatalog = BangCatalogSnapshot.EmptyDisabled,
            ),
        )
        assertEquals("!w kotlin", disabledResult.query)
    }
}
