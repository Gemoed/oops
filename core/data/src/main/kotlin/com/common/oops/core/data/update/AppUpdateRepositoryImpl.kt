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
package com.common.oops.core.data.update

import android.content.pm.PackageInstaller
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.datastore.UpdatePreferencesDataSource
import com.common.oops.core.model.runtime.AppUpdateRuntimeConfig
import com.common.oops.core.model.update.PendingUpdate
import com.common.oops.core.model.update.UpdateError
import com.common.oops.core.model.update.UpdateInfo
import com.common.oops.core.model.update.UpdateStage
import com.common.oops.core.model.update.UpdateState
import com.common.oops.core.network.GithubReleaseNetworkDataSource
import com.common.oops.core.network.GithubReleasesResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppUpdateRepositoryImpl @Inject constructor(
    private val runtimeConfig: AppUpdateRuntimeConfig,
    private val releaseDataSource: GithubReleaseNetworkDataSource,
    private val preferences: UpdatePreferencesDataSource,
    private val downloadPort: UpdateDownloadPort,
    private val verifier: UpdateVerifierPort,
    private val installPort: UpdateInstallPort,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : AppUpdateRepository {

    internal var clock: () -> Long = System::currentTimeMillis

    private val _state = MutableStateFlow<UpdateState>(
        if (runtimeConfig.offered) UpdateState.Idle else UpdateState.NotOffered,
    )
    override val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val checkMutex = Mutex()
    private var retainedInfo: UpdateInfo? = null

    override fun checkForUpdates(manual: Boolean) {
        if (!runtimeConfig.offered) return
        val current = _state.value
        if (current is UpdateState.Checking ||
            current is UpdateState.Downloading ||
            current is UpdateState.Verifying ||
            current is UpdateState.Installing ||
            current is UpdateState.NeedsPermission
        ) {
            return
        }
        appScope.launch { checkForUpdatesInternal(manual) }
    }

    override suspend fun autoCheckIfDue() {
        if (!runtimeConfig.offered) return
        val now = clock()
        val lastCheck = preferences.lastCheckEpochMs()
        if (lastCheck != null && now - lastCheck < CHECK_THROTTLE_MS) return
        checkForUpdatesInternal(manual = false)
    }

    internal suspend fun checkForUpdatesInternal(manual: Boolean) {
        if (!runtimeConfig.offered) return
        if (!checkMutex.tryLock()) return
        try {
            val previousState = _state.value
            _state.value = UpdateState.Checking
            val result = releaseDataSource.fetchReleases(
                repository = runtimeConfig.repository,
                userAgent = runtimeConfig.userAgent,
            )
            val completedAt = clock()
            when (result) {
                is GithubReleasesResult.Failure -> {
                    preferences.setLastCheckEpochMs(completedAt)
                    if (manual) {
                        _state.value = UpdateState.Failed(
                            stage = UpdateStage.CHECK,
                            error = result.error,
                            retryable = true,
                        )
                    } else {
                        _state.value = previousState.takeUnless { it is UpdateState.Checking }
                            ?: UpdateState.Idle
                    }
                }

                is GithubReleasesResult.Success -> {
                    val selection = AppUpdateSelection.select(result.releases, runtimeConfig)
                    val newState = when (selection) {
                        AppUpdateSelection.Result.UpToDate -> {
                            retainedInfo = null
                            UpdateState.UpToDate
                        }

                        AppUpdateSelection.Result.NoCompatibleUpdate -> UpdateState.NoCompatibleUpdate

                        is AppUpdateSelection.Result.Available -> {
                            retainedInfo = selection.info
                            UpdateState.Available(selection.info)
                        }
                    }
                    _state.value = if (!manual && newState is UpdateState.NoCompatibleUpdate) {
                        previousState.takeUnless { it is UpdateState.Checking } ?: UpdateState.Idle
                    } else {
                        newState
                    }
                    preferences.setLastCheckEpochMs(completedAt)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            if (manual) {
                _state.value = UpdateState.Failed(UpdateStage.CHECK, UpdateError.UNKNOWN, retryable = true)
            } else if (_state.value is UpdateState.Checking) {
                _state.value = UpdateState.Idle
            }
        } finally {
            checkMutex.unlock()
        }
    }

    override fun downloadUpdate() {
        if (!runtimeConfig.offered) return
        val info = when (val current = _state.value) {
            is UpdateState.Available -> current.info

            is UpdateState.Failed -> if (
                current.stage == UpdateStage.DOWNLOAD || current.stage == UpdateStage.VERIFY
            ) {
                retainedInfo
            } else {
                null
            }

            else -> null
        } ?: return
        appScope.launch { startDownload(info) }
    }

    internal suspend fun startDownload(info: UpdateInfo) {
        if (_state.value is UpdateState.Downloading ||
            _state.value is UpdateState.Verifying ||
            _state.value is UpdateState.Installing
        ) {
            return
        }
        retainedInfo = info
        val apkFile = downloadPort.fileFor(info.apkAssetName)
        val basePending = PendingUpdate(
            downloadId = null,
            versionName = info.versionName,
            abi = info.abi,
            apkAssetName = info.apkAssetName,
            apkPath = apkFile.absolutePath,
            sha256Hex = info.sha256Hex,
            releaseUrl = info.apkUrl,
            enqueuedAtMs = clock(),
            stage = PendingUpdate.STAGE_DOWNLOADING,
        )
        preferences.writePending(basePending)
        _state.value = UpdateState.Downloading(
            info = info,
            bytesDownloaded = 0L,
            totalBytes = info.apkSizeBytes.takeIf { it > 0L },
        )
        val enqueueResult = downloadPort.enqueue(info)
        if (enqueueResult.isFailure) {
            preferences.clearPending()
            _state.value = UpdateState.Failed(
                stage = UpdateStage.DOWNLOAD,
                error = UpdateError.DOWNLOAD_FAILED,
                retryable = true,
            )
            return
        }
        preferences.writePending(basePending.copy(downloadId = enqueueResult.getOrThrow()))
    }

    override fun cancelDownload() {
        if (!runtimeConfig.offered) return
        val current = _state.value as? UpdateState.Downloading ?: return
        appScope.launch {
            val pending = preferences.readPending()
            pending.downloadId?.let { id -> runCatching { downloadPort.cancel(id) } }
            val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(current.info.apkAssetName)
            withContext(ioDispatcher) { runCatching { file.delete() } }
            preferences.clearPending()
            _state.value = UpdateState.Available(current.info)
        }
    }

    override fun installUpdate() {
        if (!runtimeConfig.offered) return
        appScope.launch { installUpdateInternal() }
    }

    internal suspend fun installUpdateInternal() {
        val current = _state.value
        val info = when (current) {
            is UpdateState.NeedsPermission -> current.info

            is UpdateState.Failed -> if (
                current.stage == UpdateStage.PERMISSION || current.stage == UpdateStage.INSTALL
            ) {
                retainedInfo
            } else {
                null
            }

            else -> null
        } ?: return
        val pending = preferences.readPending()
        val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(info.apkAssetName)
        if (!file.isFile) {
            preferences.clearPending()
            _state.value = UpdateState.Failed(
                stage = UpdateStage.DOWNLOAD,
                error = UpdateError.DOWNLOAD_FAILED,
                retryable = true,
            )
            return
        }
        if (!installPort.canRequestPackageInstalls(runtimeConfig.packageName)) {
            preferences.setPendingStage(PendingUpdate.STAGE_NEEDS_PERMISSION)
            _state.value = UpdateState.NeedsPermission(info)
        } else {
            proceedInstall(info, file)
        }
    }

    override fun onAppResumed() {
        if (!runtimeConfig.offered) return
        appScope.launch {
            val current = _state.value as? UpdateState.NeedsPermission ?: return@launch
            if (!installPort.canRequestPackageInstalls(runtimeConfig.packageName)) return@launch
            val pending = preferences.readPending()
            val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(current.info.apkAssetName)
            if (file.isFile) {
                proceedInstall(current.info, file)
            }
        }
    }

    override fun onDownloadComplete(downloadId: Long) {
        if (!runtimeConfig.offered) return
        appScope.launch {
            val pending = preferences.readPending()
            if (pending.downloadId == null || pending.downloadId != downloadId) return@launch
            val activeInfo = (_state.value as? UpdateState.Downloading)?.info
            val info = activeInfo ?: updateInfoFromPending(pending)
            if (info != null) {
                retainedInfo = info
            }
            if (info == null) {
                preferences.clearPending()
                _state.value = UpdateState.Failed(
                    stage = UpdateStage.DOWNLOAD,
                    error = UpdateError.DOWNLOAD_FAILED,
                    retryable = true,
                )
                return@launch
            }
            when (val status = downloadPort.query(downloadId)) {
                is UpdateDownloadStatus.Successful -> {
                    val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(info.apkAssetName)
                    verifyPendingDownload(info, file)
                }

                is UpdateDownloadStatus.Running -> {
                    _state.value = UpdateState.Downloading(
                        info = info,
                        bytesDownloaded = status.bytesDownloaded,
                        totalBytes = status.totalBytes ?: info.apkSizeBytes.takeIf { it > 0L },
                    )
                }

                is UpdateDownloadStatus.Failed, UpdateDownloadStatus.Missing -> {
                    val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(info.apkAssetName)
                    withContext(ioDispatcher) { runCatching { file.delete() } }
                    preferences.clearPending()
                    _state.value = UpdateState.Failed(
                        stage = UpdateStage.DOWNLOAD,
                        error = UpdateError.DOWNLOAD_FAILED,
                        retryable = true,
                    )
                }
            }
        }
    }

    override suspend fun reconcilePendingUpdate() {
        if (!runtimeConfig.offered) return
        val pending = preferences.readPending()
        if (!pending.isActive) return
        val info = updateInfoFromPending(pending)
        if (info == null) {
            preferences.clearPending()
            _state.value = UpdateState.Failed(
                stage = UpdateStage.DOWNLOAD,
                error = UpdateError.DOWNLOAD_FAILED,
                retryable = true,
            )
            return
        }
        retainedInfo = info
        val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(info.apkAssetName)
        when (pending.stage) {
            PendingUpdate.STAGE_DOWNLOADING -> {
                val downloadId = pending.downloadId
                if (downloadId == null) {
                    preferences.clearPending()
                    _state.value = UpdateState.Failed(
                        stage = UpdateStage.DOWNLOAD,
                        error = UpdateError.DOWNLOAD_FAILED,
                        retryable = true,
                    )
                    return
                }
                when (val status = downloadPort.query(downloadId)) {
                    is UpdateDownloadStatus.Running -> {
                        _state.value = UpdateState.Downloading(
                            info = info,
                            bytesDownloaded = status.bytesDownloaded,
                            totalBytes = status.totalBytes ?: info.apkSizeBytes.takeIf { it > 0L },
                        )
                    }

                    is UpdateDownloadStatus.Successful -> verifyPendingDownload(info, file)

                    is UpdateDownloadStatus.Failed, UpdateDownloadStatus.Missing -> {
                        withContext(ioDispatcher) { runCatching { file.delete() } }
                        preferences.clearPending()
                        _state.value = UpdateState.Failed(
                            stage = UpdateStage.DOWNLOAD,
                            error = UpdateError.DOWNLOAD_FAILED,
                            retryable = true,
                        )
                    }
                }
            }

            PendingUpdate.STAGE_VERIFYING -> {
                if (file.isFile) {
                    verifyPendingDownload(info, file)
                } else {
                    preferences.clearPending()
                    _state.value = UpdateState.Failed(
                        stage = UpdateStage.DOWNLOAD,
                        error = UpdateError.DOWNLOAD_FAILED,
                        retryable = true,
                    )
                }
            }

            PendingUpdate.STAGE_NEEDS_PERMISSION -> {
                if (file.isFile) {
                    _state.value = UpdateState.NeedsPermission(info)
                } else {
                    preferences.clearPending()
                    _state.value = UpdateState.Failed(
                        stage = UpdateStage.DOWNLOAD,
                        error = UpdateError.DOWNLOAD_FAILED,
                        retryable = true,
                    )
                }
            }

            PendingUpdate.STAGE_INSTALLING -> {
                if (!file.isFile) {
                    preferences.clearPending()
                    _state.value = UpdateState.Failed(
                        stage = UpdateStage.DOWNLOAD,
                        error = UpdateError.DOWNLOAD_FAILED,
                        retryable = true,
                    )
                } else if (installPort.canRequestPackageInstalls(runtimeConfig.packageName)) {
                    _state.value = UpdateState.Installing(info)
                } else {
                    preferences.setPendingStage(PendingUpdate.STAGE_NEEDS_PERMISSION)
                    _state.value = UpdateState.NeedsPermission(info)
                }
            }

            else -> {
                preferences.clearPending()
                _state.value = UpdateState.Failed(
                    stage = UpdateStage.DOWNLOAD,
                    error = UpdateError.DOWNLOAD_FAILED,
                    retryable = true,
                )
            }
        }
    }

    override suspend fun refreshDownloadProgress() {
        if (!runtimeConfig.offered) return
        val current = _state.value as? UpdateState.Downloading ?: return
        val pending = preferences.readPending()
        val downloadId = pending.downloadId ?: return
        val info = current.info
        when (val status = downloadPort.query(downloadId)) {
            is UpdateDownloadStatus.Running -> {
                _state.value = UpdateState.Downloading(
                    info = info,
                    bytesDownloaded = status.bytesDownloaded,
                    totalBytes = status.totalBytes ?: info.apkSizeBytes.takeIf { it > 0L },
                )
            }

            is UpdateDownloadStatus.Successful -> {
                val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(info.apkAssetName)
                verifyPendingDownload(info, file)
            }

            is UpdateDownloadStatus.Failed, UpdateDownloadStatus.Missing -> {
                val file = pending.apkPath?.let(::File) ?: downloadPort.fileFor(info.apkAssetName)
                withContext(ioDispatcher) { runCatching { file.delete() } }
                preferences.clearPending()
                _state.value = UpdateState.Failed(
                    stage = UpdateStage.DOWNLOAD,
                    error = UpdateError.DOWNLOAD_FAILED,
                    retryable = true,
                )
            }
        }
    }

    override fun onInstallStatus(statusCode: Int, statusMessage: String?) {
        if (!runtimeConfig.offered) return
        appScope.launch {
            val pending = preferences.readPending()
            val info = updateInfoFromPending(pending)
            val file = pending.apkPath?.let(::File) ?: info?.let { downloadPort.fileFor(it.apkAssetName) }
            when (statusCode) {
                PackageInstaller.STATUS_SUCCESS -> {
                    preferences.clearPending()
                    if (file != null) {
                        withContext(ioDispatcher) { runCatching { file.delete() } }
                    }
                    _state.value = UpdateState.Idle
                }

                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    if (_state.value !is UpdateState.Installing && info != null) {
                        _state.value = UpdateState.Installing(info)
                    }
                }

                else -> {
                    preferences.clearPending()
                    if (file != null) {
                        withContext(ioDispatcher) { runCatching { file.delete() } }
                    }
                    _state.value = UpdateState.Failed(
                        stage = UpdateStage.INSTALL,
                        error = mapInstallStatusError(statusCode),
                        retryable = true,
                    )
                }
            }
        }
    }

    private suspend fun verifyPendingDownload(info: UpdateInfo, apkFile: File) {
        retainedInfo = info
        preferences.setPendingStage(PendingUpdate.STAGE_VERIFYING)
        _state.value = UpdateState.Verifying(info)
        if (!apkFile.isFile) {
            preferences.clearPending()
            _state.value = UpdateState.Failed(
                stage = UpdateStage.DOWNLOAD,
                error = UpdateError.DOWNLOAD_FAILED,
                retryable = true,
            )
            return
        }
        val result = verifier.verify(apkFile, info)
        when (result) {
            is UpdateVerificationResult.Failed -> {
                preferences.clearPending()
                withContext(ioDispatcher) { runCatching { apkFile.delete() } }
                _state.value = UpdateState.Failed(
                    stage = UpdateStage.VERIFY,
                    error = result.error,
                    retryable = result.retryable,
                )
            }

            UpdateVerificationResult.Verified -> {
                if (!installPort.canRequestPackageInstalls(runtimeConfig.packageName)) {
                    preferences.setPendingStage(PendingUpdate.STAGE_NEEDS_PERMISSION)
                    _state.value = UpdateState.NeedsPermission(info)
                } else {
                    proceedInstall(info, apkFile)
                }
            }
        }
    }

    private suspend fun proceedInstall(info: UpdateInfo, apkFile: File) {
        preferences.setPendingStage(PendingUpdate.STAGE_INSTALLING)
        _state.value = UpdateState.Installing(info)
        val result = installPort.install(apkFile, runtimeConfig.packageName)
        if (result.isFailure) {
            preferences.clearPending()
            withContext(ioDispatcher) { runCatching { apkFile.delete() } }
            _state.value = UpdateState.Failed(
                stage = UpdateStage.INSTALL,
                error = UpdateError.INSTALLER_REJECTED,
                retryable = true,
            )
        }
    }

    private fun updateInfoFromPending(pending: PendingUpdate): UpdateInfo? {
        val versionName = pending.versionName?.takeIf { it.isNotBlank() } ?: return null
        val abi = pending.abi?.takeIf { it.isNotBlank() } ?: return null
        val apkAssetName = pending.apkAssetName?.takeIf { it.isNotBlank() } ?: return null
        val apkUrl = pending.releaseUrl?.takeIf { it.isNotBlank() } ?: return null
        return UpdateInfo(
            versionName = versionName,
            tagName = "${runtimeConfig.tagPrefix}$versionName",
            abi = abi,
            apkAssetName = apkAssetName,
            apkUrl = apkUrl,
            apkSizeBytes = 0L,
            sha256Hex = pending.sha256Hex,
            releaseUrl = "",
            publishedAtEpochMs = 0L,
        )
    }

    private fun mapInstallStatusError(statusCode: Int): UpdateError = when (statusCode) {
        PackageInstaller.STATUS_FAILURE_BLOCKED,
        PackageInstaller.STATUS_FAILURE_CONFLICT,
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
        PackageInstaller.STATUS_FAILURE_INVALID,
        -> UpdateError.INSTALLER_REJECTED

        PackageInstaller.STATUS_FAILURE_ABORTED,
        PackageInstaller.STATUS_FAILURE_STORAGE,
        PackageInstaller.STATUS_FAILURE_TIMEOUT,
        -> UpdateError.UNKNOWN

        else -> UpdateError.INSTALLER_REJECTED
    }

    companion object {
        const val CHECK_THROTTLE_MS = 6L * 60L * 60L * 1_000L
        const val LAUNCH_CHECK_DELAY_MS = 8_000L
    }
}
