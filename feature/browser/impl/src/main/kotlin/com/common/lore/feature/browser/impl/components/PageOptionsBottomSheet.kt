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
package com.common.lore.feature.browser.impl.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.feature.browser.impl.R
import java.net.URI

/**
 * Page Options Bottom Sheet opened via the bottom bar's right Arrow button or upward swipe.
 * Provides a top URL header (Back, Forward, security lock + editable URL, Copy Link, Reload/Stop),
 * direct page actions (Bookmark, Find in Page, Share, Desktop Site), and browser shortcuts
 * (New Private Tab, History, Bookmarks, Settings).
 */
@Composable
internal fun PageOptionsBottomSheet(
    session: BrowserSessionState,
    hasActivePage: Boolean,
    isCurrentPageBookmarked: Boolean,
    onDismiss: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onEditCurrentUrl: () -> Unit,
    onCopyLink: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onFindInPage: () -> Unit,
    onShareLink: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (session.isPrivate) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = containerColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageOptionsUrlHeader(
                session = session,
                hasActivePage = hasActivePage,
                onGoBack = onGoBack,
                onGoForward = onGoForward,
                onEditCurrentUrl = onEditCurrentUrl,
                onCopyLink = onCopyLink,
                onReloadOrStop = onReloadOrStop,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PageActionTile(
                    icon = if (isCurrentPageBookmarked) {
                        LoreIcons.Bookmark
                    } else {
                        LoreIcons.BookmarkBorder
                    },
                    label = stringResource(
                        if (isCurrentPageBookmarked) {
                            R.string.feature_browser_impl_menu_remove_bookmark
                        } else {
                            R.string.feature_browser_impl_menu_bookmark
                        },
                    ),
                    enabled = hasActivePage,
                    selected = isCurrentPageBookmarked,
                    onClick = onToggleBookmark,
                    modifier = Modifier.weight(1f),
                )
                PageActionTile(
                    icon = LoreIcons.FindInPage,
                    label = stringResource(R.string.feature_browser_impl_menu_find_in_page),
                    enabled = hasActivePage,
                    selected = session.findInPage.isActive,
                    onClick = onFindInPage,
                    modifier = Modifier.weight(1f),
                )
                PageActionTile(
                    icon = LoreIcons.Share,
                    label = stringResource(R.string.feature_browser_impl_menu_share),
                    enabled = hasActivePage,
                    selected = false,
                    onClick = onShareLink,
                    modifier = Modifier.weight(1f),
                )
                PageActionTile(
                    icon = LoreIcons.DesktopWindows,
                    label = stringResource(R.string.feature_browser_impl_menu_desktop_site),
                    enabled = hasActivePage,
                    selected = session.isDesktopMode,
                    onClick = onToggleDesktopMode,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.feature_browser_impl_browser_shortcuts_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ShortcutListRow(
                            icon = LoreIcons.VisibilityOff,
                            label = stringResource(R.string.feature_browser_impl_menu_new_private_tab),
                            onClick = onNewPrivateTab,
                        )
                        ShortcutListRow(
                            icon = LoreIcons.History,
                            label = stringResource(R.string.feature_browser_impl_menu_history),
                            onClick = onOpenHistory,
                        )
                        ShortcutListRow(
                            icon = LoreIcons.Bookmark,
                            label = stringResource(R.string.feature_browser_impl_menu_bookmarks),
                            onClick = onOpenBookmarks,
                        )
                        ShortcutListRow(
                            icon = LoreIcons.Settings,
                            label = stringResource(R.string.feature_browser_impl_menu_settings),
                            onClick = onOpenSettings,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PageOptionsUrlHeader(
    session: BrowserSessionState,
    hasActivePage: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onEditCurrentUrl: () -> Unit,
    onCopyLink: () -> Unit,
    onReloadOrStop: () -> Unit,
) {
    val editUrlDescription = stringResource(R.string.feature_browser_impl_edit_url)
    val urlDisplayText = if (hasActivePage) {
        formatUrlForHeader(session.currentUrl)
    } else {
        stringResource(R.string.feature_browser_impl_page_options_empty_url)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onGoBack,
                enabled = hasActivePage && session.canGoBack,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.ArrowBack),
                    contentDescription = stringResource(R.string.feature_browser_impl_back),
                )
            }
            IconButton(
                onClick = onGoForward,
                enabled = hasActivePage && session.canGoForward,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.ArrowForward),
                    contentDescription = stringResource(R.string.feature_browser_impl_forward),
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEditCurrentUrl)
                    .semantics { contentDescription = editUrlDescription }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (hasActivePage && session.isSecure) {
                    Icon(
                        painter = painterResource(LoreIcons.Lock),
                        contentDescription = stringResource(R.string.feature_browser_impl_secure_connection),
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = urlDisplayText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasActivePage) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onCopyLink,
                enabled = hasActivePage,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Link),
                    contentDescription = stringResource(R.string.feature_browser_impl_menu_copy_link),
                )
            }

            IconButton(
                onClick = onReloadOrStop,
                enabled = hasActivePage,
            ) {
                Icon(
                    painter = painterResource(if (session.isLoading) LoreIcons.Close else LoreIcons.Refresh),
                    contentDescription = stringResource(
                        if (session.isLoading) {
                            R.string.feature_browser_impl_stop
                        } else {
                            R.string.feature_browser_impl_reload
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun PageActionTile(
    @DrawableRes icon: Int,
    label: String,
    enabled: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ShortcutListRow(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun formatUrlForHeader(rawUrl: String): String {
    val host = runCatching { URI(rawUrl).host }.getOrNull()?.removePrefix("www.")
    return host?.takeIf { it.isNotBlank() } ?: rawUrl
}

internal data class PageOptionsPreviewData(
    val session: BrowserSessionState,
    val hasActivePage: Boolean,
    val isCurrentPageBookmarked: Boolean,
)

internal class PageOptionsPreviewParameterProvider : PreviewParameterProvider<PageOptionsPreviewData> {
    override val values: Sequence<PageOptionsPreviewData> = sequenceOf(
        PageOptionsPreviewData(
            session = BrowserSessionState(
                currentUrl = "https://developer.android.com/jetpack/compose",
                title = "Jetpack Compose",
                isLoading = false,
                canGoBack = true,
                canGoForward = false,
                isSecure = true,
                isDesktopMode = false,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
        ),
        PageOptionsPreviewData(
            session = BrowserSessionState(
                currentUrl = "https://kotlinlang.org/docs/home.html",
                title = "Kotlin Docs",
                isLoading = false,
                canGoBack = true,
                canGoForward = true,
                isSecure = true,
                isDesktopMode = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = true,
        ),
        PageOptionsPreviewData(
            session = BrowserSessionState(
                currentUrl = "https://example.org",
                title = "Loading...",
                isLoading = true,
                progress = 45,
                canGoBack = false,
                canGoForward = false,
                isSecure = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
        ),
        PageOptionsPreviewData(
            session = BrowserSessionState(),
            hasActivePage = false,
            isCurrentPageBookmarked = false,
        ),
    )
}

@ThemePreviews
@Composable
private fun PageOptionsBottomSheetPreview(
    @PreviewParameter(PageOptionsPreviewParameterProvider::class)
    data: PageOptionsPreviewData,
) {
    LoreTheme {
        PageOptionsBottomSheet(
            session = data.session,
            hasActivePage = data.hasActivePage,
            isCurrentPageBookmarked = data.isCurrentPageBookmarked,
            onDismiss = {},
            onGoBack = {},
            onGoForward = {},
            onEditCurrentUrl = {},
            onCopyLink = {},
            onReloadOrStop = {},
            onToggleBookmark = {},
            onFindInPage = {},
            onShareLink = {},
            onToggleDesktopMode = {},
            onNewPrivateTab = {},
            onOpenHistory = {},
            onOpenBookmarks = {},
            onOpenSettings = {},
        )
    }
}
