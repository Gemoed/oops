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
package com.common.oops.core.model.browser

/**
 * Lightweight immutable representation of a browser tab's live or persisted metadata.
 */
data class TabSummary(
    val id: String,
    val url: String = "",
    val title: String = "",
    val createdAtEpochMs: Long,
    val lastAccessedAtEpochMs: Long,
    val parentTabId: String? = null,
    val faviconUrl: String? = null,
    val thumbnailPath: String? = null,
    val errorType: BrowserErrorType? = null,

    val isEngineSessionLive: Boolean = false,
    val isPrivate: Boolean = false,
    val isArchived: Boolean = false,
) {
    /**
     * Returns the page title when present, else the trimmed URL, or `null` when untitled & blank.
     */
    fun displayTitleOrNull(): String? = title.takeIf { it.isNotBlank() } ?: url.trim().takeIf { it.isNotBlank() }
}
