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
package com.common.oops.core.model.data

data class ExtensionAuthor(
    val name: String,
    val url: String = "",
)

data class ExtensionRating(
    val average: Float,
    val reviews: Int,
)

data class ExtensionPermission(
    val name: String,
    val granted: Boolean,
)

enum class ExtensionIncognitoMode {
    SPANNING,
    SPLIT,
    NOT_ALLOWED,
}

data class InstalledExtensionState(
    val id: String,
    val version: String,
    val name: String,
    val optionsPageUrl: String? = null,
    val openOptionsPageInTab: Boolean = false,
    val enabled: Boolean = true,
    val supported: Boolean = true,
    val disabledReason: ExtensionDisabledReason? = null,
    val allowedInPrivateBrowsing: Boolean = false,
    val isBuiltIn: Boolean = false,
    val isTemporary: Boolean = false,
    val iconBytes: ByteArray? = null,
    val baseUrl: String = "",
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InstalledExtensionState) return false
        return id == other.id &&
            version == other.version &&
            name == other.name &&
            optionsPageUrl == other.optionsPageUrl &&
            openOptionsPageInTab == other.openOptionsPageInTab &&
            enabled == other.enabled &&
            supported == other.supported &&
            disabledReason == other.disabledReason &&
            allowedInPrivateBrowsing == other.allowedInPrivateBrowsing &&
            isBuiltIn == other.isBuiltIn &&
            isTemporary == other.isTemporary &&
            baseUrl == other.baseUrl &&
            iconBytes.contentEqualsNullable(other.iconBytes)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + version.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + (optionsPageUrl?.hashCode() ?: 0)
        result = 31 * result + openOptionsPageInTab.hashCode()
        result = 31 * result + enabled.hashCode()
        result = 31 * result + supported.hashCode()
        result = 31 * result + (disabledReason?.hashCode() ?: 0)
        result = 31 * result + allowedInPrivateBrowsing.hashCode()
        result = 31 * result + isBuiltIn.hashCode()
        result = 31 * result + isTemporary.hashCode()
        result = 31 * result + baseUrl.hashCode()
        result = 31 * result + (iconBytes?.contentHashCode() ?: 0)
        return result
    }
}

data class Extension(
    val id: String,
    val author: ExtensionAuthor? = null,
    val downloadUrl: String = "",
    val version: String = "",
    val permissions: List<String> = emptyList(),
    val optionalPermissions: List<ExtensionPermission> = emptyList(),
    val optionalOrigins: List<ExtensionPermission> = emptyList(),
    val requiredDataCollectionPermissions: List<String> = emptyList(),
    val optionalDataCollectionPermissions: List<ExtensionPermission> = emptyList(),
    val translatableName: Map<String, String> = emptyMap(),
    val translatableDescription: Map<String, String> = emptyMap(),
    val translatableSummary: Map<String, String> = emptyMap(),
    val defaultLocale: String = "en-us",
    val iconUrl: String = "",
    val iconBytes: ByteArray? = null,
    val homepageUrl: String = "",
    val detailUrl: String = "",
    val ratingUrl: String = "",
    val rating: ExtensionRating? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val incognitoMode: ExtensionIncognitoMode = ExtensionIncognitoMode.SPANNING,
    val installedState: InstalledExtensionState? = null,
) {
    val isInstalled: Boolean get() = installedState != null

    val isEnabled: Boolean get() = installedState?.enabled == true

    val isSupported: Boolean get() = installedState?.supported ?: true

    val isAllowedInPrivateBrowsing: Boolean
        get() = installedState?.allowedInPrivateBrowsing == true &&
            incognitoMode != ExtensionIncognitoMode.NOT_ALLOWED

    fun displayName(localeTag: String = defaultLocale): String = resolveTranslation(translatableName, localeTag, defaultLocale)
        ?: installedState?.name?.takeIf { it.isNotBlank() }
        ?: id

    fun displaySummary(localeTag: String = defaultLocale): String = resolveTranslation(translatableSummary, localeTag, defaultLocale).orEmpty()

    fun displayDescription(localeTag: String = defaultLocale): String = resolveTranslation(translatableDescription, localeTag, defaultLocale).orEmpty()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Extension) return false
        return id == other.id &&
            author == other.author &&
            downloadUrl == other.downloadUrl &&
            version == other.version &&
            permissions == other.permissions &&
            optionalPermissions == other.optionalPermissions &&
            optionalOrigins == other.optionalOrigins &&
            requiredDataCollectionPermissions == other.requiredDataCollectionPermissions &&
            optionalDataCollectionPermissions == other.optionalDataCollectionPermissions &&
            translatableName == other.translatableName &&
            translatableDescription == other.translatableDescription &&
            translatableSummary == other.translatableSummary &&
            defaultLocale == other.defaultLocale &&
            iconUrl == other.iconUrl &&
            iconBytes.contentEqualsNullable(other.iconBytes) &&
            homepageUrl == other.homepageUrl &&
            detailUrl == other.detailUrl &&
            ratingUrl == other.ratingUrl &&
            rating == other.rating &&
            createdAt == other.createdAt &&
            updatedAt == other.updatedAt &&
            incognitoMode == other.incognitoMode &&
            installedState == other.installedState
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + (author?.hashCode() ?: 0)
        result = 31 * result + downloadUrl.hashCode()
        result = 31 * result + version.hashCode()
        result = 31 * result + permissions.hashCode()
        result = 31 * result + optionalPermissions.hashCode()
        result = 31 * result + optionalOrigins.hashCode()
        result = 31 * result + requiredDataCollectionPermissions.hashCode()
        result = 31 * result + optionalDataCollectionPermissions.hashCode()
        result = 31 * result + translatableName.hashCode()
        result = 31 * result + translatableDescription.hashCode()
        result = 31 * result + translatableSummary.hashCode()
        result = 31 * result + defaultLocale.hashCode()
        result = 31 * result + iconUrl.hashCode()
        result = 31 * result + (iconBytes?.contentHashCode() ?: 0)
        result = 31 * result + homepageUrl.hashCode()
        result = 31 * result + detailUrl.hashCode()
        result = 31 * result + ratingUrl.hashCode()
        result = 31 * result + (rating?.hashCode() ?: 0)
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + updatedAt.hashCode()
        result = 31 * result + incognitoMode.hashCode()
        result = 31 * result + (installedState?.hashCode() ?: 0)
        return result
    }
}

private fun resolveTranslation(
    translations: Map<String, String>,
    localeTag: String,
    defaultLocale: String,
): String? {
    if (translations.isEmpty()) return null
    val normalized = localeTag.lowercase().replace('_', '-')
    val langOnly = normalized.substringBefore('-')
    val defaultNormalized = defaultLocale.lowercase().replace('_', '-')
    return translations[localeTag]
        ?: translations.entries.firstOrNull { it.key.lowercase().replace('_', '-') == normalized }?.value
        ?: translations.entries.firstOrNull { it.key.lowercase().replace('_', '-').substringBefore('-') == langOnly }?.value
        ?: translations[defaultLocale]
        ?: translations.entries.firstOrNull { it.key.lowercase().replace('_', '-') == defaultNormalized }?.value
        ?: translations.values.firstOrNull { it.isNotBlank() }
}

internal fun ByteArray?.contentEqualsNullable(other: ByteArray?): Boolean = when {
    this === other -> true
    this == null || other == null -> false
    else -> this.contentEquals(other)
}
