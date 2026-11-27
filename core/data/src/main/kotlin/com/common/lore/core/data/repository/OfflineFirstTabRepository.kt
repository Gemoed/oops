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

import android.content.Context
import android.net.Uri
import com.common.lore.core.common.network.Dispatcher
import com.common.lore.core.common.network.LoreDispatchers
import com.common.lore.core.database.dao.TabDao
import com.common.lore.core.database.model.TabEntity
import com.common.lore.core.model.browser.PersistedTab
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Room-backed [TabRepository] that mirrors Firefox `SessionStorage` snapshot semantics and
 * filters unreadable expired `content://` URIs during restoration.
 */
internal class OfflineFirstTabRepository internal constructor(
    private val tabDao: TabDao,
    private val ioDispatcher: CoroutineDispatcher,
    private val isContentUriReadable: (String) -> Boolean,
) : TabRepository {

    @Inject
    constructor(
        tabDao: TabDao,
        @ApplicationContext appContext: Context,
        @Dispatcher(LoreDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ) : this(
        tabDao = tabDao,
        ioDispatcher = ioDispatcher,
        isContentUriReadable = { rawUri -> checkContentUriReadable(appContext, rawUri) },
    )

    override val tabs: Flow<List<PersistedTab>> = tabDao.observeTabs()
        .map { entities -> entities.map { it.toPersistedTab() } }

    override suspend fun loadSnapshot(): List<PersistedTab> = withContext(ioDispatcher) {
        val loaded = tabDao.getAllTabsOnce()
        val readable = loaded.filterNot { entity ->
            entity.url.startsWith(CONTENT_SCHEME_PREFIX, ignoreCase = true) &&
                !isContentUriReadable(entity.url)
        }
        val selectedId = readable.firstOrNull { it.isSelected }?.id
        readable.mapIndexed { index, entity ->
            entity.toPersistedTab().copy(
                orderIndex = index,
                isSelected = entity.id == selectedId,
            )
        }
    }

    override suspend fun saveSnapshot(tabs: List<PersistedTab>) = withContext(ioDispatcher) {
        val selectedId = tabs.firstOrNull { it.isSelected }?.id
        val entities = tabs.mapIndexed { index, tab ->
            tab.toEntity(
                orderIndex = index,
                isSelected = tab.id == selectedId,
            )
        }
        tabDao.replaceAllTabs(entities)
    }

    override suspend fun deleteTabs(tabIds: Set<String>) = withContext(ioDispatcher) {
        if (tabIds.isNotEmpty()) {
            tabDao.deleteTabsByIds(tabIds.toList())
        }
    }

    private companion object {
        const val CONTENT_SCHEME_PREFIX = "content://"

        fun checkContentUriReadable(context: Context, rawUri: String): Boolean = runCatching {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(rawUri), "r")?.use { true } ?: false
        }.getOrDefault(false)
    }
}

private fun TabEntity.toPersistedTab(): PersistedTab = PersistedTab(
    id = id,
    orderIndex = orderIndex,
    url = url,
    title = title,
    createdAtEpochMs = createdAtEpochMs,
    lastAccessedAtEpochMs = lastAccessedAtEpochMs,
    parentTabId = parentTabId,
    faviconUrl = faviconUrl,
    thumbnailPath = thumbnailPath,
    serializedSessionState = serializedSessionState,
    isSelected = isSelected,
)

private fun PersistedTab.toEntity(orderIndex: Int, isSelected: Boolean): TabEntity = TabEntity(
    id = id,
    orderIndex = orderIndex,
    url = url,
    title = title,
    createdAtEpochMs = createdAtEpochMs,
    lastAccessedAtEpochMs = lastAccessedAtEpochMs,
    parentTabId = parentTabId,
    faviconUrl = faviconUrl,
    thumbnailPath = thumbnailPath,
    serializedSessionState = serializedSessionState,
    isSelected = isSelected,
)
