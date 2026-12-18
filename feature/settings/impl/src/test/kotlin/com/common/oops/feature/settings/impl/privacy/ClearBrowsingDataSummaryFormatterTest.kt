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
package com.common.oops.feature.settings.impl.privacy

import com.common.oops.core.model.data.BrowsingDataCategory
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClearBrowsingDataSummaryFormatterTest {

    private fun format(
        selectedCategories: Set<BrowsingDataCategory>,
        openTabCount: Int = 3,
        historyCount: Int = 12,
    ): ClearBrowsingDataConfirmation = ClearBrowsingDataSummaryFormatter.format(
        selectedCategories = selectedCategories,
        openTabCount = openTabCount,
        historyCount = historyCount,
        labelFor = { category ->
            when (category) {
                BrowsingDataCategory.OPEN_TABS -> "Open tabs"
                BrowsingDataCategory.HISTORY -> "Browsing history"
                BrowsingDataCategory.COOKIES_AND_SITE_DATA -> "Cookies and site data"
                BrowsingDataCategory.CACHE -> "Cached images and files"
                BrowsingDataCategory.SITE_PERMISSIONS -> "Site permissions"
            }
        },
        tabsCountText = { count -> "$count tabs" },
        historyCountText = { count -> "$count addresses" },
        supportingTextFor = { category ->
            when (category) {
                BrowsingDataCategory.COOKIES_AND_SITE_DATA -> "You'll be signed out of most sites"
                BrowsingDataCategory.CACHE -> "Free up storage space"
                else -> null
            }
        },
    )

    @Test
    fun `selected categories render in enum order with localized labels and counts`() {
        val confirmation = format(
            selectedCategories = setOf(
                BrowsingDataCategory.SITE_PERMISSIONS,
                BrowsingDataCategory.CACHE,
                BrowsingDataCategory.HISTORY,
                BrowsingDataCategory.OPEN_TABS,
            ),
        )

        assertEquals(
            listOf(
                BrowsingDataCategory.OPEN_TABS,
                BrowsingDataCategory.HISTORY,
                BrowsingDataCategory.CACHE,
                BrowsingDataCategory.SITE_PERMISSIONS,
            ),
            confirmation.selected,
        )
        assertEquals(
            listOf(
                ClearBrowsingDataConfirmationItem(
                    category = BrowsingDataCategory.OPEN_TABS,
                    label = "Open tabs",
                    countText = "3 tabs",
                ),
                ClearBrowsingDataConfirmationItem(
                    category = BrowsingDataCategory.HISTORY,
                    label = "Browsing history",
                    countText = "12 addresses",
                ),
                ClearBrowsingDataConfirmationItem(
                    category = BrowsingDataCategory.CACHE,
                    label = "Cached images and files",
                    countText = "Free up storage space",
                ),
                ClearBrowsingDataConfirmationItem(
                    category = BrowsingDataCategory.SITE_PERMISSIONS,
                    label = "Site permissions",
                    countText = null,
                ),
            ),
            confirmation.items,
        )
        assertTrue(confirmation.items.none { it.category == BrowsingDataCategory.COOKIES_AND_SITE_DATA })
    }

    @Test
    fun `unchecked category names never appear in confirmation`() {
        val confirmation = format(
            selectedCategories = setOf(
                BrowsingDataCategory.HISTORY,
                BrowsingDataCategory.CACHE,
            ),
        )

        val text = confirmation.items.joinToString("\n") { item ->
            listOfNotNull(item.label, item.countText).joinToString(" ")
        }
        assertTrue(text.contains("Browsing history"))
        assertTrue(text.contains("12 addresses"))
        assertTrue(text.contains("Cached images and files"))
        assertTrue(text.contains("Free up storage space"))
        assertTrue(!text.contains("Open tabs"))
        assertTrue(!text.contains("Cookies and site data"))
        assertTrue(!text.contains("Site permissions"))
    }

    @Test
    fun `empty selection produces empty confirmation`() {
        val confirmation = format(selectedCategories = emptySet())

        assertTrue(confirmation.selected.isEmpty())
        assertTrue(confirmation.items.isEmpty())
    }
}
