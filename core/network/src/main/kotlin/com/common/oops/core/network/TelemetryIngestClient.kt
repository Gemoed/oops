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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends OTLP/JSON telemetry documents anonymously to the Oops Supabase ingestion RPC.
 *
 * Uses a cookie-less anonymous OkHttp client, never logs payloads or credentials, and treats
 * any non-2xx response as a silent, retryable failure.
 */
@Singleton
class TelemetryIngestClient @Inject constructor(
    callFactory: Call.Factory,
    @Dispatcher(OopsDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val anonymousCallFactory: Call.Factory by lazy {
        if (callFactory is OkHttpClient) {
            callFactory.newBuilder()
                .cookieJar(CookieJar.NO_COOKIES)
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
        } else {
            callFactory
        }
    }

    suspend fun ingest(
        baseUrl: String,
        apiKey: String,
        otlpPayloadJson: String,
        userAgent: String,
    ): Result<Unit> = withContext(ioDispatcher) {
        try {
            val endpoint = baseUrl.trimEnd('/') + INGEST_PATH
            val payloadElement = Json.parseToJsonElement(otlpPayloadJson)
            val envelope = buildJsonObject {
                put("payload", payloadElement)
            }.toString()
            val request = Request.Builder()
                .url(endpoint)
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .post(envelope.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            anonymousCallFactory.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Telemetry ingest HTTP ${response.code}"))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private companion object {
        const val INGEST_PATH = "/rest/v1/rpc/ingest_otlp"
        const val TIMEOUT_SECONDS = 15L
        val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
