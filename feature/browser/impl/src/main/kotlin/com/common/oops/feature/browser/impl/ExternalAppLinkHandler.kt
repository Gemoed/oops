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
package com.common.oops.feature.browser.impl

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.IntentSanitizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Resolves external app targets for non-browser or app-link URIs and launches them with strict
 * `IntentSanitizer` hardening.
 */
internal object ExternalAppLinkHandler {

    private val BLOCKED_EXTERNAL_SCHEMES = setOf("file", "content", "javascript", "data", "about", "blob")

    private val sanitizer: IntentSanitizer by lazy {
        IntentSanitizer.Builder()
            .allowAction(Intent.ACTION_VIEW)
            .allowCategory(Intent.CATEGORY_BROWSABLE)
            .allowData { uri ->
                val scheme = uri.scheme?.lowercase(Locale.ROOT)
                !scheme.isNullOrBlank() && scheme !in BLOCKED_EXTERNAL_SCHEMES
            }
            .allowAnyComponent()
            .build()
    }

    suspend fun resolveTargetAppLabel(
        context: Context,
        uriString: String,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): String? = withContext(ioDispatcher) {
        val intent = buildSanitizedIntent(context, uriString) ?: return@withContext null
        val pm = context.packageManager
        val resolveInfo = resolveActivityCompat(pm, intent) ?: return@withContext null
        val targetPackage = resolveInfo.activityInfo?.packageName
        if (isDisallowedTargetPackage(context, targetPackage)) {
            return@withContext null
        }
        resolveInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() }
    }

    fun launchExternalApp(context: Context, uriString: String): Boolean {
        val intent = buildSanitizedIntent(context, uriString) ?: return false
        val resolveInfo = resolveActivityCompat(context.packageManager, intent) ?: return false
        if (isDisallowedTargetPackage(context, resolveInfo.activityInfo?.packageName)) {
            return false
        }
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

    internal fun buildSanitizedIntent(context: Context?, uriString: String): Intent? {
        if (uriString.isBlank()) return null
        val raw = if (uriString.startsWith("intent:", ignoreCase = true)) {
            runCatching { Intent.parseUri(uriString, Intent.URI_INTENT_SCHEME) }.getOrNull()
        } else {
            val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
            Intent(Intent.ACTION_VIEW, parsed)
        } ?: return null

        val targetPackage = raw.`package`
        if (context != null && (targetPackage == context.packageName || targetPackage == "android")) {
            return null
        }

        val dataUri = raw.data ?: return null
        val scheme = dataUri.scheme?.lowercase(Locale.ROOT)
        if (scheme.isNullOrBlank() || scheme in BLOCKED_EXTERNAL_SCHEMES) {
            return null
        }

        // Normalize into VIEW + BROWSABLE and strip clipData, extras, component, selector, and URI grants.
        val normalized = Intent(Intent.ACTION_VIEW, dataUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            `package` = targetPackage
        }
        val sanitized = runCatching { sanitizer.sanitizeByFiltering(normalized) }.getOrNull() ?: return null
        if (sanitized.data == null) return null
        sanitized.component = null
        sanitized.selector = null
        sanitized.clipData = null
        sanitized.replaceExtras(null as android.os.Bundle?)
        sanitized.flags = sanitized.flags and GRANT_FLAGS_MASK.inv()
        return sanitized
    }

    private fun resolveActivityCompat(pm: PackageManager, intent: Intent) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
    } else {
        @Suppress("DEPRECATION")
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }

    private fun isDisallowedTargetPackage(context: Context, targetPackage: String?): Boolean = targetPackage.isNullOrBlank() ||
        targetPackage == context.packageName ||
        targetPackage == "android"

    private const val GRANT_FLAGS_MASK =
        Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
}
