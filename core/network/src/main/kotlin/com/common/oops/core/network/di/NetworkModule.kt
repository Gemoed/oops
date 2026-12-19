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
package com.common.oops.core.network.di

import android.content.Context
import androidx.tracing.trace
import coil.ImageLoader
import coil.decode.SvgDecoder
import coil.util.DebugLogger
import com.common.oops.core.network.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    @Provides
    @Singleton
    fun providesNetworkJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun okHttpCallFactory(): Call.Factory = trace("OopsOkHttpClient") {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val requestBuilder = original.newBuilder()
                if (original.header("User-Agent") == null) {
                    requestBuilder.header("User-Agent", BROWSER_IMAGE_USER_AGENT)
                }
                chain.proceed(requestBuilder.build())
            }
            .build()
    }

    private const val BROWSER_IMAGE_USER_AGENT =
        "Mozilla/5.0 (Android 15; Mobile; rv:136.0) Gecko/136.0 Firefox/136.0"
    private const val IMAGE_ACCEPT_HEADER =
        "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8"

    /**
     * Since we're displaying SVGs in the app, Coil's ImageLoader needs the SVG decoder.
     */
    @Provides
    @Singleton
    fun imageLoader(
        okHttpCallFactory: dagger.Lazy<Call.Factory>,
        @ApplicationContext application: Context,
    ): ImageLoader = trace("OopsImageLoader") {
        val imageCallFactory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            val baseFactory = okHttpCallFactory.get()
            (baseFactory as? OkHttpClient)
                ?.newBuilder()
                ?.addInterceptor { chain ->
                    val original = chain.request()
                    val request = if (original.header("Accept") == null) {
                        original.newBuilder()
                            .header("Accept", IMAGE_ACCEPT_HEADER)
                            .build()
                    } else {
                        original
                    }
                    chain.proceed(request)
                }
                ?.build()
                ?: baseFactory
        }
        ImageLoader.Builder(application)
            .callFactory {
                imageCallFactory
            }
            .components {
                add(SvgDecoder.Factory())
            }
            .respectCacheHeaders(false)
            .apply {
                if (BuildConfig.DEBUG) {
                    logger(DebugLogger())
                }
            }
            .build()
    }
}
