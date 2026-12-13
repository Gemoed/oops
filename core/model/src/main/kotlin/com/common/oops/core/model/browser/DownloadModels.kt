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
package com.common.oops.core.model.browser

/**
 * Lifecycle state of an in-app tracked download.
 */
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

/**
 * Failure reason classified by the download transfer runner.
 */
enum class DownloadFailureReason {
    NETWORK_ERROR,
    INSUFFICIENT_STORAGE,
    SERVER_ERROR,
    UNKNOWN,
}

/**
 * Immutable download item surfaced in the Downloads manager and notifications.
 */
data class DownloadRecord(
    val id: String,
    val fileName: String,
    val url: String,
    val mimeType: String? = null,
    val destinationUri: String? = null,
    val partialFilePath: String? = null,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long? = null,
    val eTag: String? = null,
    val supportsRanges: Boolean = false,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val failureReason: DownloadFailureReason? = null,
    val isPrivate: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

/**
 * Isolated high-frequency download transfer progress, decoupled from [DownloadRecord]
 * structural list updates so progress ticks only recompose leaf progress indicators.
 */
data class DownloadProgress(
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val fraction: Float = if (totalBytes != null && totalBytes > 0L) {
        (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    },
)

/**
 * Request payload to enqueue a new download into [com.common.oops.core.data.downloads.DownloadRepository].
 */
data class EnqueueDownloadRequest(
    val id: String,
    val fileName: String,
    val url: String,
    val mimeType: String? = null,
    val totalBytes: Long? = null,
    val isPrivate: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Download lifecycle events emitted from `:core:browser` to `:core:data` without leaking GeckoView types.
 */
sealed interface BrowserDownloadEvent {
    data class Enqueue(val request: EnqueueDownloadRequest) : BrowserDownloadEvent

    data class DirectCompleted(
        val id: String,
        val fileName: String,
        val url: String,
        val mimeType: String?,
        val destinationUri: String,
        val bytesDownloaded: Long,
        val isPrivate: Boolean,
    ) : BrowserDownloadEvent

    data class DirectFailed(
        val id: String,
        val fileName: String,
        val url: String,
        val mimeType: String?,
        val reason: DownloadFailureReason,
        val isPrivate: Boolean,
    ) : BrowserDownloadEvent
}
