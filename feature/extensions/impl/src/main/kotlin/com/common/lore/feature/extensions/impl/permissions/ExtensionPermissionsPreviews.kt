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
package com.common.lore.feature.extensions.impl.permissions

import androidx.compose.runtime.Composable
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionPermission
import com.common.lore.core.model.data.InstalledExtensionState

@ThemePreviews
@Composable
private fun ExtensionPermissionsScreenPreview() {
    val ext = Extension(
        id = "uBlock0@raymondhill.net",
        permissions = listOf("tabs", "webNavigation", "https://example.com/*"),
        optionalPermissions = listOf(ExtensionPermission("history", granted = false)),
        optionalOrigins = listOf(
            ExtensionPermission("<all_urls>", granted = false),
            ExtensionPermission("https://news.ycombinator.com/*", granted = true),
        ),
        requiredDataCollectionPermissions = listOf("technicalAndInteraction"),
        optionalDataCollectionPermissions = listOf(ExtensionPermission("searchTerms", granted = false)),
        translatableName = mapOf("en-us" to "uBlock Origin"),
        installedState = InstalledExtensionState(
            id = "uBlock0@raymondhill.net",
            version = "1.61.0",
            name = "uBlock Origin",
        ),
    )
    LoreTheme {
        LoreBackground {
            ExtensionPermissionsScreen(
                uiState = ExtensionPermissionsUiState.Content(extension = ext),
                onNavigateBack = {},
                onToggleOptionalPermission = { _, _ -> },
                onToggleOptionalOrigin = { _, _ -> },
                onToggleOptionalDataCollection = { _, _ -> },
                onReviewPendingUpdate = {},
                onDismissPendingUpdate = {},
                onOpenUrlInNewTab = {},
            )
        }
    }
}
