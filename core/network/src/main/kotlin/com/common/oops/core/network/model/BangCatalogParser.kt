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
package com.common.oops.core.network.model

import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.model.data.BangCatalogSnapshot
import com.common.oops.core.model.data.BangCatalogSource
import com.common.oops.core.model.data.BangCategory
import com.common.oops.core.model.data.BangShortcut
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromStream
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class RawBangEntry(
    val s: String = "",
    val u: String = "",
    val ts: List<String> = emptyList(),
    val sc: String? = null,
)

/**
 * Parses and validates Helium `bangs.json` payloads into [BangCatalogSnapshot].
 */
@Singleton
class BangCatalogParser @Inject constructor(
    private val json: Json,
) {
    /**
     * Streams and decodes a `bangs.json` payload directly from [inputStream] without buffering
     * the entire response body as a UTF-8 `String` or building a DOM [JsonArray].
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun parseStreamToSnapshot(
        inputStream: InputStream,
        source: BangCatalogSource,
    ): BangCatalogSnapshot? {
        val entries = runCatching {
            val buffered = if (inputStream is BufferedInputStream) inputStream else BufferedInputStream(inputStream, 16 * 1024)
            json.decodeFromStream<List<RawBangEntry>>(buffered)
        }.getOrNull() ?: return null
        return buildSnapshotFromEntries(entries, source)
    }

    fun parseToSnapshot(
        rawJson: String,
        source: BangCatalogSource,
    ): BangCatalogSnapshot? {
        if (rawJson.isBlank()) return null
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonArray ?: return null

        val shortcuts = ArrayList<BangShortcut>(root.size)
        val byTrigger = LinkedHashMap<String, BangShortcut>(root.size)
        var nextId = 0

        for (element in root) {
            val obj = element as? JsonObject ?: continue
            val siteName = (obj["s"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (siteName.isEmpty()) continue

            val templateUrl = (obj["u"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (!isValidTemplateUrl(templateUrl)) continue

            val triggersArray = obj["ts"] as? JsonArray ?: continue
            val category = when ((obj["sc"] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase(Locale.ROOT)) {
                "ai" -> BangCategory.AI
                else -> BangCategory.SEARCH
            }

            for (triggerElement in triggersArray) {
                val rawTrigger = (triggerElement as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val normalizedTrigger = rawTrigger.removePrefix("!").trim().lowercase(Locale.ROOT)
                if (normalizedTrigger.isEmpty() || normalizedTrigger.any { it.isWhitespace() }) continue

                val shortcut = BangShortcut(
                    id = nextId++,
                    trigger = normalizedTrigger,
                    siteName = siteName,
                    templateUrl = templateUrl,
                    category = category,
                )
                shortcuts.add(shortcut)
                byTrigger.putIfAbsent(normalizedTrigger, shortcut)
            }
        }

        if (shortcuts.isEmpty()) return null
        return BangCatalogSnapshot(
            shortcuts = shortcuts,
            byTrigger = byTrigger,
            source = source,
        )
    }

    private fun buildSnapshotFromEntries(
        entries: List<RawBangEntry>,
        source: BangCatalogSource,
    ): BangCatalogSnapshot? {
        val shortcuts = ArrayList<BangShortcut>(entries.size)
        val byTrigger = LinkedHashMap<String, BangShortcut>(entries.size)
        var nextId = 0
        for (entry in entries) {
            val siteName = entry.s.trim()
            if (siteName.isEmpty()) continue
            val templateUrl = entry.u.trim()
            if (!isValidTemplateUrl(templateUrl)) continue
            if (entry.ts.isEmpty()) continue
            val category = when (entry.sc?.trim()?.lowercase(Locale.ROOT)) {
                "ai" -> BangCategory.AI
                else -> BangCategory.SEARCH
            }
            for (rawTrigger in entry.ts) {
                val normalizedTrigger = rawTrigger.trim().removePrefix("!").trim().lowercase(Locale.ROOT)
                if (normalizedTrigger.isEmpty() || normalizedTrigger.any { it.isWhitespace() }) continue
                val shortcut = BangShortcut(
                    id = nextId++,
                    trigger = normalizedTrigger,
                    siteName = siteName,
                    templateUrl = templateUrl,
                    category = category,
                )
                shortcuts.add(shortcut)
                byTrigger.putIfAbsent(normalizedTrigger, shortcut)
            }
        }
        if (shortcuts.isEmpty()) return null
        return BangCatalogSnapshot(
            shortcuts = shortcuts,
            byTrigger = byTrigger,
            source = source,
        )
    }

    internal fun isValidTemplateUrl(templateUrl: String): Boolean {
        if (templateUrl.isBlank()) return false
        val probe = OopsUrlUtils.substituteSearchTemplate(templateUrl, replacement = "test")
        val parsed = probe.toHttpUrlOrNull() ?: return false
        return (parsed.scheme == "http" || parsed.scheme == "https") && parsed.host.isNotBlank()
    }
}
