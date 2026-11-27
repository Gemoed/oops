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
package com.common.lore.core.data.repository

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.util.Patterns
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class AndroidClipboardRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : ClipboardRepository {

    override fun getCopiedUrl(): String? {
        val clipboard = context.getSystemService<ClipboardManager>() ?: return null
        if (!clipboard.hasPrimaryClip()) return null
        val description = clipboard.primaryClipDescription ?: return null
        val hasText = description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
            description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
        if (!hasText) return null

        val rawText = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null

        val matcher = Patterns.WEB_URL.matcher(rawText)
        if (!matcher.find()) return null
        val matched = matcher.group().trim()
        return if (matched.startsWith("http://", ignoreCase = true) ||
            matched.startsWith("https://", ignoreCase = true)
        ) {
            matched
        } else {
            "https://$matched"
        }
    }
}
