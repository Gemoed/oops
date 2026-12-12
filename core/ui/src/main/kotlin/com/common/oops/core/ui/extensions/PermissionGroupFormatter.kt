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
package com.common.oops.core.ui.extensions

import android.content.Context
import com.common.oops.core.ui.R
import java.net.URI

data class FormattedPermissions(
    val permissions: List<String> = emptyList(),
    val allSitesLabel: String? = null,
    val siteOrigins: List<String> = emptyList(),
    val dataCollectionLabels: List<String> = emptyList(),
    val hasUserScripts: Boolean = false,
) {
    val combinedCapabilityPermissions: List<String>
        get() = buildList {
            if (allSitesLabel != null) {
                add(allSitesLabel)
            } else {
                addAll(siteOrigins)
            }
            addAll(permissions)
        }

    val hasAnyPromptableItems: Boolean
        get() = permissions.isNotEmpty() ||
            allSitesLabel != null ||
            siteOrigins.isNotEmpty() ||
            dataCollectionLabels.isNotEmpty()
}

/**
 * Maps raw WebExtension API permissions, host origin patterns, and data collection keys into
 * localized human-readable labels matching Firefox for Android's permission grouping rules.
 */
object PermissionGroupFormatter {

    fun format(
        context: Context,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String> = emptyList(),
    ): FormattedPermissions {
        val apiLabels = permissions
            .asSequence()
            .filter { it !in INTERNAL_IGNORED_PERMISSIONS }
            .mapNotNull { formatApiPermission(context, it) }
            .distinct()
            .toList()

        val hasAllUrls = origins.any(::isAllUrlsPattern)
        val allSitesLabel = if (hasAllUrls) {
            context.getString(R.string.core_ui_ext_perm_all_urls)
        } else {
            null
        }
        val siteLabels = if (hasAllUrls) {
            emptyList()
        } else {
            origins
                .asSequence()
                .filterNot(::isAllUrlsPattern)
                .mapNotNull { formatOriginPattern(context, it) }
                .distinct()
                .toList()
        }

        val dataLabels = dataCollectionPermissions
            .asSequence()
            .filter { !it.equals("none", ignoreCase = true) }
            .mapNotNull { formatDataCollectionPermission(context, it) }
            .distinct()
            .toList()

        return FormattedPermissions(
            permissions = apiLabels,
            allSitesLabel = allSitesLabel,
            siteOrigins = siteLabels,
            dataCollectionLabels = dataLabels,
            hasUserScripts = permissions.any { it == "userScripts" },
        )
    }

    fun formatApiPermission(context: Context, permission: String): String? {
        if (permission in INTERNAL_IGNORED_PERMISSIONS) return null
        val resId = API_PERMISSION_RES_MAP[permission] ?: return null
        return context.getString(resId)
    }

    fun formatDataCollectionPermission(context: Context, key: String): String? {
        val resId = DATA_COLLECTION_RES_MAP[key] ?: return null
        return context.getString(resId)
    }

    fun formatOriginPattern(context: Context, pattern: String): String? {
        if (pattern.isBlank() || isAllUrlsPattern(pattern)) return null
        val schemeIndex = pattern.indexOf("://")
        if (schemeIndex <= 0) return null
        val rest = pattern.substring(schemeIndex + 3)
        val hostPart = rest.substringBefore('/').trim()
        if (hostPart.isBlank()) return null

        val displayHost = if (hostPart.startsWith("*.")) {
            val domain = hostPart.removePrefix("*.")
            if (domain.isBlank()) return null
            context.getString(R.string.core_ui_ext_perm_sites_for_domain, domain)
        } else {
            runCatching { URI("https://$hostPart").host ?: hostPart }.getOrDefault(hostPart)
        }
        return context.getString(R.string.core_ui_ext_perm_site_access, displayHost)
    }

