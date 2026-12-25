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
package com.common.oops.core.model.update

/**
 * A single downloadable asset attached to a GitHub release.
 */
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val digestSha256: String? = null,
)

/**
 * Parsed GitHub release metadata. Only draft=false, prerelease=false tags matching the
 * configured prefix + semantic version are considered by the selector.
 */
data class ReleaseDescriptor(
    val tagName: String,
    val versionName: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val assets: List<ReleaseAsset>,
    val publishedAtEpochMs: Long = 0L,
    val htmlUrl: String = "",
)

/**
 * Resolved, installable update candidate.
 */
data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val abi: String,
    val apkAssetName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val sha256Hex: String?,
    val releaseUrl: String,
    val publishedAtEpochMs: Long,
)

enum class UpdateError {
    OFFLINE,
    RATE_LIMITED,
    SERVER_ERROR,
    MALFORMED_METADATA,
    DOWNLOAD_FAILED,
    CHECKSUM_MISSING,
    CHECKSUM_MISMATCH,
    PERMISSION_DENIED,
    INSTALLER_REJECTED,
    UNKNOWN,
}

enum class UpdateStage {
    CHECK,
    DOWNLOAD,
    VERIFY,
    PERMISSION,
    INSTALL,
}

/**
 * Observable self-update state. [NotOffered] hides the update section entirely.
 */
sealed interface UpdateState {
    data object NotOffered : UpdateState
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(
        val info: UpdateInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long?,
    ) : UpdateState

    data class Verifying(val info: UpdateInfo) : UpdateState
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    data class Installing(val info: UpdateInfo) : UpdateState
    data object NoCompatibleUpdate : UpdateState
    data class Failed(
        val stage: UpdateStage,
        val error: UpdateError,
        val retryable: Boolean,
    ) : UpdateState
}

/**
 * Persisted pending update download/install metadata used for process-death reconciliation.
 */
data class PendingUpdate(
    val downloadId: Long? = null,
    val versionName: String? = null,
    val abi: String? = null,
    val apkAssetName: String? = null,
    val apkPath: String? = null,
    val sha256Hex: String? = null,
    val releaseUrl: String? = null,
    val enqueuedAtMs: Long? = null,
    val stage: String? = null,
) {
    val isActive: Boolean
        get() = (downloadId ?: 0L) > 0L ||
            !versionName.isNullOrBlank() ||
            !apkPath.isNullOrBlank()

    companion object {
        const val STAGE_DOWNLOADING = "downloading"
        const val STAGE_VERIFYING = "verifying"
        const val STAGE_NEEDS_PERMISSION = "needs_permission"
        const val STAGE_INSTALLING = "installing"
    }
}
