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
package com.common.oops.feature.downloads.impl.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.downloads.impl.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadsOverflowMenu(
    expanded: Boolean,
    hasActive: Boolean,
    hasPaused: Boolean,
    hasCompleted: Boolean,
    onDismiss: () -> Unit,
    onPauseAllActive: () -> Unit,
    onResumeAllPaused: () -> Unit,
    onClearCompleted: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismiss,
        popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(
            MenuAnchorPosition.Below,
        ),
    ) {
        DownloadsOverflowMenuContent(
            hasActive = hasActive,
            hasPaused = hasPaused,
            hasCompleted = hasCompleted,
            onPauseAllActive = onPauseAllActive,
            onResumeAllPaused = onResumeAllPaused,
            onClearCompleted = onClearCompleted,
            onDeleteAll = onDeleteAll,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadsOverflowMenuContent(
    hasActive: Boolean,
    hasPaused: Boolean,
    hasCompleted: Boolean,
    onPauseAllActive: () -> Unit,
    onResumeAllPaused: () -> Unit,
    onClearCompleted: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = buildList {
        when {
            hasActive -> add(
                DownloadsOverflowAction(
                    labelRes = R.string.feature_downloads_impl_pause_all_active,
                    iconRes = OopsIcons.Pause,
                    onClick = onPauseAllActive,
                ),
            )

            hasPaused -> add(
                DownloadsOverflowAction(
                    labelRes = R.string.feature_downloads_impl_resume_all_paused,
                    iconRes = OopsIcons.PlayArrow,
                    onClick = onResumeAllPaused,
                ),
            )
        }
        if (hasCompleted) {
            add(
                DownloadsOverflowAction(
                    labelRes = R.string.feature_downloads_impl_clear_completed,
                    iconRes = OopsIcons.Mop,
                    onClick = onClearCompleted,
                ),
            )
        }
        add(
            DownloadsOverflowAction(
                labelRes = R.string.feature_downloads_impl_delete_all,
                iconRes = OopsIcons.Delete,
                onClick = onDeleteAll,
            ),
        )
    }

    Column(
        modifier = modifier
            .widthIn(min = 200.dp, max = 280.dp)
            .width(IntrinsicSize.Max),
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = 1),
            containerColor = MenuDefaults.groupVibrantContainerColor,
            modifier = Modifier.fillMaxWidth(),
        ) {
            actions.fastForEachIndexed { index, action ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(action.labelRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    shape = MenuDefaults.itemShape(index, actions.size).shape,
                    colors = MenuDefaults.itemVibrantColors(),
                    trailingContent = {
                        Icon(
                            painter = painterResource(action.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                        )
                    },
                    onClick = action.onClick,
                )
            }
        }
    }
}

private data class DownloadsOverflowAction(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    val onClick: () -> Unit,
)

@ThemePreviews
@Composable
private fun DownloadsOverflowMenuContentPreview() {
    OopsTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            DownloadsOverflowMenuContent(
                hasActive = true,
                hasPaused = false,
                hasCompleted = true,
                onPauseAllActive = {},
                onResumeAllPaused = {},
                onClearCompleted = {},
                onDeleteAll = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadsOverflowMenuContentPausedPreview() {
    OopsTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            DownloadsOverflowMenuContent(
                hasActive = false,
                hasPaused = true,
                hasCompleted = false,
                onPauseAllActive = {},
                onResumeAllPaused = {},
                onClearCompleted = {},
                onDeleteAll = {},
            )
        }
    }
}
