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
import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.feature.settings.api.AppIconSettingsNavKey
import com.common.lore.feature.settings.api.AppearanceSettingsNavKey
import com.common.lore.feature.settings.api.ArchiveSettingsNavKey
import com.common.lore.feature.settings.api.AutoArchiveSettingsNavKey
import com.common.lore.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.lore.feature.settings.api.CookieBannerSettingsNavKey
import com.common.lore.feature.settings.api.DeveloperOptionsSettingsNavKey
import com.common.lore.feature.settings.api.DohSettingsNavKey
import com.common.lore.feature.settings.api.GesturesSettingsNavKey
import com.common.lore.feature.settings.api.HelpAndSettingsNavKey
import com.common.lore.feature.settings.api.HttpsOnlySettingsNavKey
import com.common.lore.feature.settings.api.OpenLinksInAppsSettingsNavKey
import com.common.lore.feature.settings.api.OpenSourceLicenseDetailNavKey
import com.common.lore.feature.settings.api.OpenSourceLicensesNavKey
import com.common.lore.feature.settings.api.PrivacySecuritySettingsNavKey
import com.common.lore.feature.settings.api.SearchEngineSettingsNavKey
import com.common.lore.feature.settings.api.SearchSettingsNavKey
import com.common.lore.feature.settings.api.SettingsNavKey
import com.common.lore.feature.settings.api.SiteAutoplaySettingsNavKey
import com.common.lore.feature.settings.api.SitePermissionDetailNavKey
import com.common.lore.feature.settings.api.SiteSettingsNavKey
import com.common.lore.feature.settings.api.TabsAndBrowsingSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionInfoSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionSettingsNavKey
import com.common.lore.feature.settings.api.TranslationLanguagesNavKey
import com.common.lore.feature.settings.api.TranslationNeverSitesNavKey
import com.common.lore.feature.settings.api.TranslationSettingsNavKey
import com.common.lore.feature.settings.api.WebsitesSettingsNavKey
import com.common.lore.feature.settings.impl.AppIconSettingsRoute
import com.common.lore.feature.settings.impl.AppearanceSettingsRoute
import com.common.lore.feature.settings.impl.ArchiveSettingsRoute
import com.common.lore.feature.settings.impl.AutoArchiveSettingsRoute
import com.common.lore.feature.settings.impl.ClearBrowsingDataSettingsRoute
import com.common.lore.feature.settings.impl.CookieBannerSettingsRoute
import com.common.lore.feature.settings.impl.DohSettingsRoute
import com.common.lore.feature.settings.impl.GesturesSettingsRoute
import com.common.lore.feature.settings.impl.HelpAndSettingsRoute
import com.common.lore.feature.settings.impl.HttpsOnlySettingsRoute
import com.common.lore.feature.settings.impl.OpenLinksInAppsSettingsRoute
import com.common.lore.feature.settings.impl.OpenSourceLicenseDetailRoute
import com.common.lore.feature.settings.impl.OpenSourceLicensesRoute
import com.common.lore.feature.settings.impl.PrivacySecuritySettingsRoute
import com.common.lore.feature.settings.impl.SearchEngineSettingsRoute
import com.common.lore.feature.settings.impl.SearchSettingsRoute
import com.common.lore.feature.settings.impl.SettingsRoute
import com.common.lore.feature.settings.impl.SettingsViewModel
import com.common.lore.feature.settings.impl.SiteAutoplaySettingsRoute
import com.common.lore.feature.settings.impl.SitePermissionDetailRoute
import com.common.lore.feature.settings.impl.SiteSettingsRoute
import com.common.lore.feature.settings.impl.TabsAndBrowsingSettingsRoute
import com.common.lore.feature.settings.impl.TrackingProtectionInfoSettingsRoute
import com.common.lore.feature.settings.impl.TrackingProtectionSettingsRoute
import com.common.lore.feature.settings.impl.TranslationLanguagesRoute
import com.common.lore.feature.settings.impl.TranslationNeverSitesRoute
import com.common.lore.feature.settings.impl.TranslationSettingsRoute
import com.common.lore.feature.settings.impl.TranslationSettingsViewModel
import com.common.lore.feature.settings.impl.WebsitesSettingsRoute
import com.common.lore.feature.settings.impl.developer.DeveloperOptionsRoute

@Composable
private fun rememberSharedTranslationViewModel(
    sharedViewModelStoreOwner: ViewModelStoreOwner?,
): TranslationSettingsViewModel = if (sharedViewModelStoreOwner != null) {
    hiltViewModel(viewModelStoreOwner = sharedViewModelStoreOwner)
} else {
    hiltViewModel()
}

