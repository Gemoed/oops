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

import android.os.Handler
import android.os.Looper
import com.common.lore.core.browser.BrowserTranslationsDelegate
import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguageModelStatus
import com.common.lore.core.model.browser.LanguagePolicy
import com.common.lore.core.model.browser.TabTranslationState
import com.common.lore.core.model.browser.TranslationLanguage
import com.common.lore.core.model.browser.TranslationPhase
import dagger.Lazy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.TranslationsController
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Coordinates GeckoView `TranslationsController.RuntimeTranslation` and per-session
 * `SessionTranslation.Delegate` callbacks into an isolated [activeTranslationState] flow.
 */
@Singleton
internal class GeckoTranslationController @Inject constructor(
    private val runtime: Lazy<GeckoRuntime>,
) : BrowserTranslationsDelegate {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val stateByTabId = ConcurrentHashMap<String, TabTranslationState>()
    private val _activeTranslationState = MutableStateFlow(TabTranslationState())
    val activeTranslationState: StateFlow<TabTranslationState> = _activeTranslationState.asStateFlow()

    @Volatile
    private var selectedTabId: String? = null

    @Volatile
    private var cachedFromLanguages: List<TranslationLanguage> = emptyList()

    @Volatile
    private var cachedToLanguages: List<TranslationLanguage> = emptyList()

    @Volatile
    private var cachedSupported: Boolean? = null

    fun onActiveTabChanged(tabId: String?) {
        selectedTabId = tabId
        _activeTranslationState.value = tabId?.let { stateByTabId[it] } ?: TabTranslationState(
            isEngineSupported = cachedSupported ?: false,
            supportedFromLanguages = cachedFromLanguages,
            supportedToLanguages = cachedToLanguages,
        )
    }

    fun onTabClosed(tabId: String) {
        stateByTabId.remove(tabId)
        if (selectedTabId == tabId) {
            _activeTranslationState.value = TabTranslationState()
        }
    }

    fun createSessionDelegate(tabId: String): TranslationsController.SessionTranslation.Delegate = object : TranslationsController.SessionTranslation.Delegate {
        override fun onExpectedTranslate(session: GeckoSession) {
            updateTabState(tabId) { cur ->
                val nextPhase = if (cur.phase == TranslationPhase.TRANSLATED ||
                    cur.phase == TranslationPhase.TRANSLATING
                ) {
                    cur.phase
                } else {
                    TranslationPhase.OFFER_AVAILABLE
                }
                cur.copy(isEngineSupported = true, phase = nextPhase)
            }
            ensureLanguagesPreloaded(tabId)
            refreshNeverTranslateFlag(tabId, session)
        }

        override fun onOfferTranslate(session: GeckoSession) {
            updateTabState(tabId) { cur ->
                if (cur.phase == TranslationPhase.TRANSLATED || cur.phase == TranslationPhase.TRANSLATING) {
                    cur
                } else {
                    cur.copy(isEngineSupported = true, phase = TranslationPhase.OFFER_AVAILABLE)
                }
            }
            ensureLanguagesPreloaded(tabId)
        }

        override fun onTranslationStateChange(
            session: GeckoSession,
            state: TranslationsController.SessionTranslation.TranslationState?,
        ) {
            val prev = stateByTabId[tabId] ?: TabTranslationState(tabId = tabId)
            val mapped = mapSessionTranslationState(
                tabId = tabId,
                previous = prev,
                geckoState = state,
                fromLanguages = cachedFromLanguages,
                toLanguages = cachedToLanguages,
            )
            putAndPublish(tabId, mapped)
            ensureLanguagesPreloaded(tabId)
        }
    }

    fun translateSession(
        tabId: String,
        session: GeckoSession?,
        fromLanguage: String,
        toLanguage: String,
    ) {
        val translator = session?.sessionTranslation ?: return
        updateTabState(tabId) {
            it.copy(
                phase = TranslationPhase.TRANSLATING,
                detectedSourceLanguage = fromLanguage,
                activeTargetLanguage = toLanguage,
                errorMessage = null,
            )
        }
        runOnMainThread {
            val options = TranslationsController.SessionTranslation.TranslationOptions.Builder()
                .downloadModel(true)
                .build()
            translator.translate(fromLanguage, toLanguage, options).accept(
                {
                    updateTabState(tabId) { cur ->
                        cur.copy(phase = TranslationPhase.TRANSLATED, errorMessage = null)
                    }
                },
                { error ->
                    updateTabState(tabId) { cur ->
                        cur.copy(
                            phase = TranslationPhase.ERROR,
                            errorMessage = error?.message ?: "Translation failed",
                        )
                    }
                },
            )
        }
    }

    fun restoreOriginal(tabId: String, session: GeckoSession?) {
        val translator = session?.sessionTranslation ?: return
        runOnMainThread {
            translator.restoreOriginalPage().accept(
                {
                    updateTabState(tabId) { cur ->
                        cur.copy(
                            phase = TranslationPhase.OFFER_AVAILABLE,
                            activeTargetLanguage = null,
                            errorMessage = null,
                        )
                    }
                },
                {},
            )
        }
    }

    fun setNeverTranslateSite(tabId: String, session: GeckoSession?, neverTranslate: Boolean) {
        val translator = session?.sessionTranslation ?: return
        runOnMainThread {
            translator.setNeverTranslateSiteSetting(neverTranslate).accept(
                {
                    updateTabState(tabId) { it.copy(isNeverTranslateSite = neverTranslate) }
                },
                {},
            )
        }
    }

    override suspend fun isSupported(): Boolean {
        cachedSupported?.let { return it }
        val result = awaitGeckoResult { TranslationsController.RuntimeTranslation.isTranslationsEngineSupported() }
        val supported = result == true
        cachedSupported = supported
        return supported
    }

    override suspend fun getSupportedLanguages(): Pair<List<TranslationLanguage>, List<TranslationLanguage>> {
        if (cachedFromLanguages.isNotEmpty() && cachedToLanguages.isNotEmpty()) {
            return cachedFromLanguages to cachedToLanguages
        }
        val support = awaitGeckoResult { TranslationsController.RuntimeTranslation.listSupportedLanguages() }
        val from = support?.fromLanguages.orEmpty().mapNotNull { it.toDomainLanguage() }
        val to = support?.toLanguages.orEmpty().mapNotNull { it.toDomainLanguage() }
        cachedFromLanguages = from
        cachedToLanguages = to
        return from to to
    }

    override suspend fun getLanguageModelStates(): List<LanguageModelInfo> {
        val models = awaitGeckoResult { TranslationsController.RuntimeTranslation.listModelDownloadStates() }.orEmpty()
        return models.mapNotNull { model ->
            val language = model.language.toDomainLanguage() ?: return@mapNotNull null
            LanguageModelInfo(
                language = language,
                status = if (model.isDownloaded == true) {
                    LanguageModelStatus.DOWNLOADED
                } else {
                    LanguageModelStatus.NOT_DOWNLOADED
                },
                sizeBytes = model.size,
            )
        }
    }

    override suspend fun manageLanguageModel(languageCode: String, download: Boolean): Result<Unit> {
        val op = if (download) {
            TranslationsController.RuntimeTranslation.DOWNLOAD
        } else {
            TranslationsController.RuntimeTranslation.DELETE
        }
        val options = TranslationsController.RuntimeTranslation.ModelManagementOptions.Builder()
            .languageToManage(languageCode)
            .operation(op)
            .operationLevel(TranslationsController.RuntimeTranslation.LANGUAGE)
            .build()
        return awaitVoidResult { TranslationsController.RuntimeTranslation.manageLanguageModel(options) }
    }

    override suspend fun getLanguagePolicies(): Map<String, LanguagePolicy> {
        val raw = awaitGeckoResult { TranslationsController.RuntimeTranslation.getLanguageSettings() }.orEmpty()
        return raw.mapValues { (_, value) ->
            when (value) {
                TranslationsController.RuntimeTranslation.ALWAYS -> LanguagePolicy.ALWAYS
                TranslationsController.RuntimeTranslation.NEVER -> LanguagePolicy.NEVER
                else -> LanguagePolicy.OFFER
            }
        }
    }

    override suspend fun setLanguagePolicy(languageCode: String, policy: LanguagePolicy): Result<Unit> {
        val raw = when (policy) {
            LanguagePolicy.ALWAYS -> TranslationsController.RuntimeTranslation.ALWAYS
            LanguagePolicy.NEVER -> TranslationsController.RuntimeTranslation.NEVER
            LanguagePolicy.OFFER -> TranslationsController.RuntimeTranslation.OFFER
        }
        return awaitVoidResult { TranslationsController.RuntimeTranslation.setLanguageSettings(languageCode, raw) }
    }

    override suspend fun getNeverTranslateSites(): List<String> = awaitGeckoResult { TranslationsController.RuntimeTranslation.getNeverTranslateSiteList() }.orEmpty()

    override suspend fun setNeverTranslateSite(origin: String, neverTranslate: Boolean): Result<Unit> = awaitVoidResult {
        TranslationsController.RuntimeTranslation.setNeverTranslateSpecifiedSite(neverTranslate, origin)
    }

    private fun refreshNeverTranslateFlag(tabId: String, session: GeckoSession) {
        val translator = session.sessionTranslation ?: return
        runOnMainThread {
            translator.neverTranslateSiteSetting.accept(
                { never ->
                    if (never != null) {
                        updateTabState(tabId) { it.copy(isNeverTranslateSite = never) }
                    }
                },
                {},
            )
        }
    }

    private fun ensureLanguagesPreloaded(tabId: String) {
        if (cachedFromLanguages.isNotEmpty() && cachedToLanguages.isNotEmpty()) return
        runOnMainThread {
            runtime.get()
            TranslationsController.RuntimeTranslation.listSupportedLanguages().accept(
                { support ->
                    if (support != null) {
                        val from = support.fromLanguages.orEmpty().mapNotNull { it.toDomainLanguage() }
                        val to = support.toLanguages.orEmpty().mapNotNull { it.toDomainLanguage() }
                        cachedFromLanguages = from
                        cachedToLanguages = to
                        updateTabState(tabId) { cur ->
                            cur.copy(
                                supportedFromLanguages = from,
                                supportedToLanguages = to,
                            )
                        }
                    }
                },
                {},
            )
        }
    }

    private fun TranslationsController.Language?.toDomainLanguage(): TranslationLanguage? {
        val code = this?.code?.takeIf { it.isNotBlank() } ?: return null
        val displayName = localizedDisplayName?.takeIf { it.isNotBlank() } ?: code
        return TranslationLanguage(code = code, localizedName = displayName)
    }

    private fun updateTabState(
        tabId: String,
        transform: (TabTranslationState) -> TabTranslationState,
    ) {
        val cur = stateByTabId[tabId] ?: TabTranslationState(
            tabId = tabId,
            isEngineSupported = cachedSupported ?: true,
            phase = TranslationPhase.IDLE,
            supportedFromLanguages = cachedFromLanguages,
            supportedToLanguages = cachedToLanguages,
        )
        putAndPublish(tabId, transform(cur))
    }

    private fun putAndPublish(tabId: String, next: TabTranslationState) {
        stateByTabId[tabId] = next
        if (selectedTabId == tabId) {
            _activeTranslationState.value = next
        }
    }

    private suspend fun <T> awaitGeckoResult(block: () -> GeckoResult<T>): T? = suspendCancellableCoroutine { cont ->
        runOnMainThread {
            runtime.get()
            runCatching(block).getOrNull()?.accept(
                { value -> if (cont.isActive) cont.resume(value) },
                { if (cont.isActive) cont.resume(null) },
            ) ?: run { if (cont.isActive) cont.resume(null) }
        }
    }

    private suspend fun awaitVoidResult(block: () -> GeckoResult<Void>): Result<Unit> = suspendCancellableCoroutine { cont ->
        runOnMainThread {
            runtime.get()
            runCatching(block).getOrNull()?.accept(
                { if (cont.isActive) cont.resume(Result.success(Unit)) },
                { err -> if (cont.isActive) cont.resume(Result.failure(err ?: IllegalStateException("Translation operation failed"))) },
            ) ?: run {
                if (cont.isActive) cont.resume(Result.failure(IllegalStateException("Translation operation unavailable")))
            }
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        internal fun mapSessionTranslationState(
            tabId: String,
            previous: TabTranslationState,
            geckoState: TranslationsController.SessionTranslation.TranslationState?,
            fromLanguages: List<TranslationLanguage>,
            toLanguages: List<TranslationLanguage>,
        ): TabTranslationState {
            if (geckoState == null) return previous.copy(tabId = tabId)
            val detected = geckoState.detectedLanguages
            val pair = geckoState.requestedTranslationPair
            val hasError = !geckoState.error.isNullOrBlank()
            val isEngineReady = geckoState.isEngineReady == true
            val hasPair = !pair?.fromLanguage.isNullOrBlank() && !pair?.toLanguage.isNullOrBlank()
            val hasVisibleChange = geckoState.hasVisibleChange == true
            val isDocSupported = detected?.isDocLangTagSupported == true

            val nextPhase = when {
                hasError -> TranslationPhase.ERROR
                hasPair && !isEngineReady -> TranslationPhase.DOWNLOADING_MODEL
                hasPair && hasVisibleChange -> TranslationPhase.TRANSLATED
                hasPair -> TranslationPhase.TRANSLATING
                isDocSupported -> TranslationPhase.OFFER_AVAILABLE
                else -> TranslationPhase.IDLE
            }

            return previous.copy(
                tabId = tabId,
                isEngineSupported = true,
                phase = nextPhase,
                detectedSourceLanguage = detected?.docLangTag ?: pair?.fromLanguage ?: previous.detectedSourceLanguage,
                activeTargetLanguage = pair?.toLanguage ?: detected?.userLangTag ?: Locale.getDefault().language,
                supportedFromLanguages = fromLanguages.ifEmpty { previous.supportedFromLanguages },
                supportedToLanguages = toLanguages.ifEmpty { previous.supportedToLanguages },
                errorMessage = geckoState.error,
            )
        }
    }
}
