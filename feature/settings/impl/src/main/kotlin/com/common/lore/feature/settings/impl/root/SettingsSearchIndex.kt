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
package com.common.lore.feature.settings.impl.root

import androidx.annotation.StringRes
import com.common.lore.core.model.data.ConfigurableSitePermission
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
import com.common.lore.feature.settings.api.OpenSourceLicensesNavKey
import com.common.lore.feature.settings.api.PrivacySettingsNavKey
import com.common.lore.feature.settings.api.SearchEngineSettingsNavKey
import com.common.lore.feature.settings.api.SearchSettingsNavKey
import com.common.lore.feature.settings.api.SecureConnectionsSettingsNavKey
import com.common.lore.feature.settings.api.SettingsDestinationNavKey
import com.common.lore.feature.settings.api.SiteAutoplaySettingsNavKey
import com.common.lore.feature.settings.api.SitePermissionDetailNavKey
import com.common.lore.feature.settings.api.TabsAndLinksSettingsNavKey
import com.common.lore.feature.settings.api.TrackingProtectionSettingsNavKey
import com.common.lore.feature.settings.api.TranslationLanguagesNavKey
import com.common.lore.feature.settings.api.TranslationNeverSitesNavKey
import com.common.lore.feature.settings.api.WebsitesSettingsNavKey
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.labelRes
import java.util.Locale

internal enum class SettingsRootSection(
    @StringRes val titleRes: Int,
) {
    DEFAULT_BROWSER(R.string.feature_settings_impl_default_browser),
    SEARCH(R.string.feature_settings_impl_root_search_title),
    ADDRESS_BAR(R.string.feature_settings_impl_root_address_bar_title),
    APPEARANCE_BEHAVIOR(R.string.feature_settings_impl_root_appearance_title),
    PRIVACY(R.string.feature_settings_impl_root_privacy_title),
    SECURE_CONNECTIONS(R.string.feature_settings_impl_root_connections_title),
    WEBSITES(R.string.feature_settings_impl_root_websites_title),
    TABS_LINKS(R.string.feature_settings_impl_root_tabs_title),
    ADVANCED(R.string.feature_settings_impl_root_advanced_title),
    ABOUT_SUPPORT(R.string.feature_settings_impl_help_and_settings),
}

internal sealed interface SettingsSearchAction {
    data class Navigate(val navKey: SettingsDestinationNavKey) : SettingsSearchAction
    data object RequestDefaultBrowser : SettingsSearchAction
}

internal data class SettingsAvailabilityContext(
    val supportsDynamicColor: Boolean,
)

internal data class SettingsSearchEntry(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int? = null,
    val section: SettingsRootSection,
    val keywords: List<String> = emptyList(),
    val action: SettingsSearchAction,
    val isAvailable: (SettingsAvailabilityContext) -> Boolean = { true },
)

internal data class SettingsSearchResultGroup(
    val section: SettingsRootSection,
    @StringRes val sectionTitleRes: Int,
    val items: List<SettingsSearchEntry>,
)

internal data class PreparedSettingsSearchEntry(
    val entry: SettingsSearchEntry,
    val searchHaystack: String,
)

internal class PreparedSettingsSearchIndex(
    val entries: List<PreparedSettingsSearchEntry>,
)

internal sealed interface SettingsSearchUiState {
    data object EmptyPrompt : SettingsSearchUiState
    data object NoResults : SettingsSearchUiState
    data class Results(val groups: List<SettingsSearchResultGroup>) : SettingsSearchUiState
}

internal object SettingsSearchIndex {

