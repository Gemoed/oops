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
package com.common.lore.feature.settings.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation 3 destination key for the browser settings screen.
 */
@Serializable
data object SettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the search engine settings sub-page.
 */
@Serializable
data object SearchEngineSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the appearance settings sub-page.
 */
@Serializable
data object AppearanceSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the tracking protection settings sub-page.
 */
@Serializable
data object TrackingProtectionSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the blocked content details sub-page of a tracking protection level.
 */
@Serializable
data class TrackingProtectionInfoSettingsNavKey(
    val levelName: String,
) : NavKey

/**
 * Navigation 3 destination key for the auto-archive inactive tabs settings sub-page.
 */
@Serializable
data object AutoArchiveSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the archived tabs settings sub-page.
 */
@Serializable
data object ArchiveSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the clear browsing data settings sub-page.
 */
@Serializable
data object ClearBrowsingDataSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the search & address bar settings sub-page.
 */
@Serializable
data object SearchSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the custom app icon settings sub-page.
 */
@Serializable
data object AppIconSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the gestures settings sub-page.
 */
@Serializable
data object GesturesSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the HTTPS-Only Mode settings sub-page.
 */
@Serializable
data object HttpsOnlySettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the DNS over HTTPS settings sub-page.
 */
@Serializable
data object DohSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the global site permissions settings sub-page.
 */
@Serializable
data object SiteSettingsNavKey : NavKey

/**
 * Navigation 3 destination key for the autoplay policy settings sub-page.
 */
@Serializable
data object SiteAutoplaySettingsNavKey : NavKey

/**
 * Navigation 3 destination key for a single site permission detail settings sub-page.
 */
@Serializable
data class SitePermissionDetailNavKey(
    val permissionName: String,
) : NavKey

/**
 * Navigation 3 destination key for the open links in apps settings sub-page.
 */
@Serializable
data object OpenLinksInAppsSettingsNavKey : NavKey
