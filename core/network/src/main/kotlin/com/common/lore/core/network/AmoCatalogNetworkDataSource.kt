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
package com.common.lore.core.network

import com.common.lore.core.model.data.Extension

data class AmoCollectionFetchResult(
    val rawJson: String,
    val extensions: List<Extension>,
)

interface AmoCatalogNetworkDataSource {
    suspend fun fetchCollectionAddons(
        collectionUser: String = DEFAULT_COLLECTION_USER,
        collectionName: String = DEFAULT_COLLECTION_NAME,
        lang: String,
        useFastTimeout: Boolean,
    ): AmoCollectionFetchResult

    suspend fun searchAddonByGuid(
        guid: String,
        lang: String,
    ): Extension?

    fun parseCollectionJson(
        rawJson: String,
        lang: String,
    ): List<Extension>

    suspend fun fetchIconBytes(iconUrl: String): ByteArray?

    companion object {
        const val DEFAULT_COLLECTION_USER = "mozilla"
        const val DEFAULT_COLLECTION_NAME = "7e8d6dc651b54ab385fb8791bf9dac"
        const val DEFAULT_READ_TIMEOUT_SECONDS = 20L
        const val INSTALLED_FAST_READ_TIMEOUT_SECONDS = 3L
        const val MAX_ICON_BYTES = 5 * 1024 * 1024
    }
}
