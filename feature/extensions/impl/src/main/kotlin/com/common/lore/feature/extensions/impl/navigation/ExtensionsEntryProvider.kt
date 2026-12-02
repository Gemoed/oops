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
package com.common.lore.feature.extensions.impl.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.common.lore.core.navigation.Navigator
import com.common.lore.feature.extensions.api.ExtensionDetailsNavKey
import com.common.lore.feature.extensions.api.ExtensionOptionsNavKey
import com.common.lore.feature.extensions.api.ExtensionPermissionsNavKey
import com.common.lore.feature.extensions.api.ExtensionPopupNavKey
import com.common.lore.feature.extensions.api.ExtensionsNavKey
import com.common.lore.feature.extensions.api.InstalledExtensionNavKey
import com.common.lore.feature.extensions.api.navigateToExtensionDetails
import com.common.lore.feature.extensions.api.navigateToExtensionOptions
import com.common.lore.feature.extensions.api.navigateToExtensionPermissions
import com.common.lore.feature.extensions.api.navigateToInstalledExtension
import com.common.lore.feature.extensions.impl.details.ExtensionDetailsRoute
import com.common.lore.feature.extensions.impl.installed.InstalledExtensionRoute
import com.common.lore.feature.extensions.impl.manager.ExtensionsManagerRoute
import com.common.lore.feature.extensions.impl.options.ExtensionOptionsRoute
import com.common.lore.feature.extensions.impl.permissions.ExtensionPermissionsRoute
import com.common.lore.feature.extensions.impl.popup.ExtensionPopupRoute

/**
 * Registers all Browser Extensions destinations in Navigation 3's [EntryProviderScope].
 */
fun EntryProviderScope<NavKey>.extensionEntries(
    navigator: Navigator,
    onOpenUrlInNewTab: (String) -> Unit,
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
) {
    entry<ExtensionsNavKey> {
        ExtensionsManagerRoute(
            onNavigateBack = navigator::goBack,
            onOpenInstalledExtension = navigator::navigateToInstalledExtension,
            onOpenExtensionDetails = navigator::navigateToExtensionDetails,
            onOpenUrlInNewTab = onOpenUrlInNewTab,
        )
    }
    entry<InstalledExtensionNavKey> { key ->
        InstalledExtensionRoute(
            extensionId = key.extensionId,
            onNavigateBack = navigator::goBack,
            onOpenOptions = { extensionId, title, optionsPageUrl, openInTab ->
                if (openInTab) {
                    onOpenUrlInNewTab(optionsPageUrl)
                } else {
                    navigator.navigateToExtensionOptions(extensionId, title, optionsPageUrl)
                }
            },
            onOpenPermissions = navigator::navigateToExtensionPermissions,
            onOpenDetails = navigator::navigateToExtensionDetails,
            onOpenUrlInNewTab = onOpenUrlInNewTab,
        )
    }
    entry<ExtensionDetailsNavKey> { key ->
        ExtensionDetailsRoute(
            extensionId = key.extensionId,
            onNavigateBack = navigator::goBack,
            onOpenUrlInNewTab = onOpenUrlInNewTab,
        )
    }
    entry<ExtensionPermissionsNavKey> { key ->
        ExtensionPermissionsRoute(
            extensionId = key.extensionId,
            onNavigateBack = navigator::goBack,
            onOpenUrlInNewTab = onOpenUrlInNewTab,
        )
    }
    entry<ExtensionPopupNavKey> { key ->
        ExtensionPopupRoute(
            extensionId = key.extensionId,
            title = key.title,
            onNavigateBack = navigator::goBack,
        )
    }
    entry<ExtensionOptionsNavKey> { key ->
        ExtensionOptionsRoute(
            extensionId = key.extensionId,
            title = key.title,
            optionsPageUrl = key.optionsPageUrl,
            onNavigateBack = navigator::goBack,
        )
    }
}
