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
package com.common.oops.core.data.repository

import android.content.Context
import androidx.core.util.AtomicFile
import com.common.oops.core.common.network.Dispatcher
import com.common.oops.core.common.network.OopsDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Atomic disk cache and bundled seed reader for the `!bangs` JSON catalog.
 */
@Singleton
internal class BangCatalogDiskCache private constructor(
    private val cacheDirectoryProvider: () -> File,
    private val ioDispatcher: CoroutineDispatcher,
    private val seedReader: () -> String?,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        @Dispatcher(OopsDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        cacheDirectoryProvider = { context.filesDir },
        ioDispatcher = ioDispatcher,
        seedReader = {
            runCatching {
                context.assets.open(SEED_ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrNull()
        },
    )

    internal constructor(
        cacheDirectory: File,
        ioDispatcher: CoroutineDispatcher,
        bundledSeedJson: String?,
    ) : this(
        cacheDirectoryProvider = { cacheDirectory },
        ioDispatcher = ioDispatcher,
        seedReader = { bundledSeedJson },
    )

    suspend fun createTempCatalogFile(): File = withContext(ioDispatcher) {
        val dir = cacheDirectoryProvider()
        dir.mkdirs()
        File(dir, TEMP_CACHE_FILE_NAME)
    }

    suspend fun commitTempCatalogFile(tempFile: File) = withContext(ioDispatcher) {
        val dest = cacheFile()
        if (!tempFile.exists()) return@withContext
        val atomicFile = AtomicFile(dest)
        val stream = atomicFile.startWrite()
        try {
            FileInputStream(tempFile).use { input ->
                input.copyTo(stream, bufferSize = 8 * 1024)
            }
            atomicFile.finishWrite(stream)
        } catch (t: Throwable) {
            atomicFile.failWrite(stream)
            throw t
        }
    }

    suspend fun <T> withCachedStream(block: (InputStream) -> T): T? = withContext(ioDispatcher) {
        val file = cacheFile()
        if (!file.exists()) return@withContext null
        runCatching {
            FileInputStream(file).use(block)
        }.getOrNull()
    }

    suspend fun readCachedJson(): String? = withContext(ioDispatcher) {
        val file = cacheFile()
        if (!file.exists()) return@withContext null
        runCatching {
            AtomicFile(file).readFully().toString(Charsets.UTF_8)
        }.getOrNull()
    }

    suspend fun writeCachedJson(rawJson: String) = withContext(ioDispatcher) {
        cacheDirectoryProvider().mkdirs()
        val atomicFile = AtomicFile(cacheFile())
        val stream = atomicFile.startWrite()
        try {
            stream.write(rawJson.toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(stream)
        } catch (t: Throwable) {
            atomicFile.failWrite(stream)
            throw t
        }
    }

    suspend fun readBundledSeedJson(): String? = withContext(ioDispatcher) {
        seedReader()
    }

    private fun cacheFile(): File = File(cacheDirectoryProvider(), CACHE_FILE_NAME)

    companion object {
        const val CACHE_FILE_NAME = "oops_bangs_catalog.json"
        const val TEMP_CACHE_FILE_NAME = "oops_bangs_catalog.tmp"
        const val SEED_ASSET_NAME = "bangs_seed.json"
    }
}
