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
package com.common.lore.feature.extensions.api

import androidx.navigation3.runtime.NavKey
import com.common.lore.core.navigation.Navigator
import kotlinx.serialization.Serializable

/**
 * Marker interface for extension-related destinations so the app shell can suppress programmatic
 * options-page openings while the user is managing extensions.
 */
sealed interface ExtensionsDestinationNavKey : NavKey

@Serializable
data object ExtensionsNavKey : ExtensionsDestinationNavKey

@Serializable
data class InstalledExtensionNavKey(
    val extensionId: String,
) : ExtensionsDestinationNavKey

@Serializable
data class ExtensionDetailsNavKey(
    val extensionId: String,
) : ExtensionsDestinationNavKey

@Serializable
data class ExtensionPermissionsNavKey(
    val extensionId: String,
) : ExtensionsDestinationNavKey

@Serializable
data class ExtensionPopupNavKey(
    val extensionId: String,
    val title: String,
) : NavKey

@Serializable
data class ExtensionOptionsNavKey(
    val extensionId: String,
    val title: String,
    val optionsPageUrl: String,
) : ExtensionsDestinationNavKey

fun Navigator.navigateToExtensions() = navigate(ExtensionsNavKey)

fun Navigator.navigateToInstalledExtension(extensionId: String) = navigate(InstalledExtensionNavKey(extensionId = extensionId))

fun Navigator.navigateToExtensionDetails(extensionId: String) = navigate(ExtensionDetailsNavKey(extensionId = extensionId))

fun Navigator.navigateToExtensionPermissions(extensionId: String) = navigate(ExtensionPermissionsNavKey(extensionId = extensionId))

fun Navigator.navigateToExtensionPopup(extensionId: String, title: String) = navigate(ExtensionPopupNavKey(extensionId = extensionId, title = title))

fun Navigator.navigateToExtensionOptions(
    extensionId: String,
    title: String,
    optionsPageUrl: String,
) = navigate(
    ExtensionOptionsNavKey(
        extensionId = extensionId,
        title = title,
        optionsPageUrl = optionsPageUrl,
    ),
)
