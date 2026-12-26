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
package com.common.oops.core.browser.internal.controller

import com.common.oops.core.browser.BrowserPrivacyController
import com.common.oops.core.browser.internal.delegates.OopsPermissionDelegate
import com.common.oops.core.browser.internal.engine.GeckoRuntimeManager
import com.common.oops.core.browser.internal.engine.InitialRuntimeConfigSnapshot
import com.common.oops.core.browser.internal.engine.MainThreadDispatcher
import com.common.oops.core.browser.internal.engine.RuntimeSettingsMapper
import com.common.oops.core.browser.internal.extensions.GeckoAdBlockerExtensionBridge
import com.common.oops.core.browser.internal.extensions.GeckoForceDarkExtensionBridge
import com.common.oops.core.browser.internal.security.GeckoSiteSecurityController
import com.common.oops.core.browser.internal.security.GeckoStorageCleaner
import com.common.oops.core.browser.internal.security.SessionPermissionStore
import com.common.oops.core.browser.internal.security.SiteSecurityMapper
import com.common.oops.core.browser.internal.security.TrackingProtectionMapper
import com.common.oops.core.browser.internal.state.GeckoSessionHolder
import com.common.oops.core.model.browser.SitePermissionEntry
import com.common.oops.core.model.browser.SitePermissionScope
import com.common.oops.core.model.browser.SitePermissionState
import com.common.oops.core.model.data.AdBlockerPolicy
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.CookieBannerMode
import com.common.oops.core.model.data.DarkThemeConfig
import com.common.oops.core.model.data.DohProtectionLevel
import com.common.oops.core.model.data.DohProviderId
import com.common.oops.core.model.data.GlobalPermissionPolicy
import com.common.oops.core.model.data.HttpsOnlyMode
import com.common.oops.core.model.data.SitePermissionSettings
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import dagger.Lazy
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates privacy settings (ETP, per-tab/host HTTPS-Only exception handling without global
 * settings downgrade, DoH, GPC, LNA/site permissions, cookie banners, and engine data clearance).
 */
