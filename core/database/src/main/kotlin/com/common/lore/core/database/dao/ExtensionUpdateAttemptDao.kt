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
package com.common.lore.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.common.lore.core.database.model.ExtensionUpdateAttemptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExtensionUpdateAttemptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExtensionUpdateAttemptEntity)

    @Query("SELECT * FROM extension_update_attempts WHERE extension_id = :extensionId")
    fun observeByExtensionId(extensionId: String): Flow<ExtensionUpdateAttemptEntity?>

    @Query("SELECT * FROM extension_update_attempts WHERE extension_id = :extensionId")
    suspend fun getByExtensionId(extensionId: String): ExtensionUpdateAttemptEntity?

    @Query("DELETE FROM extension_update_attempts WHERE extension_id = :extensionId")
    suspend fun deleteByExtensionId(extensionId: String)
}
