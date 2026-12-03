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

enum class SitePermissionType {
    LOCATION,
    CAMERA,
    MICROPHONE,
    NOTIFICATIONS,
    PERSISTENT_STORAGE,
    CROSS_SITE_COOKIES,
    LOCAL_NETWORK_DEVICES,
}

enum class PermissionDecision {
    ALLOW,
    DENY,
}

sealed interface BrowserInteractionRequest {
    val requestId: String

    data class ScriptAlert(
        override val requestId: String,
        val title: String,
        val message: String,
    ) : BrowserInteractionRequest

    data class ScriptConfirm(
        override val requestId: String,
        val title: String,
        val message: String,
    ) : BrowserInteractionRequest

    data class ScriptPrompt(
        override val requestId: String,
        val title: String,
        val message: String,
        val defaultValue: String,
    ) : BrowserInteractionRequest

    data class FileUpload(
        override val requestId: String,
        val mimeTypes: List<String>,
        val allowMultiple: Boolean,
    ) : BrowserInteractionRequest

    data class OsPermission(
        override val requestId: String,
        val androidPermissions: List<String>,
    ) : BrowserInteractionRequest

    data class SitePermission(
        override val requestId: String,
        val origin: String,
        val permissions: Set<SitePermissionType>,
    ) : BrowserInteractionRequest

    data class DownloadConfirmation(
        override val requestId: String,
        val fileName: String,
        val url: String,
        val mimeType: String?,
        val contentLengthBytes: Long?,
    ) : BrowserInteractionRequest
}
