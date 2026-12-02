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
package com.common.lore.feature.extensions.impl.manager

import androidx.compose.runtime.Composable
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.domain.extensions.ExtensionsOverview
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionProcessState
import com.common.lore.core.model.data.ExtensionRating
import com.common.lore.core.model.data.InstalledExtensionState

@ThemePreviews
@Composable
private fun ExtensionsManagerScreenPreview() {
    val enabled = Extension(
        id = "uBlock0@raymondhill.net",
        translatableName = mapOf("en-us" to "uBlock Origin"),
        translatableSummary = mapOf("en-us" to "Finally, an efficient wide-spectrum content blocker."),
        installedState = InstalledExtensionState(
            id = "uBlock0@raymondhill.net",
            version = "1.61.0",
            name = "uBlock Origin",
            enabled = true,
            allowedInPrivateBrowsing = true,
        ),
    )
    val recommended = Extension(
        id = "addon@darkreader.org",
        translatableName = mapOf("en-us" to "Dark Reader"),
        translatableSummary = mapOf("en-us" to "Dark mode for every website."),
        rating = ExtensionRating(average = 4.7f, reviews = 12450),
    )
    LoreTheme {
        LoreBackground {
            ExtensionsManagerScreen(
                uiState = ExtensionsManagerUiState.Content(
                    overview = ExtensionsOverview(
                        enabled = listOf(enabled),
                        recommended = listOf(recommended),
                        processState = ExtensionProcessState(),
                    ),
                    isRefreshingCatalog = false,
                ),
                onNavigateBack = {},
                onOpenInstalledExtension = {},
                onOpenExtensionDetails = {},
                onInstallRecommended = {},
                onRequestRemove = {},
                onConfirmRemove = {},
                onDismissRemove = {},
                onReviewPendingUpdate = {},
                onDismissPendingUpdate = {},
                onRestartProcess = {},
                onFindMoreExtensions = {},
                onOpenUrlInNewTab = {},
            )
        }
    }
}
