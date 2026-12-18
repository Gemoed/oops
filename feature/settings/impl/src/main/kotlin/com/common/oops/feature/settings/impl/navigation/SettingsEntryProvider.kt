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
package com.common.oops.feature.settings.impl.navigation

import androidx.annotation.RawRes
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.feature.settings.api.AboutSettingsNavKey
import com.common.oops.feature.settings.api.AddressBarSettingsNavKey
import com.common.oops.feature.settings.api.AppLinksConfig
import com.common.oops.feature.settings.api.AppearanceSettingsNavKey
import com.common.oops.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.oops.feature.settings.api.CookieBannerSettingsNavKey
import com.common.oops.feature.settings.api.GlobalSiteSettingsNavKey
import com.common.oops.feature.settings.api.HttpsOnlySettingsNavKey
import com.common.oops.feature.settings.api.OpenLinksInAppsSettingsNavKey
import com.common.oops.feature.settings.api.OpenSourceLicenseDetailNavKey
import com.common.oops.feature.settings.api.OpenSourceLicensesNavKey
import com.common.oops.feature.settings.api.PrivacySettingsNavKey
import com.common.oops.feature.settings.api.SearchEngineSettingsNavKey
import com.common.oops.feature.settings.api.SearchSettingsNavKey
import com.common.oops.feature.settings.api.SecureConnectionsSettingsNavKey
import com.common.oops.feature.settings.api.SettingsNavKey
import com.common.oops.feature.settings.api.TabsAndLinksSettingsNavKey
import com.common.oops.feature.settings.api.TrackingProtectionInfoSettingsNavKey
import com.common.oops.feature.settings.api.TrackingProtectionSettingsNavKey
import com.common.oops.feature.settings.impl.about.AboutSettingsRoute
import com.common.oops.feature.settings.impl.about.OpenSourceLicenseDetailRoute
import com.common.oops.feature.settings.impl.about.OpenSourceLicensesRoute
import com.common.oops.feature.settings.impl.addressbar.AddressBarSettingsRoute
import com.common.oops.feature.settings.impl.appearance.AppearanceSettingsRoute
import com.common.oops.feature.settings.impl.connections.HttpsOnlySettingsRoute
import com.common.oops.feature.settings.impl.connections.SecureConnectionsSettingsRoute
import com.common.oops.feature.settings.impl.privacy.ClearBrowsingDataSettingsRoute
import com.common.oops.feature.settings.impl.privacy.CookieBannerSettingsRoute
import com.common.oops.feature.settings.impl.privacy.PrivacySettingsRoute
import com.common.oops.feature.settings.impl.privacy.TrackingProtectionInfoSettingsRoute
import com.common.oops.feature.settings.impl.privacy.TrackingProtectionSettingsRoute
import com.common.oops.feature.settings.impl.root.SettingsRoute
import com.common.oops.feature.settings.impl.search.SearchEngineSettingsRoute
import com.common.oops.feature.settings.impl.search.SearchSettingsRoute
import com.common.oops.feature.settings.impl.sitesettings.GlobalSiteSettingsRoute
import com.common.oops.feature.settings.impl.tabslinks.OpenLinksInAppsSettingsRoute
import com.common.oops.feature.settings.impl.tabslinks.TabsAndLinksSettingsRoute

/**
 * Registers the Settings root, 9 top-level destinations, and sub-pages in Navigation 3's
 * [EntryProviderScope]. Each destination owns its own scoped ViewModel and DataStore slice.
 */
fun EntryProviderScope<NavKey>.settingsEntries(
    onNavigateTo: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    appLinksConfig: AppLinksConfig,
    onOpenUrlInNewTab: (String) -> Unit = {},
    @RawRes aboutLibrariesResId: Int = 0,
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
) {
    entry<SettingsNavKey> {
        SettingsRoute(
            onNavigateTo = onNavigateTo,
            onNavigateBack = onNavigateBack,
            onShowSnackbar = onShowSnackbar,
        )
    }

    entry<SearchSettingsNavKey> {
        SearchSettingsRoute(
            onNavigateToSearchEngine = { onNavigateTo(SearchEngineSettingsNavKey) },
            onNavigateBack = onNavigateBack,
        )
    }

    entry<SearchEngineSettingsNavKey> {
        SearchEngineSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<AddressBarSettingsNavKey> {
        AddressBarSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<AppearanceSettingsNavKey> {
        AppearanceSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<PrivacySettingsNavKey> {
        PrivacySettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenTrackingProtection = { onNavigateTo(TrackingProtectionSettingsNavKey) },
            onOpenCookieBannerSettings = { onNavigateTo(CookieBannerSettingsNavKey) },
            onOpenClearBrowsingData = { onNavigateTo(ClearBrowsingDataSettingsNavKey) },
        )
    }

    entry<GlobalSiteSettingsNavKey> {
        GlobalSiteSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<TrackingProtectionSettingsNavKey> {
        TrackingProtectionSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenLevelInfo = { level ->
                onNavigateTo(TrackingProtectionInfoSettingsNavKey(level.name))
            },
        )
    }

    entry<TrackingProtectionInfoSettingsNavKey> { key ->
        val level = runCatching { TrackingProtectionLevel.valueOf(key.levelName) }
            .getOrDefault(TrackingProtectionLevel.STANDARD)
        TrackingProtectionInfoSettingsRoute(
            level = level,
            onNavigateBack = onNavigateBack,
        )
    }

    entry<CookieBannerSettingsNavKey> {
        CookieBannerSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<ClearBrowsingDataSettingsNavKey> {
        ClearBrowsingDataSettingsRoute(
            onNavigateBack = onNavigateBack,
            onShowSnackbar = onShowSnackbar,
        )
    }

    entry<SecureConnectionsSettingsNavKey> {
        SecureConnectionsSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenHttpsOnly = { onNavigateTo(HttpsOnlySettingsNavKey) },
        )
    }

    entry<HttpsOnlySettingsNavKey> {
        HttpsOnlySettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<TabsAndLinksSettingsNavKey> {
        TabsAndLinksSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenLinksInApps = { onNavigateTo(OpenLinksInAppsSettingsNavKey) },
        )
    }

    entry<OpenLinksInAppsSettingsNavKey> {
        OpenLinksInAppsSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<AboutSettingsNavKey> {
        AboutSettingsRoute(
            appLinksConfig = appLinksConfig,
            onNavigateBack = onNavigateBack,
            onOpenTermsAndPrivacy = onOpenUrlInNewTab,
            onOpenLicenses = { onNavigateTo(OpenSourceLicensesNavKey) },
            onShowSnackbar = onShowSnackbar,
        )
    }

    entry<OpenSourceLicensesNavKey> {
        OpenSourceLicensesRoute(
            aboutLibrariesResId = aboutLibrariesResId,
            onNavigateBack = onNavigateBack,
            onOpenLibrary = { libraryUniqueId ->
                onNavigateTo(OpenSourceLicenseDetailNavKey(libraryUniqueId))
            },
        )
    }

    entry<OpenSourceLicenseDetailNavKey> { key ->
        OpenSourceLicenseDetailRoute(
            aboutLibrariesResId = aboutLibrariesResId,
            libraryUniqueId = key.libraryUniqueId,
            onNavigateBack = onNavigateBack,
        )
    }
}
