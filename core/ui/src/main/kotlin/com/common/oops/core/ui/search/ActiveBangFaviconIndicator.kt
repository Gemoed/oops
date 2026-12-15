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
package com.common.oops.core.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.ActiveBangSelection
import com.common.oops.core.model.data.BangCategory
import com.common.oops.core.ui.R

@Composable
fun ActiveBangFaviconIndicator(
    activeBang: ActiveBangSelection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAi = activeBang.category == BangCategory.AI
    val faviconUrl = remember(activeBang.templateUrl) {
        OopsUrlUtils.deriveFaviconUrlFromTemplate(activeBang.templateUrl)
    }
    val clearLabel = stringResource(
        R.string.core_ui_bang_clear_cd,
        activeBang.siteName,
    )
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .semantics { contentDescription = clearLabel }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FaviconLeadingIcon(
            faviconUrl = faviconUrl,
            fallbackIcon = OopsIcons.Search,
            fallbackTint = if (isAi) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.primary
            },
            iconSize = 20.dp,
        )
    }
}

@ThemePreviews
@Composable
private fun ActiveBangFaviconIndicatorPreview() {
    OopsTheme {
        ActiveBangFaviconIndicator(
            activeBang = ActiveBangSelection(
                trigger = "g",
                siteName = "Google",
                templateUrl = "https://www.google.com/search?q={searchTerms}",
                category = BangCategory.SEARCH,
            ),
            onClick = {},
        )
    }
}
