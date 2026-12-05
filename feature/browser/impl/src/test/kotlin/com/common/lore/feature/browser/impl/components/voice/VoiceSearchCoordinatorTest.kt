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

import android.speech.SpeechRecognizer
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VoiceSearchCoordinatorTest {

    private class FakeSpeechRecognizerClient(
        var available: Boolean = true,
        var failOnStart: Boolean = false,
    ) : SpeechRecognizerClient {
        var lastCallbacks: SpeechRecognizerClient.Callbacks? = null
        var startCount: Int = 0
        var stopCount: Int = 0
        var cancelCount: Int = 0
        var destroyCount: Int = 0

        override fun isRecognitionAvailable(): Boolean = available

        override fun startListening(languageTag: String?, callbacks: SpeechRecognizerClient.Callbacks) {
            if (failOnStart) error("Recognizer failed")
            startCount += 1
            lastCallbacks = callbacks
        }

        override fun stopListening() {
            stopCount += 1
        }

        override fun cancel() {
            cancelCount += 1
        }

        override fun destroy() {
            destroyCount += 1
        }
    }

    @Test
    fun unavailableDeviceReportsErrorUnavailableWithoutRequestingPermission() {
        val client = FakeSpeechRecognizerClient(available = false)
        var requested = false
        val coordinator = VoiceSearchCoordinator(client) {}

        coordinator.requestStart(
            hasAudioPermission = false,
            requestPermission = { requested = true },
        )

        assertThat(requested).isFalse()
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.ERROR_UNAVAILABLE)
    }

    @Test
    fun missingPermissionEntersRequestingAndMapsDeniedBranches() {
        val client = FakeSpeechRecognizerClient(available = true)
        var requested = false
        val coordinator = VoiceSearchCoordinator(client) {}

        coordinator.requestStart(
            hasAudioPermission = false,
            requestPermission = { requested = true },
        )
        assertThat(requested).isTrue()
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.REQUESTING_PERMISSION)

        coordinator.onPermissionResult(granted = false, shouldShowRationale = true)
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY)

        coordinator.onPermissionResult(granted = false, shouldShowRationale = false)
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.PERMISSION_DENIED_PERMANENT)
    }

    @Test
    fun partialAndFinalResultsUpdateTranscriptSubmitQueryAndResetToIdle() {
        val client = FakeSpeechRecognizerClient(available = true)
        val submitted = mutableListOf<String>()
        val coordinator = VoiceSearchCoordinator(client) { submitted += it }

        coordinator.requestStart(hasAudioPermission = true, requestPermission = {})
        assertThat(client.startCount).isEqualTo(1)
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.LISTENING)

        val callbacks = client.lastCallbacks!!
        callbacks.onRmsChanged(4.0f)
        assertThat(coordinator.rmsLevelFlow.value).isEqualTo(0.5f)

        callbacks.onPartialResult("mozilla fire")
        assertThat(coordinator.uiState.value.partialTranscript).isEqualTo("mozilla fire")

        callbacks.onEndOfSpeech()
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.PROCESSING)
        assertThat(coordinator.rmsLevelFlow.value).isEqualTo(0f)

        callbacks.onFinalResult("  mozilla firefox  ")
        assertThat(submitted).containsExactly("mozilla firefox")
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.IDLE)
        assertThat(coordinator.uiState.value.partialTranscript).isEmpty()
    }

    @Test
    fun recognizerErrorsMapToExpectedUiStates() {
        val client = FakeSpeechRecognizerClient(available = true)
        val coordinator = VoiceSearchCoordinator(client) {}
        coordinator.requestStart(hasAudioPermission = true, requestPermission = {})
        val callbacks = client.lastCallbacks!!

        callbacks.onError(SpeechRecognizer.ERROR_NO_MATCH)
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.ERROR_NO_MATCH)

        callbacks.onError(SpeechRecognizer.ERROR_NETWORK)
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.ERROR_NETWORK)

        callbacks.onError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY)

        callbacks.onFinalResult("   ")
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.ERROR_NO_MATCH)
    }

    @Test
    fun dismissAndDisposeCancelAndReleaseRecognizer() {
        val client = FakeSpeechRecognizerClient(available = true)
        val coordinator = VoiceSearchCoordinator(client) {}
        coordinator.requestStart(hasAudioPermission = true, requestPermission = {})

        coordinator.dismiss()
        assertThat(client.cancelCount).isEqualTo(1)
        assertThat(coordinator.uiState.value.status).isEqualTo(VoiceSearchStatus.IDLE)

        coordinator.dispose()
        assertThat(client.destroyCount).isEqualTo(1)
    }

    @Test
    fun statusHelpersClassifyActiveAndErrorStatesAccurately() {
        assertThat(VoiceSearchStatus.IDLE.isPillVoiceActive).isFalse()
        assertThat(VoiceSearchStatus.IDLE.isError).isFalse()

        assertThat(VoiceSearchStatus.REQUESTING_PERMISSION.isPillVoiceActive).isTrue()
        assertThat(VoiceSearchStatus.LISTENING.isPillVoiceActive).isTrue()
        assertThat(VoiceSearchStatus.PROCESSING.isPillVoiceActive).isTrue()

        assertThat(VoiceSearchStatus.ERROR_NO_MATCH.isPillVoiceActive).isFalse()
        assertThat(VoiceSearchStatus.ERROR_NO_MATCH.isError).isTrue()
        assertThat(VoiceSearchStatus.ERROR_NETWORK.isError).isTrue()
        assertThat(VoiceSearchStatus.ERROR_UNAVAILABLE.isError).isTrue()
        assertThat(VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY.isError).isTrue()
        assertThat(VoiceSearchStatus.PERMISSION_DENIED_PERMANENT.isError).isTrue()
    }
}
