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
package com.common.oops.core.model.runtime

/**
 * Environment tag attached to every anonymous telemetry document.
 */
enum class TelemetryEnvironment(
    val wireValue: String,
) {
    DEV("dev"),
    TEST("test"),
    PRODUCTION("production"),
    ;

    companion object {
        fun fromWireValue(value: String): TelemetryEnvironment = entries.firstOrNull {
            it.wireValue.equals(value.trim(), ignoreCase = true)
        } ?: PRODUCTION
    }
}

/**
 * Release-build-gated runtime configuration for anonymous telemetry.
 *
 * [enabled] is `false` for debug, benchmark, non-official package, or missing endpoint/key
 * configurations. All telemetry recording and transmission paths gate on this value.
 */
data class TelemetryRuntimeConfig(
    val enabled: Boolean,
    val endpointUrl: String,
    val apiKey: String,
    val environment: TelemetryEnvironment,
    val appVersion: String,
    val appBuild: Long,
    val osVersion: String,
)

/**
 * Release-build-gated runtime configuration for the in-app self-updater.
 *
 * [offered] is `false` in debug, benchmark, non-official builds, or when the installed version
 * name is blank. When `false`, the update UI is hidden and no GitHub requests are made.
 */
data class AppUpdateRuntimeConfig(
    val offered: Boolean,
    val repository: String,
    val tagPrefix: String,
    val assetPrefix: String,
    val installedVersionName: String,
    val packageName: String,
    val deviceAbis: List<String>,
    val userAgent: String,
) {
    companion object {
        const val OFFICIAL_PACKAGE_NAME = "com.common.oops"
    }
}
