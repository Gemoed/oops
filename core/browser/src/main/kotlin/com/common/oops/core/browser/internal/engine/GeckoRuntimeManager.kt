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
package com.common.oops.core.browser.internal.engine

import android.content.Context
import com.common.oops.core.browser.internal.security.TrackingProtectionMapper
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.TrackingProtectionLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoWebExecutor
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class GeckoRuntimeManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Any()

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    private var webExecutor: GeckoWebExecutor? = null

    @Volatile
    private var preferredColorScheme: Int = GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM

    @Volatile
    private var initialSecurityConfig = InitialRuntimeSecurityConfig()

    internal data class InitialRuntimeSecurityConfig(
        val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
        val httpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS,
        val cookieBannerNormal: CookieBannerMode = CookieBannerMode.REJECT_ALL,
        val cookieBannerPrivate: CookieBannerMode = CookieBannerMode.REJECT_ALL,
    )

    fun hasRuntime(): Boolean = runtime != null

    fun updateInitialSecurityConfig(
        transform: (InitialRuntimeSecurityConfig) -> InitialRuntimeSecurityConfig,
    ) {
        synchronized(lock) {
            initialSecurityConfig = transform(initialSecurityConfig)
        }
    }

    fun getOrCreateRuntimeSync(): GeckoRuntime {
        runtime?.let { return it }
        return synchronized(lock) {
            runtime?.let { return it }
            val localeTag = Locale.getDefault().toLanguageTag()
            val settings = GeckoRuntimeSettings.Builder()
                .preferredColorScheme(preferredColorScheme)
                .extensionsProcessEnabled(true)
                .extensionsWebAPIEnabled(true)
                .automaticFontSizeAdjustment(true)
                .locales(arrayOf(localeTag))
                .build()

            GeckoRuntime.create(context, settings).also { created ->
                created.delegate = GeckoRuntime.Delegate {
                    // Fail fast on unsolicited runtime shutdown matching Firefox `GeckoEngine`.
                    throw RuntimeException("GeckoRuntime is shutting down")
                }
                applyInitialSecuritySettings(created.settings, initialSecurityConfig)
                runtime = created
            }
        }
    }

    internal fun applyInitialSecuritySettings(
        settings: GeckoRuntimeSettings,
        config: InitialRuntimeSecurityConfig = initialSecurityConfig,
    ) {
        TrackingProtectionMapper.applyToRuntime(
            level = config.trackingProtectionLevel,
            contentBlocking = settings.contentBlocking,
        )
        RuntimeSettingsMapper.applyHttpsOnlyMode(
            mode = config.httpsOnlyMode,
            settings = settings,
        )
        RuntimeSettingsMapper.applyCookieBannerModes(
            normalMode = config.cookieBannerNormal,
            privateMode = config.cookieBannerPrivate,
            contentBlocking = settings.contentBlocking,
        )
    }

    fun speculativeConnect(url: String) {
        if (!OopsUrlUtils.isHttpOrHttpsUrl(url)) return
        val executor = webExecutor ?: synchronized(lock) {
            webExecutor ?: GeckoWebExecutor(getOrCreateRuntimeSync()).also { webExecutor = it }
        }
        executor.speculativeConnect(url)
    }

    fun applyAccessibilityFontSettings(
        automaticFontSizeAdjustment: Boolean,
        fontSizeFactor: Float = 1.0f,
    ) {
        val current = runtime ?: return
        current.settings.setAutomaticFontSizeAdjustment(automaticFontSizeAdjustment)
        if (!automaticFontSizeAdjustment) {
            current.settings.setFontSizeFactor(fontSizeFactor.coerceIn(0.5f, 3.0f))
        }
    }

    fun applyAutomaticLanguageAdjustment(locales: Array<String> = arrayOf(Locale.getDefault().toLanguageTag())) {
        val current = runtime ?: return
        current.settings.locales = locales
    }

    fun setPreferredColorScheme(darkThemeConfig: DarkThemeConfig) {
        val scheme = when (darkThemeConfig) {
            DarkThemeConfig.FOLLOW_SYSTEM -> GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
            DarkThemeConfig.LIGHT -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
            DarkThemeConfig.DARK -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
        }
        preferredColorScheme = scheme
        runtime?.settings?.preferredColorScheme = scheme
    }
}
