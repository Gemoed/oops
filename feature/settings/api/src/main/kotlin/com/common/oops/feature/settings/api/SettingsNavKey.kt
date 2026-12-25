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
package com.common.oops.feature.settings.api

import androidx.navigation3.runtime.NavKey
import com.common.oops.core.navigation.Navigator
import kotlinx.serialization.Serializable

/**
 * Marker interface for all Settings destinations so [OopsApp] can layer Settings cleanly above the
 * persistent bottom bar without dismissing or sliding the bottom bar container out of view.
 */
sealed interface SettingsDestinationNavKey : NavKey

/**
 * Navigation 3 destination key for the root browser settings screen.
 */
@Serializable
data object SettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Search & address bar settings destination.
 */
@Serializable
data object SearchSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the search engine selection sub-page.
 */
@Serializable
data object SearchEngineSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Appearance (theme, display) settings destination.
 */
@Serializable
data object AppearanceSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Gestures & toolbar settings destination.
 */
@Serializable
data object GesturesSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Tabs & links settings destination.
 */
@Serializable
data object TabsAndLinksSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Privacy & security settings destination.
 */
@Serializable
data object PrivacySettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the tracking protection settings sub-page.
 */
@Serializable
data object TrackingProtectionSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the HTTPS-Only Mode settings sub-page.
 */
@Serializable
data object HttpsOnlySettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Data & storage settings destination.
 */
@Serializable
data object DataAndStorageSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the clear browsing data settings sub-page.
 */
@Serializable
data object ClearBrowsingDataSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the Data collection settings destination.
 */
@Serializable
data object DataCollectionSettingsNavKey : SettingsDestinationNavKey

/**
 * Navigation 3 destination key for the About & support settings destination.
 */
@Serializable
data object AboutSettingsNavKey : SettingsDestinationNavKey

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

/**
 * Navigates to the Data collection telemetry settings destination.
 */
fun Navigator.navigateToDataCollectionSettings() = navigate(DataCollectionSettingsNavKey)
