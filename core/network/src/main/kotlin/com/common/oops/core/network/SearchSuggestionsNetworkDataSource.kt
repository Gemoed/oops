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
import com.common.oops.core.model.data.SearchEngineId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Fetches search query suggestions over HTTPS from supported search engine OpenSearch endpoints.
 */
@Singleton
class SearchSuggestionsNetworkDataSource @Inject constructor(
    private val callFactory: Call.Factory,
    private val json: Json,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun fetchSuggestions(
        query: String,
        searchEngineId: SearchEngineId,
        limit: Int = DEFAULT_LIMIT,
    ): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || limit <= 0) return emptyList()
        val endpointUrl = buildSuggestionUrl(trimmed, searchEngineId) ?: return emptyList()

        return withContext(ioDispatcher) {
            try {
                val request = Request.Builder()
                    .url(endpointUrl)
                    .get()
                    .build()
                val call = callFactory.newCall(request)
                suspendCancellableCoroutine<Response> { cont ->
                    cont.invokeOnCancellation { call.cancel() }
                    call.enqueue(
                        object : Callback {
                            override fun onFailure(call: Call, e: IOException) {
                                if (cont.isActive) cont.resumeWithException(e)
                            }

                            override fun onResponse(call: Call, response: Response) {
                                if (cont.isActive) {
                                    cont.resume(response)
                                } else {
                                    response.close()
                                }
                            }
                        },
                    )
                }.use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val body = response.body?.string().orEmpty()
                    parseOpenSearchJson(body, limit)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    internal fun parseOpenSearchJson(body: String, limit: Int): List<String> {
        if (body.isBlank()) return emptyList()
        val root = json.parseToJsonElement(body).jsonArray
        if (root.size < 2) return emptyList()
        return root[1].jsonArray
            .asSequence()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(limit)
            .toList()
    }

    internal fun buildSuggestionUrl(
        query: String,
        searchEngineId: SearchEngineId,
    ): String? {
        val template = SUGGESTION_ENDPOINTS[searchEngineId] ?: return null
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        return template.replace("%s", encoded)
    }

    companion object {
        const val DEFAULT_LIMIT = 5

        private val SUGGESTION_ENDPOINTS = mapOf(
            SearchEngineId.GOOGLE to "https://www.google.com/complete/search?client=firefox&q=%s",
            SearchEngineId.DUCKDUCKGO to "https://duckduckgo.com/ac/?q=%s&type=list",
            SearchEngineId.KAGI to "https://kagi.com/api/autosuggest?q=%s",
            SearchEngineId.BRAVE to "https://search.brave.com/api/suggest?q=%s",
        )
    }
}
