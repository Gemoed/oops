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
package com.common.oops.core.browser.internal.engine

import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission

/**
 * Gateway wrapping GeckoView's `StorageController` and `ContentBlockingController` for
 * deterministic unit testing of permissions, exceptions, and site data clearing.
 */
internal interface EngineStorageGateway {
    suspend fun getPermissions(origin: String, isPrivate: Boolean): List<ContentPermission>

    suspend fun getAllPermissions(): List<ContentPermission>

    suspend fun setPermission(
        permission: ContentPermission,
        value: Int,
        isPrivate: Boolean,
    )

    suspend fun setPermissionByType(
        origin: String,
        permissionType: Int,
        value: Int,
        isPrivate: Boolean,
    )

    suspend fun clearData(flags: Long): Result<Unit>

    suspend fun clearDataFromHostOrBaseDomain(domain: String, flags: Long): Result<Unit>

    suspend fun getCookieBannerModeForDomain(domain: String, isPrivate: Boolean): Int?

    suspend fun setCookieBannerModeForDomain(domain: String, mode: Int, isPrivate: Boolean)

    suspend fun removeCookieBannerModeForDomain(domain: String, isPrivate: Boolean)

    suspend fun getContentBlockingLog(session: EngineSessionAdapter): List<ContentBlockingController.LogEntry>
}
