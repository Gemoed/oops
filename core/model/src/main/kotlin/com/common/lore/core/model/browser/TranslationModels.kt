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
package com.common.lore.core.model.browser

/**
 * Current lifecycle phase of on-device page translation for a browser tab.
 */
enum class TranslationPhase {
    UNAVAILABLE,
    IDLE,
    OFFER_AVAILABLE,
    DOWNLOADING_MODEL,
    TRANSLATING,
    TRANSLATED,
    ERROR,
}

/**
 * Language identifier and localized display name supported by GeckoView's translation engine.
 */
data class TranslationLanguage(
    val code: String,
    val localizedName: String,
)

/**
 * Per-language automatic translation rule matching Firefox for Android.
 */
enum class LanguagePolicy {
    OFFER,
    ALWAYS,
    NEVER,
}

/**
 * Download status of an offline neural machine translation language pack.
 */
enum class LanguageModelStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
    ERROR,
}

/**
 * Offline language model metadata surfaced in Translation Settings.
 */
data class LanguageModelInfo(
    val language: TranslationLanguage,
    val status: LanguageModelStatus,
    val sizeBytes: Long? = null,
)

/**
 * Isolated per-tab translation state observed independently by translation UI surfaces.
 */
data class TabTranslationState(
    val tabId: String? = null,
    val isEngineSupported: Boolean = false,
    val phase: TranslationPhase = TranslationPhase.UNAVAILABLE,
    val detectedSourceLanguage: String? = null,
    val activeTargetLanguage: String? = null,
    val isNeverTranslateSite: Boolean = false,
    val supportedFromLanguages: List<TranslationLanguage> = emptyList(),
    val supportedToLanguages: List<TranslationLanguage> = emptyList(),
    val requiredDownloadSizeBytes: Long? = null,
    val errorMessage: String? = null,
)
