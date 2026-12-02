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
package com.common.lore.feature.browser.impl.components.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * Abstraction over Android [SpeechRecognizer] enabling headless production execution and
 * deterministic pure-JVM unit tests without Robolectric.
 */
internal interface SpeechRecognizerClient {
    fun isRecognitionAvailable(): Boolean
    fun startListening(languageTag: String?, callbacks: Callbacks)
    fun stopListening()
    fun cancel()
    fun destroy()

    interface Callbacks {
        fun onReadyForSpeech()
        fun onBeginningOfSpeech()
        fun onRmsChanged(rmsDb: Float)
        fun onEndOfSpeech()
        fun onPartialResult(transcript: String)
        fun onFinalResult(transcript: String)
        fun onError(errorCode: Int)
    }
}

internal class AndroidSpeechRecognizerClient(
    private val context: Context,
) : SpeechRecognizerClient {

    private var recognizer: SpeechRecognizer? = null

    override fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    override fun startListening(languageTag: String?, callbacks: SpeechRecognizerClient.Callbacks) {
        val instance = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            recognizer = it
        }
        instance.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = callbacks.onReadyForSpeech()
                override fun onBeginningOfSpeech() = callbacks.onBeginningOfSpeech()
                override fun onRmsChanged(rmsdB: Float) = callbacks.onRmsChanged(rmsdB)
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = callbacks.onEndOfSpeech()
                override fun onError(error: Int) = callbacks.onError(error)

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }
                        ?.trim()
                        .orEmpty()
                    if (text.isNotEmpty()) {
                        callbacks.onPartialResult(text)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }
                        ?.trim()
                        .orEmpty()
                    callbacks.onFinalResult(text)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag ?: Locale.getDefault().toLanguageTag())
        }
        instance.startListening(intent)
    }

    override fun stopListening() {
        recognizer?.stopListening()
    }

    override fun cancel() {
        recognizer?.cancel()
    }

    override fun destroy() {
        recognizer?.destroy()
        recognizer = null
    }
}

/**
 * Coordinates headless in-app speech recognition without launching Google's system voice UI.
 */
internal class VoiceSearchCoordinator(
    private val client: SpeechRecognizerClient,
    private val onRecognizedQuery: (String) -> Unit,
) {
    private val _uiState = MutableStateFlow(VoiceSearchUiState())
    val uiState: StateFlow<VoiceSearchUiState> = _uiState.asStateFlow()

    private val _rmsLevelFlow = MutableStateFlow(0f)
    val rmsLevelFlow: StateFlow<Float> = _rmsLevelFlow.asStateFlow()

    private val callbacks = object : SpeechRecognizerClient.Callbacks {
        override fun onReadyForSpeech() {
            _uiState.update {
                it.copy(
                    status = VoiceSearchStatus.LISTENING,
                    partialTranscript = "",
                    errorDetail = null,
                )
            }
        }

        override fun onBeginningOfSpeech() {
            _uiState.update {
                it.copy(status = VoiceSearchStatus.LISTENING, errorDetail = null)
            }
        }

        override fun onRmsChanged(rmsDb: Float) {
            // SpeechRecognizer RMS dB typically spans -2 dB (quiet) to +10 dB (loud).
            _rmsLevelFlow.value = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onEndOfSpeech() {
            _rmsLevelFlow.value = 0f
            _uiState.update { current ->
                if (current.status == VoiceSearchStatus.LISTENING) {
                    current.copy(status = VoiceSearchStatus.PROCESSING)
                } else {
                    current
                }
            }
        }

        override fun onPartialResult(transcript: String) {
            val clean = transcript.trim()
            if (clean.isEmpty()) return
            _uiState.update { it.copy(partialTranscript = clean) }
        }

        override fun onFinalResult(transcript: String) {
            _rmsLevelFlow.value = 0f
            val finalQuery = transcript.trim()
            if (finalQuery.isEmpty()) {
                _uiState.update {
                    it.copy(
                        status = VoiceSearchStatus.ERROR_NO_MATCH,
                        partialTranscript = "",
                    )
                }
                return
            }
            _uiState.value = VoiceSearchUiState(status = VoiceSearchStatus.IDLE)
            onRecognizedQuery(finalQuery)
        }

        override fun onError(errorCode: Int) {
            _rmsLevelFlow.value = 0f
            val nextStatus = mapRecognizerError(errorCode) ?: return
            _uiState.update {
                it.copy(
                    status = nextStatus,
                    errorDetail = null,
                )
            }
        }
    }

    fun requestStart(
        hasAudioPermission: Boolean,
        requestPermission: () -> Unit,
        languageTag: String? = null,
    ) {
        if (!client.isRecognitionAvailable()) {
            _uiState.value = VoiceSearchUiState(status = VoiceSearchStatus.ERROR_UNAVAILABLE)
            return
        }
        if (!hasAudioPermission) {
            _uiState.value = VoiceSearchUiState(status = VoiceSearchStatus.REQUESTING_PERMISSION)
            requestPermission()
            return
        }
        startListeningInternal(languageTag)
    }

    fun onPermissionResult(
        granted: Boolean,
        shouldShowRationale: Boolean,
        languageTag: String? = null,
    ) {
        if (granted) {
            if (!client.isRecognitionAvailable()) {
                _uiState.value = VoiceSearchUiState(status = VoiceSearchStatus.ERROR_UNAVAILABLE)
            } else {
                startListeningInternal(languageTag)
            }
        } else {
            val nextStatus = if (shouldShowRationale) {
                VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY
            } else {
                VoiceSearchStatus.PERMISSION_DENIED_PERMANENT
            }
            _uiState.value = VoiceSearchUiState(status = nextStatus)
        }
    }

    fun retry(hasAudioPermission: Boolean, requestPermission: () -> Unit, languageTag: String? = null) {
        requestStart(
            hasAudioPermission = hasAudioPermission,
            requestPermission = requestPermission,
            languageTag = languageTag,
        )
    }

    fun stopAndFinish() {
        _rmsLevelFlow.value = 0f
        _uiState.update { it.copy(status = VoiceSearchStatus.PROCESSING) }
        client.stopListening()
    }

    fun dismiss() {
        _rmsLevelFlow.value = 0f
        client.cancel()
        _uiState.value = VoiceSearchUiState(status = VoiceSearchStatus.IDLE)
    }

    fun dispose() {
        _rmsLevelFlow.value = 0f
        client.cancel()
        client.destroy()
    }

    private fun startListeningInternal(languageTag: String?) {
        _rmsLevelFlow.value = 0f
        _uiState.value = VoiceSearchUiState(status = VoiceSearchStatus.LISTENING)
        runCatching {
            client.startListening(languageTag = languageTag, callbacks = callbacks)
        }.onFailure {
            _rmsLevelFlow.value = 0f
            _uiState.value = VoiceSearchUiState(status = VoiceSearchStatus.ERROR_UNAVAILABLE)
        }
    }

    private fun mapRecognizerError(errorCode: Int): VoiceSearchStatus? = when (errorCode) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY

        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
        SpeechRecognizer.ERROR_AUDIO,
        -> VoiceSearchStatus.ERROR_NO_MATCH

        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        -> VoiceSearchStatus.ERROR_NETWORK

        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> null

        else -> VoiceSearchStatus.ERROR_UNAVAILABLE
    }
}
