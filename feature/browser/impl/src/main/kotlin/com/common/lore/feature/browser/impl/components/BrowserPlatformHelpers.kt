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
package com.common.lore.feature.browser.impl.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.webkit.MimeTypeMap

internal fun sharePageLink(context: Context, title: String, url: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        if (title.isNotBlank()) {
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        putExtra(Intent.EXTRA_TEXT, url)
    }
    val chooser = Intent.createChooser(shareIntent, null).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    runCatching { context.startActivity(chooser) }
}

internal fun addEmailToContact(context: Context, email: String) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.Contacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.EMAIL, email)
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    runCatching { context.startActivity(intent) }
}

internal fun normalizeAcceptMimeTypes(rawTypes: List<String>): Array<String> {
    if (rawTypes.isEmpty()) return arrayOf("*/*")
    val resolved = rawTypes.mapNotNull { entry ->
        val trimmed = entry.trim()
        when {
            trimmed.isEmpty() -> null

            '/' in trimmed -> trimmed

            trimmed.startsWith(".") ->
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(trimmed.removePrefix("."))

            else -> null
        }
    }
    return if (resolved.isEmpty()) arrayOf("*/*") else resolved.toTypedArray()
}
