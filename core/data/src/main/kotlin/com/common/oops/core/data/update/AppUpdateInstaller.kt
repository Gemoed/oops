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

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction over Android's [PackageInstaller] permission gate and session handoff.
 */
interface UpdateInstallPort {
    fun canRequestPackageInstalls(packageName: String): Boolean

    suspend fun install(apkFile: File, packageName: String): Result<Unit>
}

@Singleton
class AppUpdateInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : UpdateInstallPort {

    override fun canRequestPackageInstalls(packageName: String): Boolean = runCatching {
        context.packageManager.canRequestPackageInstalls()
    }.getOrDefault(false)

    override suspend fun install(apkFile: File, packageName: String): Result<Unit> = withContext(ioDispatcher) {
        if (!apkFile.isFile) {
            return@withContext Result.failure(IllegalStateException("APK file missing"))
        }
        var sessionId = -1
        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL,
            ).apply {
                setAppPackageName(packageName)
            }
            sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            try {
                session.openWrite(SESSION_APK_NAME, 0L, apkFile.length()).use { output ->
                    FileInputStream(apkFile).use { input ->
                        input.copyTo(output, COPY_BUFFER_BYTES)
                    }
                    session.fsync(output)
                }
                val statusIntent = Intent()
                    .setClassName(packageName, INSTALL_RECEIVER_CLASS)
                    .setAction(ACTION_INSTALL_STATUS)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    INSTALL_STATUS_REQUEST_CODE,
                    statusIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(pendingIntent.intentSender)
                session.close()
            } catch (t: Throwable) {
                runCatching { session.abandon() }
                throw t
            }
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            if (sessionId >= 0) {
                runCatching { context.packageManager.packageInstaller.abandonSession(sessionId) }
            }
            Result.failure(t)
        }
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "com.common.oops.action.INSTALL_STATUS"
        const val INSTALL_RECEIVER_CLASS = "com.common.oops.update.AppUpdateInstallReceiver"
        private const val SESSION_APK_NAME = "base.apk"
        private const val INSTALL_STATUS_REQUEST_CODE = 4045
        private const val COPY_BUFFER_BYTES = 256 * 1024
    }
}
