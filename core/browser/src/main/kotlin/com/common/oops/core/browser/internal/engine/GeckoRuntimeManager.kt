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
import android.os.Trace
import com.common.oops.core.browser.internal.security.TrackingProtectionMapper
import com.common.oops.core.model.browser.SpeculativeIntent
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
    private var initialConfigSnapshot: InitialRuntimeConfigSnapshot = InitialRuntimeConfigSnapshot.FAIL_CLOSED_DEFAULTS

    @Volatile
    private var lastAppliedInitialConfig: InitialRuntimeConfigSnapshot? = null

    private val speculativeConnectPolicy = SpeculativeConnectPolicy()

    /**
     * Backwards-compatible projection of [InitialRuntimeConfigSnapshot] used by older callers.
     */
    internal data class InitialRuntimeSecurityConfig(
        val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
        val httpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS,
        val cookieBannerNormal: CookieBannerMode = CookieBannerMode.REJECT_ALL,
        val cookieBannerPrivate: CookieBannerMode = CookieBannerMode.REJECT_ALL,
    )

    fun hasRuntime(): Boolean = runtime != null

    internal fun currentInitialRuntimeConfig(): InitialRuntimeConfigSnapshot = synchronized(lock) {
        initialConfigSnapshot
    }

    internal fun updateInitialRuntimeConfig(
        transform: (InitialRuntimeConfigSnapshot) -> InitialRuntimeConfigSnapshot,
    ): InitialRuntimeConfigSnapshot = synchronized(lock) {
        initialConfigSnapshot = transform(initialConfigSnapshot)
        initialConfigSnapshot
    }

    fun updateInitialSecurityConfig(
        transform: (InitialRuntimeSecurityConfig) -> InitialRuntimeSecurityConfig,
    ) {
        synchronized(lock) {
            val current = initialConfigSnapshot
            val legacy = InitialRuntimeSecurityConfig(
                trackingProtectionLevel = current.trackingProtectionLevel,
                httpsOnlyMode = current.httpsOnlyMode,
                cookieBannerNormal = current.cookieBannerMode,
                cookieBannerPrivate = current.cookieBannerPrivateMode,
            )
            val transformed = transform(legacy)
            initialConfigSnapshot = current.copy(
                trackingProtectionLevel = transformed.trackingProtectionLevel,
                httpsOnlyMode = transformed.httpsOnlyMode,
                cookieBannerMode = transformed.cookieBannerNormal,
                cookieBannerPrivateMode = transformed.cookieBannerPrivate,
            )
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
                applyInitialSecuritySettings(created.settings, initialConfigSnapshot)
                runtime = created
            }
        }
    }

    internal fun applyInitialSecuritySettings(
        settings: GeckoRuntimeSettings,
        config: InitialRuntimeConfigSnapshot = initialConfigSnapshot,
    ) {
        if (lastAppliedInitialConfig == config) return
        synchronized(lock) {
            if (lastAppliedInitialConfig == config) return
            TrackingProtectionMapper.applyToRuntime(
                level = config.trackingProtectionLevel,
                contentBlocking = settings.contentBlocking,
            )
            RuntimeSettingsMapper.applyHttpsOnlyMode(
                mode = config.httpsOnlyMode,
                settings = settings,
            )
            RuntimeSettingsMapper.applyCookieBannerModes(
                normalMode = config.cookieBannerMode,
                privateMode = config.cookieBannerPrivateMode,
                contentBlocking = settings.contentBlocking,
            )
            RuntimeSettingsMapper.applyDohSettings(
                level = config.dohMode,
                providerUri = config.dohUri,
                settings = settings,
            )
            RuntimeSettingsMapper.applyGlobalPrivacyControl(
                enabled = config.globalPrivacyControlEnabled,
                settings = settings,
            )
            lastAppliedInitialConfig = config
        }
    }

    internal fun applyInitialSecuritySettings(
        settings: GeckoRuntimeSettings,
        config: InitialRuntimeSecurityConfig,
    ) = applyInitialSecuritySettings(
        settings = settings,
        config = initialConfigSnapshot.copy(
            trackingProtectionLevel = config.trackingProtectionLevel,
            httpsOnlyMode = config.httpsOnlyMode,
            cookieBannerMode = config.cookieBannerNormal,
            cookieBannerPrivateMode = config.cookieBannerPrivate,
        ),
    )

    /** Normal-mode compatibility entry point for a single speculative URL candidate. */
    fun speculativeConnect(url: String) {
        speculativeConnect(
            intent = SpeculativeIntent.SearchSuggestion(url),
            isPrivate = false,
            isDesktopMode = false,
        )
    }

    /**
     * Evaluates and dispatches a single typed speculative intent. Returns true only when the
     * policy accepted it, including normal-mode, scheme, and origin-cooldown checks.
     */
    fun speculativeConnect(
        intent: SpeculativeIntent,
        isPrivate: Boolean,
        isDesktopMode: Boolean = false,
    ): Boolean {
        val decision = speculativeConnectPolicy.accept(
            intent = intent,
            isPrivate = isPrivate,
            isDesktopMode = isDesktopMode,
        )
        if (!decision.allowed) return false
        val target = decision.targetUrl ?: return true
        val executor = webExecutor ?: synchronized(lock) {
            webExecutor ?: GeckoWebExecutor(getOrCreateRuntimeSync()).also { webExecutor = it }
        }
        Trace.beginSection("Oops:speculative_connect")
        try {
            executor.speculativeConnect(target)
        } finally {
            Trace.endSection()
        }
        return true
    }

    fun onSpeculativePolicyChanged() {
        speculativeConnectPolicy.onPolicyChanged()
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
