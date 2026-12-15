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
package com.common.oops.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.getSystemService
import com.common.oops.MainActivity
import com.common.oops.R
import com.common.oops.core.data.downloads.DownloadRepository
import com.common.oops.core.data.downloads.DownloadTransferPort
import com.common.oops.core.data.downloads.DownloadTransferRunner
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Foreground service executing resumable downloads via [DownloadTransferRunner] and exposing
 * Pause/Resume/Cancel notification controls matching Firefox for Android's download service.
 */
@AndroidEntryPoint
class DownloadForegroundService : Service() {

    @Inject
    lateinit var downloadRepository: DownloadRepository

    @Inject
    lateinit var transferRunner: DownloadTransferRunner

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private var notificationTickerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val downloadId = intent?.getStringExtra(EXTRA_DOWNLOAD_ID)
        when (intent?.action) {
            ACTION_START -> if (!downloadId.isNullOrBlank()) {
                val headers = IntentCompat.getSerializableExtra(
                    intent,
                    EXTRA_HEADERS,
                    HashMap::class.java,
                )?.entries?.mapNotNull { (k, v) ->
                    val key = k as? String ?: return@mapNotNull null
                    val value = v as? String ?: return@mapNotNull null
                    key to value
                }?.toMap().orEmpty()
                launchDownloadJob(downloadId, headers)
            } else {
                ensureForegroundNotification()
                stopIfIdle()
            }

            ACTION_PAUSE -> {
                ensureForegroundNotification()
                if (!downloadId.isNullOrBlank()) {
                    activeJobs.remove(downloadId)?.cancel()
                    serviceScope.launch {
                        downloadRepository.pauseDownload(downloadId)
                        stopIfIdle()
                    }
                } else {
                    stopIfIdle()
                }
            }

            ACTION_RESUME -> {
                ensureForegroundNotification()
                if (!downloadId.isNullOrBlank()) {
                    serviceScope.launch {
                        downloadRepository.resumeDownload(downloadId)
                        stopIfIdle()
                    }
                } else {
                    stopIfIdle()
                }
            }

            ACTION_CANCEL -> {
                ensureForegroundNotification()
                if (!downloadId.isNullOrBlank()) {
                    activeJobs.remove(downloadId)?.cancel()
                    serviceScope.launch {
                        downloadRepository.cancelDownload(downloadId)
                        getSystemService<NotificationManager>()?.cancel(downloadId.hashCode())
                        stopIfIdle()
                    }
                } else {
                    stopIfIdle()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        notificationTickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun launchDownloadJob(downloadId: String, headers: Map<String, String>) {
        if (activeJobs.containsKey(downloadId)) return
        ensureForegroundNotification()

        lateinit var job: Job
        job = serviceScope.launch(start = CoroutineStart.LAZY) {
            try {
                transferRunner.executeTransfer(downloadId, headers)
                val finalRecord = downloadRepository.getDownload(downloadId)
                if (finalRecord != null &&
                    (finalRecord.status == DownloadStatus.COMPLETED || finalRecord.status == DownloadStatus.FAILED)
                ) {
                    postTerminalNotification(finalRecord)
                }
            } finally {
                activeJobs.remove(downloadId, job)
                stopIfIdle()
            }
        }
        if (activeJobs.putIfAbsent(downloadId, job) != null) {
            job.cancel()
            return
        }
        job.start()
        startNotificationTickerIfNeeded()
    }

    private fun ensureForegroundNotification() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.download_service_in_progress))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, FOREGROUND_NOTIFICATION_ID, notification, fgsType)
    }

    private fun startNotificationTickerIfNeeded() {
        if (notificationTickerJob?.isActive == true) return
        notificationTickerJob = serviceScope.launch {
            while (isActive && activeJobs.isNotEmpty()) {
                val nm = getSystemService<NotificationManager>()
                for (id in activeJobs.keys) {
                    val record = downloadRepository.getDownload(id) ?: continue
                    if (record.status == DownloadStatus.DOWNLOADING || record.status == DownloadStatus.QUEUED) {
                        nm?.notify(id.hashCode(), buildProgressNotification(record))
                    }
                }
                delay(PROGRESS_UPDATE_INTERVAL_MS)
            }
        }
    }

    private fun buildProgressNotification(record: DownloadRecord): Notification {
        val total = record.totalBytes ?: 0L
        val indeterminate = total <= 0L
        val progressPct = if (total > 0L) ((record.bytesDownloaded * 100L) / total).toInt().coerceIn(0, 100) else 0

        val pauseIntent = actionPendingIntent(ACTION_PAUSE, record.id, 1)
        val cancelIntent = actionPendingIntent(ACTION_CANCEL, record.id, 2)
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(record.fileName)
            .setProgress(100, progressPct, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .addAction(0, getString(R.string.download_action_pause), pauseIntent)
            .addAction(0, getString(R.string.download_action_cancel), cancelIntent)
            .build()
    }

    private fun postTerminalNotification(record: DownloadRecord) {
        val nm = getSystemService<NotificationManager>() ?: return
        val icon = if (record.status == DownloadStatus.COMPLETED) {
            android.R.drawable.stat_sys_download_done
        } else {
            android.R.drawable.stat_notify_error
        }
        val text = if (record.status == DownloadStatus.COMPLETED) {
            getString(R.string.download_service_completed)
        } else {
            getString(R.string.download_service_failed)
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(record.fileName)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        nm.notify(record.id.hashCode(), notification)
    }

    private fun actionPendingIntent(action: String, downloadId: String, salt: Int): PendingIntent {
        val intent = Intent(this, DownloadForegroundService::class.java).apply {
            this.action = action
            putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        }
        return PendingIntent.getService(
            this,
            downloadId.hashCode() + salt,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun stopIfIdle() {
        if (activeJobs.isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService<NotificationManager>() ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        getString(R.string.download_channel_name),
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "oops_downloads"
        private const val FOREGROUND_NOTIFICATION_ID = 4_102
        private const val PROGRESS_UPDATE_INTERVAL_MS = 1_000L

        const val ACTION_START = "com.common.oops.action.DOWNLOAD_START"
        const val ACTION_PAUSE = "com.common.oops.action.DOWNLOAD_PAUSE"
        const val ACTION_RESUME = "com.common.oops.action.DOWNLOAD_RESUME"
        const val ACTION_CANCEL = "com.common.oops.action.DOWNLOAD_CANCEL"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_HEADERS = "extra_headers"
    }
}

@Singleton
internal class DownloadServiceTransferPort @Inject constructor(
    @ApplicationContext private val context: Context,
) : DownloadTransferPort {

    override fun startTransfer(downloadId: String, headers: Map<String, String>) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_START
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, downloadId)
            putExtra(DownloadForegroundService.EXTRA_HEADERS, HashMap(headers))
        }
        ContextCompat.startForegroundService(context, intent)
    }

    override fun pauseTransfer(downloadId: String) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_PAUSE
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, downloadId)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    override fun cancelTransfer(downloadId: String) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_CANCEL
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, downloadId)
        }
        ContextCompat.startForegroundService(context, intent)
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DownloadServiceModule {
    @Binds
    @Singleton
    abstract fun bindDownloadTransferPort(
        impl: DownloadServiceTransferPort,
    ): DownloadTransferPort
}
