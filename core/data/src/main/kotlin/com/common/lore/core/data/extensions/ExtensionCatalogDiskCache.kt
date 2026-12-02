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
package com.common.lore.core.data.extensions

import android.content.Context
import androidx.core.util.AtomicFile
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ExtensionCatalogDiskCache @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(LoreDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun readValidCache(
        owner: String,
        collection: String,
        lang: String,
        maxCacheAgeMinutes: Long = DEFAULT_CACHE_AGE_MINUTES,
    ): String? = withContext(ioDispatcher) {
        val file = cacheFile(owner, collection, lang)
        if (!file.exists()) return@withContext null
        val ageMs = System.currentTimeMillis() - file.lastModified()
        if (ageMs > TimeUnit.MINUTES.toMillis(maxCacheAgeMinutes)) return@withContext null
        readAtomic(file)
    }

    suspend fun readFallbackCache(
        owner: String,
        collection: String,
        lang: String,
    ): Pair<String, String>? = withContext(ioDispatcher) {
        val exact = cacheFile(owner, collection, lang)
        if (exact.exists()) {
            readAtomic(exact)?.let { return@withContext it to lang }
        }
        val prefix = cacheFilePrefix(owner, collection)
        val fallbackFile = context.filesDir
            .listFiles { file -> file.name.startsWith(prefix) && file.name.endsWith(".json") }
            ?.maxByOrNull { it.lastModified() }
            ?: return@withContext null
        val fallbackLang = fallbackFile.name
            .removePrefix(prefix)
            .removeSuffix(".json")
            .ifBlank { lang }
        readAtomic(fallbackFile)?.let { it to fallbackLang }
    }

    suspend fun write(
        owner: String,
        collection: String,
        lang: String,
        rawJson: String,
    ) = withContext(ioDispatcher) {
        val file = cacheFile(owner, collection, lang)
        val atomicFile = AtomicFile(file)
        val stream = atomicFile.startWrite()
        try {
            stream.write(rawJson.toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(stream)
        } catch (t: Throwable) {
            atomicFile.failWrite(stream)
            throw t
        }
    }

    suspend fun clearAll() = withContext(ioDispatcher) {
        context.filesDir
            .listFiles { file -> file.name.startsWith(FILE_PREFIX) && file.name.endsWith(".json") }
            ?.forEach { it.delete() }
    }

    private fun readAtomic(file: File): String? = runCatching {
        AtomicFile(file).readFully().toString(Charsets.UTF_8)
    }.getOrNull()

    private fun cacheFile(owner: String, collection: String, lang: String): File = File(context.filesDir, "${cacheFilePrefix(owner, collection)}${sanitize(lang)}.json")

    private fun cacheFilePrefix(owner: String, collection: String): String = "${FILE_PREFIX}${sanitize(owner)}_${sanitize(collection)}_"

    private fun sanitize(segment: String): String = segment.lowercase().replace(Regex("[^a-z0-9._-]"), "_")

    companion object {
        const val DEFAULT_CACHE_AGE_MINUTES = 2_880L // 48 hours
        private const val FILE_PREFIX = "lore_amo_collection_"
    }
}
