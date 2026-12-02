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
package com.common.lore.core.network.model

import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAuthor
import com.common.lore.core.model.data.ExtensionPermission
import com.common.lore.core.model.data.ExtensionRating
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
data class AmoCollectionResponseDto(
    val results: List<AmoCollectionItemDto> = emptyList(),
)

@Serializable
data class AmoCollectionItemDto(
    val addon: AmoAddonDto? = null,
)

@Serializable
data class AmoSearchResponseDto(
    val results: List<AmoAddonDto> = emptyList(),
)

@Serializable
data class AmoAddonDto(
    val guid: String = "",
    val name: JsonElement? = null,
    val summary: JsonElement? = null,
    val description: JsonElement? = null,
    @SerialName("default_locale")
    val defaultLocale: String? = null,
    @SerialName("icon_url")
    val iconUrl: String? = null,
    val homepage: JsonElement? = null,
    val url: String? = null,
    @SerialName("ratings_url")
    val ratingsUrl: String? = null,
    val ratings: AmoRatingsDto? = null,
    val authors: List<AmoAuthorDto> = emptyList(),
    @SerialName("last_updated")
    val lastUpdated: String? = null,
    val created: String? = null,
    @SerialName("current_version")
    val currentVersion: AmoVersionDto? = null,
)

@Serializable
data class AmoRatingsDto(
    val average: Float = 0f,
    val count: Int = 0,
)

@Serializable
data class AmoAuthorDto(
    val name: String = "",
    val url: String? = null,
)

@Serializable
data class AmoVersionDto(
    val version: String = "",
    val file: AmoFileDto? = null,
    val files: List<AmoFileDto> = emptyList(),
)

@Serializable
data class AmoFileDto(
    val url: String = "",
    val permissions: List<String> = emptyList(),
    @SerialName("optional_permissions")
    val optionalPermissions: List<String> = emptyList(),
    @SerialName("host_permissions")
    val hostPermissions: List<String> = emptyList(),
    @SerialName("data_collection_permissions")
    val dataCollectionPermissions: AmoDataCollectionPermissionsDto? = null,
)

@Serializable
data class AmoDataCollectionPermissionsDto(
    val required: List<String> = emptyList(),
    val optional: List<String> = emptyList(),
)

fun AmoAddonDto.toDomain(activeLang: String): Extension? {
    if (guid.isBlank()) return null
    val defaultLoc = defaultLocale?.takeIf { it.isNotBlank() } ?: "en-us"
    val versionObj = currentVersion
    val fileObj = versionObj?.file ?: versionObj?.files?.firstOrNull()
    val firstAuthor = authors.firstOrNull { it.name.isNotBlank() }
    val detailLink = url.orEmpty()
    val derivedRatingUrl = ratingsUrl?.takeIf { it.isNotBlank() }
        ?: if (detailLink.isNotBlank()) "${detailLink.trimEnd('/')}/reviews/" else ""

    return Extension(
        id = guid,
        author = firstAuthor?.let { ExtensionAuthor(name = it.name, url = it.url.orEmpty()) },
        downloadUrl = fileObj?.url.orEmpty(),
        version = versionObj?.version.orEmpty(),
        permissions = (fileObj?.permissions.orEmpty() + fileObj?.hostPermissions.orEmpty()).distinct(),
        optionalPermissions = fileObj?.optionalPermissions.orEmpty().map {
            ExtensionPermission(name = it, granted = false)
        },
        requiredDataCollectionPermissions = fileObj?.dataCollectionPermissions?.required.orEmpty(),
        optionalDataCollectionPermissions = fileObj?.dataCollectionPermissions?.optional.orEmpty().map {
            ExtensionPermission(name = it, granted = false)
        },
        translatableName = name.toTranslatableMap(activeLang, defaultLoc),
        translatableDescription = description.toTranslatableMap(activeLang, defaultLoc),
        translatableSummary = summary.toTranslatableMap(activeLang, defaultLoc),
        defaultLocale = defaultLoc,
        iconUrl = iconUrl.orEmpty(),
        homepageUrl = homepage.toSingleLocalizedUrl(activeLang, defaultLoc),
        detailUrl = detailLink,
        ratingUrl = derivedRatingUrl,
        rating = ratings?.takeIf { it.count > 0 || it.average > 0f }?.let {
            ExtensionRating(average = it.average, reviews = it.count)
        },
        createdAt = created.orEmpty(),
        updatedAt = lastUpdated.orEmpty(),
    )
}

private fun JsonElement?.toTranslatableMap(
    activeLang: String,
    defaultLocale: String,
): Map<String, String> = when (this) {
    is JsonPrimitive -> contentOrNull?.let { mapOf(activeLang to it) } ?: emptyMap()

    is JsonObject -> entries.mapNotNull { (key, value) ->
        (value as? JsonPrimitive)?.contentOrNull?.let { key.lowercase() to it }
    }.toMap()

    else -> emptyMap()
}.ifEmpty {
    emptyMap()
}.let { map ->
    if (map.isEmpty() && this is JsonPrimitive) {
        val text = this.contentOrNull
        if (!text.isNullOrBlank()) mapOf(defaultLocale.lowercase() to text) else emptyMap()
    } else {
        map
    }
}

private fun JsonElement?.toSingleLocalizedUrl(
    activeLang: String,
    defaultLocale: String,
): String {
    val map = toTranslatableMap(activeLang, defaultLocale)
    return map[activeLang.lowercase()]
        ?: map[defaultLocale.lowercase()]
        ?: map.values.firstOrNull()
        ?: ""
}
