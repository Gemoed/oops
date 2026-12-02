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
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers.IO
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.model.data.ExtensionUpdateStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

@HiltWorker
internal class ExtensionUpdateWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    @param:Dispatcher(IO) private val ioDispatcher: CoroutineDispatcher,
    private val extensionRepository: ExtensionRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(ioDispatcher) {
        val extensionId = inputData.getString(KEY_EXTENSION_ID)?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure()

        val attempt = extensionRepository.checkAndApplyUpdate(extensionId)
        when (attempt.status) {
            ExtensionUpdateStatus.NOT_INSTALLED,
            ExtensionUpdateStatus.SUCCESSFULLY_UPDATED,
            ExtensionUpdateStatus.NO_UPDATE_AVAILABLE,
            -> Result.success()

            ExtensionUpdateStatus.ERROR -> Result.retry()
        }
    }

    companion object {
        const val KEY_EXTENSION_ID = "extension_id"
        private const val UPDATE_INTERVAL_HOURS = 12L

        private fun updateConstraints(): Constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresStorageNotLow(true)
            .build()

        fun periodicWorkName(extensionId: String): String = "extension_periodic_update_$extensionId"

        fun immediateWorkName(extensionId: String): String = "extension_immediate_update_$extensionId"

        fun buildPeriodicRequest(extensionId: String): PeriodicWorkRequest = PeriodicWorkRequestBuilder<DelegatingWorker>(UPDATE_INTERVAL_HOURS, TimeUnit.HOURS)
            .setConstraints(updateConstraints())
            .setInputData(buildInputData(extensionId))
            .build()

        fun buildImmediateRequest(extensionId: String): OneTimeWorkRequest = OneTimeWorkRequestBuilder<DelegatingWorker>()
            .setConstraints(updateConstraints())
            .setInputData(buildInputData(extensionId))
            .build()

        private fun buildInputData(extensionId: String): Data {
            val delegated = ExtensionUpdateWorker::class.delegatedData()
            return Data.Builder()
                .putAll(delegated)
                .putString(KEY_EXTENSION_ID, extensionId)
                .build()
        }
    }
}
