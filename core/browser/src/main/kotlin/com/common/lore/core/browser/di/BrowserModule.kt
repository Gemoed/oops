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
package com.common.lore.core.browser.di

import android.content.Context
import android.os.StrictMode
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.internal.GeckoBrowserController
import com.common.lore.core.browser.internal.TrackingProtectionMapper
import com.common.lore.core.model.data.TrackingProtectionLevel
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BrowserModule {

    @Binds
    @Singleton
    abstract fun bindBrowserController(
        impl: GeckoBrowserController,
    ): BrowserController

    companion object {
        @Provides
        @Singleton
        fun provideGeckoRuntime(
            @ApplicationContext context: Context,
        ): GeckoRuntime {
            val settings = GeckoRuntimeSettings.Builder()
                .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM)
                .build()
            val previousPolicy = StrictMode.allowThreadDiskReads()
            return try {
                GeckoRuntime.create(context, settings).also { runtime ->
                    TrackingProtectionMapper.applyToRuntime(
                        level = TrackingProtectionLevel.STANDARD,
                        contentBlocking = runtime.settings.contentBlocking,
                    )
                }
            } finally {
                StrictMode.setThreadPolicy(previousPolicy)
            }
        }
    }
}
