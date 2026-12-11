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
package com.common.lore.feature.downloads.impl

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.DownloadRecord
import com.common.lore.core.model.browser.DownloadStatus
import com.common.lore.feature.downloads.impl.components.DownloadListItem
import kotlinx.coroutines.launch
import java.io.File

@Composable
internal fun DownloadsRoute(
    onNavigateBack: () -> Unit,
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedLinkMsg = stringResource(R.string.feature_downloads_impl_copied_link)
    val openFailedMsg = stringResource(R.string.feature_downloads_impl_open_failed)

    DownloadsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onPause = viewModel::onPause,
        onResume = viewModel::onResume,
        onCancel = viewModel::onCancel,
        onRetry = viewModel::onRetry,
        onDelete = { id -> viewModel.onDelete(id, deleteFile = true) },
        onClearCompleted = viewModel::onClearCompleted,
        onCopyLink = { url ->
            viewModel.onCopyLink(url)
            scope.launch { onShowSnackbar(copiedLinkMsg, null) }
        },
        onOpenFile = { record ->
            if (!openDownloadUri(context, record)) {
                scope.launch { onShowSnackbar(openFailedMsg, null) }
            }
        },
        onShareFile = { record ->
            shareDownloadUri(context, record)
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadsScreen(
    uiState: DownloadsUiState,
    onNavigateBack: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onCopyLink: (String) -> Unit,
    onOpenFile: (DownloadRecord) -> Unit,
    onShareFile: (DownloadRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasCompleted = (uiState as? DownloadsUiState.Content)
        ?.downloads
        ?.any { it.status == DownloadStatus.COMPLETED } == true

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.exclude(WindowInsets.navigationBars),
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.feature_downloads_impl_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(LoreIcons.ChevronLeft),
                            contentDescription = stringResource(R.string.feature_downloads_impl_back),
                        )
                    }
                },
                actions = {
                    if (hasCompleted) {
                        TextButton(onClick = onClearCompleted) {
                            Text(text = stringResource(R.string.feature_downloads_impl_clear_completed))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        when (uiState) {
            DownloadsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is DownloadsUiState.Content -> {
                if (uiState.downloads.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.feature_downloads_impl_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.feature_downloads_impl_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 24.dp + navBarPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        itemsIndexed(
                            items = uiState.downloads,
                            key = { _, item -> item.id },
                        ) { index, record ->
                            DownloadListItem(
                                record = record,
                                index = index,
                                count = uiState.downloads.size,
                                onOpen = { onOpenFile(record) },
                                onPause = { onPause(record.id) },
                                onResume = { onResume(record.id) },
                                onCancel = { onCancel(record.id) },
                                onRetry = { onRetry(record.id) },
                                onShare = { onShareFile(record) },
                                onCopyLink = { onCopyLink(record.url) },
                                onDelete = { onDelete(record.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveShareableUri(context: Context, uriString: String): Uri? {
    val parsed = Uri.parse(uriString)
    return if ("file".equals(parsed.scheme, ignoreCase = true)) {
        val path = parsed.path?.takeIf { it.isNotBlank() } ?: return null
        runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
        }.getOrNull()
    } else {
        parsed
    }
}

private fun openDownloadUri(context: Context, record: DownloadRecord): Boolean {
    val uriStr = record.destinationUri ?: return false
    val uri = resolveShareableUri(context, uriStr) ?: return false
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, record.mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun shareDownloadUri(context: Context, record: DownloadRecord) {
    val uriStr = record.destinationUri ?: return
    val uri = resolveShareableUri(context, uriStr) ?: return
    runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = record.mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, record.fileName))
    }
}

@ThemePreviews
@Composable
private fun DownloadsScreenPreview() {
    LoreTheme {
        LoreBackground {
            DownloadsScreen(
                uiState = DownloadsUiState.Content(
                    downloads = listOf(
                        DownloadRecord(
                            id = "1",
                            fileName = "guide.pdf",
                            url = "https://example.org/guide.pdf",
                            bytesDownloaded = 250_000L,
                            totalBytes = 500_000L,
                            status = DownloadStatus.DOWNLOADING,
                        ),
                        DownloadRecord(
                            id = "2",
                            fileName = "image.png",
                            url = "https://example.org/image.png",
                            destinationUri = "content://downloads/2",
                            bytesDownloaded = 128_000L,
                            totalBytes = 128_000L,
                            status = DownloadStatus.COMPLETED,
                        ),
                    ),
                ),
                onNavigateBack = {},
                onPause = {},
                onResume = {},
                onCancel = {},
                onRetry = {},
                onDelete = {},
                onClearCompleted = {},
                onCopyLink = {},
                onOpenFile = {},
                onShareFile = {},
            )
        }
    }
}