    val entries: List<SettingsSearchEntry> = buildList {
        add(
            SettingsSearchEntry(
                id = "default_browser",
                titleRes = R.string.feature_settings_impl_default_browser_not_default,
                subtitleRes = R.string.feature_settings_impl_default_browser_not_default_subtitle,
                section = SettingsRootSection.DEFAULT_BROWSER,
                keywords = listOf("default", "browser", "links", "system"),
                action = SettingsSearchAction.RequestDefaultBrowser,
            ),
        )

        // Search
        add(
            SettingsSearchEntry(
                id = "search.root",
                titleRes = R.string.feature_settings_impl_root_search_title,
                subtitleRes = R.string.feature_settings_impl_root_search_subtitle,
                section = SettingsRootSection.SEARCH,
                keywords = listOf("search", "engine", "suggestions", "bangs"),
                action = SettingsSearchAction.Navigate(SearchSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "search.default_engine",
                titleRes = R.string.feature_settings_impl_default_search_engine,
                subtitleRes = R.string.feature_settings_impl_search_subsection_engine,
                section = SettingsRootSection.SEARCH,
                keywords = listOf(
                    "google",
                    "duckduckgo",
                    "kagi",
                    "brave",
                    "perplexity",
                    "custom",
                    "url",
                    "template",
                    "%s",
                ),
                action = SettingsSearchAction.Navigate(SearchEngineSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "search.suggestions",
                titleRes = R.string.feature_settings_impl_show_search_suggestions,
                subtitleRes = R.string.feature_settings_impl_show_search_suggestions_subtitle,
                section = SettingsRootSection.SEARCH,
                keywords = listOf("search", "suggestions", "query", "autocomplete"),
                action = SettingsSearchAction.Navigate(SearchSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "search.recent_searches",
                titleRes = R.string.feature_settings_impl_show_recent_searches,
                subtitleRes = R.string.feature_settings_impl_show_recent_searches_subtitle,
                section = SettingsRootSection.SEARCH,
                keywords = listOf("recent", "searches", "history"),
                action = SettingsSearchAction.Navigate(SearchSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "search.bangs",
                titleRes = R.string.feature_settings_impl_enable_bangs,
                subtitleRes = R.string.feature_settings_impl_enable_bangs_subtitle,
                section = SettingsRootSection.SEARCH,
                keywords = listOf("bangs", "!bangs", "!w", "!yt", "shortcuts", "ai", "duckduckgo"),
                action = SettingsSearchAction.Navigate(SearchSettingsNavKey),
            ),
        )

        // Address bar
        add(
            SettingsSearchEntry(
                id = "address_bar.root",
                titleRes = R.string.feature_settings_impl_root_address_bar_title,
                subtitleRes = R.string.feature_settings_impl_root_address_bar_subtitle,
                section = SettingsRootSection.ADDRESS_BAR,
                keywords = listOf("address", "bar", "url", "omnibox", "suggestions"),
                action = SettingsSearchAction.Navigate(AddressBarSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "address_bar.history",
                titleRes = R.string.feature_settings_impl_search_browsing_history,
                subtitleRes = R.string.feature_settings_impl_search_browsing_history_subtitle,
                section = SettingsRootSection.ADDRESS_BAR,
                keywords = listOf("browsing", "history", "visited", "pages"),
                action = SettingsSearchAction.Navigate(AddressBarSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "address_bar.bookmarks",
                titleRes = R.string.feature_settings_impl_search_bookmarks,
                subtitleRes = R.string.feature_settings_impl_search_bookmarks_subtitle,
                section = SettingsRootSection.ADDRESS_BAR,
                keywords = listOf("bookmarks", "saved", "favorites"),
                action = SettingsSearchAction.Navigate(AddressBarSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "address_bar.clipboard",
                titleRes = R.string.feature_settings_impl_show_clipboard_suggestions,
                subtitleRes = R.string.feature_settings_impl_show_clipboard_suggestions_subtitle,
                section = SettingsRootSection.ADDRESS_BAR,
                keywords = listOf("clipboard", "copied", "paste", "link"),
                action = SettingsSearchAction.Navigate(AddressBarSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "address_bar.autocomplete",
                titleRes = R.string.feature_settings_impl_autocomplete_urls,
                subtitleRes = R.string.feature_settings_impl_autocomplete_urls_subtitle,
                section = SettingsRootSection.ADDRESS_BAR,
                keywords = listOf("autocomplete", "urls", "domain", "typing"),
                action = SettingsSearchAction.Navigate(AddressBarSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "address_bar.auto_open_keyboard",
                titleRes = R.string.feature_settings_impl_auto_open_keyboard,
                subtitleRes = R.string.feature_settings_impl_auto_open_keyboard_subtitle,
                section = SettingsRootSection.ADDRESS_BAR,
                keywords = listOf("keyboard", "startup", "launch", "focus"),
                action = SettingsSearchAction.Navigate(AddressBarSettingsNavKey),
            ),
        )

        // Appearance & behavior
        add(
            SettingsSearchEntry(
                id = "appearance.root",
                titleRes = R.string.feature_settings_impl_root_appearance_title,
                subtitleRes = R.string.feature_settings_impl_root_appearance_subtitle,
                section = SettingsRootSection.APPEARANCE_BEHAVIOR,
                keywords = listOf("appearance", "behavior", "theme", "gestures", "toolbar"),
                action = SettingsSearchAction.Navigate(AppearanceSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "appearance.theme",
                titleRes = R.string.feature_settings_impl_theme_mode,
                subtitleRes = R.string.feature_settings_impl_theme_system_subtitle,
                section = SettingsRootSection.APPEARANCE_BEHAVIOR,
                keywords = listOf("theme", "dark", "light", "system", "night"),
                action = SettingsSearchAction.Navigate(AppearanceSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "appearance.dynamic_color",
                titleRes = R.string.feature_settings_impl_dynamic_color,
                subtitleRes = R.string.feature_settings_impl_dynamic_color_subtitle,
                section = SettingsRootSection.APPEARANCE_BEHAVIOR,
                keywords = listOf("dynamic", "colors", "wallpaper", "material you"),
                action = SettingsSearchAction.Navigate(AppearanceSettingsNavKey),
                isAvailable = { it.supportsDynamicColor },
            ),
        )
        add(
            SettingsSearchEntry(
                id = "appearance.app_icon",
                titleRes = R.string.feature_settings_impl_app_icon,
                subtitleRes = R.string.feature_settings_impl_app_icon_subtitle,
                section = SettingsRootSection.APPEARANCE_BEHAVIOR,
                keywords = listOf("app", "icon", "launcher", "monochrome", "dark", "light"),
                action = SettingsSearchAction.Navigate(AppIconSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "appearance.pull_to_refresh",
                titleRes = R.string.feature_settings_impl_pull_to_refresh,
                subtitleRes = R.string.feature_settings_impl_pull_to_refresh_subtitle,
                section = SettingsRootSection.APPEARANCE_BEHAVIOR,
                keywords = listOf("pull", "refresh", "reload", "gesture"),
                action = SettingsSearchAction.Navigate(AppearanceSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "appearance.scroll_hide_toolbar",
                titleRes = R.string.feature_settings_impl_scroll_to_hide_toolbar,
                subtitleRes = R.string.feature_settings_impl_scroll_to_hide_toolbar_subtitle,
                section = SettingsRootSection.APPEARANCE_BEHAVIOR,
                keywords = listOf("scroll", "hide", "toolbar", "bottom", "bar"),
                action = SettingsSearchAction.Navigate(AppearanceSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "appearance.swipe_address_bar",
                titleRes = R.string.feature_settings_impl_swipe_address_bar,
                subtitleRes = R.string.feature_settings_impl_swipe_address_bar_subtitle,
                section = SettingsRootSection.APPEARANCE_BEHAVIOR,
                keywords = listOf("swipe", "address", "bar", "switch", "tabs", "gesture"),
                action = SettingsSearchAction.Navigate(AppearanceSettingsNavKey),
            ),
        )

        // Privacy
        add(
            SettingsSearchEntry(
                id = "privacy.root",
                titleRes = R.string.feature_settings_impl_root_privacy_title,
                subtitleRes = R.string.feature_settings_impl_root_privacy_subtitle,
                section = SettingsRootSection.PRIVACY,
                keywords = listOf("privacy", "tracking", "cookies", "browsing", "data"),
                action = SettingsSearchAction.Navigate(PrivacySettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "privacy.tracking_protection",
                titleRes = R.string.feature_settings_impl_tracking_protection,
                subtitleRes = R.string.feature_settings_impl_tracking_protection_subtitle,
                section = SettingsRootSection.PRIVACY,
                keywords = listOf(
                    "etp",
                    "tracking",
                    "protection",
                    "standard",
                    "strict",
                    "trackers",
                    "fingerprinters",
                    "cryptominers",
                ),
                action = SettingsSearchAction.Navigate(TrackingProtectionSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "privacy.gpc",
                titleRes = R.string.feature_settings_impl_gpc_title,
                subtitleRes = R.string.feature_settings_impl_gpc_subtitle,
                section = SettingsRootSection.PRIVACY,
                keywords = listOf("gpc", "global", "privacy", "control", "sell", "share"),
                action = SettingsSearchAction.Navigate(PrivacySettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "privacy.cookie_banner",
                titleRes = R.string.feature_settings_impl_cookie_banner_title,
                subtitleRes = R.string.feature_settings_impl_cookie_banner_subtitle,
                section = SettingsRootSection.PRIVACY,
                keywords = listOf("cookie", "banner", "consent", "reject", "popup"),
                action = SettingsSearchAction.Navigate(CookieBannerSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "privacy.private_screenshots",
                titleRes = R.string.feature_settings_impl_block_private_screenshots,
                subtitleRes = R.string.feature_settings_impl_block_private_screenshots_subtitle,
                section = SettingsRootSection.PRIVACY,
                keywords = listOf("screenshots", "screen", "recording", "private", "incognito"),
                action = SettingsSearchAction.Navigate(PrivacySettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "privacy.clear_browsing_data",
                titleRes = R.string.feature_settings_impl_clear_browsing_data,
                subtitleRes = R.string.feature_settings_impl_clear_browsing_data_subtitle,
                section = SettingsRootSection.PRIVACY,
                keywords = listOf("clear", "delete", "browsing", "data", "cache", "cookies", "history"),
                action = SettingsSearchAction.Navigate(ClearBrowsingDataSettingsNavKey),
            ),
        )

        // Secure connections
        add(
            SettingsSearchEntry(
                id = "connections.root",
                titleRes = R.string.feature_settings_impl_root_connections_title,
                subtitleRes = R.string.feature_settings_impl_root_connections_subtitle,
                section = SettingsRootSection.SECURE_CONNECTIONS,
                keywords = listOf("secure", "connections", "https", "dns", "doh"),
                action = SettingsSearchAction.Navigate(SecureConnectionsSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "connections.https_only",
                titleRes = R.string.feature_settings_impl_https_only_mode,
                subtitleRes = R.string.feature_settings_impl_https_only_mode_subtitle,
                section = SettingsRootSection.SECURE_CONNECTIONS,
                keywords = listOf("https", "only", "encrypted", "http", "ssl", "tls"),
                action = SettingsSearchAction.Navigate(HttpsOnlySettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "connections.doh",
                titleRes = R.string.feature_settings_impl_doh,
                subtitleRes = R.string.feature_settings_impl_doh_subtitle,
                section = SettingsRootSection.SECURE_CONNECTIONS,
                keywords = listOf("dns", "doh", "resolver", "cloudflare", "nextdns", "custom"),
                action = SettingsSearchAction.Navigate(DohSettingsNavKey),
            ),
        )

        // Websites
        add(
            SettingsSearchEntry(
                id = "websites.root",
                titleRes = R.string.feature_settings_impl_root_websites_title,
                subtitleRes = R.string.feature_settings_impl_root_websites_subtitle,
                section = SettingsRootSection.WEBSITES,
                keywords = listOf("websites", "site", "settings", "permissions", "autoplay", "translation"),
                action = SettingsSearchAction.Navigate(WebsitesSettingsNavKey),
            ),
        )
        ConfigurableSitePermission.entries.forEach { permission ->
            add(
                SettingsSearchEntry(
                    id = "websites.permission.${permission.name.lowercase(Locale.ROOT)}",
                    titleRes = permission.labelRes(),
                    subtitleRes = R.string.feature_settings_impl_site_settings_subtitle,
                    section = SettingsRootSection.WEBSITES,
                    keywords = permissionKeywords(permission),
                    action = SettingsSearchAction.Navigate(SitePermissionDetailNavKey(permission.name)),
                ),
            )
        }
        add(
            SettingsSearchEntry(
                id = "websites.autoplay",
                titleRes = R.string.feature_settings_impl_site_autoplay,
                subtitleRes = R.string.feature_settings_impl_site_autoplay_subtitle,
                section = SettingsRootSection.WEBSITES,
                keywords = listOf("autoplay", "media", "video", "audio", "cellular", "wifi"),
                action = SettingsSearchAction.Navigate(SiteAutoplaySettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "websites.translation_offer",
                titleRes = R.string.feature_settings_impl_translations_offer_popup,
                subtitleRes = R.string.feature_settings_impl_translations_offer_popup_subtitle,
                section = SettingsRootSection.WEBSITES,
                keywords = listOf("translate", "translation", "offer", "language"),
                action = SettingsSearchAction.Navigate(WebsitesSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "websites.translation_languages",
                titleRes = R.string.feature_settings_impl_translations_languages_title,
                subtitleRes = R.string.feature_settings_impl_translations_languages_subtitle,
                section = SettingsRootSection.WEBSITES,
                keywords = listOf("translate", "language", "packs", "offline", "download"),
                action = SettingsSearchAction.Navigate(TranslationLanguagesNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "websites.translation_never_sites",
                titleRes = R.string.feature_settings_impl_translations_never_sites_title,
                subtitleRes = R.string.feature_settings_impl_translations_never_sites_subtitle,
                section = SettingsRootSection.WEBSITES,
                keywords = listOf("translate", "never", "excluded", "sites"),
                action = SettingsSearchAction.Navigate(TranslationNeverSitesNavKey),
            ),
        )

        // Tabs & links
        add(
            SettingsSearchEntry(
                id = "tabs_links.root",
                titleRes = R.string.feature_settings_impl_root_tabs_title,
                subtitleRes = R.string.feature_settings_impl_root_tabs_subtitle,
                section = SettingsRootSection.TABS_LINKS,
                keywords = listOf("tabs", "links", "archive", "apps"),
                action = SettingsSearchAction.Navigate(TabsAndLinksSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "tabs_links.auto_archive",
                titleRes = R.string.feature_settings_impl_auto_archive,
                subtitleRes = R.string.feature_settings_impl_auto_archive_toggle_subtitle,
                section = SettingsRootSection.TABS_LINKS,
                keywords = listOf("archive", "inactive", "tabs", "auto", "duration"),
                action = SettingsSearchAction.Navigate(AutoArchiveSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "tabs_links.open_links_in_apps",
                titleRes = R.string.feature_settings_impl_open_links_in_apps,
                subtitleRes = R.string.feature_settings_impl_open_links_subtitle,
                section = SettingsRootSection.TABS_LINKS,
                keywords = listOf("open", "links", "apps", "external"),
                action = SettingsSearchAction.Navigate(OpenLinksInAppsSettingsNavKey),
            ),
        )

        // Advanced
        add(
            SettingsSearchEntry(
                id = "advanced.developer_options",
                titleRes = R.string.feature_settings_impl_developer_options,
                subtitleRes = R.string.feature_settings_impl_developer_options_subtitle,
                section = SettingsRootSection.ADVANCED,
                keywords = listOf("advanced", "developer", "extensions", "addons", "xpi", "zip", "amo", "collection"),
                action = SettingsSearchAction.Navigate(DeveloperOptionsSettingsNavKey),
            ),
        )

        // About & support
        add(
            SettingsSearchEntry(
                id = "about.root",
                titleRes = R.string.feature_settings_impl_help_and_settings,
                subtitleRes = R.string.feature_settings_impl_help_and_settings_subtitle,
                section = SettingsRootSection.ABOUT_SUPPORT,
                keywords = listOf("about", "support", "help", "feedback", "version"),
                action = SettingsSearchAction.Navigate(AboutSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "about.send_feedback",
                titleRes = R.string.feature_settings_impl_help_contact_team,
                subtitleRes = R.string.feature_settings_impl_help_contact_team_subtitle,
                section = SettingsRootSection.ABOUT_SUPPORT,
                keywords = listOf("feedback", "bug", "report", "email", "contact"),
                action = SettingsSearchAction.Navigate(AboutSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "about.terms_privacy",
                titleRes = R.string.feature_settings_impl_help_terms_privacy,
                subtitleRes = R.string.feature_settings_impl_help_terms_privacy_subtitle,
                section = SettingsRootSection.ABOUT_SUPPORT,
                keywords = listOf("terms", "privacy", "policy", "legal"),
                action = SettingsSearchAction.Navigate(AboutSettingsNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "about.open_source_licenses",
                titleRes = R.string.feature_settings_impl_help_open_source_licenses,
                subtitleRes = R.string.feature_settings_impl_help_open_source_licenses_subtitle,
                section = SettingsRootSection.ABOUT_SUPPORT,
                keywords = listOf("open", "source", "licenses", "libraries", "third-party"),
                action = SettingsSearchAction.Navigate(OpenSourceLicensesNavKey),
            ),
        )
        add(
            SettingsSearchEntry(
                id = "about.app_info",
                titleRes = R.string.feature_settings_impl_help_app_info,
                section = SettingsRootSection.ABOUT_SUPPORT,
                keywords = listOf("app", "info", "version", "build", "code"),
                action = SettingsSearchAction.Navigate(AboutSettingsNavKey),
            ),
        )
    }

    fun prepare(
        availability: SettingsAvailabilityContext,
        resolveString: (Int) -> String,
    ): PreparedSettingsSearchIndex {
        val preparedEntries = entries.mapNotNull { entry ->
            if (!entry.isAvailable(availability)) return@mapNotNull null
            val title = resolveString(entry.titleRes).lowercase(Locale.ROOT)
            val subtitle = entry.subtitleRes?.let { resolveString(it).lowercase(Locale.ROOT) }.orEmpty()
            val section = resolveString(entry.section.titleRes).lowercase(Locale.ROOT)
            val haystack = buildString {
                append(title)
                append(' ')
                append(subtitle)
                append(' ')
                append(section)
                for (keyword in entry.keywords) {
                    append(' ')
                    append(keyword.lowercase(Locale.ROOT))
                }
            }
            PreparedSettingsSearchEntry(
                entry = entry,
                searchHaystack = haystack,
            )
        }
        return PreparedSettingsSearchIndex(preparedEntries)
    }

    fun search(
        query: String,
        preparedIndex: PreparedSettingsSearchIndex,
    ): SettingsSearchUiState {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SettingsSearchUiState.EmptyPrompt

        val tokens = trimmed.lowercase(Locale.ROOT)
            .split(WHITESPACE_REGEX)
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return SettingsSearchUiState.EmptyPrompt

        val matched = preparedIndex.entries.mapNotNull { prepared ->
            if (tokens.all { token -> prepared.searchHaystack.contains(token) }) {
                prepared.entry
            } else {
                null
            }
        }

        if (matched.isEmpty()) return SettingsSearchUiState.NoResults

        val grouped = matched.groupBy { it.section }
        val orderedGroups = SettingsRootSection.entries.mapNotNull { section ->
            val items = grouped[section] ?: return@mapNotNull null
            SettingsSearchResultGroup(
                section = section,
                sectionTitleRes = section.titleRes,
                items = items,
            )
        }
        return SettingsSearchUiState.Results(orderedGroups)
    }

    fun search(
        query: String,
        availability: SettingsAvailabilityContext,
        resolveString: (Int) -> String,
    ): SettingsSearchUiState = search(
        query = query,
        preparedIndex = prepare(availability = availability, resolveString = resolveString),
    )

    private fun permissionKeywords(permission: ConfigurableSitePermission): List<String> = when (permission) {
        ConfigurableSitePermission.CAMERA -> listOf("camera", "video", "site", "settings", "permissions")

        ConfigurableSitePermission.CROSS_SITE_COOKIES ->
            listOf("cross-site", "cookies", "third-party", "site", "settings", "permissions")

        ConfigurableSitePermission.LOCAL_NETWORK_DEVICES ->
            listOf("local", "network", "devices", "lan", "cast", "site", "settings", "permissions")

        ConfigurableSitePermission.LOCATION -> listOf("location", "gps", "site", "settings", "permissions")

        ConfigurableSitePermission.MICROPHONE ->
            listOf("mic", "microphone", "audio", "voice", "site", "settings", "permissions")

        ConfigurableSitePermission.NOTIFICATIONS ->
            listOf("notifications", "alerts", "site", "settings", "permissions")

        ConfigurableSitePermission.PERSISTENT_STORAGE ->
            listOf("persistent", "storage", "site", "settings", "permissions")

        ConfigurableSitePermission.DRM_CONTENT ->
            listOf("drm", "protected", "media", "widevine", "site", "settings", "permissions")
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
}
