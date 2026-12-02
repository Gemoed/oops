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
package com.common.lore.sync.workers

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.common.lore.core.data.extensions.ExtensionUpdateScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class WorkManagerExtensionUpdateScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ExtensionUpdateScheduler {

    override fun schedulePeriodicUpdate(extensionId: String) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ExtensionUpdateWorker.periodicWorkName(extensionId),
            ExistingPeriodicWorkPolicy.KEEP,
            ExtensionUpdateWorker.buildPeriodicRequest(extensionId),
        )
    }

    override fun cancelPeriodicUpdate(extensionId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(
            ExtensionUpdateWorker.periodicWorkName(extensionId),
        )
    }

    override fun triggerImmediateUpdate(extensionId: String) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            ExtensionUpdateWorker.immediateWorkName(extensionId),
            ExistingWorkPolicy.REPLACE,
            ExtensionUpdateWorker.buildImmediateRequest(extensionId),
        )
    }

    override fun scheduleSupportedExtensionsCheck() {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SupportedExtensionsCheckWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            SupportedExtensionsCheckWorker.buildPeriodicRequest(),
        )
    }

    override fun cancelSupportedExtensionsCheck() {
        WorkManager.getInstance(context).cancelUniqueWork(
            SupportedExtensionsCheckWorker.WORK_NAME,
        )
    }
}
