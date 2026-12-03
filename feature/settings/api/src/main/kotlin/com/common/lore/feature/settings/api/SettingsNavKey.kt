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
import com.common.lore.core.navigation.Navigator
import kotlinx.serialization.Serializable

/**
 * Marker interface for all Settings destinations so [LoreApp] can layer Settings cleanly above the
 * persistent bottom bar without dismissing or sliding the bottom bar container out of view.
 */
sealed interface SettingsDestinationNavKey : NavKey

/**
 * Navigation 3 destination key for the browser settings screen.
 */
@Serializable
data object SettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the search engine settings sub-page.
 */
@Serializable
data object SearchEngineSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the appearance settings sub-page.
 */
@Serializable
data object AppearanceSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Privacy & security settings hub sub-page.
 */
@Serializable
data object PrivacySecuritySettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Websites settings hub sub-page.
 */
@Serializable
data object WebsitesSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Tabs & browsing settings hub sub-page.
 */
@Serializable
data object TabsAndBrowsingSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the tracking protection settings sub-page.
 */
@Serializable
data object TrackingProtectionSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Cookie Banner Reduction settings sub-page.
 */
@Serializable
data object CookieBannerSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the blocked content details sub-page of a tracking protection level.
 */
@Serializable
data class TrackingProtectionInfoSettingsNavKey(
    val levelName: String,
) : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the auto-archive inactive tabs settings sub-page.
 */
@Serializable
data object AutoArchiveSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the archived tabs settings sub-page.
 */
@Serializable
data object ArchiveSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the clear browsing data settings sub-page.
 */
@Serializable
data object ClearBrowsingDataSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the search & address bar settings sub-page.
 */
@Serializable
data object SearchSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the custom app icon settings sub-page.
 */
@Serializable
data object AppIconSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the gestures settings sub-page.
 */
@Serializable
data object GesturesSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the HTTPS-Only Mode settings sub-page.
 */
@Serializable
data object HttpsOnlySettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the DNS over HTTPS settings sub-page.
 */
@Serializable
data object DohSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the global site permissions settings sub-page.
 */
@Serializable
data object SiteSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the autoplay policy settings sub-page.
 */
@Serializable
data object SiteAutoplaySettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for a single site permission detail settings sub-page.
 */
@Serializable
data class SitePermissionDetailNavKey(
    val permissionName: String,
) : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the open links in apps settings sub-page.
 */
@Serializable
data object OpenLinksInAppsSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for developer extension options.
 */
@Serializable
data object DeveloperOptionsSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for root on-device translation settings.
 */
@Serializable
data object TranslationSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for downloadable translation language models.
 */
@Serializable
data object TranslationLanguagesNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for never-translate sites management.
 */
@Serializable
data object TranslationNeverSitesNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the help and settings sub-page.
 */
@Serializable
data object HelpAndSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the open source licenses sub-page.
 */
@Serializable
data object OpenSourceLicensesNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for a single open source library license detail page.
 */
@Serializable
data class OpenSourceLicenseDetailNavKey(
    val libraryUniqueId: String,
) : SettingsDestinationNavKey

/**
 * Navigates to the root browser settings destination.
 */
fun Navigator.navigateToSettings() = navigate(SettingsNavKey)
