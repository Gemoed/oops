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
package com.common.oops

import android.app.ActivityManager
import android.app.Application
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Process
import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy.Builder
import androidx.annotation.VisibleForTesting
import androidx.core.content.getSystemService
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.common.oops.core.browser.BrowserController
import com.common.oops.core.browser.BrowserThumbnailCache
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.common.network.di.ApplicationScope
import com.common.oops.core.data.browser.TabSessionSynchronizer
import com.common.oops.core.data.repository.BangRepository
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.data.telemetry.TelemetrySessionTracker
import com.common.oops.core.data.telemetry.TelemetryUploadScheduler
import com.common.oops.core.data.update.AppUpdateRepository
import com.common.oops.core.data.update.AppUpdateRepositoryImpl
import com.common.oops.core.ui.trimAdaptiveIconBitmapCache
import com.common.oops.util.ProfileVerifierLogger
import com.common.oops.util.VisualCompletenessQueue
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * [Application] class for Oops configuring Hilt, Coil [ImageLoader], StrictMode, and startup work.
 *
 * All singleton entry points are resolved lazily via [MainProcessEntryPoint] strictly after
 * [isMainProcess] succeeds so GeckoView child processes (`:tab*`, `:gpu*`, `:crashhelper*`)
 * never instantiate Room, DataStore, OkHttp, or browser controllers.
 */
