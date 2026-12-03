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
package com.common.lore.core.network

import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches Helium's `!bangs` catalog anonymously without cookies or user identifiers.
 */
@Singleton
class BangCatalogNetworkDataSource @Inject constructor(
    private val callFactory: Call.Factory,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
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

    suspend fun fetchCatalogJson(
        endpointUrl: String = HELIUM_BANGS_URL,
    ): Result<String> = withContext(ioDispatcher) {
        try {
            val request = Request.Builder()
                .url(endpointUrl)
                .header("Accept", "application/json")
                .get()
                .build()

            anonymousCallFactory.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("Unexpected HTTP ${response.code} fetching bangs catalog"),
                    )
                }
                val body = response.body
                val declaredLength = body.contentLength()
                if (declaredLength > MAX_PAYLOAD_BYTES) {
                    return@withContext Result.failure(
                        IOException("Bangs catalog payload exceeds $MAX_PAYLOAD_BYTES bytes"),
                    )
                }

                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8 * 1024)
                var totalRead = 0L
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(chunk)
                        if (read == -1) break
                        totalRead += read
                        if (totalRead > MAX_PAYLOAD_BYTES) {
                            return@withContext Result.failure(
                                IOException("Bangs catalog payload exceeded $MAX_PAYLOAD_BYTES bytes"),
                            )
                        }
                        buffer.write(chunk, 0, read)
                    }
                }
                Result.success(buffer.toString(Charsets.UTF_8.name()))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    companion object {
        const val HELIUM_BANGS_URL = "https://services.helium.imput.net/bangs.json"
        const val TIMEOUT_SECONDS = 30L
        const val MAX_PAYLOAD_BYTES = 5_000_000L
    }
}
