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

import com.common.oops.core.model.update.UpdateState
import kotlinx.coroutines.flow.StateFlow

/**
 * Self-update state machine. All operations are no-ops when the update feature is not offered
 * for the current build.
 */
interface AppUpdateRepository {
    val state: StateFlow<UpdateState>

    fun checkForUpdates(manual: Boolean = true)

    suspend fun autoCheckIfDue()

    fun downloadUpdate()

    fun cancelDownload()

    fun installUpdate()

    fun onDownloadComplete(downloadId: Long)

    fun onAppResumed()

    suspend fun reconcilePendingUpdate()

    suspend fun refreshDownloadProgress()

    fun onInstallStatus(statusCode: Int, statusMessage: String?)
}