internal class GeckoPrivacyPolicyCoordinator(
    private val runtime: Lazy<GeckoRuntime>,
    private val mainThreadDispatcher: MainThreadDispatcher,
    private val sessionPermissionStore: SessionPermissionStore,
    val siteSecurityController: GeckoSiteSecurityController,
    private val adBlockerBridge: GeckoAdBlockerExtensionBridge = GeckoAdBlockerExtensionBridge(
        runtime = runtime,
        mainThreadDispatcher = mainThreadDispatcher,
        onBlockedCount = siteSecurityController::onUblockBlockedCount,
    ),
    private val forceDarkBridge: GeckoForceDarkExtensionBridge = GeckoForceDarkExtensionBridge(
        runtime = runtime,
        mainThreadDispatcher = mainThreadDispatcher,
    ),
    private val applyRuntimeHttpsOnlyMode: (HttpsOnlyMode) -> Unit = { mode ->
        RuntimeSettingsMapper.applyHttpsOnlyMode(mode, runtime.get().settings)
    },
    private val dispatchBypassLoad: (GeckoSession, String) -> Unit = { session, httpUrl ->
        session.load(
            GeckoSession.Loader()
                .uri(httpUrl)
                .flags(GeckoSession.LOAD_FLAGS_REPLACE_HISTORY or GeckoSession.LOAD_FLAGS_BYPASS_CACHE),
        )
    },
    private val collectLiveSessions: () -> List<GeckoSession> = { emptyList() },
    private val applyPreferredColorScheme: (DarkThemeConfig) -> Unit = {},
    private val invokeBypassReloadOnActiveTab: () -> Unit = {},
    private val isRuntimeCreated: () -> Boolean = { true },
    private val updateInitialSecurityConfig: ((GeckoRuntimeManager.InitialRuntimeSecurityConfig) -> GeckoRuntimeManager.InitialRuntimeSecurityConfig) -> Unit = {},
    private val updateInitialRuntimeConfig: ((InitialRuntimeConfigSnapshot) -> InitialRuntimeConfigSnapshot) -> Unit = {},
) : BrowserPrivacyController {
    @Volatile
    var currentTrackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT
        private set

    @Volatile
    var currentHttpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.ALL_TABS
        private set

    @Volatile
    var currentSitePermissionSettings: SitePermissionSettings = SitePermissionSettings()
        private set

    private val policyLock = Any()

    @Volatile
    private var configSnapshot: InitialRuntimeConfigSnapshot = InitialRuntimeConfigSnapshot.FAIL_CLOSED_DEFAULTS

    @Volatile
    private var appliedRuntimeConfig: InitialRuntimeConfigSnapshot = InitialRuntimeConfigSnapshot.FAIL_CLOSED_DEFAULTS

    @Volatile
    private var currentAdBlockerPolicy: AdBlockerPolicy = AdBlockerPolicy()

    @Volatile
    private var adBlockerPolicyInitialized: Boolean = false

    @Volatile
    private var forceDarkInitialized: Boolean = false

    @Volatile
    private var sitePermissionsInitialized: Boolean = false

    @Volatile
    private var speculativePolicyListener: () -> Unit = {}

    // Scopes HTTP-Only exceptions strictly per `(tabId -> exempted hosts)` rather than downgrading
    // global runtime policy across all tabs.
    private val bypassedHttpsOnlyHostsByTab = ConcurrentHashMap<String, MutableSet<String>>()

    fun setSpeculativePolicyInvalidationListener(listener: () -> Unit) {
        speculativePolicyListener = listener
    }

    private fun notifySpeculativePolicyInvalidated() {
        speculativePolicyListener.invoke()
    }

    private fun pushSnapshot(next: InitialRuntimeConfigSnapshot) {
        configSnapshot = next
        updateInitialRuntimeConfig { next }
        updateInitialSecurityConfig {
            it.copy(
                trackingProtectionLevel = next.trackingProtectionLevel,
                httpsOnlyMode = next.httpsOnlyMode,
                cookieBannerNormal = next.cookieBannerMode,
                cookieBannerPrivate = next.cookieBannerPrivateMode,
            )
        }
    }

    /**
     * Seeds the runtime initial config from cached persisted preferences before the runtime is
     * created, eliminating duplicate default-then-userData mutation on cold start.
     */
    override fun primeInitialRuntimeConfig(userData: UserData) {
        val dohUri = if (userData.dohProviderId == DohProviderId.CUSTOM) {
            userData.dohCustomProviderUrl
        } else {
            userData.dohProviderId.defaultUri
        }
        val next = InitialRuntimeConfigSnapshot(
            trackingProtectionLevel = userData.trackingProtectionLevel,
            httpsOnlyMode = userData.httpsOnlyMode,
            cookieBannerMode = userData.cookieBannerModeNormal,
            cookieBannerPrivateMode = userData.cookieBannerModePrivate,
            dohMode = userData.dohProtectionLevel,
            dohUri = dohUri,
            globalPrivacyControlEnabled = userData.globalPrivacyControlEnabled,
            adBlockerEnabled = userData.adBlockEnabled,
            forceDarkEnabled = userData.forceDarkThemeEnabled,
            forceDarkEverInstalled = userData.forceDarkThemeEnabled,
        )
        synchronized(policyLock) {
            currentTrackingProtectionLevel = next.trackingProtectionLevel
            currentHttpsOnlyMode = next.httpsOnlyMode
            currentSitePermissionSettings = userData.sitePermissions
            currentAdBlockerPolicy = userData.adBlockerPolicy
            pushSnapshot(next)
            if (!isRuntimeCreated()) {
                appliedRuntimeConfig = next
            }
        }
    }

    private fun applyRuntimeConfigDelta(
        transform: (InitialRuntimeConfigSnapshot) -> InitialRuntimeConfigSnapshot,
        applyRuntime: (InitialRuntimeConfigSnapshot) -> Unit,
        notifyPolicyChange: Boolean = false,
    ) {
        val (previous, next) = synchronized(policyLock) {
            val before = configSnapshot
            val updated = transform(before)
            pushSnapshot(updated)
            before to updated
        }
        if (notifyPolicyChange && previous != next) {
            notifySpeculativePolicyInvalidated()
        }
        if (!isRuntimeCreated()) {
            synchronized(policyLock) {
                appliedRuntimeConfig = next
            }
            return
        }
        if (appliedRuntimeConfig == next) return
        mainThreadDispatcher.run {
            synchronized(policyLock) {
                if (appliedRuntimeConfig == next) return@run
                applyRuntime(next)
                appliedRuntimeConfig = next
            }
        }
    }

    fun hasHttpsOnlyBypassForHost(tabId: String, host: String): Boolean {
        val cleanHost = host.trim().lowercase()
        return cleanHost.isNotEmpty() && bypassedHttpsOnlyHostsByTab[tabId]?.contains(cleanHost) == true
    }

    fun recordHttpsOnlyBypass(tabId: String, httpUrl: String): String? {
        val host = SiteSecurityMapper.extractHost(httpUrl)
        if (host.isBlank()) return null
        bypassedHttpsOnlyHostsByTab.computeIfAbsent(tabId) { ConcurrentHashMap.newKeySet() }.add(host)
        siteSecurityController.recordHttpsOnlyException(tabId, host)
        return host
    }

    fun onTabClosed(tabId: String) {
        val removed = bypassedHttpsOnlyHostsByTab.remove(tabId)
        siteSecurityController.onTabClosed(tabId)
        if (removed != null && currentHttpsOnlyMode != HttpsOnlyMode.OFF) {
            applyHttpsOnlyIfChanged(currentHttpsOnlyMode)
        }
    }

    fun onPrivateSessionEnded() {
        sessionPermissionStore.clearPrivateSessionPermissions()
    }

    fun onTabSelected(tabId: String?, currentHost: String) {
        val isExemptHere = tabId != null && hasHttpsOnlyBypassForHost(tabId, currentHost)
        syncRuntimeHttpsOnlyForActiveNavigation(tabId, currentHost, isActiveBypassLoading = isExemptHere)
    }

    fun onLocationUpdated(tabId: String, url: String) {
        val host = SiteSecurityMapper.extractHost(url)
        val isExemptHere = hasHttpsOnlyBypassForHost(tabId, host)
        if (!isExemptHere && bypassedHttpsOnlyHostsByTab[tabId] != null) {
            // Leaving the exempted host: immediately restore configured runtime HTTPS-Only policy.
            syncRuntimeHttpsOnlyForActiveNavigation(tabId, host, isActiveBypassLoading = false)
        }
    }

    fun allowHttpsOnlyBypassAndReload(
        tabId: String,
        failingUrl: String,
        session: GeckoSession,
    ) {
        val httpUrl = if (failingUrl.startsWith("https://", ignoreCase = true)) {
            "http://" + failingUrl.removePrefix("https://")
        } else {
            failingUrl
        }
        val host = recordHttpsOnlyBypass(tabId, httpUrl) ?: return
        syncRuntimeHttpsOnlyForActiveNavigation(tabId, host, isActiveBypassLoading = true)
        mainThreadDispatcher.run {
            dispatchBypassLoad(session, httpUrl)
        }
    }

    internal fun shouldAllowTemporaryHttpsLoad(tabId: String?, host: String): Boolean = tabId != null && currentHttpsOnlyMode != HttpsOnlyMode.OFF && hasHttpsOnlyBypassForHost(tabId, host)

    private fun applyHttpsOnlyIfChanged(targetMode: HttpsOnlyMode) {
        if (appliedRuntimeConfig.httpsOnlyMode == targetMode) return
        mainThreadDispatcher.run {
            synchronized(policyLock) {
                if (appliedRuntimeConfig.httpsOnlyMode == targetMode) return@run
                applyRuntimeHttpsOnlyMode(targetMode)
                appliedRuntimeConfig = appliedRuntimeConfig.copy(httpsOnlyMode = targetMode)
            }
        }
    }

    private fun syncRuntimeHttpsOnlyForActiveNavigation(
        tabId: String?,
        host: String,
        isActiveBypassLoading: Boolean,
    ) {
        val targetMode = if (isActiveBypassLoading && shouldAllowTemporaryHttpsLoad(tabId, host)) {
            HttpsOnlyMode.OFF
        } else {
            currentHttpsOnlyMode
        }
        applyHttpsOnlyIfChanged(targetMode)
    }

    override fun setTrackingProtectionLevel(level: TrackingProtectionLevel) = setTrackingProtectionLevel(level, collectLiveSessions())

    fun setTrackingProtectionLevel(
        level: TrackingProtectionLevel,
        sessions: List<GeckoSession>,
    ) {
        val previousLevel = currentTrackingProtectionLevel
        currentTrackingProtectionLevel = level
        applyRuntimeConfigDelta(
            transform = { it.copy(trackingProtectionLevel = level) },
            applyRuntime = { config ->
                val geckoRuntime = runtime.get()
                TrackingProtectionMapper.applyToRuntime(level, geckoRuntime.settings.contentBlocking)
                for (session in sessions) {
                    TrackingProtectionMapper.applyToSession(config.trackingProtectionLevel, session)
                }
            },
            notifyPolicyChange = previousLevel != level,
        )
    }

    override fun setHttpsOnlyMode(mode: HttpsOnlyMode) {
        val previousMode = currentHttpsOnlyMode
        currentHttpsOnlyMode = mode
        bypassedHttpsOnlyHostsByTab.clear()
        applyRuntimeConfigDelta(
            transform = { it.copy(httpsOnlyMode = mode) },
            applyRuntime = { config -> applyRuntimeHttpsOnlyMode(config.httpsOnlyMode) },
            notifyPolicyChange = previousMode != mode,
        )
    }

    override fun setDohSettings(level: DohProtectionLevel, providerUri: String) {
        val previous = configSnapshot.dohMode to configSnapshot.dohUri
        if (previous == (level to providerUri)) return
        applyRuntimeConfigDelta(
            transform = { it.copy(dohMode = level, dohUri = providerUri) },
            applyRuntime = { config ->
                RuntimeSettingsMapper.applyDohSettings(config.dohMode, config.dohUri, runtime.get().settings)
            },
            notifyPolicyChange = true,
        )
    }

    override fun setGlobalPrivacyControlEnabled(enabled: Boolean) {
        if (configSnapshot.globalPrivacyControlEnabled == enabled) return
        applyRuntimeConfigDelta(
            transform = { it.copy(globalPrivacyControlEnabled = enabled) },
            applyRuntime = { config ->
                RuntimeSettingsMapper.applyGlobalPrivacyControl(config.globalPrivacyControlEnabled, runtime.get().settings)
            },
            notifyPolicyChange = true,
        )
    }

    override fun setSitePermissionSettings(settings: SitePermissionSettings) = setSitePermissionSettings(settings, collectLiveSessions())

    fun setSitePermissionSettings(
        settings: SitePermissionSettings,
        sessions: List<GeckoSession>,
    ) {
        if (sitePermissionsInitialized && currentSitePermissionSettings == settings) return
        sitePermissionsInitialized = true
        currentSitePermissionSettings = settings
        mainThreadDispatcher.run {
            val runtimeSettings = runtime.get().settings
            runtimeSettings.setLnaEnabled(true)
            runtimeSettings.setLnaBlocking(settings.localNetworkDevices == GlobalPermissionPolicy.BLOCKED)
            for (session in sessions) {
                (session.permissionDelegate as? OopsPermissionDelegate)?.sitePermissionSettings = settings
            }
        }
    }

    override fun setCookieBannerMode(normalMode: CookieBannerMode, privateMode: CookieBannerMode) {
        val previous = configSnapshot.cookieBannerMode to configSnapshot.cookieBannerPrivateMode
        if (previous == (normalMode to privateMode)) return
        applyRuntimeConfigDelta(
            transform = { it.copy(cookieBannerMode = normalMode, cookieBannerPrivateMode = privateMode) },
            applyRuntime = { config ->
                RuntimeSettingsMapper.applyCookieBannerModes(
                    config.cookieBannerMode,
                    config.cookieBannerPrivateMode,
                    runtime.get().settings.contentBlocking,
                )
            },
            notifyPolicyChange = true,
        )
    }

    override fun setPreferredColorScheme(darkThemeConfig: DarkThemeConfig) = applyPreferredColorScheme(darkThemeConfig)

    override fun allowHttpsOnlyBypassAndReload() = invokeBypassReloadOnActiveTab()

    override fun setAdBlockerPolicy(policy: AdBlockerPolicy) {
        if (adBlockerPolicyInitialized && currentAdBlockerPolicy == policy) return
        val changed = adBlockerPolicyInitialized && currentAdBlockerPolicy != policy
        adBlockerPolicyInitialized = true
        currentAdBlockerPolicy = policy
        adBlockerBridge.setPolicy(policy)
        synchronized(policyLock) {
            pushSnapshot(configSnapshot.copy(adBlockerEnabled = policy.globalEnabled))
        }
        if (changed) notifySpeculativePolicyInvalidated()
    }

    override fun setForceDarkThemeEnabled(enabled: Boolean) {
        if (forceDarkInitialized && configSnapshot.forceDarkEnabled == enabled) return
        val everInstalled = configSnapshot.forceDarkEverInstalled || forceDarkBridge.hasEverInstalled()
        forceDarkInitialized = true
        if (!enabled && !everInstalled) {
            forceDarkBridge.applyInitialConfig(forceDarkEnabled = false, forceDarkEverInstalled = false)
        } else {
            forceDarkBridge.setEnabled(enabled)
        }
        synchronized(policyLock) {
            pushSnapshot(
                configSnapshot.copy(
                    forceDarkEnabled = enabled,
                    forceDarkEverInstalled = everInstalled || enabled,
                ),
            )
        }
    }

    suspend fun getSitePermissions(origin: String, isPrivate: Boolean): List<SitePermissionEntry> = siteSecurityController.getSitePermissions(origin, isPrivate)

    suspend fun setSitePermission(
        origin: String,
        scope: SitePermissionScope,
        decision: SitePermissionState,
        isPrivate: Boolean,
    ) = siteSecurityController.setSitePermission(origin, scope, decision, isPrivate)

    suspend fun setTrackingProtectionException(
        tabId: String?,
        origin: String,
        exempt: Boolean,
        isPrivate: Boolean,
    ) = siteSecurityController.setTrackingProtectionException(tabId, origin, exempt, isPrivate)

    suspend fun setCookieBannerException(
        tabId: String?,
        domain: String,
        exempt: Boolean,
        isPrivate: Boolean,
    ) = siteSecurityController.setCookieBannerException(tabId, domain, exempt, isPrivate)

    suspend fun clearSiteData(domain: String): Result<Unit> = siteSecurityController.clearSiteData(domain)

    override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = GeckoStorageCleaner.clear(
        storageControllerProvider = { runtime.get().storageController },
        categories = categories,
        runOnMain = mainThreadDispatcher::run,
        onPermissionsCleared = sessionPermissionStore::clear,
    )

    fun attachAdBlockerActionDelegate(session: GeckoSession) {
        adBlockerBridge.attachSessionActionDelegate(session)
    }

    companion object {
        fun collectLiveSessions(holders: Map<String, GeckoSessionHolder>): List<GeckoSession> = holders.values.mapNotNull { it.session }
    }
}
