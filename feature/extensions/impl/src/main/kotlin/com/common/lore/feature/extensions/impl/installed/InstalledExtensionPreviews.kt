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
package com.common.lore.feature.extensions.impl.installed

import androidx.compose.runtime.Composable
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionDisabledReason
import com.common.lore.core.model.data.ExtensionIncognitoMode
import com.common.lore.core.model.data.InstalledExtensionState

@ThemePreviews
@Composable
private fun InstalledExtensionEnabledPreview() {
    val extension = Extension(
        id = "uBlock0@raymondhill.net",
        translatableName = mapOf("en-us" to "uBlock Origin"),
        incognitoMode = ExtensionIncognitoMode.SPANNING,
        installedState = InstalledExtensionState(
            id = "uBlock0@raymondhill.net",
            version = "1.61.0",
            name = "uBlock Origin",
            optionsPageUrl = "moz-extension://uuid/dashboard.html",
            enabled = true,
            allowedInPrivateBrowsing = true,
        ),
    )
    LoreTheme {
        LoreBackground {
            InstalledExtensionScreen(
                uiState = InstalledExtensionUiState.Content(extension = extension),
                onNavigateBack = {},
                onToggleEnabled = {},
                onTogglePrivateBrowsing = {},
                onOpenOptions = { _, _, _, _ -> },
                onOpenPermissions = {},
                onOpenDetails = {},
                onShowRemoveDialog = {},
                onDismissRemoveDialog = {},
                onConfirmRemove = {},
                onReviewPendingUpdate = {},
                onDismissPendingUpdate = {},
                onOpenUrlInNewTab = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun InstalledExtensionSoftBlockedPreview() {
    val extension = Extension(
        id = "example@addon.org",
        translatableName = mapOf("en-us" to "Example Addon"),
        incognitoMode = ExtensionIncognitoMode.NOT_ALLOWED,
        installedState = InstalledExtensionState(
            id = "example@addon.org",
            version = "2.0.0",
            name = "Example Addon",
            enabled = false,
            disabledReason = ExtensionDisabledReason.SOFT_BLOCKED,
        ),
    )
    LoreTheme {
        LoreBackground {
            InstalledExtensionScreen(
                uiState = InstalledExtensionUiState.Content(extension = extension),
                onNavigateBack = {},
                onToggleEnabled = {},
                onTogglePrivateBrowsing = {},
                onOpenOptions = { _, _, _, _ -> },
                onOpenPermissions = {},
                onOpenDetails = {},
                onShowRemoveDialog = {},
                onDismissRemoveDialog = {},
                onConfirmRemove = {},
                onReviewPendingUpdate = {},
                onDismissPendingUpdate = {},
                onOpenUrlInNewTab = {},
            )
        }
    }
}
