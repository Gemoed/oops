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
package com.common.lore.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.common.lore.core.model.data.ExtensionUpdateAttempt
import com.common.lore.core.model.data.ExtensionUpdateStatus

@Entity(tableName = "extension_update_attempts")
data class ExtensionUpdateAttemptEntity(
    @PrimaryKey
    @ColumnInfo(name = "extension_id")
    val extensionId: String,
    @ColumnInfo(name = "attempt_epoch_ms")
    val attemptEpochMs: Long,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "error_message")
    val errorMessage: String? = null,
)

fun ExtensionUpdateAttemptEntity.asExternalModel(): ExtensionUpdateAttempt = ExtensionUpdateAttempt(
    extensionId = extensionId,
    attemptEpochMs = attemptEpochMs,
    status = runCatching { ExtensionUpdateStatus.valueOf(status) }.getOrDefault(ExtensionUpdateStatus.ERROR),
    errorMessage = errorMessage,
)

fun ExtensionUpdateAttempt.asEntity(): ExtensionUpdateAttemptEntity = ExtensionUpdateAttemptEntity(
    extensionId = extensionId,
    attemptEpochMs = attemptEpochMs,
    status = status.name,
    errorMessage = errorMessage,
)
