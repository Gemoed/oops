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
package com.common.lore.core.data.browser

import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguagePolicy
import com.common.lore.core.model.browser.TranslationLanguage

/**
 * Port bridging GeckoView's runtime-wide on-device translation configuration, language model
 * downloads, and never-translate site/language rules to feature settings without coupling
 * `:feature:settings:impl` directly to `:core:browser`.
 */
interface BrowserTranslationsPort {
    suspend fun isSupported(): Boolean
    suspend fun getSupportedLanguages(): Pair<List<TranslationLanguage>, List<TranslationLanguage>>
    suspend fun getLanguageModelStates(): List<LanguageModelInfo>
    suspend fun manageLanguageModel(languageCode: String, download: Boolean): Result<Unit>
    suspend fun getLanguagePolicies(): Map<String, LanguagePolicy>
    suspend fun setLanguagePolicy(languageCode: String, policy: LanguagePolicy): Result<Unit>
    suspend fun getNeverTranslateSites(): List<String>
    suspend fun setNeverTranslateSite(origin: String, neverTranslate: Boolean): Result<Unit>
}
