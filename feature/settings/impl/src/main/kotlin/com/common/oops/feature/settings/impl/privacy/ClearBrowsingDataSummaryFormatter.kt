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

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.labelRes

internal data class ClearBrowsingDataConfirmationItem(
    val category: BrowsingDataCategory,
    val label: String,
    val countText: String?,
)

internal data class ClearBrowsingDataConfirmation(
    val selected: List<BrowsingDataCategory>,
    val items: List<ClearBrowsingDataConfirmationItem>,
)

/**
 * Builds the confirmation summary for Clear Browsing Data, listing exactly the selected
 * categories in stable [BrowsingDataCategory.entries] order with localized labels/counts.
 */
internal object ClearBrowsingDataSummaryFormatter {
    fun format(
        selectedCategories: Set<BrowsingDataCategory>,
        openTabCount: Int,
        historyCount: Int,
        labelFor: (BrowsingDataCategory) -> String,
        tabsCountText: (Int) -> String,
        historyCountText: (Int) -> String,
        supportingTextFor: (BrowsingDataCategory) -> String?,
    ): ClearBrowsingDataConfirmation {
        val selected = BrowsingDataCategory.entries.filter { category ->
            category in selectedCategories
        }
        val items = selected.map { category ->
            val countText = when (category) {
                BrowsingDataCategory.OPEN_TABS -> tabsCountText(openTabCount)

                BrowsingDataCategory.HISTORY -> historyCountText(historyCount)

                BrowsingDataCategory.COOKIES_AND_SITE_DATA,
                BrowsingDataCategory.CACHE,
                BrowsingDataCategory.SITE_PERMISSIONS,
                -> supportingTextFor(category)
            }
            ClearBrowsingDataConfirmationItem(
                category = category,
                label = labelFor(category),
                countText = countText,
            )
        }
        return ClearBrowsingDataConfirmation(
            selected = selected,
            items = items,
        )
    }
}

@Composable
internal fun rememberClearBrowsingDataConfirmation(
    selectedCategories: Set<BrowsingDataCategory>,
    openTabCount: Int,
    historyCount: Int,
): ClearBrowsingDataConfirmation {
    val labels = BrowsingDataCategory.entries.associateWith { category ->
        stringResource(category.labelRes())
    }
    val tabsCount = pluralStringResource(
        R.plurals.feature_settings_impl_clear_tabs_count,
        openTabCount,
        openTabCount,
    )
    val historyCountText = pluralStringResource(
        R.plurals.feature_settings_impl_clear_history_count,
        historyCount,
        historyCount,
    )
    val cookiesSupportingText = stringResource(R.string.feature_settings_impl_clear_cookies_subtitle)
    val cacheSupportingText = stringResource(R.string.feature_settings_impl_clear_cache_subtitle)
    return ClearBrowsingDataSummaryFormatter.format(
        selectedCategories = selectedCategories,
        openTabCount = openTabCount,
        historyCount = historyCount,
        labelFor = { labels.getValue(it) },
        tabsCountText = { tabsCount },
        historyCountText = { historyCountText },
        supportingTextFor = { category ->
            when (category) {
                BrowsingDataCategory.OPEN_TABS,
                BrowsingDataCategory.HISTORY,
                -> null

                BrowsingDataCategory.COOKIES_AND_SITE_DATA -> cookiesSupportingText

                BrowsingDataCategory.CACHE -> cacheSupportingText

                BrowsingDataCategory.SITE_PERMISSIONS -> null
            }
        },
    )
}
