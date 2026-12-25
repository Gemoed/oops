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
package com.common.oops.core.model.telemetry

import com.common.oops.core.model.runtime.TelemetryEnvironment

/**
 * Source that changed the telemetry sharing preference.
 */
enum class TelemetryChangeSource(
    val wireValue: String,
) {
    SETTINGS("settings"),
    ONBOARDING("onboarding"),
    ;

    companion object {
        fun fromWireValue(value: String?): TelemetryChangeSource? = entries.firstOrNull {
            it.wireValue == value
        }
    }
}

/**
 * Outcome of the previous application session as reported by `app_launched`.
 */
enum class TelemetrySessionOutcome(
    val wireValue: String,
) {
    CLEAN("clean"),
    UNCLEAN("unclean"),
}

/**
 * Classification of an ungracefully ended previous session.
 */
enum class TelemetryExitKind {
    CRASHED,
    BACKGROUND_EVICTED,
}

/**
 * Settings pane categories tracked by `settings_pane_opened`.
 *
 * Only the pane category is recorded; settings search text and option values are never
 * accepted by the recorder API.
 */
enum class SettingsPane(
    val wireValue: String,
) {
    ROOT("root"),
    PRIVACY("privacy"),
    TRACKING_PROTECTION("tracking_protection"),
    HTTPS_ONLY("https_only"),
    SEARCH("search"),
    SEARCH_ENGINE("search_engine"),
    APPEARANCE("appearance"),
    TABS_AND_LINKS("tabs_and_links"),
    DATA_STORAGE("data_storage"),
    CLEAR_BROWSING_DATA("clear_browsing_data"),
    DATA_COLLECTION("data_collection"),
    ABOUT("about"),
    OPEN_SOURCE_LICENSES("open_source_licenses"),
}

/**
 * Protection settings whose changes are tracked by `protection_setting_changed`.
 */
enum class ProtectionSetting(
    val wireValue: String,
) {
    TRACKING_PROTECTION("tracking_protection"),
    HTTPS_ONLY("https_only"),
    DOH("doh"),
    GPC("gpc"),
    BLOCK_PRIVATE_SCREENSHOTS("block_private_screenshots"),
    COOKIE_BANNERS("cookie_banners"),
    AD_BLOCK("ad_block"),
}

/**
 * Typed telemetry usage metrics. No variant accepts free text, URLs, titles, queries,
 * filenames, or arbitrary maps, so privacy-violating payloads are unrepresentable.
 */
sealed interface TelemetryMetric {
    data object TabsOpened : TelemetryMetric
    data object FaviconsSkipped : TelemetryMetric
    data object Searches : TelemetryMetric
    data object ArchiveOpened : TelemetryMetric
    data class SettingsPaneOpened(val pane: SettingsPane) : TelemetryMetric
    data object FindInPageOpened : TelemetryMetric
    data object DownloadsSaved : TelemetryMetric
    data object DownloadsFailed : TelemetryMetric
    data object DownloadsCancelled : TelemetryMetric
    data object ClearBrowsingData : TelemetryMetric
    data object PullToRefreshTimeout : TelemetryMetric
    data object OnboardingCompleted : TelemetryMetric
    data class ProtectionSettingChanged(val setting: ProtectionSetting) : TelemetryMetric
}

/**
 * User-visible telemetry preference state. Defaults to ON in official release builds.
 */
data class TelemetryPreference(
    val enabled: Boolean = true,
    val lastChangeSource: TelemetryChangeSource? = null,
    val lastChangedAtEpochMs: Long? = null,
)

/**
 * Common resource metadata attached to every OTLP telemetry document.
 */
data class TelemetryMetadata(
    val installId: String,
    val sessionId: String,
    val appVersion: String,
    val appBuild: Long,
    val osVersion: String,
    val environment: TelemetryEnvironment,
)
