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
package com.common.oops.core.browser.internal.security

import com.common.oops.core.model.data.BrowsingDataCategory
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.StorageController
import kotlin.coroutines.resume

/**
 * Maps [BrowsingDataCategory] selections to GeckoView [StorageController.ClearFlags] and
 * suspends until [StorageController.clearData] completes.
 */
internal object GeckoStorageCleaner {

    fun clearFlagsFor(categories: Set<BrowsingDataCategory>): Long {
        var flags = 0L
        if (BrowsingDataCategory.COOKIES_AND_SITE_DATA in categories) {
            flags = flags or
                StorageController.ClearFlags.COOKIES or
                StorageController.ClearFlags.AUTH_SESSIONS or
                StorageController.ClearFlags.DOM_STORAGES
        }
        if (BrowsingDataCategory.CACHE in categories) {
            flags = flags or StorageController.ClearFlags.ALL_CACHES
        }
        if (BrowsingDataCategory.SITE_PERMISSIONS in categories) {
            flags = flags or
                StorageController.ClearFlags.SITE_SETTINGS or
                StorageController.ClearFlags.PERMISSIONS
        }
        return flags
    }

    suspend fun clear(
        storageControllerProvider: () -> StorageController,
        categories: Set<BrowsingDataCategory>,
        runOnMain: (() -> Unit) -> Unit,
        onPermissionsCleared: () -> Unit = {},
    ): Result<Unit> {
        val flags = clearFlagsFor(categories)
        val clearedPermissions = BrowsingDataCategory.SITE_PERMISSIONS in categories
        if (flags == 0L) {
            if (clearedPermissions) onPermissionsCleared()
            return Result.success(Unit)
        }
        return suspendCancellableCoroutine { continuation ->
            runOnMain {
                storageControllerProvider().clearData(flags).accept(
                    {
                        if (clearedPermissions) onPermissionsCleared()
                        if (continuation.isActive) {
                            continuation.resume(Result.success(Unit))
                        }
                    },
                    { error ->
                        if (continuation.isActive) {
                            continuation.resume(
                                Result.failure(error ?: IllegalStateException("Failed to clear engine data")),
                            )
                        }
                    },
                )
            }
        }
    }
}
