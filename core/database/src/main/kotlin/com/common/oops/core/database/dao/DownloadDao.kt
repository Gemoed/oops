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
package com.common.oops.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.common.oops.core.database.model.DownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY created_at_epoch_ms DESC LIMIT :limit")
    fun observeDownloads(limit: Int = DEFAULT_DOWNLOAD_LIMIT): Flow<List<DownloadEntity>>

    private companion object {
        const val DEFAULT_DOWNLOAD_LIMIT = 500
    }

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Upsert
    suspend fun upsert(entity: DownloadEntity)

    @Query(
        """
        UPDATE downloads
        SET bytes_downloaded = :bytesDownloaded,
            total_bytes = :totalBytes,
            updated_at_epoch_ms = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateProgress(
        id: String,
        bytesDownloaded: Long,
        totalBytes: Long?,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            failure_reason = :failureReason,
            updated_at_epoch_ms = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateStatus(
        id: String,
        status: String,
        failureReason: String?,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE downloads
        SET file_name = :fileName,
            destination_uri = :destinationUri
        WHERE id = :id
        """,
    )
    suspend fun updateFileName(
        id: String,
        fileName: String,
        destinationUri: String?,
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status = 'COMPLETED'")
    suspend fun deleteCompleted()
}
