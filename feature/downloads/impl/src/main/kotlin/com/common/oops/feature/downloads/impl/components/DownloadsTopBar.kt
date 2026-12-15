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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.downloads.impl.R

internal enum class DownloadsTopBarMode {
    NORMAL,
    SEARCH,
    SELECTION,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadsTopBar(
    topBarMode: DownloadsTopBarMode,
    selectedCount: Int,
    textFieldState: TextFieldState,
    hasAnyDownloads: Boolean,
    showOverflowMenu: Boolean,
    hasActive: Boolean,
    hasPaused: Boolean,
    hasCompleted: Boolean,
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigateBack: () -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onShowOverflowMenuChange: (Boolean) -> Unit,
    onPauseAllActive: () -> Unit,
    onResumeAllPaused: () -> Unit,
    onClearCompleted: () -> Unit,
    onDeleteAllClick: () -> Unit,
) {
    val spatialSpec = OopsMotion.standard.fastSpatialSpec<IntOffset>()
    val effectsSpec = OopsMotion.standard.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = topBarMode,
        transitionSpec = {
            (fadeIn(animationSpec = effectsSpec) + slideInVertically(animationSpec = spatialSpec) { -it / 4 })
                .togetherWith(
                    fadeOut(animationSpec = effectsSpec) +
                        slideOutVertically(animationSpec = spatialSpec) { -it / 4 },
                )
                .using(SizeTransform(clip = false))
        },
        label = "downloads_top_bar",
    ) { mode ->
        when (mode) {
            DownloadsTopBarMode.SELECTION -> {
                DownloadsSelectionTopBar(
                    selectedCount = selectedCount,
                    onCancelSelection = onClearSelection,
                    onSelectAll = onSelectAll,
                )
            }

            DownloadsTopBarMode.SEARCH -> {
                DownloadsInlineSearchBar(
                    textFieldState = textFieldState,
                    onCloseSearch = { onSearchActiveChange(false) },
                )
            }

            DownloadsTopBarMode.NORMAL -> {
                MediumFlexibleTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.feature_downloads_impl_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        DownloadsTooltipIconButton(
                            iconRes = OopsIcons.ArrowBack,
                            contentDescription = stringResource(R.string.feature_downloads_impl_back),
                            onClick = onNavigateBack,
                        )
                    },
                    actions = {
                        if (hasAnyDownloads) {
                            DownloadsTooltipIconButton(
                                iconRes = OopsIcons.Search,
                                contentDescription = stringResource(R.string.feature_downloads_impl_search),
                                onClick = { onSearchActiveChange(true) },
                            )
                            Box {
                                DownloadsTooltipIconButton(
                                    iconRes = OopsIcons.MoreVert,
                                    contentDescription = stringResource(
                                        R.string.feature_downloads_impl_more_options,
                                    ),
                                    onClick = { onShowOverflowMenuChange(true) },
                                )
                                DownloadsOverflowMenu(
                                    expanded = showOverflowMenu,
                                    hasActive = hasActive,
                                    hasPaused = hasPaused,
                                    hasCompleted = hasCompleted,
                                    onDismiss = { onShowOverflowMenuChange(false) },
                                    onPauseAllActive = {
                                        onShowOverflowMenuChange(false)
                                        onPauseAllActive()
                                    },
                                    onResumeAllPaused = {
                                        onShowOverflowMenuChange(false)
                                        onResumeAllPaused()
                                    },
                                    onClearCompleted = {
                                        onShowOverflowMenuChange(false)
                                        onClearCompleted()
                                    },
                                    onDeleteAll = {
                                        onShowOverflowMenuChange(false)
                                        onDeleteAllClick()
                                    },
                                )
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        }
    }
}
