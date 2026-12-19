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
package com.common.oops.feature.archive.impl

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.common.oops.core.domain.archive.ArchiveTimeBucket
import com.common.oops.core.model.browser.TabSummary

/**
 * UI string-resource mapping for [ArchiveTimeBucket].
 */
enum class ArchiveTimeGroup(
    @param:StringRes val labelRes: Int,
) {
    TODAY(R.string.feature_archive_impl_group_today),
    YESTERDAY(R.string.feature_archive_impl_group_yesterday),
    THIS_WEEK(R.string.feature_archive_impl_group_last_7_days),
    THIS_MONTH(R.string.feature_archive_impl_group_last_30_days),
    OLDER(R.string.feature_archive_impl_group_older),
}

internal fun ArchiveTimeBucket.toUiGroup(): ArchiveTimeGroup = when (this) {
    ArchiveTimeBucket.TODAY -> ArchiveTimeGroup.TODAY
    ArchiveTimeBucket.YESTERDAY -> ArchiveTimeGroup.YESTERDAY
    ArchiveTimeBucket.THIS_WEEK -> ArchiveTimeGroup.THIS_WEEK
    ArchiveTimeBucket.THIS_MONTH -> ArchiveTimeGroup.THIS_MONTH
    ArchiveTimeBucket.OLDER -> ArchiveTimeGroup.OLDER
}

/**
 * A chronological group of archived tabs under a single [ArchiveTimeGroup] header.
 */
@Immutable
data class ArchiveTimeGroupSection(
    val group: ArchiveTimeGroup,
    val tabs: List<TabSummary>,
)