@Composable
private fun rememberSharedSettingsViewModel(
    sharedViewModelStoreOwner: ViewModelStoreOwner?,
): SettingsViewModel = if (sharedViewModelStoreOwner != null) {
    hiltViewModel(viewModelStoreOwner = sharedViewModelStoreOwner)
} else {
    hiltViewModel()
}

/**
 * Registers the Settings root and sub-page destinations in Navigation 3's [EntryProviderScope].
 */
fun EntryProviderScope<NavKey>.settingsEntries(
    onNavigateTo: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit = {},
    @RawRes aboutLibrariesResId: Int = 0,
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
    sharedViewModelStoreOwner: ViewModelStoreOwner? = null,
) {
    entry<SettingsNavKey> {
        SettingsRoute(
            onNavigateTo = onNavigateTo,
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<SearchEngineSettingsNavKey> {
        SearchEngineSettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<SearchSettingsNavKey> {
        SearchSettingsRoute(
            onNavigateToSearchEngine = { onNavigateTo(SearchEngineSettingsNavKey) },
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<AppearanceSettingsNavKey> {
        AppearanceSettingsRoute(
            onNavigateBack = onNavigateBack,
            onNavigateToAppIcon = { onNavigateTo(AppIconSettingsNavKey) },
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<PrivacySecuritySettingsNavKey> {
        PrivacySecuritySettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenTrackingProtection = { onNavigateTo(TrackingProtectionSettingsNavKey) },
            onOpenCookieBannerSettings = { onNavigateTo(CookieBannerSettingsNavKey) },
            onOpenHttpsOnly = { onNavigateTo(HttpsOnlySettingsNavKey) },
            onOpenDoh = { onNavigateTo(DohSettingsNavKey) },
            onOpenClearBrowsingData = { onNavigateTo(ClearBrowsingDataSettingsNavKey) },
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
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
            settingsViewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
            translationViewModel = rememberSharedTranslationViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<TabsAndBrowsingSettingsNavKey> {
        TabsAndBrowsingSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenAutoArchive = { onNavigateTo(AutoArchiveSettingsNavKey) },
            onOpenLinksInApps = { onNavigateTo(OpenLinksInAppsSettingsNavKey) },
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<AppIconSettingsNavKey> {
        AppIconSettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<GesturesSettingsNavKey> {
        GesturesSettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<TrackingProtectionSettingsNavKey> {
        TrackingProtectionSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenLevelInfo = { level ->
                onNavigateTo(TrackingProtectionInfoSettingsNavKey(level.name))
            },
            onOpenCookieBannerSettings = { onNavigateTo(CookieBannerSettingsNavKey) },
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<CookieBannerSettingsNavKey> {
        CookieBannerSettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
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

    entry<HttpsOnlySettingsNavKey> {
        HttpsOnlySettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<DohSettingsNavKey> {
        DohSettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<SiteSettingsNavKey> {
        SiteSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenAutoplay = { onNavigateTo(SiteAutoplaySettingsNavKey) },
            onOpenPermission = { permission ->
                onNavigateTo(SitePermissionDetailNavKey(permission.name))
            },
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<SiteAutoplaySettingsNavKey> {
        SiteAutoplaySettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<SitePermissionDetailNavKey> { key ->
        val permission = runCatching { ConfigurableSitePermission.valueOf(key.permissionName) }
            .getOrDefault(ConfigurableSitePermission.CAMERA)
        SitePermissionDetailRoute(
            permission = permission,
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<AutoArchiveSettingsNavKey> {
        AutoArchiveSettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<ArchiveSettingsNavKey> {
        ArchiveSettingsRoute(
            onNavigateBack = onNavigateBack,
        )
    }

    entry<ClearBrowsingDataSettingsNavKey> {
        ClearBrowsingDataSettingsRoute(
            onNavigateBack = onNavigateBack,
            onShowSnackbar = onShowSnackbar,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<OpenLinksInAppsSettingsNavKey> {
        OpenLinksInAppsSettingsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<DeveloperOptionsSettingsNavKey> {
        DeveloperOptionsRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedSettingsViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<TranslationSettingsNavKey> {
        TranslationSettingsRoute(
            onNavigateBack = onNavigateBack,
            onOpenLanguages = { onNavigateTo(TranslationLanguagesNavKey) },
            onOpenNeverSites = { onNavigateTo(TranslationNeverSitesNavKey) },
            viewModel = rememberSharedTranslationViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<TranslationLanguagesNavKey> {
        TranslationLanguagesRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedTranslationViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<TranslationNeverSitesNavKey> {
        TranslationNeverSitesRoute(
            onNavigateBack = onNavigateBack,
            viewModel = rememberSharedTranslationViewModel(sharedViewModelStoreOwner),
        )
    }

    entry<HelpAndSettingsNavKey> {
        HelpAndSettingsRoute(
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
