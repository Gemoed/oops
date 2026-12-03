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

import com.common.lore.core.browser.BrowserTranslationsDelegate
import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguagePolicy
import com.common.lore.core.model.browser.TranslationLanguage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class GeckoBrowserTranslationsPort @Inject constructor(
    private val translationsDelegate: BrowserTranslationsDelegate,
) : BrowserTranslationsPort {
    override suspend fun isSupported(): Boolean = translationsDelegate.isSupported()

    override suspend fun getSupportedLanguages(): Pair<List<TranslationLanguage>, List<TranslationLanguage>> = translationsDelegate.getSupportedLanguages()

    override suspend fun getLanguageModelStates(): List<LanguageModelInfo> = translationsDelegate.getLanguageModelStates()

    override suspend fun manageLanguageModel(languageCode: String, download: Boolean): Result<Unit> = translationsDelegate.manageLanguageModel(languageCode = languageCode, download = download)

    override suspend fun getLanguagePolicies(): Map<String, LanguagePolicy> = translationsDelegate.getLanguagePolicies()

    override suspend fun setLanguagePolicy(languageCode: String, policy: LanguagePolicy): Result<Unit> = translationsDelegate.setLanguagePolicy(languageCode = languageCode, policy = policy)

    override suspend fun getNeverTranslateSites(): List<String> = translationsDelegate.getNeverTranslateSites()

    override suspend fun setNeverTranslateSite(origin: String, neverTranslate: Boolean): Result<Unit> = translationsDelegate.setNeverTranslateSite(origin = origin, neverTranslate = neverTranslate)
}
