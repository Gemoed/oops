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
package com.common.lore.feature.settings.impl.navigation

import androidx.annotation.RawRes
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.feature.settings.api.AboutSettingsNavKey
import com.common.lore.feature.settings.api.AddressBarSettingsNavKey
import com.common.lore.feature.settings.api.AppIconSettingsNavKey
import com.common.lore.feature.settings.api.AppearanceSettingsNavKey
import com.common.lore.feature.settings.api.AutoArchiveSettingsNavKey
import com.common.lore.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.lore.feature.settings.api.CookieBannerSettingsNavKey
import com.common.lore.feature.settings.api.DeveloperOptionsSettingsNavKey
import com.common.lore.feature.settings.api.DohSettingsNavKey
import com.common.lore.feature.settings.api.HttpsOnlySettingsNavKey
import com.common.lore.feature.settings.api.OpenLinksInAppsSettingsNavKey
import com.common.lore.feature.settings.api.OpenSourceLicenseDetailNavKey
import com.common.lore.feature.settings.api.OpenSourceLicensesNavKey
import com.common.lore.feature.settings.api.PrivacySettingsNavKey
import com.common.lore.feature.settings.api.SearchEngineSettingsNavKey
import com.common.lore.feature.settings.api.SearchSettingsNavKey
import com.common.lore.feature.settings.api.SecureConnectionsSettingsNavKey
import com.common.lore.feature.settings.api.SettingsNavKey
import com.common.lore.feature.settings.api.SiteAutoplaySettingsNavKey
import com.common.lore.feature.settings.api.SitePermissionDetailNavKey
import com.common.lore.feature.settings.api.TabsAndLinksSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionInfoSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionSettingsNavKey
import com.common.lore.feature.settings.api.TranslationLanguagesNavKey
import com.common.lore.feature.settings.api.TranslationNeverSitesNavKey
import com.common.lore.feature.settings.api.WebsitesSettingsNavKey
import com.common.lore.feature.settings.impl.about.AboutSettingsRoute
import com.common.lore.feature.settings.impl.about.OpenSourceLicenseDetailRoute
import com.common.lore.feature.settings.impl.about.OpenSourceLicensesRoute
import com.common.lore.feature.settings.impl.addressbar.AddressBarSettingsRoute
import com.common.lore.feature.settings.impl.appearance.AppIconSettingsRoute
import com.common.lore.feature.settings.impl.appearance.AppearanceSettingsRoute
import com.common.lore.feature.settings.impl.connections.DohSettingsRoute
import com.common.lore.feature.settings.impl.connections.HttpsOnlySettingsRoute
import com.common.lore.feature.settings.impl.connections.SecureConnectionsSettingsRoute
import com.common.lore.feature.settings.impl.developer.DeveloperOptionsRoute
import com.common.lore.feature.settings.impl.privacy.ClearBrowsingDataSettingsRoute
import com.common.lore.feature.settings.impl.privacy.CookieBannerSettingsRoute
import com.common.lore.feature.settings.impl.privacy.PrivacySettingsRoute
import com.common.lore.feature.settings.impl.privacy.TrackingProtectionInfoSettingsRoute
import com.common.lore.feature.settings.impl.privacy.TrackingProtectionSettingsRoute
import com.common.lore.feature.settings.impl.root.SettingsRoute
import com.common.lore.feature.settings.impl.search.SearchEngineSettingsRoute
import com.common.lore.feature.settings.impl.search.SearchSettingsRoute
import com.common.lore.feature.settings.impl.tabslinks.AutoArchiveSettingsRoute
import com.common.lore.feature.settings.impl.tabslinks.OpenLinksInAppsSettingsRoute
import com.common.lore.feature.settings.impl.tabslinks.TabsAndLinksSettingsRoute
import com.common.lore.feature.settings.impl.websites.SiteAutoplaySettingsRoute
import com.common.lore.feature.settings.impl.websites.SitePermissionDetailRoute
import com.common.lore.feature.settings.impl.websites.TranslationLanguagesRoute
import com.common.lore.feature.settings.impl.websites.TranslationNeverSitesRoute
import com.common.lore.feature.settings.impl.websites.WebsitesSettingsRoute

/**
 * Registers the Settings root, 9 top-level destinations, and sub-pages in Navigation 3's
 * [EntryProviderScope]. Each destination owns its own scoped ViewModel and DataStore slice.
 */
fun EntryProviderScope<NavKey>.settingsEntries(
    onNavigateTo: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit = {},
    @RawRes aboutLibrariesResId: Int = 0,
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
) {
    entry<SettingsNavKey> {
        SettingsRoute(
            onNavigateTo = onNavigateTo,
            onNavigateBack = onNavigateBack,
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
            onNavigateToAppIcon = { onNavigateTo(AppIconSettingsNavKey) },
        )
    }

    entry<AppIconSettingsNavKey> {
        AppIconSettingsRoute(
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
            onOpenDoh = { onNavigateTo(DohSettingsNavKey) },
        )
    }

    entry<HttpsOnlySettingsNavKey> {
        HttpsOnlySettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<DohSettingsNavKey> {
        DohSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<WebsitesSettingsNavKey> {
        WebsitesSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenAutoplay = { onNavigateTo(SiteAutoplaySettingsNavKey) },
            onOpenPermission = { permission ->
                onNavigateTo(SitePermissionDetailNavKey(permission.name))
            },
            onOpenTranslationLanguages = { onNavigateTo(TranslationLanguagesNavKey) },
            onOpenTranslationNeverSites = { onNavigateTo(TranslationNeverSitesNavKey) },
        )
    }

    entry<SiteAutoplaySettingsNavKey> {
        SiteAutoplaySettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<SitePermissionDetailNavKey> { key ->
        val permission = runCatching { ConfigurableSitePermission.valueOf(key.permissionName) }
            .getOrDefault(ConfigurableSitePermission.CAMERA)
        SitePermissionDetailRoute(
            permission = permission,
            onNavigateBack = onNavigateBack,
        )
    }

    entry<TranslationLanguagesNavKey> {
        TranslationLanguagesRoute(
            onNavigateBack = onNavigateBack,
            onShowSnackbar = onShowSnackbar,
        )
    }

    entry<TranslationNeverSitesNavKey> {
        TranslationNeverSitesRoute(
            onNavigateBack = onNavigateBack,
            onShowSnackbar = onShowSnackbar,
        )
    }

    entry<TabsAndLinksSettingsNavKey> {
        TabsAndLinksSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenAutoArchive = { onNavigateTo(AutoArchiveSettingsNavKey) },
            onOpenLinksInApps = { onNavigateTo(OpenLinksInAppsSettingsNavKey) },
        )
    }

    entry<AutoArchiveSettingsNavKey> {
        AutoArchiveSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<OpenLinksInAppsSettingsNavKey> {
        OpenLinksInAppsSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<DeveloperOptionsSettingsNavKey> {
        DeveloperOptionsRoute(
            onNavigateBack = onNavigateBack,
            onShowSnackbar = onShowSnackbar,
        )
    }

    entry<AboutSettingsNavKey> {
        AboutSettingsRoute(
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
