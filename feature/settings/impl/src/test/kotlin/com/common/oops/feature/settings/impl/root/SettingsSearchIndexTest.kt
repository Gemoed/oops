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

import com.common.oops.feature.settings.api.GlobalSiteSettingsNavKey
import com.common.oops.feature.settings.api.HttpsOnlySettingsNavKey
import com.common.oops.feature.settings.impl.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SettingsSearchIndexTest {

    private val testStrings: Map<Int, String> = mapOf(
        R.string.feature_settings_impl_default_browser to "Default browser",
        R.string.feature_settings_impl_default_browser_not_default to "Set as default browser",
        R.string.feature_settings_impl_default_browser_not_default_subtitle to "Make Oops your default browser for links and searches",
        R.string.feature_settings_impl_root_search_title to "Search",
        R.string.feature_settings_impl_root_search_subtitle to "Search engine, suggestions, !bangs",
        R.string.feature_settings_impl_default_search_engine to "Default search engine",
        R.string.feature_settings_impl_search_subsection_engine to "Search engine",
        R.string.feature_settings_impl_show_search_suggestions to "Show search suggestions",
        R.string.feature_settings_impl_show_search_suggestions_subtitle to "Show suggestions from your selected search engine",
        R.string.feature_settings_impl_show_recent_searches to "Show recent searches",
        R.string.feature_settings_impl_show_recent_searches_subtitle to "Display your recent searches in the address bar",
        R.string.feature_settings_impl_enable_bangs to "Enable !bangs",
        R.string.feature_settings_impl_enable_bangs_subtitle to "Use !w, !yt, and AI shortcuts from the address bar",
        R.string.feature_settings_impl_root_address_bar_title to "Address bar",
        R.string.feature_settings_impl_root_address_bar_subtitle to "History, bookmarks, clipboard, URL autocomplete",
        R.string.feature_settings_impl_search_browsing_history to "Search browsing history",
        R.string.feature_settings_impl_search_browsing_history_subtitle to "Include visited pages in address bar suggestions",
        R.string.feature_settings_impl_search_bookmarks to "Search bookmarks",
        R.string.feature_settings_impl_search_bookmarks_subtitle to "Include bookmarks in address bar suggestions",
        R.string.feature_settings_impl_show_clipboard_suggestions to "Show clipboard suggestions",
        R.string.feature_settings_impl_show_clipboard_suggestions_subtitle to "Suggest copied links when you open the address bar",
        R.string.feature_settings_impl_autocomplete_urls to "Autocomplete URLs",
        R.string.feature_settings_impl_autocomplete_urls_subtitle to "Complete matching website addresses as you type",
        R.string.feature_settings_impl_auto_open_keyboard to "Auto-open keyboard",
        R.string.feature_settings_impl_auto_open_keyboard_subtitle to "Open the address bar and keyboard when Oops starts",
        R.string.feature_settings_impl_root_appearance_title to "Appearance & behavior",
        R.string.feature_settings_impl_root_appearance_subtitle to "Theme, gestures, toolbar",
        R.string.feature_settings_impl_theme_mode to "Theme",
        R.string.feature_settings_impl_theme_system_subtitle to "Follow your device's dark theme setting",
        R.string.feature_settings_impl_dynamic_color to "Dynamic colors",
        R.string.feature_settings_impl_dynamic_color_subtitle to "Use colors based on your wallpaper",
        R.string.feature_settings_impl_pull_to_refresh to "Pull to refresh",
        R.string.feature_settings_impl_pull_to_refresh_subtitle to "Pull down from the top of a page to reload",
        R.string.feature_settings_impl_scroll_to_hide_toolbar to "Scroll to hide toolbar",
        R.string.feature_settings_impl_scroll_to_hide_toolbar_subtitle to "Hide the bottom bar while scrolling down",
        R.string.feature_settings_impl_swipe_address_bar to "Swipe address bar sideways to switch tabs",
        R.string.feature_settings_impl_swipe_address_bar_subtitle to "Swipe left or right on the bottom bar to switch tabs",
        R.string.feature_settings_impl_root_privacy_title to "Privacy",
        R.string.feature_settings_impl_root_privacy_subtitle to "Tracking protection, cookies, browsing data",
        R.string.feature_settings_impl_tracking_protection to "Tracking protection",
        R.string.feature_settings_impl_tracking_protection_subtitle to "Block known trackers as you browse",
        R.string.feature_settings_impl_gpc_title to "Ask websites not to sell or share your data",
        R.string.feature_settings_impl_gpc_subtitle to "Send a Global Privacy Control signal to websites",
        R.string.feature_settings_impl_cookie_banner_title to "Cookie banner handling",
        R.string.feature_settings_impl_cookie_banner_subtitle to "Automatically handle cookie consent banners",
        R.string.feature_settings_impl_block_private_screenshots to "Block screenshots in Private Browsing",
        R.string.feature_settings_impl_block_private_screenshots_subtitle to "Hide private tabs in screenshots, screen recordings, and the app switcher",
        R.string.feature_settings_impl_clear_browsing_data to "Clear browsing data",
        R.string.feature_settings_impl_clear_browsing_data_subtitle to "Delete history, cookies, cache, and site data",
        R.string.feature_settings_impl_root_global_site_settings_title to "Global Site Settings",
        R.string.feature_settings_impl_root_global_site_settings_subtitle to "Ad blocking and forced dark theme",
        R.string.feature_settings_impl_global_site_settings_block_ads_title to "Block ads and trackers",
        R.string.feature_settings_impl_global_site_settings_block_ads_subtitle to "Block ads and trackers across websites by default with uBlock Origin",
        R.string.feature_settings_impl_global_site_settings_force_dark_title to "Force Dark Theme",
        R.string.feature_settings_impl_global_site_settings_force_dark_subtitle to "Apply dark theme to websites that do not natively support dark mode",
        R.string.feature_settings_impl_root_connections_title to "Secure connections",
        R.string.feature_settings_impl_root_connections_subtitle to "HTTPS-Only Mode",
        R.string.feature_settings_impl_https_only_mode to "HTTPS-Only Mode",
        R.string.feature_settings_impl_https_only_mode_subtitle to "Try HTTPS before using an unencrypted connection",
        R.string.feature_settings_impl_root_websites_title to "Websites",
        R.string.feature_settings_impl_root_websites_subtitle to "Permissions, autoplay, page translation",
        R.string.feature_settings_impl_translations_offer_popup to "Offer to translate pages",
        R.string.feature_settings_impl_translations_offer_popup_subtitle to "Suggest translation for pages in other languages",
        R.string.feature_settings_impl_translations_languages_title to "Language packs",
        R.string.feature_settings_impl_translations_languages_subtitle to "Manage downloaded language packs for offline translation",
        R.string.feature_settings_impl_translations_never_sites_title to "Never translate these sites",
        R.string.feature_settings_impl_translations_never_sites_subtitle to "Manage sites excluded from translation",
        R.string.feature_settings_impl_root_tabs_title to "Tabs & links",
        R.string.feature_settings_impl_root_tabs_subtitle to "Open links in apps",
        R.string.feature_settings_impl_open_links_in_apps to "Open links in apps",
        R.string.feature_settings_impl_open_links_subtitle to "Choose how links for installed apps are handled",
        R.string.feature_settings_impl_root_advanced_title to "Advanced",
        R.string.feature_settings_impl_developer_options to "Developer options",
        R.string.feature_settings_impl_developer_options_subtitle to "Install local extensions and use custom collections",
        R.string.feature_settings_impl_help_and_settings to "About & support",
        R.string.feature_settings_impl_help_and_settings_subtitle to "Feedback, legal information, app details",
        R.string.feature_settings_impl_help_contact_team to "Send feedback",
        R.string.feature_settings_impl_help_contact_team_subtitle to "Open your email app to send feedback or report an issue",
        R.string.feature_settings_impl_help_terms_privacy to "Terms and privacy policy",
        R.string.feature_settings_impl_help_terms_privacy_subtitle to "Read our terms of service and privacy policy",
        R.string.feature_settings_impl_help_open_source_licenses to "Open source licenses",
        R.string.feature_settings_impl_help_open_source_licenses_subtitle to "View third-party libraries and license notices",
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
    fun partialAndMultiTokenQueriesMatchCaseInsensitivelyAndGroupBySection() {
        val context = SettingsAvailabilityContext(supportsDynamicColor = true)

        val httpsState = SettingsSearchIndex.search("  HtTpS ", context, resolver)
        assertThat(httpsState).isInstanceOf(SettingsSearchUiState.Results::class.java)
        val httpsItems = (httpsState as SettingsSearchUiState.Results).groups.flatMap { it.items }
        assertThat(httpsItems.map { it.id }).contains("connections.https_only")
        val httpsEntry = httpsItems.first { it.id == "connections.https_only" }
        assertThat(httpsEntry.action)
            .isEqualTo(SettingsSearchAction.Navigate(HttpsOnlySettingsNavKey))

        val gpcState = SettingsSearchIndex.search("global privacy", context, resolver)
        assertThat(gpcState).isInstanceOf(SettingsSearchUiState.Results::class.java)
        val gpcGroups = (gpcState as SettingsSearchUiState.Results).groups
        assertThat(gpcGroups.first().section).isEqualTo(SettingsRootSection.PRIVACY)
        assertThat(gpcGroups.first().items.map { it.id }).contains("privacy.gpc")

        val siteSettingsState = SettingsSearchIndex.search("ublock", context, resolver)
        assertThat(siteSettingsState).isInstanceOf(SettingsSearchUiState.Results::class.java)
        val siteEntries = (siteSettingsState as SettingsSearchUiState.Results).groups.flatMap { it.items }
        assertThat(siteEntries.map { it.id }).contains("global_site_settings.block_ads")
        assertThat(siteEntries.first { it.id == "global_site_settings.block_ads" }.action)
            .isEqualTo(SettingsSearchAction.Navigate(GlobalSiteSettingsNavKey))
    }

    @Test
    fun dynamicColorEntryIsFilteredWhenDeviceDoesNotSupportDynamicColor() {
        val unsupported = SettingsAvailabilityContext(supportsDynamicColor = false)
        val supported = SettingsAvailabilityContext(supportsDynamicColor = true)

        val unsupportedResult = SettingsSearchIndex.search("dynamic", unsupported, resolver)
        assertThat(unsupportedResult).isEqualTo(SettingsSearchUiState.NoResults)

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
    fun removedCapabilitiesReturnNoResultsWhileHttpsStillFindsHttpsOnly() {
        val context = SettingsAvailabilityContext(supportsDynamicColor = true)

        listOf("DNS", "DoH", "app icon", "auto-archive", "archive policy").forEach { query ->
            assertThat(SettingsSearchIndex.search(query, context, resolver))
                .isEqualTo(SettingsSearchUiState.NoResults)
        }

        val httpsState = SettingsSearchIndex.search("HTTPS", context, resolver)
        assertThat(httpsState).isInstanceOf(SettingsSearchUiState.Results::class.java)
        val httpsItems = (httpsState as SettingsSearchUiState.Results).groups.flatMap { it.items }
        assertThat(httpsItems.map { it.id }).contains("connections.https_only")
        assertThat(httpsItems.map { it.id }).containsAtLeast(
            "connections.root",
            "connections.https_only",
        )
    }

    @Test
    fun settingsSubtitleCopyDoesNotAdvertiseRemovedControls() {
        val advertisedCopyResIds = listOf(
            R.string.feature_settings_impl_root_appearance_subtitle,
            R.string.feature_settings_impl_root_connections_subtitle,
            R.string.feature_settings_impl_connections_page_subtitle,
            R.string.feature_settings_impl_root_tabs_subtitle,
            R.string.feature_settings_impl_tabs_links_page_subtitle,
            R.string.feature_settings_impl_help_contact_team_subtitle,
        )
        val combinedCopy = advertisedCopyResIds
            .map { resolver(it) }
            .joinToString(separator = " ")
            .lowercase()

        assertThat(combinedCopy).doesNotContain("dns")
        assertThat(combinedCopy).doesNotContain("doh")
        assertThat(combinedCopy).doesNotContain("app icon")
        assertThat(combinedCopy).doesNotContain("archive")
        assertThat(combinedCopy).contains("https-only mode")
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

        val queries = listOf("  HtTpS ", "global privacy", "dynamic", "zzzz", "")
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
        assertThat(ids).containsExactly("connections.https_only")
    }
}
