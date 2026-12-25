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
import com.common.oops.core.datastore.TelemetryUpdatePreferences
import com.common.oops.core.datastore.UpdatePreferencesDataSource
import com.common.oops.core.datastore.test.InMemoryDataStore
import com.common.oops.core.model.runtime.AppUpdateRuntimeConfig
import com.common.oops.core.model.update.PendingUpdate
import com.common.oops.core.model.update.UpdateError
import com.common.oops.core.model.update.UpdateInfo
import com.common.oops.core.model.update.UpdateStage
import com.common.oops.core.model.update.UpdateState
import com.common.oops.core.network.GithubReleaseNetworkDataSource
import com.common.oops.core.testing.LocalHttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateRepositoryImplTest {

    private val apkContent = "apk-binary-content"
    private val apkHash = MessageDigest.getInstance("SHA-256")
        .digest(apkContent.toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private class FakeDownloadPort(
        private val directory: File,
    ) : UpdateDownloadPort {
        var enqueueResult: Result<Long> = Result.success(101L)
        var queryStatus: UpdateDownloadStatus = UpdateDownloadStatus.Running(0L, 1000L)
        val enqueued = mutableListOf<UpdateInfo>()
        val cancelled = mutableListOf<Long>()
        val queried = mutableListOf<Long>()

        override suspend fun enqueue(info: UpdateInfo): Result<Long> {
            enqueued += info
            return enqueueResult
        }

        override suspend fun query(downloadId: Long): UpdateDownloadStatus {
            queried += downloadId
            return queryStatus
        }

        override suspend fun cancel(downloadId: Long) {
            cancelled += downloadId
        }

        override fun fileFor(assetName: String): File = File(directory, assetName)
    }

    private class FakeVerifier : UpdateVerifierPort {
        var result: UpdateVerificationResult = UpdateVerificationResult.Verified
        val calls = mutableListOf<Pair<File, UpdateInfo>>()

        override suspend fun verify(
            apkFile: File,
            info: UpdateInfo,
            checksumUrl: String?,
        ): UpdateVerificationResult {
            calls += apkFile to info
            return result
        }
    }

    private class FakeInstallPort : UpdateInstallPort {
        var canInstall = true
        var installResult: Result<Unit> = Result.success(Unit)
        val installedFiles = mutableListOf<File>()
        var installCalls = 0

        override fun canRequestPackageInstalls(packageName: String): Boolean = canInstall

        override suspend fun install(apkFile: File, packageName: String): Result<Unit> {
            installCalls += 1
            installedFiles += apkFile
            return installResult
        }
    }

    private class ServerState {
        var releasesStatus: Int = 200
        var releasesJson: String = ""
        var checksumStatus: Int = 200
        var checksumBody: String = ""
    }

    private class Harness(
        val server: LocalHttpServer,
        val tempDir: File,
        val downloadPort: FakeDownloadPort,
        val verifier: FakeVerifier,
        val installPort: FakeInstallPort,
        val preferences: UpdatePreferencesDataSource,
        val repository: AppUpdateRepositoryImpl,
        val serverState: ServerState,
        var now: Long = 1_800_000_000_000L,
    ) {
        var releasesStatus: Int
            get() = serverState.releasesStatus
            set(value) {
                serverState.releasesStatus = value
            }

        var releasesJson: String
            get() = serverState.releasesJson
            set(value) {
                serverState.releasesJson = value
            }

        var checksumStatus: Int
            get() = serverState.checksumStatus
            set(value) {
                serverState.checksumStatus = value
            }

        var checksumBody: String
            get() = serverState.checksumBody
            set(value) {
                serverState.checksumBody = value
            }
    }

    private fun releasesJson(
        baseUrl: String = "https://github.com",
        version: String = "1.2.0",
        tag: String = "android-v$version",
        draft: Boolean = false,
        prerelease: Boolean = false,
        abi: String = "arm64-v8a",
        assetPrefix: String = "Oops",
        includeApk: Boolean = true,
        includeChecksumAsset: Boolean = true,
        digest: String? = null,
    ): String {
        val apkName = "$assetPrefix-$version-$abi.apk"
        val apkUrl = "$baseUrl/Gemoed/oops/releases/download/android-v$version/$apkName"
        val assets = buildList {
            if (includeApk) {
                add(
                    """
                    {
                      "name": "$apkName",
                      "browser_download_url": "$apkUrl",
                      "size": 18,
                      ${if (digest != null) "\"digest\": \"$digest\"," else ""}
                      "url": "$baseUrl/assets/1"
                    }
                    """.trimIndent(),
                )
            }
            if (includeChecksumAsset) {
                add(
                    """
                    {
                      "name": "$apkName.sha256",
                      "browser_download_url": "$apkUrl.sha256",
                      "size": 64
                    }
                    """.trimIndent(),
                )
            }
        }
        return """
            [
              {
                "tag_name": "$tag",
                "draft": $draft,
                "prerelease": $prerelease,
                "published_at": "2026-12-20T10:00:00Z",
                "html_url": "https://github.com/Gemoed/oops/releases/tag/$tag",
                "assets": [${assets.joinToString(",")}]
              }
            ]
        """.trimIndent()
    }

    private fun createHarness(
        scope: CoroutineScope,
        dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        offered: Boolean = true,
        installedVersion: String = "1.0.0",
        abis: List<String> = listOf("arm64-v8a"),
    ): Harness {
        val tempDir = Files.createTempDirectory("oops-update-test").toFile()
        val downloadPort = FakeDownloadPort(tempDir)
        val verifier = FakeVerifier()
        val installPort = FakeInstallPort()
        val preferences = UpdatePreferencesDataSource(
            InMemoryDataStore(TelemetryUpdatePreferences.getDefaultInstance()),
        )
        val serverState = ServerState()
        val server = LocalHttpServer { request ->
            when {
                request.path.startsWith("/repos/Gemoed/oops/releases") ->
                    LocalHttpServer.HttpResponse(serverState.releasesStatus, serverState.releasesJson)

                request.path.endsWith(".sha256") ->
                    LocalHttpServer.HttpResponse(serverState.checksumStatus, serverState.checksumBody)

                else -> LocalHttpServer.HttpResponse(404, "not found")
            }
        }
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
        val releaseDataSource = GithubReleaseNetworkDataSource(
            callFactory = OkHttpClient(),
            json = json,
            ioDispatcher = dispatcher,
        ).apply { apiBaseUrl = server.baseUrl }
        val runtimeConfig = AppUpdateRuntimeConfig(
            offered = offered,
            repository = "Gemoed/oops",
            tagPrefix = "android-v",
            assetPrefix = "Oops",
            installedVersionName = installedVersion,
            packageName = "com.common.oops",
            deviceAbis = abis,
            userAgent = "Oops-Android/$installedVersion",
        )
        val repository = AppUpdateRepositoryImpl(
            runtimeConfig = runtimeConfig,
            releaseDataSource = releaseDataSource,
            preferences = preferences,
            downloadPort = downloadPort,
            verifier = verifier,
            installPort = installPort,
            appScope = scope,
            ioDispatcher = dispatcher,
        )
        val harness = Harness(
            server = server,
            tempDir = tempDir,
            downloadPort = downloadPort,
            verifier = verifier,
            installPort = installPort,
            preferences = preferences,
            repository = repository,
            serverState = serverState,
        )
        harness.releasesJson = releasesJson()
        harness.checksumBody = apkHash
        repository.clock = { harness.now }
        return harness
    }

    private fun Harness.cleanup() {
        runCatching { server.close() }
        runCatching { tempDir.deleteRecursively() }
    }

    private fun Harness.writeApkFile(name: String = "Oops-1.2.0-arm64-v8a.apk", content: String = apkContent): File = downloadPort.fileFor(name).apply {
        parentFile?.mkdirs()
        writeText(content)
    }

    private fun sampleInfo(baseUrl: String): UpdateInfo = UpdateInfo(
        versionName = "1.2.0",
        tagName = "android-v1.2.0",
        abi = "arm64-v8a",
        apkAssetName = "Oops-1.2.0-arm64-v8a.apk",
        apkUrl = "$baseUrl/Oops-1.2.0-arm64-v8a.apk",
        apkSizeBytes = 18L,
        sha256Hex = null,
        releaseUrl = "https://github.com/Gemoed/oops/releases/tag/android-v1.2.0",
        publishedAtEpochMs = 1L,
    )

    private suspend fun Harness.gotoAvailable() {
        repository.checkForUpdates(manual = true)
        advanceForTest()
    }

    private suspend fun Harness.gotoDownloading() {
        gotoAvailable()
        repository.downloadUpdate()
        advanceForTest()
    }

    private suspend fun Harness.advanceForTest() {
        // UnconfinedTestDispatcher executes launches eagerly; nothing else needed here.
    }

    @Test
    fun `not offered build stays NotOffered and performs zero network or download work`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher, offered = false)
        try {
            assertEquals(UpdateState.NotOffered, harness.repository.state.value)
            harness.repository.checkForUpdates(manual = true)
            harness.repository.autoCheckIfDue()
            harness.repository.downloadUpdate()
            harness.repository.cancelDownload()
            harness.repository.installUpdate()
            harness.repository.onAppResumed()
            harness.repository.onDownloadComplete(1L)
            harness.repository.reconcilePendingUpdate()
            harness.repository.refreshDownloadProgress()
            harness.repository.onInstallStatus(PackageInstaller.STATUS_SUCCESS, null)
            advanceUntilIdle()
            assertEquals(UpdateState.NotOffered, harness.repository.state.value)
            assertEquals(0, harness.server.requestCount)
            assertTrue(harness.downloadPort.enqueued.isEmpty())
            assertEquals(0, harness.installPort.installCalls)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `manual check finds update while auto check is throttled six hours and failures stay silent`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            // First auto check runs because no previous timestamp exists.
            harness.repository.autoCheckIfDue()
            advanceUntilIdle()
            val available = assertIs<UpdateState.Available>(harness.repository.state.value)
            assertEquals("1.2.0", available.info.versionName)
            assertEquals(1, harness.server.requestCount)
            assertEquals(harness.now, harness.preferences.lastCheckEpochMs())

            // Within six hours: auto check is skipped.
            harness.now += 60L * 60L * 1_000L
            harness.repository.autoCheckIfDue()
            advanceUntilIdle()
            assertEquals(1, harness.server.requestCount)

            // Manual check bypasses throttle; server failure surfaces retryable error.
            harness.releasesStatus = 500
            harness.repository.checkForUpdates(manual = true)
            advanceUntilIdle()
            val failed = assertIs<UpdateState.Failed>(harness.repository.state.value)
            assertEquals(UpdateStage.CHECK, failed.stage)
            assertEquals(UpdateError.SERVER_ERROR, failed.error)
            assertTrue(failed.retryable)
            assertEquals(2, harness.server.requestCount)
            assertEquals(harness.now, harness.preferences.lastCheckEpochMs())

            harness.releasesStatus = 429
            harness.repository.checkForUpdates(manual = true)
            advanceUntilIdle()
            assertEquals(
                UpdateError.RATE_LIMITED,
                assertIs<UpdateState.Failed>(harness.repository.state.value).error,
            )

            harness.releasesStatus = 200
            harness.releasesJson = "not-json"
            harness.repository.checkForUpdates(manual = true)
            advanceUntilIdle()
            assertEquals(
                UpdateError.MALFORMED_METADATA,
                assertIs<UpdateState.Failed>(harness.repository.state.value).error,
            )

            // Automatic failure is silent: restore Available via manual success, then fail auto.
            harness.releasesJson = releasesJson()
            harness.repository.checkForUpdates(manual = true)
            advanceUntilIdle()
            assertTrue(harness.repository.state.value is UpdateState.Available)
            harness.now += AppUpdateRepositoryImpl.CHECK_THROTTLE_MS
            harness.releasesStatus = 503
            harness.repository.autoCheckIfDue()
            advanceUntilIdle()
            assertTrue(harness.repository.state.value is UpdateState.Available)
            assertEquals(harness.now, harness.preferences.lastCheckEpochMs())
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `up to date and no compatible update outcomes`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher, installedVersion = "1.2.0")
        try {
            harness.repository.checkForUpdates(manual = true)
            advanceUntilIdle()
            assertEquals(UpdateState.UpToDate, harness.repository.state.value)
        } finally {
            harness.cleanup()
        }
        val missingChecksumScope = CoroutineScope(SupervisorJob() + dispatcher)
        val missing = createHarness(missingChecksumScope, dispatcher, installedVersion = "1.0.0")
        try {
            missing.releasesJson = releasesJson(includeChecksumAsset = false)
            missing.repository.autoCheckIfDue()
            advanceUntilIdle()
            // Automatic NoCompatibleUpdate stays silent (state remains Idle).
            assertEquals(UpdateState.Idle, missing.repository.state.value)
            missing.repository.checkForUpdates(manual = true)
            advanceUntilIdle()
            assertEquals(UpdateState.NoCompatibleUpdate, missing.repository.state.value)
        } finally {
            missing.cleanup()
        }
    }

    @Test
    fun `download verify install handoff success flow`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.gotoAvailable()
            val info = assertIs<UpdateState.Available>(harness.repository.state.value).info
            assertNull(harness.preferences.readPending().downloadId)

            harness.repository.downloadUpdate()
            advanceUntilIdle()
            val downloading = assertIs<UpdateState.Downloading>(harness.repository.state.value)
            assertEquals(info, downloading.info)
            assertEquals(0L, downloading.bytesDownloaded)
            assertEquals(18L, downloading.totalBytes)
            val pending = harness.preferences.readPending()
            assertEquals(101L, pending.downloadId)
            assertEquals(PendingUpdate.STAGE_DOWNLOADING, pending.stage)
            assertEquals(1, harness.downloadPort.enqueued.size)

            harness.writeApkFile()
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Successful("file://downloaded")
            harness.repository.onDownloadComplete(101L)
            advanceUntilIdle()
            val installing = assertIs<UpdateState.Installing>(harness.repository.state.value)
            assertEquals(info, installing.info)
            assertEquals(1, harness.installPort.installCalls)
            assertEquals(PendingUpdate.STAGE_INSTALLING, harness.preferences.readPending().stage)

            harness.repository.onInstallStatus(PackageInstaller.STATUS_SUCCESS, null)
            advanceUntilIdle()
            assertEquals(UpdateState.Idle, harness.repository.state.value)
            assertFalse(harness.preferences.readPending().isActive)
            assertFalse(harness.downloadPort.fileFor(info.apkAssetName).isFile)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `missing install permission enters NeedsPermission and resumes install on app resume`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.installPort.canInstall = false
            harness.gotoAvailable()
            harness.writeApkFile()
            harness.repository.downloadUpdate()
            advanceUntilIdle()
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Successful(null)
            harness.repository.onDownloadComplete(101L)
            advanceUntilIdle()

            val needsPermission = assertIs<UpdateState.NeedsPermission>(harness.repository.state.value)
            assertEquals("1.2.0", needsPermission.info.versionName)
            assertEquals(0, harness.installPort.installCalls)
            assertEquals(PendingUpdate.STAGE_NEEDS_PERMISSION, harness.preferences.readPending().stage)

            // Resume without granting permission: stays NeedsPermission and does not prompt loop.
            harness.repository.onAppResumed()
            advanceUntilIdle()
            assertIs<UpdateState.NeedsPermission>(harness.repository.state.value)
            assertEquals(0, harness.installPort.installCalls)

            harness.repository.installUpdate()
            advanceUntilIdle()
            assertIs<UpdateState.NeedsPermission>(harness.repository.state.value)
            assertEquals(0, harness.installPort.installCalls)

            // Grant permission and resume: install handoff proceeds.
            harness.installPort.canInstall = true
            harness.repository.onAppResumed()
            advanceUntilIdle()
            assertIs<UpdateState.Installing>(harness.repository.state.value)
            assertEquals(1, harness.installPort.installCalls)

            // Pending user action keeps Installing state.
            harness.repository.onInstallStatus(PackageInstaller.STATUS_PENDING_USER_ACTION, null)
            advanceUntilIdle()
            assertIs<UpdateState.Installing>(harness.repository.state.value)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `checksum mismatch deletes artifact and retry starts fresh download`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.gotoDownloading()
            val info = assertIs<UpdateState.Downloading>(harness.repository.state.value).info
            harness.writeApkFile(content = "tampered-content")
            harness.verifier.result = UpdateVerificationResult.Failed(UpdateError.CHECKSUM_MISMATCH)
            harness.repository.downloadUpdate() // ignored while downloading
            advanceUntilIdle()
            assertEquals(1, harness.downloadPort.enqueued.size)

            harness.downloadPort.queryStatus = UpdateDownloadStatus.Successful(null)
            harness.repository.onDownloadComplete(101L)
            advanceUntilIdle()
            val failed = assertIs<UpdateState.Failed>(harness.repository.state.value)
            assertEquals(UpdateStage.VERIFY, failed.stage)
            assertEquals(UpdateError.CHECKSUM_MISMATCH, failed.error)
            assertTrue(failed.retryable)
            assertEquals(0, harness.installPort.installCalls)
            assertFalse(harness.preferences.readPending().isActive)
            assertFalse(harness.downloadPort.fileFor(info.apkAssetName).isFile)

            // Retry from checksum failure triggers a fresh download.
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Running(0L, 18L)
            harness.repository.downloadUpdate()
            advanceUntilIdle()
            assertIs<UpdateState.Downloading>(harness.repository.state.value)
            assertEquals(2, harness.downloadPort.enqueued.size)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `cancel download removes pending metadata and returns to available`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.gotoDownloading()
            val info = assertIs<UpdateState.Downloading>(harness.repository.state.value).info
            harness.writeApkFile()
            harness.repository.cancelDownload()
            advanceUntilIdle()
            assertEquals(listOf(101L), harness.downloadPort.cancelled)
            assertFalse(harness.preferences.readPending().isActive)
            assertFalse(harness.downloadPort.fileFor(info.apkAssetName).isFile)
            assertEquals(UpdateState.Available(info), harness.repository.state.value)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `download failure reports retryable download error and clears pending`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.gotoDownloading()
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Failed(5)
            harness.repository.onDownloadComplete(101L)
            advanceUntilIdle()
            val failed = assertIs<UpdateState.Failed>(harness.repository.state.value)
            assertEquals(UpdateStage.DOWNLOAD, failed.stage)
            assertEquals(UpdateError.DOWNLOAD_FAILED, failed.error)
            assertTrue(failed.retryable)
            assertFalse(harness.preferences.readPending().isActive)
            assertEquals(0, harness.installPort.installCalls)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `enqueue failure maps to download failed`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.gotoAvailable()
            harness.downloadPort.enqueueResult = Result.failure(IllegalStateException("no manager"))
            harness.repository.downloadUpdate()
            advanceUntilIdle()
            val failed = assertIs<UpdateState.Failed>(harness.repository.state.value)
            assertEquals(UpdateStage.DOWNLOAD, failed.stage)
            assertEquals(UpdateError.DOWNLOAD_FAILED, failed.error)
            assertFalse(harness.preferences.readPending().isActive)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `refreshDownloadProgress updates running progress and verifies on success`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.gotoDownloading()
            val info = assertIs<UpdateState.Downloading>(harness.repository.state.value).info
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Running(250L, 1000L)
            harness.repository.refreshDownloadProgress()
            advanceUntilIdle()
            val running = assertIs<UpdateState.Downloading>(harness.repository.state.value)
            assertEquals(250L, running.bytesDownloaded)
            assertEquals(1000L, running.totalBytes)

            harness.writeApkFile()
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Successful(null)
            harness.repository.refreshDownloadProgress()
            advanceUntilIdle()
            assertIs<UpdateState.Installing>(harness.repository.state.value)
            assertEquals(1, harness.installPort.installCalls)
            assertEquals(info.versionName, assertIs<UpdateState.Installing>(harness.repository.state.value).info.versionName)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `install commit failure and installer status failure map to installer rejected`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.installPort.installResult = Result.failure(IllegalStateException("signature mismatch"))
            harness.gotoAvailable()
            harness.writeApkFile()
            harness.repository.downloadUpdate()
            advanceUntilIdle()
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Successful(null)
            harness.repository.onDownloadComplete(101L)
            advanceUntilIdle()
            val failed = assertIs<UpdateState.Failed>(harness.repository.state.value)
            assertEquals(UpdateStage.INSTALL, failed.stage)
            assertEquals(UpdateError.INSTALLER_REJECTED, failed.error)
            assertTrue(failed.retryable)
            assertFalse(harness.preferences.readPending().isActive)
        } finally {
            harness.cleanup()
        }
    }

    @Test
    fun `installer status failures map conflict to rejected and storage to unknown`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            harness.gotoAvailable()
            harness.writeApkFile()
            harness.repository.downloadUpdate()
            advanceUntilIdle()
            harness.downloadPort.queryStatus = UpdateDownloadStatus.Successful(null)
            harness.repository.onDownloadComplete(101L)
            advanceUntilIdle()
            assertIs<UpdateState.Installing>(harness.repository.state.value)
            harness.repository.onInstallStatus(PackageInstaller.STATUS_FAILURE_CONFLICT, "conflict")
            advanceUntilIdle()
            val conflict = assertIs<UpdateState.Failed>(harness.repository.state.value)
            assertEquals(UpdateStage.INSTALL, conflict.stage)
            assertEquals(UpdateError.INSTALLER_REJECTED, conflict.error)
            assertFalse(harness.preferences.readPending().isActive)
        } finally {
            harness.cleanup()
        }
        val storageScope = CoroutineScope(SupervisorJob() + dispatcher)
        val storageHarness = createHarness(storageScope, dispatcher)
        try {
            storageHarness.gotoAvailable()
            storageHarness.writeApkFile()
            storageHarness.repository.downloadUpdate()
            advanceUntilIdle()
            storageHarness.downloadPort.queryStatus = UpdateDownloadStatus.Successful(null)
            storageHarness.repository.onDownloadComplete(101L)
            advanceUntilIdle()
            storageHarness.repository.onInstallStatus(PackageInstaller.STATUS_FAILURE_STORAGE, "storage")
            advanceUntilIdle()
            assertEquals(
                UpdateError.UNKNOWN,
                assertIs<UpdateState.Failed>(storageHarness.repository.state.value).error,
            )
        } finally {
            storageHarness.cleanup()
        }
    }

    @Test
    fun `reconciliation restores running download verifying and permission states after process death`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)

        // Running download -> Downloading.
        val running = createHarness(scope, dispatcher)
        try {
            val info = sampleInfo(running.server.baseUrl)
            running.preferences.writePending(
                PendingUpdate(
                    downloadId = 101L,
                    versionName = info.versionName,
                    abi = info.abi,
                    apkAssetName = info.apkAssetName,
                    apkPath = running.downloadPort.fileFor(info.apkAssetName).absolutePath,
                    sha256Hex = null,
                    releaseUrl = info.apkUrl,
                    enqueuedAtMs = 1L,
                    stage = PendingUpdate.STAGE_DOWNLOADING,
                ),
            )
            running.downloadPort.queryStatus = UpdateDownloadStatus.Running(400L, 1000L)
            running.repository.reconcilePendingUpdate()
            val downloading = assertIs<UpdateState.Downloading>(running.repository.state.value)
            assertEquals(400L, downloading.bytesDownloaded)
            assertEquals(1000L, downloading.totalBytes)
        } finally {
            running.cleanup()
        }

        // Successful download while dead -> verifying and install handoff.
        val verifying = createHarness(scope, dispatcher)
        try {
            val info = sampleInfo(verifying.server.baseUrl)
            verifying.writeApkFile()
            verifying.preferences.writePending(
                PendingUpdate(
                    downloadId = 101L,
                    versionName = info.versionName,
                    abi = info.abi,
                    apkAssetName = info.apkAssetName,
                    apkPath = verifying.downloadPort.fileFor(info.apkAssetName).absolutePath,
                    sha256Hex = null,
                    releaseUrl = info.apkUrl,
                    enqueuedAtMs = 1L,
                    stage = PendingUpdate.STAGE_DOWNLOADING,
                ),
            )
            verifying.downloadPort.queryStatus = UpdateDownloadStatus.Successful(null)
            verifying.repository.reconcilePendingUpdate()
            assertIs<UpdateState.Installing>(verifying.repository.state.value)
            assertEquals(1, verifying.installPort.installCalls)
        } finally {
            verifying.cleanup()
        }

        // NeedsPermission persists with verified file.
        val permission = createHarness(scope, dispatcher)
        try {
            permission.installPort.canInstall = false
            val info = sampleInfo(permission.server.baseUrl)
            permission.writeApkFile()
            permission.preferences.writePending(
                PendingUpdate(
                    downloadId = 101L,
                    versionName = info.versionName,
                    abi = info.abi,
                    apkAssetName = info.apkAssetName,
                    apkPath = permission.downloadPort.fileFor(info.apkAssetName).absolutePath,
                    sha256Hex = null,
                    releaseUrl = info.apkUrl,
                    enqueuedAtMs = 1L,
                    stage = PendingUpdate.STAGE_NEEDS_PERMISSION,
                ),
            )
            permission.repository.reconcilePendingUpdate()
            assertIs<UpdateState.NeedsPermission>(permission.repository.state.value)
            assertEquals(0, permission.installPort.installCalls)
        } finally {
            permission.cleanup()
        }

        // Installing stage without permission downgrades to NeedsPermission.
        val installing = createHarness(scope, dispatcher)
        try {
            installing.installPort.canInstall = false
            val info = sampleInfo(installing.server.baseUrl)
            installing.writeApkFile()
            installing.preferences.writePending(
                PendingUpdate(
                    downloadId = 101L,
                    versionName = info.versionName,
                    abi = info.abi,
                    apkAssetName = info.apkAssetName,
                    apkPath = installing.downloadPort.fileFor(info.apkAssetName).absolutePath,
                    sha256Hex = null,
                    releaseUrl = info.apkUrl,
                    enqueuedAtMs = 1L,
                    stage = PendingUpdate.STAGE_INSTALLING,
                ),
            )
            installing.repository.reconcilePendingUpdate()
            assertIs<UpdateState.NeedsPermission>(installing.repository.state.value)
            assertEquals(PendingUpdate.STAGE_NEEDS_PERMISSION, installing.preferences.readPending().stage)
        } finally {
            installing.cleanup()
        }
    }

    @Test
    fun `reconciliation clears missing or failed pending downloads`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val missing = createHarness(scope, dispatcher)
        try {
            val info = sampleInfo(missing.server.baseUrl)
            missing.preferences.writePending(
                PendingUpdate(
                    downloadId = 101L,
                    versionName = info.versionName,
                    abi = info.abi,
                    apkAssetName = info.apkAssetName,
                    apkPath = missing.downloadPort.fileFor(info.apkAssetName).absolutePath,
                    sha256Hex = null,
                    releaseUrl = info.apkUrl,
                    enqueuedAtMs = 1L,
                    stage = PendingUpdate.STAGE_DOWNLOADING,
                ),
            )
            missing.downloadPort.queryStatus = UpdateDownloadStatus.Failed(7)
            missing.repository.reconcilePendingUpdate()
            val failed = assertIs<UpdateState.Failed>(missing.repository.state.value)
            assertEquals(UpdateStage.DOWNLOAD, failed.stage)
            assertEquals(UpdateError.DOWNLOAD_FAILED, failed.error)
            assertFalse(missing.preferences.readPending().isActive)
        } finally {
            missing.cleanup()
        }

        val missingFile = createHarness(scope, dispatcher)
        try {
            val info = sampleInfo(missingFile.server.baseUrl)
            missingFile.preferences.writePending(
                PendingUpdate(
                    downloadId = 101L,
                    versionName = info.versionName,
                    abi = info.abi,
                    apkAssetName = info.apkAssetName,
                    apkPath = missingFile.downloadPort.fileFor(info.apkAssetName).absolutePath,
                    sha256Hex = null,
                    releaseUrl = info.apkUrl,
                    enqueuedAtMs = 1L,
                    stage = PendingUpdate.STAGE_VERIFYING,
                ),
            )
            missingFile.repository.reconcilePendingUpdate()
            val failed = assertIs<UpdateState.Failed>(missingFile.repository.state.value)
            assertEquals(UpdateStage.DOWNLOAD, failed.stage)
            assertEquals(UpdateError.DOWNLOAD_FAILED, failed.error)
            assertFalse(missingFile.preferences.readPending().isActive)
        } finally {
            missingFile.cleanup()
        }
    }

    @Test
    fun `reconciliation verifying artifact with missing checksum fails verify and deletes artifact`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val harness = createHarness(scope, dispatcher)
        try {
            val info = sampleInfo(harness.server.baseUrl)
            harness.writeApkFile()
            harness.verifier.result = UpdateVerificationResult.Failed(UpdateError.CHECKSUM_MISSING)
            harness.preferences.writePending(
                PendingUpdate(
                    downloadId = 101L,
                    versionName = info.versionName,
                    abi = info.abi,
                    apkAssetName = info.apkAssetName,
                    apkPath = harness.downloadPort.fileFor(info.apkAssetName).absolutePath,
                    sha256Hex = null,
                    releaseUrl = info.apkUrl,
                    enqueuedAtMs = 1L,
                    stage = PendingUpdate.STAGE_VERIFYING,
                ),
            )
            harness.repository.reconcilePendingUpdate()
            val failed = assertIs<UpdateState.Failed>(harness.repository.state.value)
            assertEquals(UpdateStage.VERIFY, failed.stage)
            assertEquals(UpdateError.CHECKSUM_MISSING, failed.error)
            assertFalse(harness.downloadPort.fileFor(info.apkAssetName).isFile)
            assertEquals(0, harness.installPort.installCalls)
        } finally {
            harness.cleanup()
        }
    }
}
