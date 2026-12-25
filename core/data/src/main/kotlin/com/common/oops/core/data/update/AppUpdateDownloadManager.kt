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

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.model.update.UpdateInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UpdateDownloadStatus {
    data class Running(
        val bytesDownloaded: Long,
        val totalBytes: Long?,
    ) : UpdateDownloadStatus

    data class Successful(val localUri: String?) : UpdateDownloadStatus
    data class Failed(val reason: Int?) : UpdateDownloadStatus
    data object Missing : UpdateDownloadStatus
}

/**
 * Abstraction over Android's [DownloadManager] so the update repository can be unit/Robolectric
 * tested with fakes.
 */
interface UpdateDownloadPort {
    suspend fun enqueue(info: UpdateInfo): Result<Long>

    suspend fun query(downloadId: Long): UpdateDownloadStatus

    suspend fun cancel(downloadId: Long)

    fun fileFor(assetName: String): File
}

@Singleton
class AppUpdateDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : UpdateDownloadPort {

    override suspend fun enqueue(info: UpdateInfo): Result<Long> = withContext(ioDispatcher) {
        try {
            val downloadManager = context.getSystemService(DownloadManager::class.java)
                ?: return@withContext Result.failure(IllegalStateException("DownloadManager unavailable"))
            val request = DownloadManager.Request(Uri.parse(info.apkUrl))
                .setTitle("Oops update ${info.versionName}")
                .setDescription("Downloading Oops ${info.versionName}")
                .setMimeType(APK_MIME_TYPE)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(
                    context,
                    Environment.DIRECTORY_DOWNLOADS,
                    "${UPDATE_DIR}" + "/" + info.apkAssetName,
                )
            val downloadId = downloadManager.enqueue(request)
            if (downloadId <= 0L) {
                Result.failure(IllegalStateException("DownloadManager rejected enqueue"))
            } else {
                Result.success(downloadId)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun query(downloadId: Long): UpdateDownloadStatus = withContext(ioDispatcher) {
        try {
            val downloadManager = context.getSystemService(DownloadManager::class.java)
                ?: return@withContext UpdateDownloadStatus.Missing
            val cursor = downloadManager.query(
                DownloadManager.Query().setFilterById(downloadId),
            )
            cursor.use { c ->
                if (c == null || !c.moveToFirst()) return@withContext UpdateDownloadStatus.Missing
                val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val bytes = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)).toLong()
                val total = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).toLong()
                val localUri = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                when (status) {
                    DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING -> UpdateDownloadStatus.Running(
                        bytesDownloaded = bytes.coerceAtLeast(0L),
                        totalBytes = total.takeIf { it > 0L },
                    )

                    DownloadManager.STATUS_SUCCESSFUL -> UpdateDownloadStatus.Successful(localUri)

                    DownloadManager.STATUS_FAILED -> UpdateDownloadStatus.Failed(
                        reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
                    )

                    else -> UpdateDownloadStatus.Missing
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            UpdateDownloadStatus.Missing
        }
    }

    override suspend fun cancel(downloadId: Long) {
        withContext(ioDispatcher) {
            runCatching {
                context.getSystemService(DownloadManager::class.java)?.remove(downloadId)
            }
        }
    }

    override fun fileFor(assetName: String): File {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        return File(File(baseDir, UPDATE_DIR), assetName)
    }

    private companion object {
        const val UPDATE_DIR = "updates"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
