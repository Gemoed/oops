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
package com.common.lore.core.network.retrofit

import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.model.data.Extension
import com.common.lore.core.network.AmoCatalogNetworkDataSource
import com.common.lore.core.network.AmoCatalogNetworkDataSource.Companion.DEFAULT_READ_TIMEOUT_SECONDS
import com.common.lore.core.network.AmoCatalogNetworkDataSource.Companion.INSTALLED_FAST_READ_TIMEOUT_SECONDS
import com.common.lore.core.network.AmoCatalogNetworkDataSource.Companion.MAX_ICON_BYTES
import com.common.lore.core.network.AmoCollectionFetchResult
import com.common.lore.core.network.model.AmoCollectionResponseDto
import com.common.lore.core.network.model.AmoSearchResponseDto
import com.common.lore.core.network.model.toDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

internal interface AmoRetrofitApi {
    @GET("accounts/account/{collectionUser}/collections/{collectionName}/addons/")
    suspend fun getCollectionAddonsRaw(
        @Path("collectionUser") collectionUser: String,
        @Path("collectionName") collectionName: String,
        @Query("page_size") pageSize: Int = 50,
        @Query("sort") sort: String = "-popularity",
        @Query("lang") lang: String,
    ): ResponseBody

    @GET("addons/search/")
    suspend fun searchAddonByGuidRaw(
        @Query("guid") guid: String,
        @Query("lang") lang: String,
    ): ResponseBody
}

@Singleton
internal class RetrofitAmoCatalogNetworkDataSource @Inject constructor(
    private val callFactory: Call.Factory,
    private val json: Json,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : AmoCatalogNetworkDataSource {

    private val defaultApi: AmoRetrofitApi by lazy { createApi(DEFAULT_READ_TIMEOUT_SECONDS) }
    private val fastApi: AmoRetrofitApi by lazy { createApi(INSTALLED_FAST_READ_TIMEOUT_SECONDS) }

    override suspend fun fetchCollectionAddons(
        collectionUser: String,
        collectionName: String,
        lang: String,
        useFastTimeout: Boolean,
    ): AmoCollectionFetchResult = withContext(ioDispatcher) {
        val api = if (useFastTimeout) fastApi else defaultApi
        val rawJson = api.getCollectionAddonsRaw(
            collectionUser = collectionUser,
            collectionName = collectionName,
            lang = lang,
        ).use { it.string() }
        AmoCollectionFetchResult(
            rawJson = rawJson,
            extensions = parseCollectionJson(rawJson, lang),
        )
    }

    override suspend fun searchAddonByGuid(
        guid: String,
        lang: String,
    ): Extension? = withContext(ioDispatcher) {
        if (guid.isBlank()) return@withContext null
        try {
            val rawJson = fastApi.searchAddonByGuidRaw(guid = guid, lang = lang).use { it.string() }
            val dto = json.decodeFromString(AmoSearchResponseDto.serializer(), rawJson)
            dto.results.firstOrNull()?.toDomain(lang)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    override fun parseCollectionJson(rawJson: String, lang: String): List<Extension> {
        if (rawJson.isBlank()) return emptyList()
        val dto = json.decodeFromString(AmoCollectionResponseDto.serializer(), rawJson)
        return dto.results.mapNotNull { it.addon?.toDomain(lang) }
    }

    override suspend fun fetchIconBytes(iconUrl: String): ByteArray? = withContext(ioDispatcher) {
        val parsed = iconUrl.toHttpUrlOrNull() ?: return@withContext null
        if (parsed.scheme != "https" && parsed.scheme != "http") return@withContext null
        try {
            val request = Request.Builder()
                .url(parsed)
                .get()
                .build()
            callFactory.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bytes = response.body.bytes()
                if (bytes.isEmpty() || bytes.size > MAX_ICON_BYTES) null else bytes
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun createApi(readTimeoutSeconds: Long): AmoRetrofitApi {
        val baseClient = (callFactory as? OkHttpClient) ?: OkHttpClient()
        val configuredClient = baseClient.newBuilder()
            .connectTimeout(DEFAULT_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(AMO_BASE_URL)
            .callFactory(configuredClient)
            .build()
            .create(AmoRetrofitApi::class.java)
    }

    private companion object {
        const val AMO_BASE_URL = "https://services.addons.mozilla.org/api/v4/"
    }
}
