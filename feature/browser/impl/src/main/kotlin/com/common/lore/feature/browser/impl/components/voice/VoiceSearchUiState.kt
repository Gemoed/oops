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

/**
 * Lifecycle status of the headless in-app voice recognition session.
 */
enum class VoiceSearchStatus {
    IDLE,
    REQUESTING_PERMISSION,
    LISTENING,
    PROCESSING,
    PERMISSION_DENIED_TEMPORARY,
    PERMISSION_DENIED_PERMANENT,
    ERROR_NO_MATCH,
    ERROR_NETWORK,
    ERROR_UNAVAILABLE,
}

/**
 * Low-frequency UI state for [VoiceSearchOverlay]. High-frequency microphone RMS
 * amplitude updates live in a dedicated `StateFlow<Float>` on [VoiceSearchCoordinator]
 * so audio ticks never invalidate parent composition.
 */
data class VoiceSearchUiState(
    val status: VoiceSearchStatus = VoiceSearchStatus.IDLE,
    val partialTranscript: String = "",
    val errorDetail: String? = null,
)
