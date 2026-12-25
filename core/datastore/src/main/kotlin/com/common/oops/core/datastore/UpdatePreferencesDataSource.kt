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
package com.common.oops.core.datastore

import androidx.datastore.core.DataStore
import com.common.oops.core.datastore.di.TelemetryUpdateDataStore
import com.common.oops.core.model.update.PendingUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages updater throttle and pending download/install metadata in `telemetry_update.pb`.
 */
@Singleton
class UpdatePreferencesDataSource @Inject constructor(
    @TelemetryUpdateDataStore private val dataStore: DataStore<TelemetryUpdatePreferences>,
) {
    val preferences: Flow<UpdatePreferences> = dataStore.data.map { it.update }

    suspend fun lastCheckEpochMs(): Long? {
        val update = dataStore.data.first().update
        return update.lastCheckEpochMs.takeIf { update.hasLastCheckEpochMs() }
    }

    suspend fun setLastCheckEpochMs(epochMs: Long) {
        update { current ->
            current.toBuilder().setLastCheckEpochMs(epochMs).build()
        }
    }

    suspend fun readPending(): PendingUpdate {
        val update = dataStore.data.first().update
        return PendingUpdate(
            downloadId = if (update.hasPendingDownloadId()) {
                update.pendingDownloadId.trim().toLongOrNull()
            } else {
                null
            },
            versionName = update.pendingVersionName.takeIf {
                update.hasPendingVersionName() && it.isNotBlank()
            },
            abi = update.pendingAbi.takeIf { update.hasPendingAbi() && it.isNotBlank() },
            apkAssetName = update.pendingApkAssetName.takeIf {
                update.hasPendingApkAssetName() && it.isNotBlank()
            },
            apkPath = update.pendingApkPath.takeIf { update.hasPendingApkPath() && it.isNotBlank() },
            sha256Hex = update.pendingSha256.takeIf {
                update.hasPendingSha256() && it.isNotBlank()
            },
            releaseUrl = update.pendingReleaseUrl.takeIf {
                update.hasPendingReleaseUrl() && it.isNotBlank()
            },
            enqueuedAtMs = update.pendingEnqueuedAtMs.takeIf { update.hasPendingEnqueuedAtMs() },
            stage = update.pendingStage.takeIf { update.hasPendingStage() && it.isNotBlank() },
        )
    }

    suspend fun writePending(pending: PendingUpdate) {
        val downloadId = pending.downloadId
        val versionName = pending.versionName
        val abi = pending.abi
        val apkAssetName = pending.apkAssetName
        val apkPath = pending.apkPath
        val sha256Hex = pending.sha256Hex
        val releaseUrl = pending.releaseUrl
        val enqueuedAtMs = pending.enqueuedAtMs
        val stage = pending.stage
        update { current ->
            val builder = current.toBuilder()
            if (downloadId != null) {
                builder.setPendingDownloadId(downloadId.toString())
            } else {
                builder.clearPendingDownloadId()
            }
            if (versionName != null) {
                builder.setPendingVersionName(versionName)
            } else {
                builder.clearPendingVersionName()
            }
            if (abi != null) {
                builder.setPendingAbi(abi)
            } else {
                builder.clearPendingAbi()
            }
            if (apkAssetName != null) {
                builder.setPendingApkAssetName(apkAssetName)
            } else {
                builder.clearPendingApkAssetName()
            }
            if (apkPath != null) {
                builder.setPendingApkPath(apkPath)
            } else {
                builder.clearPendingApkPath()
            }
            if (sha256Hex != null) {
                builder.setPendingSha256(sha256Hex)
            } else {
                builder.clearPendingSha256()
            }
            if (releaseUrl != null) {
                builder.setPendingReleaseUrl(releaseUrl)
            } else {
                builder.clearPendingReleaseUrl()
            }
            if (enqueuedAtMs != null) {
                builder.setPendingEnqueuedAtMs(enqueuedAtMs)
            } else {
                builder.clearPendingEnqueuedAtMs()
            }
            if (stage != null) {
                builder.setPendingStage(stage)
            } else {
                builder.clearPendingStage()
            }
            builder.build()
        }
    }

    suspend fun setPendingStage(stage: String?) {
        update { current ->
            val builder = current.toBuilder()
            if (stage != null) {
                builder.setPendingStage(stage)
            } else {
                builder.clearPendingStage()
            }
            builder.build()
        }
    }

    suspend fun clearPending() {
        update { current ->
            current.toBuilder()
                .clearPendingDownloadId()
                .clearPendingVersionName()
                .clearPendingAbi()
                .clearPendingApkAssetName()
                .clearPendingApkPath()
                .clearPendingSha256()
                .clearPendingReleaseUrl()
                .clearPendingEnqueuedAtMs()
                .clearPendingStage()
                .build()
        }
    }

    private suspend fun update(transform: (UpdatePreferences) -> UpdatePreferences) {
        dataStore.updateData { root ->
            root.toBuilder()
                .setUpdate(transform(root.update))
                .build()
        }
    }
}