@HiltAndroidApp
class OopsApplication :
    Application(),
    ImageLoaderFactory {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    internal interface MainProcessEntryPoint {
        fun imageLoader(): dagger.Lazy<ImageLoader>
        fun browserThumbnailCache(): dagger.Lazy<BrowserThumbnailCache>
        fun profileVerifierLogger(): dagger.Lazy<ProfileVerifierLogger>
        fun tabSessionSynchronizer(): dagger.Lazy<TabSessionSynchronizer>
        fun browserController(): dagger.Lazy<BrowserController>
        fun bangRepository(): dagger.Lazy<BangRepository>
        fun userDataRepository(): dagger.Lazy<UserDataRepository>
        fun telemetrySessionTracker(): dagger.Lazy<TelemetrySessionTracker>
        fun telemetryUploadScheduler(): dagger.Lazy<TelemetryUploadScheduler>
        fun appUpdateRepository(): dagger.Lazy<AppUpdateRepository>

        @ApplicationScope
        fun appScope(): CoroutineScope

        @Dispatcher(OopsDispatchers.IO)
        fun ioDispatcher(): CoroutineDispatcher
        fun visualCompletenessQueue(): VisualCompletenessQueue
    }

    @Volatile
    private var mainProcessEntryPoint: MainProcessEntryPoint? = null

    @Volatile
    private var imageLoaderInstance: ImageLoader? = null

    @Volatile
    private var mainActivityLaunches: Int = 0

    private var updateDownloadCompleteReceiver: BroadcastReceiver? = null

    /** Records a MainActivity launch, returning true when this process already launched it before. */
    internal fun markMainActivityLaunched(): Boolean {
        val alreadyLaunched = mainActivityLaunches > 0
        mainActivityLaunches += 1
        return alreadyLaunched
    }

    override fun onCreate() {
        super.onCreate()
        // GeckoView spawns child service processes (e.g. :tab*, :gpu*, :crashhelper*);
        // main-app singletons and observers MUST only be resolved and started in the main process.
        if (!isMainProcess()) return

        initializeMainProcess(resolveMainProcessEntryPoint())
    }

    @VisibleForTesting
    internal fun initializeMainProcess(entryPoint: MainProcessEntryPoint) {
        setStrictModePolicy()
        val visualCompletenessQueue = entryPoint.visualCompletenessQueue()
        val synchronizer = entryPoint.tabSessionSynchronizer().get()
        val telemetrySessionTracker = entryPoint.telemetrySessionTracker().get()
        val telemetryUploadScheduler = entryPoint.telemetryUploadScheduler().get()
        val appUpdateRepository = entryPoint.appUpdateRepository().get()
        telemetryUploadScheduler.start()
        registerUpdateDownloadCompleteReceiver(entryPoint)
        entryPoint.appScope().launch {
            telemetrySessionTracker.onMainProcessStarted(launchKind = "cold")
            telemetryUploadScheduler.onProcessStarted()
            appUpdateRepository.reconcilePendingUpdate()
            delay(AppUpdateRepositoryImpl.LAUNCH_CHECK_DELAY_MS)
            appUpdateRepository.autoCheckIfDue()
        }
        runMainProcessStartup(
            warmUpEngine = {
                if (!isRobolectricRuntime()) {
                    val controller = entryPoint.browserController().get()
                    entryPoint.userDataRepository().get().cachedUserData?.let { cached ->
                        controller.primeInitialRuntimeConfig(cached)
                    }
                    controller.warmUp()
                }
            },
            startSessionObserving = synchronizer::startObserving,
            scheduleDeferredVisualWork = {
                visualCompletenessQueue.runIfReadyOrQueue {
                    entryPoint.profileVerifierLogger().get().invoke()
                }
                entryPoint.appScope().launch {
                    delay(VISUAL_COMPLETENESS_FALLBACK_MS)
                    visualCompletenessQueue.attachVisualCompletenessReady()
                }
            },
        )
    }

    /**
     * Warms up the Gecko runtime synchronously during main-process initialization, before and
     * independent of onboarding state, tab-session restoration, and visual-completeness queues.
     * onboarding state, tab-session restoration, and visual-completeness queues.
     */
    @VisibleForTesting
    internal fun runMainProcessStartup(
        warmUpEngine: () -> Unit,
        startSessionObserving: () -> Unit,
        scheduleDeferredVisualWork: () -> Unit,
    ) {
        warmUpEngine()
        startSessionObserving()
        scheduleDeferredVisualWork()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (isMainProcess()) {
            val entryPoint = resolveMainProcessEntryPoint()
            entryPoint.tabSessionSynchronizer().get().onTrimMemory(level)
            entryPoint.browserThumbnailCache().get().trimMemory(level)
            // Only trim an already-created ImageLoader; trim callbacks must not construct
            // singletons/coil clients during memory pressure.
            imageLoaderInstance?.memoryCache?.trimMemory(level)
            entryPoint.bangRepository().get().trimMemory(level)
            trimAdaptiveIconBitmapCache(level)
            if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                entryPoint.telemetrySessionTracker().get().onBackgrounded()
            }
        }
    }

    override fun newImageLoader(): ImageLoader = resolveMainProcessEntryPoint().imageLoader().get().also { imageLoaderInstance = it }

    private fun registerUpdateDownloadCompleteReceiver(entryPoint: MainProcessEntryPoint) {
        if (updateDownloadCompleteReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (downloadId > 0L) {
                    entryPoint.appUpdateRepository().get().onDownloadComplete(downloadId)
                }
            }
        }
        updateDownloadCompleteReceiver = receiver
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            receiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private fun resolveMainProcessEntryPoint(): MainProcessEntryPoint {
        mainProcessEntryPoint?.let { return it }
        return EntryPointAccessors.fromApplication(this, MainProcessEntryPoint::class.java).also {
            mainProcessEntryPoint = it
        }
    }

    @VisibleForTesting
    internal fun isMainProcess(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return isMainProcessName(getProcessName())
        }
        return runCatching {
            val pid = Process.myPid()
            val activityManager = getSystemService<ActivityManager>()
            activityManager?.runningAppProcesses.orEmpty().any { processInfo ->
                processInfo.pid == pid && processInfo.processName == packageName
            }
        }.getOrDefault(false)
    }

    private fun isDebuggable(): Boolean = 0 != (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE)

    private fun isRobolectricRuntime(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty()
        val hardware = Build.HARDWARE.orEmpty()
        return fingerprint.startsWith("robolectric", ignoreCase = true) ||
            hardware.equals("robolectric", ignoreCase = true)
    }

    private fun setStrictModePolicy() {
        if (isDebuggable()) {
            StrictMode.setThreadPolicy(
                Builder().detectAll().penaltyLog().build(),
            )
        }
    }

    internal companion object {
        private const val VISUAL_COMPLETENESS_FALLBACK_MS = 3_000L

        internal fun isMainProcessName(processName: String?): Boolean = !processName.isNullOrBlank() && !processName.contains(':')
    }
}