    fun isAllUrlsPattern(pattern: String): Boolean {
        val normalized = pattern.trim().lowercase()
        return normalized == "<all_urls>" ||
            normalized == "*://*/*" ||
            normalized == "http://*/*" ||
            normalized == "https://*/*"
    }

    fun splitPermissionsAndOrigins(combined: List<String>): Pair<List<String>, List<String>> {
        val origins = mutableListOf<String>()
        val apis = mutableListOf<String>()
        for (entry in combined) {
            if (entry == "<all_urls>" || entry.contains("://")) {
                origins += entry
            } else {
                apis += entry
            }
        }
        return apis to origins
    }

    private val INTERNAL_IGNORED_PERMISSIONS = setOf(
        "internal:privateBrowsingAllowed",
        "internal:svgContextPropertiesAllowed",
        "mozillaAddons",
        "geckoViewAddons",
        "activeTab",
        "contextMenus",
        "menus",
        "storage",
        "webRequestBlocking",
        "scripting",
    )

    private val API_PERMISSION_RES_MAP = mapOf(
        "bookmarks" to R.string.core_ui_ext_perm_bookmarks,
        "browserSettings" to R.string.core_ui_ext_perm_browser_settings,
        "browsingData" to R.string.core_ui_ext_perm_browsing_data,
        "clipboardRead" to R.string.core_ui_ext_perm_clipboard_read,
        "clipboardWrite" to R.string.core_ui_ext_perm_clipboard_write,
        "declarativeNetRequest" to R.string.core_ui_ext_perm_declarative_net_request,
        "declarativeNetRequestFeedback" to R.string.core_ui_ext_perm_declarative_net_request_feedback,
        "downloads" to R.string.core_ui_ext_perm_downloads,
        "downloads.open" to R.string.core_ui_ext_perm_downloads_open,
        "find" to R.string.core_ui_ext_perm_find,
        "geolocation" to R.string.core_ui_ext_perm_geolocation,
        "history" to R.string.core_ui_ext_perm_history,
        "management" to R.string.core_ui_ext_perm_management,
        "nativeMessaging" to R.string.core_ui_ext_perm_native_messaging,
        "notifications" to R.string.core_ui_ext_perm_notifications,
        "pkcs11" to R.string.core_ui_ext_perm_pkcs11,
        "privacy" to R.string.core_ui_ext_perm_privacy,
        "proxy" to R.string.core_ui_ext_perm_proxy,
        "sessions" to R.string.core_ui_ext_perm_sessions,
        "tabs" to R.string.core_ui_ext_perm_tabs,
        "topSites" to R.string.core_ui_ext_perm_top_sites,
        "unlimitedStorage" to R.string.core_ui_ext_perm_unlimited_storage,
        "userScripts" to R.string.core_ui_ext_perm_user_scripts,
        "webNavigation" to R.string.core_ui_ext_perm_web_navigation,
        "webRequest" to R.string.core_ui_ext_perm_web_request,
    )

    private val DATA_COLLECTION_RES_MAP = mapOf(
        "authenticationInfo" to R.string.core_ui_ext_data_authentication_info,
        "bookmarksInfo" to R.string.core_ui_ext_data_bookmarks_info,
        "browsingActivity" to R.string.core_ui_ext_data_browsing_activity,
        "financialAndPaymentInfo" to R.string.core_ui_ext_data_financial_and_payment_info,
        "healthInfo" to R.string.core_ui_ext_data_health_info,
        "locationInfo" to R.string.core_ui_ext_data_location_info,
        "personalCommunications" to R.string.core_ui_ext_data_personal_communications,
        "personallyIdentifyingInfo" to R.string.core_ui_ext_data_personally_identifying_info,
        "searchTerms" to R.string.core_ui_ext_data_search_terms,
        "technicalAndInteraction" to R.string.core_ui_ext_data_technical_and_interaction,
        "websiteActivity" to R.string.core_ui_ext_data_website_activity,
        "websiteContent" to R.string.core_ui_ext_data_website_content,
    )
}
