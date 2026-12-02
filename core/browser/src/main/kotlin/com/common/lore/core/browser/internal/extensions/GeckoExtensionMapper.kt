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
package com.common.lore.core.browser.internal.extensions

import android.graphics.Bitmap
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAction
import com.common.lore.core.model.data.ExtensionAuthor
import com.common.lore.core.model.data.ExtensionDisabledReason
import com.common.lore.core.model.data.ExtensionIncognitoMode
import com.common.lore.core.model.data.ExtensionInstallError
import com.common.lore.core.model.data.ExtensionInstallMethod
import com.common.lore.core.model.data.ExtensionPermission
import com.common.lore.core.model.data.ExtensionRating
import com.common.lore.core.model.data.InstalledExtensionState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.Image
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtension.DisabledFlags
import org.mozilla.geckoview.WebExtension.InstallException.ErrorCodes
import org.mozilla.geckoview.WebExtensionController
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

internal object GeckoExtensionMapper {
    private const val BUILT_IN_ZOOM_ID = "lore-zoom@common.lore"
    private const val DEFAULT_ICON_SIZE_PX = 96

    fun isUserVisibleExtension(extension: WebExtension): Boolean = !extension.isBuiltIn &&
        extension.id != BUILT_IN_ZOOM_ID &&
        !extension.location.startsWith("resource://android/", ignoreCase = true)

    fun resolveDisabledReason(disabledFlags: Int): ExtensionDisabledReason? = when {
        disabledFlags and DisabledFlags.BLOCKLIST != 0 -> ExtensionDisabledReason.BLOCKLISTED
        disabledFlags and DisabledFlags.SOFT_BLOCKLIST != 0 -> ExtensionDisabledReason.SOFT_BLOCKED
        disabledFlags and DisabledFlags.SIGNATURE != 0 -> ExtensionDisabledReason.NOT_CORRECTLY_SIGNED
        disabledFlags and DisabledFlags.APP_VERSION != 0 -> ExtensionDisabledReason.INCOMPATIBLE
        disabledFlags and DisabledFlags.APP != 0 -> ExtensionDisabledReason.UNSUPPORTED
        disabledFlags and DisabledFlags.USER != 0 -> ExtensionDisabledReason.USER_REQUESTED
        else -> null
    }

    fun mapIncognitoMode(incognito: String?): ExtensionIncognitoMode = when (incognito?.lowercase()) {
        "split" -> ExtensionIncognitoMode.SPLIT
        "not_allowed" -> ExtensionIncognitoMode.NOT_ALLOWED
        else -> ExtensionIncognitoMode.SPANNING
    }

    fun mapInstallMethod(method: ExtensionInstallMethod): String = when (method) {
        ExtensionInstallMethod.MANAGER -> WebExtensionController.INSTALLATION_METHOD_MANAGER
        ExtensionInstallMethod.FROM_FILE -> WebExtensionController.INSTALLATION_METHOD_FROM_FILE
        ExtensionInstallMethod.ONBOARDING -> WebExtensionController.INSTALLATION_METHOD_ONBOARDING
        ExtensionInstallMethod.RTAMO -> WebExtensionController.INSTALLATION_METHOD_RTAMO
    }

    fun mapInstallError(exception: WebExtension.InstallException): ExtensionInstallError = when (exception.code) {
        ErrorCodes.ERROR_USER_CANCELED -> ExtensionInstallError.UserCancelled

        ErrorCodes.ERROR_BLOCKLISTED -> ExtensionInstallError.Blocklisted(
            extensionId = exception.extensionId,
            extensionName = exception.extensionName,
            extensionVersion = exception.extensionVersion,
        )

        ErrorCodes.ERROR_SOFT_BLOCKED -> ExtensionInstallError.SoftBlocked(
            extensionId = exception.extensionId,
            extensionName = exception.extensionName,
            extensionVersion = exception.extensionVersion,
        )

        ErrorCodes.ERROR_CORRUPT_FILE,
        ErrorCodes.ERROR_INCORRECT_HASH,
        ErrorCodes.ERROR_FILE_ACCESS,
        -> ExtensionInstallError.CorruptFile

        ErrorCodes.ERROR_NETWORK_FAILURE -> ExtensionInstallError.NetworkFailure

        ErrorCodes.ERROR_SIGNEDSTATE_REQUIRED -> ExtensionInstallError.NotSigned

        ErrorCodes.ERROR_INCOMPATIBLE,
        ErrorCodes.ERROR_UNEXPECTED_ADDON_VERSION,
        -> ExtensionInstallError.Incompatible(exception.extensionName)

        ErrorCodes.ERROR_ADMIN_INSTALL_ONLY -> ExtensionInstallError.AdminInstallOnly(exception.extensionName)

        ErrorCodes.ERROR_UNSUPPORTED_ADDON_TYPE,
        ErrorCodes.ERROR_UNEXPECTED_ADDON_TYPE,
        -> ExtensionInstallError.UnsupportedAddonType(exception.extensionName)

        else -> ExtensionInstallError.Unknown(exception.extensionName)
    }

