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
package com.common.oops.core.data.platform

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.os.bundleOf
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Checks and builds OS intents for the device's Default Browser role, adapted from Firefox
 * Android's `Browsers.kt` / `navigateToDefaultBrowserAppsSettings` and DuckDuckGo's
 * `RealDefaultRoleBrowserDialog` / `DefaultBrowserSystemSettings`.
 */
interface DefaultBrowserStatusChecker {
    fun isDefaultBrowser(): Boolean
    fun supportsDynamicColor(): Boolean
    fun canRequestDefaultBrowserRole(): Boolean = false
    fun createRequestDefaultBrowserIntent(allowRolePrompt: Boolean = true): Intent
}

internal class AndroidDefaultBrowserStatusChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) : DefaultBrowserStatusChecker {

    @Volatile
    private var cachedIsDefault: Boolean? = null

    @Volatile
    private var cachedIsDefaultAtMs: Long = 0L

    override fun isDefaultBrowser(): Boolean {
        val nowMs = android.os.SystemClock.elapsedRealtime()
        val cached = cachedIsDefault
        if (cached != null && nowMs - cachedIsDefaultAtMs < STATUS_CACHE_TTL_MS) {
            return cached
        }
        val computed = queryIsDefaultBrowser()
        cachedIsDefault = computed
        cachedIsDefaultAtMs = nowMs
        return computed
    }

    private fun queryIsDefaultBrowser(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
            }
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        val activityInfo = resolveInfo?.activityInfo ?: return false
        return activityInfo.exported && activityInfo.packageName == context.packageName
    }

    override fun supportsDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    override fun canRequestDefaultBrowserRole(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
        return roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) &&
            !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
    }

    override fun createRequestDefaultBrowserIntent(allowRolePrompt: Boolean): Intent {
        cachedIsDefault = null
        cachedIsDefaultAtMs = 0L
        if (allowRolePrompt && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER)
            }
        }
        return createDefaultBrowserSettingsIntent()
    }

    private fun createDefaultBrowserSettingsIntent(): Intent {
        if (Build.MANUFACTURER.equals(HUAWEI_MANUFACTURER, ignoreCase = true)) {
            val huaweiIntent = Intent(ACTION_MANAGE_DEFAULT_APPS_SETTINGS_HUAWEI)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    huaweiIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(huaweiIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            if (resolved != null) {
                return huaweiIntent
            }
        }
        return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
            putExtra(SETTINGS_SELECT_OPTION_KEY, DEFAULT_BROWSER_APP_OPTION)
            putExtra(
                SETTINGS_SHOW_FRAGMENT_ARGS,
                bundleOf(SETTINGS_SELECT_OPTION_KEY to DEFAULT_BROWSER_APP_OPTION),
            )
        }
    }

    companion object {
        internal const val SETTINGS_SELECT_OPTION_KEY = ":settings:fragment_args_key"
        internal const val SETTINGS_SHOW_FRAGMENT_ARGS = ":settings:show_fragment_args"
        internal const val DEFAULT_BROWSER_APP_OPTION = "default_browser"
        internal const val ACTION_MANAGE_DEFAULT_APPS_SETTINGS_HUAWEI = "com.android.settings.PREFERRED_SETTINGS"
        private const val HUAWEI_MANUFACTURER = "Huawei"
        private const val STATUS_CACHE_TTL_MS = 5_000L
    }
}
