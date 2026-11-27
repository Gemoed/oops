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
package com.common.lore.feature.browser.impl

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

/**
 * Resolves external app targets for non-browser or app-link URIs and launches them safely.
 */
internal object ExternalAppLinkHandler {

    fun resolveTargetAppLabel(context: Context, uriString: String): String? {
        val intent = buildViewIntent(uriString) ?: return null
        val pm = context.packageManager
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        } ?: return null
        val targetPackage = resolveInfo.activityInfo?.packageName
        if (targetPackage == null || targetPackage == context.packageName || targetPackage == "android") {
            return null
        }
        return resolveInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() }
    }

    fun launchExternalApp(context: Context, uriString: String): Boolean {
        val intent = buildViewIntent(uriString) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun buildViewIntent(uriString: String): Intent? {
        if (uriString.isBlank()) return null
        return if (uriString.startsWith("intent:", ignoreCase = true)) {
            runCatching { Intent.parseUri(uriString, Intent.URI_INTENT_SCHEME) }.getOrNull()?.apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                component = null
                selector = null
            }
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
        }
    }
}
