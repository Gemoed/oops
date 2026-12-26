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
 * Result of one direct PostgREST insert into `public.telemetry_events`.
 *
 * [CONFLICT] means the batch contained at least one already-stored `event_id` (HTTP 409 from
 * the primary-key constraint); callers may resolve duplicates row-by-row. All other non-2xx
 * responses and network failures map to [FAILURE].
 */
enum class TelemetryInsertResult {
    SUCCESS,
    CONFLICT,
    FAILURE,
}

/**
 * Inserts anonymous telemetry rows directly into the operator's Supabase table.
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

    suspend fun insert(
        baseUrl: String,
        apiKey: String,
        rowsJson: String,
        userAgent: String,
    ): TelemetryInsertResult = withContext(ioDispatcher) {
        try {
            val endpoint = baseUrl.trimEnd('/') + INSERT_PATH
            val request = Request.Builder()
                .url(endpoint)
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .header("Prefer", "return=minimal")
                .header("User-Agent", userAgent)
                .post(rowsJson.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            anonymousCallFactory.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> TelemetryInsertResult.SUCCESS
                    response.code == 409 -> TelemetryInsertResult.CONFLICT
                    else -> TelemetryInsertResult.FAILURE
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            TelemetryInsertResult.FAILURE
        }
    }

    private companion object {
        const val INSERT_PATH = "/rest/v1/telemetry_events"
        const val TIMEOUT_SECONDS = 15L
        val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
