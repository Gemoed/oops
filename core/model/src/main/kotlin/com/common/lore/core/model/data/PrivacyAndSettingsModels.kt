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
package com.common.lore.core.model.data

/**
 * Enhanced tracking protection policy level enforced by the browser engine.
 */
enum class TrackingProtectionLevel {
    STANDARD,
    STRICT,
    OFF,
}

/**
 * Supported search engine providers.
 */
enum class SearchEngineId {
    GOOGLE,
    DUCKDUCKGO,
    KAGI,
    BRAVE,
    CUSTOM,
}

/**
 * Configurable inactivity duration after which normal tabs move to the archived section.
 */
enum class AutoArchiveDuration(val durationMs: Long?) {
    HOURS_12(12L * 3_600_000L),
    HOURS_24(24L * 3_600_000L),
    DAYS_7(7L * 86_400_000L),
    DAYS_30(30L * 86_400_000L),
    NEVER(null),
}

/**
 * Browsing data categories selectable in Clear Browsing Data.
 */
enum class BrowsingDataCategory {
    HISTORY,
    COOKIES_AND_SITE_DATA,
    CACHE,
    SITE_STORAGE,
}
