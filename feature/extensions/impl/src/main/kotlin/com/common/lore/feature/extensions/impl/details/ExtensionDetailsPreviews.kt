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
package com.common.lore.feature.extensions.impl.details

import androidx.compose.runtime.Composable
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAuthor
import com.common.lore.core.model.data.ExtensionRating
import com.common.lore.core.model.data.InstalledExtensionState

@ThemePreviews
@Composable
private fun ExtensionDetailsScreenPreview() {
    val ext = Extension(
        id = "uBlock0@raymondhill.net",
        author = ExtensionAuthor(name = "Raymond Hill", url = "https://addons.mozilla.org"),
        version = "1.61.0",
        translatableName = mapOf("en-us" to "uBlock Origin"),
        translatableDescription = mapOf(
            "en-us" to "<p>An efficient wide-spectrum content blocker. <a href=\"https://github.com/gorhill/uBlock\">Learn more</a>.</p>",
        ),
        homepageUrl = "https://github.com/gorhill/uBlock",
        detailUrl = "https://addons.mozilla.org/en-US/android/addon/ublock-origin/",
        ratingUrl = "https://addons.mozilla.org/en-US/android/addon/ublock-origin/reviews/",
        rating = ExtensionRating(average = 4.8f, reviews = 25000),
        updatedAt = "2026-10-01T12:00:00Z",
        installedState = InstalledExtensionState(
            id = "uBlock0@raymondhill.net",
            version = "1.61.0",
            name = "uBlock Origin",
        ),
    )
    LoreTheme {
        LoreBackground {
            ExtensionDetailsScreen(
                uiState = ExtensionDetailsUiState.Content(extension = ext),
                onNavigateBack = {},
                onVersionLongPress = {},
                onDismissUpdaterInfo = {},
                onReviewPendingUpdate = {},
                onDismissPendingUpdate = {},
                onOpenUrlInNewTab = {},
            )
        }
    }
}
