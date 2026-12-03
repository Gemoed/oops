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
package com.common.lore.core.network.model

import com.common.lore.core.model.data.BangCatalogSnapshot
import com.common.lore.core.model.data.BangCatalogSource
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.model.data.BangShortcut
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parses and validates Helium `bangs.json` payloads into [BangCatalogSnapshot].
 */
@Singleton
class BangCatalogParser @Inject constructor(
    private val json: Json,
) {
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

    internal fun isValidTemplateUrl(templateUrl: String): Boolean {
        if (templateUrl.isBlank()) return false
        val probe = templateUrl
            .replace("{{{s}}}", "test")
            .replace("{searchTerms}", "test")
            .replace("%s", "test")
        val parsed = probe.toHttpUrlOrNull() ?: return false
        return (parsed.scheme == "http" || parsed.scheme == "https") && parsed.host.isNotBlank()
    }
}
