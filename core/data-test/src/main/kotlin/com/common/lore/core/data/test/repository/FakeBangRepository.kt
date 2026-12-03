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
package com.common.lore.core.data.test.repository

import com.common.lore.core.data.repository.BangRepository
import com.common.lore.core.model.data.BangCatalogSnapshot
import com.common.lore.core.model.data.BangCatalogSource
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.model.data.BangShortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeBangRepository @Inject constructor() : BangRepository {
    private val _catalog = MutableStateFlow(defaultSnapshot())
    override val catalog: StateFlow<BangCatalogSnapshot> = _catalog.asStateFlow()

    var refreshCalls: Int = 0
        private set

    override suspend fun refreshCatalog(force: Boolean) {
        refreshCalls++
    }

    fun setCatalog(snapshot: BangCatalogSnapshot) {
        _catalog.value = snapshot
    }

    companion object {
        fun defaultSnapshot(): BangCatalogSnapshot {
            val shortcuts = listOf(
                BangShortcut(0, "w", "Wikipedia", "https://en.wikipedia.org/w/index.php?search={searchTerms}", BangCategory.SEARCH),
                BangShortcut(1, "wiki", "Wikipedia", "https://en.wikipedia.org/w/index.php?search={searchTerms}", BangCategory.SEARCH),
                BangShortcut(2, "yt", "YouTube", "https://www.youtube.com/results?search_query={searchTerms}", BangCategory.SEARCH),
                BangShortcut(3, "gh", "GitHub", "https://github.com/search?q={searchTerms}", BangCategory.SEARCH),
                BangShortcut(4, "ddg", "DuckDuckGo", "https://duckduckgo.com/?q={searchTerms}", BangCategory.SEARCH),
                BangShortcut(5, "g", "Google", "https://www.google.com/search?q={searchTerms}", BangCategory.SEARCH),
                BangShortcut(6, "chatgpt", "ChatGPT", "https://chatgpt.com/?q={searchTerms}", BangCategory.AI),
                BangShortcut(7, "claude", "Claude", "https://claude.ai/new?q={searchTerms}", BangCategory.AI),
                BangShortcut(8, "perplexity", "Perplexity", "https://www.perplexity.ai/search?q={searchTerms}", BangCategory.AI),
            )
            return BangCatalogSnapshot(
                shortcuts = shortcuts,
                byTrigger = shortcuts.associateBy { it.trigger },
                source = BangCatalogSource.BUNDLED_SEED,
            )
        }
    }
}
