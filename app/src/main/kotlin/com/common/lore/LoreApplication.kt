/*
 * Copyright 2026 Lore Project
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
package com.common.lore

import android.app.ActivityManager
import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy.Builder
import androidx.core.content.getSystemService
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.data.browser.TabSessionSynchronizer
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.sync.initializers.Sync
import com.common.lore.util.ProfileVerifierLogger
import com.common.lore.util.VisualCompletenessQueue
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * [Application] class for Lore configuring Hilt, Coil [ImageLoader], StrictMode, and WorkManager sync.
 */
@HiltAndroidApp
class LoreApplication :
    Application(),
    ImageLoaderFactory {

    @Inject
    lateinit var imageLoader: dagger.Lazy<ImageLoader>

    @Inject
    lateinit var profileVerifierLogger: ProfileVerifierLogger

    @Inject
    lateinit var tabSessionSynchronizer: TabSessionSynchronizer

    @Inject
    lateinit var browserController: BrowserController

    @Inject
    lateinit var userDataRepository: UserDataRepository

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    @Inject
    @Dispatcher(LoreDispatchers.IO)
    lateinit var ioDispatcher: CoroutineDispatcher

    @Inject
    lateinit var visualCompletenessQueue: VisualCompletenessQueue

    override fun onCreate() {
        super.onCreate()
        // GeckoView spawns child service processes (e.g. :tab*, :gpu*, :crashhelper*);
        // app-wide initializers like WorkManager/Sync only run in the main process.
        if (!isMainProcess()) return

        setStrictModePolicy()
        tabSessionSynchronizer.startObserving()
        appScope.launch(ioDispatcher) {
            runCatching { userDataRepository.userData.first() }
        }
        Handler(Looper.getMainLooper()).post {
            browserController.warmUp()
        }
        visualCompletenessQueue.runIfReadyOrQueue {
            Sync.initialize(context = this)
            profileVerifierLogger()
        }
        appScope.launch {
            delay(VISUAL_COMPLETENESS_FALLBACK_MS)
            visualCompletenessQueue.attachVisualCompletenessReady()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (isMainProcess()) {
            tabSessionSynchronizer.onTrimMemory(level)
        }
    }

    override fun newImageLoader(): ImageLoader = imageLoader.get()

    private fun isMainProcess(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return !getProcessName().contains(":")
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

    private fun setStrictModePolicy() {
        if (isDebuggable()) {
            StrictMode.setThreadPolicy(
                Builder().detectAll().penaltyLog().build(),
            )
        }
    }

    private companion object {
        const val VISUAL_COMPLETENESS_FALLBACK_MS = 3_000L
    }
}
