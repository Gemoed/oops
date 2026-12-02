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
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers.IO
import com.common.lore.core.data.extensions.ExtensionUpdateScheduler
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.model.data.ExtensionDisabledReason
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

@HiltWorker
internal class SupportedExtensionsCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    @param:Dispatcher(IO) private val ioDispatcher: CoroutineDispatcher,
    private val extensionRepository: ExtensionRepository,
    private val updateScheduler: ExtensionUpdateScheduler,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(ioDispatcher) {
        extensionRepository.getExtensions(allowCache = false)
        val extensions = extensionRepository.extensions.first()
        val unsupported = extensions.filter {
            it.isInstalled &&
                it.installedState?.isBuiltIn != true &&
                it.installedState?.disabledReason == ExtensionDisabledReason.UNSUPPORTED
        }
        if (unsupported.isEmpty()) {
            updateScheduler.cancelSupportedExtensionsCheck()
            return@withContext Result.success()
        }

        for (ext in unsupported) {
            if (ext.isSupported) {
                val enabled = extensionRepository.setExtensionEnabled(
                    extensionId = ext.id,
                    enabled = true,
                    fromAppSupport = true,
                )
                if (enabled.isSuccess) {
                    updateScheduler.schedulePeriodicUpdate(ext.id)
                }
            }
        }
        Result.success()
    }

    companion object {
        const val WORK_NAME = "supported_extensions_periodic_check"
        private const val CHECK_INTERVAL_HOURS = 12L

        fun buildPeriodicRequest(): PeriodicWorkRequest = PeriodicWorkRequestBuilder<DelegatingWorker>(CHECK_INTERVAL_HOURS, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setInputData(SupportedExtensionsCheckWorker::class.delegatedData())
            .build()
    }
}
