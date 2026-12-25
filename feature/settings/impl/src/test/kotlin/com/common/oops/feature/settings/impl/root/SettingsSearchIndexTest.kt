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
package com.common.oops.feature.settings.impl.root

import com.common.oops.feature.settings.api.AppearanceSettingsNavKey
import com.common.oops.feature.settings.api.ClearBrowsingDataSettingsNavKey
import com.common.oops.feature.settings.api.DataAndStorageSettingsNavKey
import com.common.oops.feature.settings.api.GesturesSettingsNavKey
import com.common.oops.feature.settings.api.HttpsOnlySettingsNavKey
import com.common.oops.feature.settings.api.PrivacySettingsNavKey
import com.common.oops.feature.settings.api.SearchSettingsNavKey
import com.common.oops.feature.settings.api.TabsAndLinksSettingsNavKey
import com.common.oops.feature.settings.impl.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SettingsSearchIndexTest {

    private val testStrings: Map<Int, String> = mapOf(
        R.string.feature_settings_impl_default_browser to "Default browser",
        R.string.feature_settings_impl_default_browser_not_default to "Make Oops your default",
        R.string.feature_settings_impl_default_browser_not_default_subtitle to "Open links from other apps in Oops",
        R.string.feature_settings_impl_root_search_title to "Search & address bar",
        R.string.feature_settings_impl_root_search_subtitle to "Engine, suggestions, !bangs, and URLs",
        R.string.feature_settings_impl_default_search_engine to "Default search engine",
        R.string.feature_settings_impl_search_subsection_engine to "Search engine",
        R.string.feature_settings_impl_search_subsection_suggestions to "Suggestions",
        R.string.feature_settings_impl_search_subsection_shortcuts to "Shortcuts & typing",
        R.string.feature_settings_impl_show_search_suggestions to "Search suggestions",
        R.string.feature_settings_impl_show_search_suggestions_subtitle to "Show suggestions from your search engine",
        R.string.feature_settings_impl_show_recent_searches to "Recent searches",
        R.string.feature_settings_impl_show_recent_searches_subtitle to "Show your recent searches in the address bar",
        R.string.feature_settings_impl_search_browsing_history to "Search history",
        R.string.feature_settings_impl_search_browsing_history_subtitle to "Include visited pages in address bar suggestions",
        R.string.feature_settings_impl_show_clipboard_suggestions to "Clipboard suggestions",
        R.string.feature_settings_impl_show_clipboard_suggestions_subtitle to "Suggest copied links when you tap the address bar",
        R.string.feature_settings_impl_enable_bangs to "Enable !bangs",
        R.string.feature_settings_impl_enable_bangs_subtitle to "Use !w, !yt, and AI shortcuts in the address bar",
        R.string.feature_settings_impl_autocomplete_urls to "Autocomplete URLs",
        R.string.feature_settings_impl_autocomplete_urls_subtitle to "Finish matching site addresses as you type",
        R.string.feature_settings_impl_auto_open_keyboard to "Auto-open keyboard",
        R.string.feature_settings_impl_auto_open_keyboard_subtitle to "Open the address bar and keyboard on launch",
        R.string.feature_settings_impl_root_appearance_title to "Appearance",
        R.string.feature_settings_impl_root_appearance_subtitle to "Theme, display, and dark sites",
        R.string.feature_settings_impl_root_gestures_title to "Gestures & toolbar",
        R.string.feature_settings_impl_root_gestures_subtitle to "Pull to refresh, hide bar, and swipe tabs",
        R.string.feature_settings_impl_appearance_subsection_display to "Display",
        R.string.feature_settings_impl_appearance_subsection_gestures to "Gestures & toolbar",
        R.string.feature_settings_impl_theme_mode to "Theme",
        R.string.feature_settings_impl_theme_system_subtitle to "Follow your device's dark theme setting",
        R.string.feature_settings_impl_dynamic_color to "Dynamic colors",
        R.string.feature_settings_impl_dynamic_color_subtitle to "Pull accent colors from your wallpaper",
        R.string.feature_settings_impl_global_site_settings_force_dark_title to "Force dark mode for websites",
        R.string.feature_settings_impl_global_site_settings_force_dark_subtitle to "Apply dark mode to sites that don't support it",
        R.string.feature_settings_impl_pull_to_refresh to "Pull to refresh",
        R.string.feature_settings_impl_pull_to_refresh_subtitle to "Pull down at the top of a page to reload",
        R.string.feature_settings_impl_scroll_to_hide_toolbar to "Scroll to hide toolbar",
        R.string.feature_settings_impl_scroll_to_hide_toolbar_subtitle to "Hide the bottom bar when scrolling down",
        R.string.feature_settings_impl_swipe_address_bar to "Swipe address bar to switch tabs",
        R.string.feature_settings_impl_swipe_address_bar_subtitle to "Swipe sideways on the bottom bar to move between tabs",
        R.string.feature_settings_impl_root_privacy_title to "Privacy & security",
        R.string.feature_settings_impl_root_privacy_subtitle to "Ad blocking, trackers, cookies, and HTTPS",
        R.string.feature_settings_impl_privacy_subsection_tracking to "Protections",
        R.string.feature_settings_impl_privacy_subsection_preferences to "Cookies & privacy",
        R.string.feature_settings_impl_global_site_settings_block_ads_title to "Block ads and trackers",
        R.string.feature_settings_impl_global_site_settings_block_ads_subtitle to "Block ads and trackers by default with uBlock Origin",
        R.string.feature_settings_impl_tracking_protection to "Tracking Protection",
        R.string.feature_settings_impl_tracking_protection_subtitle to "Block known trackers while you browse",
        R.string.feature_settings_impl_https_only_mode to "HTTPS-Only Mode",
        R.string.feature_settings_impl_https_only_mode_subtitle to "Try HTTPS before loading an unencrypted page",
        R.string.feature_settings_impl_cookie_banner_title to "Cookie banners",
        R.string.feature_settings_impl_cookie_banner_subtitle to "Handle cookie consent banners automatically",
        R.string.feature_settings_impl_gpc_title to "Tell sites not to sell or share your data",
        R.string.feature_settings_impl_gpc_subtitle to "Send a Global Privacy Control signal to websites",
        R.string.feature_settings_impl_block_private_screenshots to "Block screenshots in Private Browsing",
        R.string.feature_settings_impl_block_private_screenshots_subtitle to "Hide Private tabs from screenshots, recordings, and the app switcher",
        R.string.feature_settings_impl_root_tabs_title to "Tabs & links",
        R.string.feature_settings_impl_root_tabs_subtitle to "Auto-archive tabs and open links in apps",
        R.string.feature_settings_impl_tabs_links_page_subtitle to "Tab archiving and external app links",
        R.string.feature_settings_impl_auto_archive to "Archive inactive tabs",
        R.string.feature_settings_impl_auto_archive_subtitle to "Automatically move inactive tabs to the archive",
        R.string.feature_settings_impl_open_links_in_apps to "Open links in apps",
        R.string.feature_settings_impl_open_links_subtitle to "Control how links for installed apps open",
        R.string.feature_settings_impl_root_data_storage_title to "Data & storage",
        R.string.feature_settings_impl_root_data_storage_subtitle to "Clear browsing data and downloaded files",
        R.string.feature_settings_impl_clear_browsing_data to "Clear browsing data",
        R.string.feature_settings_impl_clear_browsing_data_subtitle to "Delete history, cookies, cache, and site data",
        R.string.feature_settings_impl_delete_downloads_title to "Delete files from device",
        R.string.feature_settings_impl_delete_downloads_subtitle to "Also delete the saved file when removing a download from the list",
        R.string.feature_settings_impl_help_and_settings to "About & support",
        R.string.feature_settings_impl_help_and_settings_subtitle to "Feedback, legal info, and app details",
        R.string.feature_settings_impl_about_support_section to "Support",
        R.string.feature_settings_impl_about_legal_section to "Legal & licenses",
        R.string.feature_settings_impl_about_app_info_section to "App details",
        R.string.feature_settings_impl_help_contact_team to "Send feedback",
        R.string.feature_settings_impl_help_contact_team_subtitle to "Open your email app to report a bug or share feedback",
        R.string.feature_settings_impl_help_terms_privacy to "Terms and privacy policy",
        R.string.feature_settings_impl_help_terms_privacy_subtitle to "Read the terms of service and privacy policy",
        R.string.feature_settings_impl_help_open_source_licenses to "Open source licenses",
        R.string.feature_settings_impl_help_open_source_licenses_subtitle to "Third-party libraries and license notices",
        R.string.feature_settings_impl_help_app_info to "App info",
    )

    private val resolver: (Int) -> String = { resId -> testStrings[resId].orEmpty() }

    @Test
    fun blankAndWhitespaceQueriesReturnEmptyPrompt() {
        val context = SettingsAvailabilityContext(supportsDynamicColor = true)

        assertThat(SettingsSearchIndex.search("", context, resolver))
            .isEqualTo(SettingsSearchUiState.EmptyPrompt)
        assertThat(SettingsSearchIndex.search("   \t ", context, resolver))
            .isEqualTo(SettingsSearchUiState.EmptyPrompt)
    }

    @Test
    fun reorganizedSettingsAreDiscoverableUnderNewSectionsAndOldNames() {
        val context = SettingsAvailabilityContext(supportsDynamicColor = true)

        // HTTPS-Only Mode now lives under Privacy & security
        val httpsItems = (SettingsSearchIndex.search("  HtTpS ", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val httpsEntry = httpsItems.first { it.id == "privacy.https_only" }
        assertThat(httpsEntry.section).isEqualTo(SettingsRootSection.PRIVACY)
        assertThat(httpsEntry.action).isEqualTo(SettingsSearchAction.Navigate(HttpsOnlySettingsNavKey))

        // Block ads (uBlock Origin) now lives under Privacy & security
        val adBlockItems = (SettingsSearchIndex.search("ublock", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val adBlockEntry = adBlockItems.first { it.id == "privacy.block_ads" }
        assertThat(adBlockEntry.section).isEqualTo(SettingsRootSection.PRIVACY)
        assertThat(adBlockEntry.action).isEqualTo(SettingsSearchAction.Navigate(PrivacySettingsNavKey))

        // Force dark mode now lives under Customize
        val forceDarkItems = (SettingsSearchIndex.search("force dark", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val forceDarkEntry = forceDarkItems.first { it.id == "appearance.force_dark_theme" }
        assertThat(forceDarkEntry.section).isEqualTo(SettingsRootSection.APPEARANCE_BEHAVIOR)
        assertThat(forceDarkEntry.action).isEqualTo(SettingsSearchAction.Navigate(AppearanceSettingsNavKey))

        // Auto-archive tabs is restored under Tabs & links
        val archiveItems = (SettingsSearchIndex.search("auto-archive", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val archiveEntry = archiveItems.first { it.id == "tabs_links.auto_archive" }
        assertThat(archiveEntry.section).isEqualTo(SettingsRootSection.TABS_LINKS)
        assertThat(archiveEntry.action).isEqualTo(SettingsSearchAction.Navigate(TabsAndLinksSettingsNavKey))

        // Clear browsing data and delete downloads now live under Data & storage
        val clearDataItems = (SettingsSearchIndex.search("clear browsing", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val clearDataEntry = clearDataItems.first { it.id == "data_storage.clear_browsing_data" }
        assertThat(clearDataEntry.section).isEqualTo(SettingsRootSection.DATA_STORAGE)
        assertThat(clearDataEntry.action).isEqualTo(SettingsSearchAction.Navigate(ClearBrowsingDataSettingsNavKey))

        val deleteDownloadItems = (SettingsSearchIndex.search("downloads", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val deleteDownloadEntry = deleteDownloadItems.first { it.id == "data_storage.delete_downloads" }
        assertThat(deleteDownloadEntry.section).isEqualTo(SettingsRootSection.DATA_STORAGE)
        assertThat(deleteDownloadEntry.action).isEqualTo(SettingsSearchAction.Navigate(DataAndStorageSettingsNavKey))

        // Gestures & toolbar is now its own root section
        val swipeItems = (SettingsSearchIndex.search("swipe tabs", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val swipeEntry = swipeItems.first { it.id == "gestures.swipe_address_bar" }
        assertThat(swipeEntry.section).isEqualTo(SettingsRootSection.GESTURES)
        assertThat(swipeEntry.action).isEqualTo(SettingsSearchAction.Navigate(GesturesSettingsNavKey))

        // Cookie banners now live as a direct toggle on Privacy & security
        val cookieBannerItems = (SettingsSearchIndex.search("cookie banner", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val cookieBannerEntry = cookieBannerItems.first { it.id == "privacy.cookie_banner" }
        assertThat(cookieBannerEntry.section).isEqualTo(SettingsRootSection.PRIVACY)
        assertThat(cookieBannerEntry.action).isEqualTo(SettingsSearchAction.Navigate(PrivacySettingsNavKey))

        // Address bar controls now live under Search & address bar
        val clipboardItems = (SettingsSearchIndex.search("clipboard", context, resolver) as SettingsSearchUiState.Results)
            .groups
            .flatMap { it.items }
        val clipboardEntry = clipboardItems.first { it.id == "search.clipboard" }
        assertThat(clipboardEntry.section).isEqualTo(SettingsRootSection.SEARCH)
        assertThat(clipboardEntry.action).isEqualTo(SettingsSearchAction.Navigate(SearchSettingsNavKey))
    }

    @Test
    fun dynamicColorEntryIsFilteredWhenDeviceDoesNotSupportDynamicColor() {
        val unsupported = SettingsAvailabilityContext(supportsDynamicColor = false)
        val supported = SettingsAvailabilityContext(supportsDynamicColor = true)

        assertThat(SettingsSearchIndex.search("dynamic", unsupported, resolver))
            .isEqualTo(SettingsSearchUiState.NoResults)

        val supportedResult = SettingsSearchIndex.search("dynamic", supported, resolver)
        assertThat(supportedResult).isInstanceOf(SettingsSearchUiState.Results::class.java)
        val ids = (supportedResult as SettingsSearchUiState.Results).groups.flatMap { it.items }.map { it.id }
        assertThat(ids).containsExactly("appearance.dynamic_color")
    }

    @Test
    fun unmatchedQueryReturnsNoResults() {
        val context = SettingsAvailabilityContext(supportsDynamicColor = true)
        assertThat(SettingsSearchIndex.search("zzzz", context, resolver))
            .isEqualTo(SettingsSearchUiState.NoResults)
    }

    @Test
    fun removedCapabilitiesReturnNoResults() {
        val context = SettingsAvailabilityContext(supportsDynamicColor = true)

        listOf("DNS", "DoH", "app icon").forEach { query ->
            assertThat(SettingsSearchIndex.search(query, context, resolver))
                .isEqualTo(SettingsSearchUiState.NoResults)
        }
    }

    @Test
    fun settingsSubtitleCopyMatchesReorganizedCapabilities() {
        val advertisedCopyResIds = listOf(
            R.string.feature_settings_impl_root_appearance_subtitle,
            R.string.feature_settings_impl_root_privacy_subtitle,
            R.string.feature_settings_impl_root_tabs_subtitle,
            R.string.feature_settings_impl_tabs_links_page_subtitle,
            R.string.feature_settings_impl_root_data_storage_subtitle,
            R.string.feature_settings_impl_help_contact_team_subtitle,
        )
        val combinedCopy = advertisedCopyResIds
            .map { resolver(it) }
            .joinToString(separator = " ")
            .lowercase()

        assertThat(combinedCopy).doesNotContain("dns")
        assertThat(combinedCopy).doesNotContain("doh")
        assertThat(combinedCopy).doesNotContain("app icon")
        assertThat(combinedCopy).contains("archive")
        assertThat(combinedCopy).contains("https")
        assertThat(combinedCopy).contains("ad blocking")
        assertThat(resolver(R.string.feature_settings_impl_help_contact_team_subtitle))
            .contains("email app")
    }

    @Test
    fun prepareResolvesStringsOnceAndSupportsMultiQueryFiltering() {
        var lookupCount = 0
        val countingResolver: (Int) -> String = { resId ->
            lookupCount++
            testStrings[resId].orEmpty()
        }
        val prepared = SettingsSearchIndex.prepare(
            availability = SettingsAvailabilityContext(supportsDynamicColor = true),
            resolveString = countingResolver,
        )

        assertThat(prepared.entries).hasSize(SettingsSearchIndex.entries.size)
        val lookupsDuringPrepare = lookupCount
        assertThat(lookupsDuringPrepare).isGreaterThan(0)

        val queries = listOf("  HtTpS ", "global privacy", "dynamic", "auto-archive", "zzzz", "")
        queries.forEach { query ->
            val result = SettingsSearchIndex.search(query, prepared)
            if (query.isBlank()) {
                assertThat(result).isEqualTo(SettingsSearchUiState.EmptyPrompt)
            } else if (query == "zzzz") {
                assertThat(result).isEqualTo(SettingsSearchUiState.NoResults)
            } else {
                assertThat(result).isInstanceOf(SettingsSearchUiState.Results::class.java)
            }
        }
        assertThat(lookupCount).isEqualTo(lookupsDuringPrepare)
    }

    @Test
    fun preparedIndexRespectsUpdatedLocalizedStrings() {
        val localizedResolver: (Int) -> String = { resId ->
            if (resId == R.string.feature_settings_impl_https_only_mode) {
                "Modo solo HTTPS"
            } else {
                testStrings[resId].orEmpty()
            }
        }
        val prepared = SettingsSearchIndex.prepare(
            availability = SettingsAvailabilityContext(supportsDynamicColor = true),
            resolveString = localizedResolver,
        )

        val result = SettingsSearchIndex.search("solo", prepared)
        assertThat(result).isInstanceOf(SettingsSearchUiState.Results::class.java)
        val ids = (result as SettingsSearchUiState.Results).groups.flatMap { it.items }.map { it.id }
        assertThat(ids).containsExactly("privacy.https_only")
    }
}
