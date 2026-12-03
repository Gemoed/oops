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
package com.common.lore.feature.settings.impl

import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.SearchEngineId

internal val PRESET_ENGINES = listOf(
    SearchEngineId.GOOGLE,
    SearchEngineId.DUCKDUCKGO,
    SearchEngineId.KAGI,
    SearchEngineId.BRAVE,
    SearchEngineId.PERPLEXITY,
)

internal fun SearchEngineId.iconRes(): Int = when (this) {
    SearchEngineId.GOOGLE -> LoreIcons.LogoGoogle
    SearchEngineId.DUCKDUCKGO -> LoreIcons.LogoDuckDuckGo
    SearchEngineId.KAGI -> LoreIcons.LogoKagi
    SearchEngineId.BRAVE -> LoreIcons.LogoBrave
    SearchEngineId.PERPLEXITY -> LoreIcons.LogoPerplexity
    SearchEngineId.CUSTOM -> LoreIcons.Globe
}

internal fun SearchEngineId.isMultiColorLogo(): Boolean = when (this) {
    SearchEngineId.GOOGLE,
    SearchEngineId.DUCKDUCKGO,
    SearchEngineId.KAGI,
    SearchEngineId.BRAVE,
    SearchEngineId.PERPLEXITY,
    -> true

    SearchEngineId.CUSTOM,
    -> false
}
