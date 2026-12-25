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
package com.common.oops.core.data.telemetry

import com.common.oops.core.model.telemetry.ProtectionSetting
import com.common.oops.core.model.telemetry.SettingsPane
import com.common.oops.core.model.telemetry.TelemetryMetric

/**
 * Single source of truth for the telemetry event allow-list, attributes and precedent
 * citations. Mirrors `specs/045-anonymous-telemetry-self-update/contracts/telemetry-event-catalog.md`.
 */
internal object TelemetryEventCatalog {
    const val SERVICE_NAME = "oops-android"
    const val SCOPE_NAME = "oops.android.telemetry"
    const val SCOPE_VERSION = "1"

    const val EVENT_TELEMETRY_PREFERENCE_TOGGLED = "telemetry_preference_toggled"
    const val EVENT_APP_LAUNCHED = "app_launched"
    const val EVENT_PERF_LAUNCH = "perf_launch"
    const val EVENT_APP_CRASHED = "app_crashed"
    const val EVENT_APP_BACKGROUND_EVICTED = "app_background_evicted"
    const val EVENT_USAGE_COUNTS = "usage_counts"

    /**
     * Common resource attribute keys in wire order. No extra resource attributes are allowed.
     */
    val RESOURCE_ATTRIBUTE_KEYS: List<String> = listOf(
        "service.name",
        "distinct_id",
        "\$session_id",
        "app_version",
        "app_build",
        "os_version",
        "environment",
        "\$process_person_profile",
        "\$geoip_disable",
    )

    data class EventSpec(
        val eventName: String,
        val requiredAttributes: Set<String>,
        val optionalAttributes: Set<String> = emptySet(),
        val precedent: String,
    )

    data class UsageActionSpec(
        val action: String,
        val detail: String?,
        val precedent: String,
    )

    val lifecycleEvents: Map<String, EventSpec> = listOf(
        EventSpec(
            eventName = EVENT_TELEMETRY_PREFERENCE_TOGGLED,
            requiredAttributes = setOf("enabled", "source"),
            precedent = "Ardia sharing_turned_on; Firefox/Fenix preference_toggled",
        ),
        EventSpec(
            eventName = EVENT_APP_LAUNCHED,
            requiredAttributes = setOf("previous_session"),
            precedent = "Ardia app_launched; Firefox app_opened",
        ),
        EventSpec(
            eventName = EVENT_PERF_LAUNCH,
            requiredAttributes = setOf("duration_ms"),
            precedent = "Ardia PerfLaunch; Firefox startup timing telemetry",
        ),
        EventSpec(
            eventName = EVENT_APP_CRASHED,
            requiredAttributes = setOf("session_duration_ms"),
            precedent = "Ardia app_crashed (ExitReports); DuckDuckGo CrashPixel",
        ),
        EventSpec(
            eventName = EVENT_APP_BACKGROUND_EVICTED,
            requiredAttributes = setOf("session_duration_ms"),
            precedent = "Ardia app_background_evicted; DuckDuckGo ANR/crash pixels",
        ),
    ).associateBy { it.eventName }

    val usageCountEventSpec: EventSpec = EventSpec(
        eventName = EVENT_USAGE_COUNTS,
        requiredAttributes = setOf("day", "action", "count"),
        optionalAttributes = setOf("detail"),
        precedent = "Ardia daily usage_counts",
    )

    val usageActions: Map<String, UsageActionSpec> = listOf(
        UsageActionSpec("tabs_opened", null, "Ardia baseline: Tabs opened"),
        UsageActionSpec("favicons_skipped", null, "Ardia baseline: Favicons skipped"),
        UsageActionSpec("searches", null, "Ardia baseline: Searches; Firefox performed_search"),
        UsageActionSpec("archive_opened", null, "Ardia baseline: Library opened"),
        UsageActionSpec(
            "settings_pane_opened",
            null,
            "Ardia baseline: Settings panes opened",
        ),
        UsageActionSpec("find_in_page_opened", null, "Ardia baseline: Find on Page opened"),
        UsageActionSpec("downloads_saved", null, "Ardia baseline: Downloads saved"),
        UsageActionSpec("downloads_failed", null, "Ardia baseline: Downloads failed"),
        UsageActionSpec("downloads_cancelled", null, "Ardia baseline: Downloads cancelled"),
        UsageActionSpec(
            "clear_browsing_data",
            null,
            "Ardia baseline: Clear Data on Exit (mapped to Clear browsing data)",
        ),
        UsageActionSpec("pull_to_refresh_timeout", null, "Ardia baseline: Pull-to-refresh timeouts"),
        UsageActionSpec(
            "onboarding_completed",
            null,
            "Firefox/Fenix onboarding completion metrics",
        ),
        UsageActionSpec(
            "protection_setting_changed",
            null,
            "Firefox/Fenix preference_toggled",
        ),
    ).associateBy { it.action }

    val settingsPaneDetails: Set<String> = SettingsPane.entries.mapTo(linkedSetOf()) { it.wireValue }
    val protectionSettingDetails: Set<String> = ProtectionSetting.entries.mapTo(linkedSetOf()) { it.wireValue }

    fun usageActionFor(metric: TelemetryMetric): UsageActionSpec = when (metric) {
        TelemetryMetric.TabsOpened -> requireAction("tabs_opened")

        TelemetryMetric.FaviconsSkipped -> requireAction("favicons_skipped")

        TelemetryMetric.Searches -> requireAction("searches")

        TelemetryMetric.ArchiveOpened -> requireAction("archive_opened")

        is TelemetryMetric.SettingsPaneOpened -> UsageActionSpec(
            action = "settings_pane_opened",
            detail = metric.pane.wireValue,
            precedent = requireAction("settings_pane_opened").precedent,
        )

        TelemetryMetric.FindInPageOpened -> requireAction("find_in_page_opened")

        TelemetryMetric.DownloadsSaved -> requireAction("downloads_saved")

        TelemetryMetric.DownloadsFailed -> requireAction("downloads_failed")

        TelemetryMetric.DownloadsCancelled -> requireAction("downloads_cancelled")

        TelemetryMetric.ClearBrowsingData -> requireAction("clear_browsing_data")

        TelemetryMetric.PullToRefreshTimeout -> requireAction("pull_to_refresh_timeout")

        TelemetryMetric.OnboardingCompleted -> requireAction("onboarding_completed")

        is TelemetryMetric.ProtectionSettingChanged -> UsageActionSpec(
            action = "protection_setting_changed",
            detail = metric.setting.wireValue,
            precedent = requireAction("protection_setting_changed").precedent,
        )
    }

    fun eventSpec(eventName: String): EventSpec? = when (eventName) {
        EVENT_USAGE_COUNTS -> usageCountEventSpec
        else -> lifecycleEvents[eventName]
    }

    fun precedentFor(eventName: String): String? = eventSpec(eventName)?.precedent

    fun allowedAttributeKeys(eventName: String): Set<String> {
        val spec = eventSpec(eventName) ?: return emptySet()
        return spec.requiredAttributes + spec.optionalAttributes
    }

    fun allowsUsageDetail(action: String, detail: String): Boolean = when (action) {
        "settings_pane_opened" -> detail in settingsPaneDetails
        "protection_setting_changed" -> detail in protectionSettingDetails
        else -> false
    }

    private fun requireAction(action: String): UsageActionSpec = checkNotNull(usageActions[action]) { "Unknown usage action: $action" }
}
