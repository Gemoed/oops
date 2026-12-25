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

/**
 * Typed, privacy-safe recording port. Call sites never pass URLs, titles, queries, filenames,
 * or free text; implementations no-op unless telemetry is enabled for an official release.
 *
 * Declared in `:core:model` so both `:core:data` and `:core:browser` can reference it without a
 * module cycle; `:core:domain` exposes it as `com.common.oops.core.domain.port.TelemetryRecorder`.
 */
interface TelemetryRecorder {
    fun recordUsage(metric: TelemetryMetric) {}

    fun recordLaunch(previousSession: TelemetrySessionOutcome) {}

    fun recordLaunchPerf(durationMs: Long) {}

    fun recordExit(kind: TelemetryExitKind, sessionDurationMs: Long) {}

    fun recordPreferenceChanged(enabled: Boolean, source: TelemetryChangeSource) {}

    fun recordSettingsPaneOpened(pane: SettingsPane) {
        recordUsage(TelemetryMetric.SettingsPaneOpened(pane))
    }
}

/**
 * Default no-op recorder for previews and unit tests.
 */
object NoOpTelemetryRecorder : TelemetryRecorder
