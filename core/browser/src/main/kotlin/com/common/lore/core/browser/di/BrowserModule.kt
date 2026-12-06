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

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.BrowserTranslationsDelegate
import com.common.lore.core.browser.EphemeralBrowserSessionHost
import com.common.lore.core.browser.ExtensionController
import com.common.lore.core.browser.internal.GeckoBrowserController
import com.common.lore.core.browser.internal.GeckoEphemeralBrowserSessionHost
import com.common.lore.core.browser.internal.GeckoRuntimeManager
import com.common.lore.core.browser.internal.GeckoTranslationController
import com.common.lore.core.browser.internal.extensions.GeckoExtensionController
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.mozilla.geckoview.GeckoRuntime
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BrowserModule {

    @Binds
    @Singleton
    abstract fun bindBrowserController(
        impl: GeckoBrowserController,
    ): BrowserController

    @Binds
    @Singleton
    abstract fun bindEphemeralBrowserSessionHost(
        impl: GeckoEphemeralBrowserSessionHost,
    ): EphemeralBrowserSessionHost

    @Binds
    @Singleton
    abstract fun bindExtensionController(
        impl: GeckoExtensionController,
    ): ExtensionController

    @Binds
    @Singleton
    abstract fun bindBrowserTranslationsDelegate(
        impl: GeckoTranslationController,
    ): BrowserTranslationsDelegate

    companion object {
        @Provides
        @Singleton
        fun provideGeckoRuntime(
            runtimeManager: GeckoRuntimeManager,
        ): GeckoRuntime = runtimeManager.getOrCreateRuntimeSync()
    }
}
