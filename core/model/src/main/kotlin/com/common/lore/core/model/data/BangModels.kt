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
 * Classification of a `!bang` shortcut matching Helium's `sc` field.
 */
enum class BangCategory {
    SEARCH,
    AI,
}

/**
 * Single validated `!bang` shortcut entry.
 *
 * @property id Deterministic non-negative index within the catalog.
 * @property trigger Lowercase non-blank trigger without leading `!` (e.g. `"w"`, `"gh"`).
 * @property siteName Non-blank human-readable destination name (e.g. `"Wikipedia"`).
 * @property templateUrl Valid `http` or `https` URL template (e.g. with `{searchTerms}`).
 * @property category Whether this shortcut targets an AI assistant or standard site search.
 */
data class BangShortcut(
    val id: Int,
    val trigger: String,
    val siteName: String,
    val templateUrl: String,
    val category: BangCategory,
)

/**
 * Origin state of the active [BangCatalogSnapshot].
 */
enum class BangCatalogSource {
    DISABLED,
    BUNDLED_SEED,
    CACHED,
    REMOTE,
}

/**
 * Immutable snapshot of validated `!bang` shortcuts with O(1) trigger lookup.
 */
data class BangCatalogSnapshot(
    val shortcuts: List<BangShortcut> = emptyList(),
    val byTrigger: Map<String, BangShortcut> = emptyMap(),
    val source: BangCatalogSource = BangCatalogSource.DISABLED,
) {
    companion object {
        val EmptyDisabled = BangCatalogSnapshot(
            shortcuts = emptyList(),
            byTrigger = emptyMap(),
            source = BangCatalogSource.DISABLED,
        )
    }
}

/**
 * Active inline bang chip/mode selected in the address bar before submission.
 */
data class ActiveBangSelection(
    val trigger: String,
    val siteName: String,
    val templateUrl: String,
    val category: BangCategory,
) {
    fun toShortcut(id: Int = 0): BangShortcut = BangShortcut(
        id = id,
        trigger = trigger,
        siteName = siteName,
        templateUrl = templateUrl,
        category = category,
    )
}

fun BangShortcut.toActiveSelection(): ActiveBangSelection = ActiveBangSelection(
    trigger = trigger,
    siteName = siteName,
    templateUrl = templateUrl,
    category = category,
)
