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
package com.common.lore.core.browser.internal

import com.common.lore.core.model.browser.TabTranslationState
import com.common.lore.core.model.browser.TranslationLanguage
import com.common.lore.core.model.browser.TranslationPhase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.mozilla.geckoview.TranslationsController

class GeckoTranslationControllerTest {

    private val fromList = listOf(TranslationLanguage("es", "Spanish"), TranslationLanguage("fr", "French"))
    private val toList = listOf(TranslationLanguage("en", "English"))

    @Test
    fun `mapSessionTranslationState transitions across offer, downloading, translated, and error`() {
        val base = TabTranslationState(tabId = "tab-1")

        val offerState = TranslationsController.SessionTranslation.TranslationState(
            null,
            null,
            TranslationsController.SessionTranslation.DetectedLanguages("en", true, "es"),
            false,
            false,
        )
        val mappedOffer = GeckoTranslationController.mapSessionTranslationState("tab-1", base, offerState, fromList, toList)
        assertThat(mappedOffer.phase).isEqualTo(TranslationPhase.OFFER_AVAILABLE)
        assertThat(mappedOffer.detectedSourceLanguage).isEqualTo("es")

        val downloadingState = TranslationsController.SessionTranslation.TranslationState(
            TranslationsController.SessionTranslation.TranslationPair("es", "en"),
            null,
            TranslationsController.SessionTranslation.DetectedLanguages("en", true, "es"),
            false,
            false,
        )
        val mappedDownloading = GeckoTranslationController.mapSessionTranslationState("tab-1", mappedOffer, downloadingState, fromList, toList)
        assertThat(mappedDownloading.phase).isEqualTo(TranslationPhase.DOWNLOADING_MODEL)

        val translatedState = TranslationsController.SessionTranslation.TranslationState(
            TranslationsController.SessionTranslation.TranslationPair("es", "en"),
            null,
            TranslationsController.SessionTranslation.DetectedLanguages("en", true, "es"),
            true,
            true,
        )
        val mappedTranslated = GeckoTranslationController.mapSessionTranslationState("tab-1", mappedDownloading, translatedState, fromList, toList)
        assertThat(mappedTranslated.phase).isEqualTo(TranslationPhase.TRANSLATED)
        assertThat(mappedTranslated.activeTargetLanguage).isEqualTo("en")

        val errorState = TranslationsController.SessionTranslation.TranslationState(
            TranslationsController.SessionTranslation.TranslationPair("es", "en"),
            "Model download failed",
            null,
            false,
            false,
        )
        val mappedError = GeckoTranslationController.mapSessionTranslationState("tab-1", mappedTranslated, errorState, fromList, toList)
        assertThat(mappedError.phase).isEqualTo(TranslationPhase.ERROR)
        assertThat(mappedError.errorMessage).isEqualTo("Model download failed")
    }
}
