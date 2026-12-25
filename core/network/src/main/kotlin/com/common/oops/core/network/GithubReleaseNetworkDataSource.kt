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
package com.common.oops.core.network

import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import com.common.oops.core.model.update.ReleaseAsset
import com.common.oops.core.model.update.ReleaseDescriptor
import com.common.oops.core.model.update.UpdateError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface GithubReleasesResult {
    data class Success(val releases: List<ReleaseDescriptor>) : GithubReleasesResult
    data class Failure(val error: UpdateError) : GithubReleasesResult
}

/**
 * Fetches public GitHub release metadata anonymously for the self-updater. No token or
 * cookie is shipped; every non-2xx/parse/network failure maps to a typed [UpdateError].
 */
@Singleton
class GithubReleaseNetworkDataSource @Inject constructor(
    callFactory: Call.Factory,
    private val json: Json,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /** Overridable only for fixture/local-server tests; official builds use GitHub's API. */
    var apiBaseUrl: String = DEFAULT_API_BASE_URL

    private val anonymousCallFactory: Call.Factory by lazy {
        if (callFactory is OkHttpClient) {
            callFactory.newBuilder()
                .cookieJar(CookieJar.NO_COOKIES)
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
        } else {
            callFactory
        }
    }

    suspend fun fetchReleases(
        repository: String,
        userAgent: String,
    ): GithubReleasesResult = withContext(ioDispatcher) {
        try {
            val url = "${apiBaseUrl.trimEnd('/')}/repos/$repository/releases?per_page=100"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", userAgent)
                .get()
                .build()
            anonymousCallFactory.newCall(request).execute().use { response ->
                val code = response.code
                when {
                    code == 403 || code == 429 -> GithubReleasesResult.Failure(UpdateError.RATE_LIMITED)

                    code in 500..599 -> GithubReleasesResult.Failure(UpdateError.SERVER_ERROR)

                    !response.isSuccessful -> GithubReleasesResult.Failure(UpdateError.SERVER_ERROR)

                    else -> {
                        val body = response.body.string()
                        parseReleases(body)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            GithubReleasesResult.Failure(UpdateError.OFFLINE)
        } catch (_: Throwable) {
            GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA)
        }
    }

    private fun parseReleases(body: String): GithubReleasesResult {
        val root = runCatching { json.parseToJsonElement(body) }.getOrElse {
            return GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA)
        }
        val array = root as? JsonArray
            ?: return GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA)
        val releases = ArrayList<ReleaseDescriptor>(array.size)
        for (element in array) {
            val obj = element as? JsonObject
                ?: return GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA)
            val tagName = obj.stringOrNull("tag_name")
                ?: return GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA)
            val draft = obj.booleanOrNull("draft") ?: false
            val prerelease = obj.booleanOrNull("prerelease") ?: false
            val assets = parseAssets(obj["assets"])
                ?: return GithubReleasesResult.Failure(UpdateError.MALFORMED_METADATA)
            val publishedAt = obj.stringOrNull("published_at")
                ?.let { value -> runCatching { Instant.parse(value).toEpochMilli() }.getOrNull() }
                ?: 0L
            val htmlUrl = obj.stringOrNull("html_url").orEmpty()
            releases += ReleaseDescriptor(
                tagName = tagName,
                versionName = extractVersionName(tagName),
                isDraft = draft,
                isPrerelease = prerelease,
                assets = assets,
                publishedAtEpochMs = publishedAt,
                htmlUrl = htmlUrl,
            )
        }
        return GithubReleasesResult.Success(releases)
    }

    private fun parseAssets(element: JsonElement?): List<ReleaseAsset>? {
        if (element == null) return emptyList()
        val array = element as? JsonArray ?: return null
        val assets = ArrayList<ReleaseAsset>(array.size)
        for (item in array) {
            val obj = item as? JsonObject ?: return null
            val name = obj.stringOrNull("name") ?: return null
            val url = obj.stringOrNull("browser_download_url").orEmpty()
            val size = (obj["size"] as? JsonPrimitive)?.longOrNull
                ?: obj.stringOrNull("size")?.toLongOrNull()
                ?: 0L
            val digest = obj.stringOrNull("digest")
            assets += ReleaseAsset(
                name = name,
                downloadUrl = url,
                sizeBytes = size,
                digestSha256 = digest,
            )
        }
        return assets
    }

    private fun JsonObject.stringOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.booleanOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun extractVersionName(tagName: String): String = ANDROID_TAG_REGEX.find(tagName)?.groupValues?.get(1) ?: tagName

    companion object {
        private const val DEFAULT_API_BASE_URL = "https://api.github.com"
        private const val TIMEOUT_SECONDS = 15L
        private val ANDROID_TAG_REGEX = Regex("^android-v(\\d+\\.\\d+\\.\\d+)$")
    }
}
