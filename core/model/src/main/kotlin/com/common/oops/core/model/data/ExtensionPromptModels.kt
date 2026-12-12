/*
 * Copyright 2026 Oops Project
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
package com.common.oops.core.model.data

enum class ExtensionDisabledReason {
    UNSUPPORTED,
    BLOCKLISTED,
    SOFT_BLOCKED,
    NOT_CORRECTLY_SIGNED,
    INCOMPATIBLE,
    USER_REQUESTED,
}

enum class ExtensionInstallMethod {
    MANAGER,
    FROM_FILE,
    ONBOARDING,
    RTAMO,
}

sealed interface ExtensionInstallError {
    data object UserCancelled : ExtensionInstallError

    data class Blocklisted(
        val extensionId: String?,
        val extensionName: String?,
        val extensionVersion: String?,
    ) : ExtensionInstallError

    data class SoftBlocked(
        val extensionId: String?,
        val extensionName: String?,
        val extensionVersion: String?,
    ) : ExtensionInstallError

    data object CorruptFile : ExtensionInstallError

    data object NetworkFailure : ExtensionInstallError

    data object NotSigned : ExtensionInstallError

    data class Incompatible(
        val extensionName: String?,
    ) : ExtensionInstallError

    data class AdminInstallOnly(
        val extensionName: String?,
    ) : ExtensionInstallError

    data class UnsupportedAddonType(
        val extensionName: String?,
    ) : ExtensionInstallError

    data class Unknown(
        val extensionName: String?,
    ) : ExtensionInstallError
}

sealed interface ExtensionPromptRequest {
    data class InstallationRequested(
        val url: String,
        val name: String?,
        val iconUrl: String?,
        val method: ExtensionInstallMethod,
    ) : ExtensionPromptRequest

    data class InstallationFailed(
        val extensionId: String?,
        val extensionName: String?,
        val extensionVersion: String?,
        val error: ExtensionInstallError,
    ) : ExtensionPromptRequest

    data class RequiredPermissions(
        val instanceId: String,
        val extension: Extension,
        val permissions: List<String>,
        val origins: List<String>,
        val dataCollectionPermissions: List<String>,
    ) : ExtensionPromptRequest

    data class OptionalPermissions(
        val instanceId: String,
        val extension: Extension,
        val permissions: List<String>,
        val origins: List<String>,
        val dataCollectionPermissions: List<String>,
    ) : ExtensionPromptRequest

    data class UpdatePermissions(
        val instanceId: String,
        val extension: Extension,
        val newPermissions: List<String>,
        val newOrigins: List<String>,
        val newDataCollectionPermissions: List<String>,
    ) : ExtensionPromptRequest

    data class PostInstallation(
        val extension: Extension,
    ) : ExtensionPromptRequest
}

data class PendingExtensionUpdate(
    val extensionId: String,
    val instanceId: String,
    val permissions: List<String> = emptyList(),
    val origins: List<String> = emptyList(),
    val dataCollectionPermissions: List<String> = emptyList(),
    val needsAttention: Boolean = false,
)

enum class ExtensionUpdateStatus {
    NOT_INSTALLED,
    SUCCESSFULLY_UPDATED,
    NO_UPDATE_AVAILABLE,
    ERROR,
}

data class ExtensionUpdateAttempt(
    val extensionId: String,
    val attemptEpochMs: Long,
    val status: ExtensionUpdateStatus,
    val errorMessage: String? = null,
)

data class ExtensionProcessState(
    val isProcessDisabled: Boolean = false,
    val shouldShowCrashPrompt: Boolean = false,
)

data class ExtensionPopupSession(
    val extensionId: String,
    val title: String,
)

data class ExtensionOptionsPageRequest(
    val instanceId: String,
    val extensionId: String,
    val title: String,
    val url: String,
    val openInTab: Boolean,
)

interface ExtensionCancellableInstall {
    fun cancel()
}

data class ExtensionUpdateStatusResult(
    val status: ExtensionUpdateStatus,
    val errorMessage: String? = null,
)
