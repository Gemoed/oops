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
package com.common.oops.feature.browser.impl.components.search

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSheetSuggestionsContentTest {

    private val typedColor = Color(0xFF111111)
    private val suffixColor = Color(0xFF777777)

    @Test
    fun `prefix match styles typed prefix and suggestion suffix without bold`() {
        val result = buildSearchSuggestionAnnotatedString(
            suggestion = "Compose material 3",
            query = "compose",
            typedColor = typedColor,
            suggestionSuffixColor = suffixColor,
        )

        assertEquals("Compose material 3", result.text)
        assertEquals(2, result.spanStyles.size)

        val prefixSpan = result.spanStyles[0]
        assertEquals(0, prefixSpan.start)
        assertEquals(7, prefixSpan.end)
        assertEquals(typedColor, prefixSpan.item.color)
        assertNull(prefixSpan.item.fontWeight)

        val suffixSpan = result.spanStyles[1]
        assertEquals(7, suffixSpan.start)
        assertEquals(18, suffixSpan.end)
        assertEquals(suffixColor, suffixSpan.item.color)
        assertNull(suffixSpan.item.fontWeight)
    }

    @Test
    fun `non prefix suggestion has no span styles`() {
        val result = buildSearchSuggestionAnnotatedString(
            suggestion = "android compose",
            query = "compose",
            typedColor = typedColor,
            suggestionSuffixColor = suffixColor,
        )

        assertEquals("android compose", result.text)
        assertTrue(result.spanStyles.isEmpty())
    }

    @Test
    fun `blank query or exact match has no span styles`() {
        val blankResult = buildSearchSuggestionAnnotatedString(
            suggestion = "compose",
            query = "   ",
            typedColor = typedColor,
            suggestionSuffixColor = suffixColor,
        )
        assertTrue(blankResult.spanStyles.isEmpty())

        val exactResult = buildSearchSuggestionAnnotatedString(
            suggestion = "compose",
            query = "compose",
            typedColor = typedColor,
            suggestionSuffixColor = suffixColor,
        )
        assertTrue(exactResult.spanStyles.isEmpty())
    }
}