    suspend fun mapExtension(
        native: WebExtension,
        ioDispatcher: CoroutineDispatcher,
    ): Extension {
        val meta = native.metaData
        val iconBytes = loadIconBytes(meta.icon, ioDispatcher)
        val disabledReason = resolveDisabledReason(meta.disabledFlags)
        val grantedPermissions = meta.grantedOptionalPermissions.orEmpty().toSet()
        val grantedOrigins = meta.grantedOptionalOrigins.orEmpty().toSet()
        val grantedData = meta.grantedOptionalDataCollectionPermissions.orEmpty().toSet()
        val name = meta.name?.takeIf { it.isNotBlank() } ?: native.id
        val description = meta.fullDescription?.takeIf { it.isNotBlank() } ?: meta.description.orEmpty()
        val summary = meta.description.orEmpty()
        val locale = "en-us"
        val supported = disabledReason != ExtensionDisabledReason.UNSUPPORTED &&
            disabledReason != ExtensionDisabledReason.INCOMPATIBLE &&
            disabledReason != ExtensionDisabledReason.BLOCKLISTED &&
            disabledReason != ExtensionDisabledReason.NOT_CORRECTLY_SIGNED

        val installedState = InstalledExtensionState(
            id = native.id,
            version = meta.version.orEmpty(),
            name = name,
            optionsPageUrl = meta.optionsPageUrl?.takeIf { it.isNotBlank() },
            openOptionsPageInTab = meta.openOptionsPageInTab,
            enabled = meta.enabled,
            supported = supported,
            disabledReason = disabledReason,
            allowedInPrivateBrowsing = meta.allowedInPrivateBrowsing,
            isBuiltIn = !isUserVisibleExtension(native),
            isTemporary = meta.temporary,
            iconBytes = iconBytes,
            baseUrl = meta.baseUrl.orEmpty(),
        )

        return Extension(
            id = native.id,
            author = meta.creatorName?.takeIf { it.isNotBlank() }?.let {
                ExtensionAuthor(name = it, url = meta.creatorUrl.orEmpty())
            },
            downloadUrl = meta.downloadUrl.orEmpty(),
            version = meta.version.orEmpty(),
            permissions = (meta.requiredPermissions.orEmpty().toList() + meta.requiredOrigins.orEmpty().toList())
                .distinct(),
            optionalPermissions = meta.optionalPermissions.orEmpty().map { perm ->
                ExtensionPermission(name = perm, granted = perm in grantedPermissions)
            },
            optionalOrigins = meta.optionalOrigins.orEmpty().map { origin ->
                ExtensionPermission(name = origin, granted = origin in grantedOrigins)
            },
            requiredDataCollectionPermissions = meta.requiredDataCollectionPermissions.orEmpty().toList(),
            optionalDataCollectionPermissions = meta.optionalDataCollectionPermissions.orEmpty().map { data ->
                ExtensionPermission(name = data, granted = data in grantedData)
            },
            translatableName = mapOf(locale to name),
            translatableDescription = if (description.isNotBlank()) mapOf(locale to description) else emptyMap(),
            translatableSummary = if (summary.isNotBlank()) mapOf(locale to summary) else emptyMap(),
            defaultLocale = locale,
            iconBytes = iconBytes,
            homepageUrl = meta.homepageUrl.orEmpty(),
            detailUrl = meta.amoListingUrl.orEmpty(),
            ratingUrl = meta.reviewUrl.orEmpty(),
            rating = if (meta.reviewCount > 0 || meta.averageRating > 0.0) {
                ExtensionRating(average = meta.averageRating.toFloat(), reviews = meta.reviewCount)
            } else {
                null
            },
            updatedAt = meta.updateDate.orEmpty(),
            incognitoMode = mapIncognitoMode(meta.incognito),
            installedState = installedState,
        )
    }

    suspend fun mapAction(
        extensionId: String,
        isPageAction: Boolean,
        action: WebExtension.Action,
        ioDispatcher: CoroutineDispatcher,
    ): ExtensionAction = ExtensionAction(
        extensionId = extensionId,
        isPageAction = isPageAction,
        title = action.title,
        enabled = action.enabled,
        iconBytes = loadIconBytes(action.icon, ioDispatcher),
        badgeText = action.badgeText,
        badgeTextColor = action.badgeTextColor,
        badgeBackgroundColor = action.badgeBackgroundColor,
    )

    suspend fun loadIconBytes(
        image: Image?,
        ioDispatcher: CoroutineDispatcher,
        sizePx: Int = DEFAULT_ICON_SIZE_PX,
    ): ByteArray? {
        if (image == null) return null
        val bitmap = withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine<Bitmap?> { cont ->
                runCatching {
                    image.getBitmap(sizePx).accept(
                        { bmp -> if (cont.isActive) cont.resume(bmp) },
                        { _ -> if (cont.isActive) cont.resume(null) },
                    )
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } ?: return null
        return withContext(ioDispatcher) {
            runCatching {
                ByteArrayOutputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.toByteArray()
                }
            }.getOrNull()
        }
    }
}
