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
package com.common.lore.feature.extensions.impl.details

import android.text.Spanned
import android.text.style.URLSpan
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.Extension
import com.common.lore.feature.extensions.impl.R
import com.common.lore.feature.extensions.impl.components.ExtensionIcon
import com.common.lore.feature.extensions.impl.components.ExtensionsSegmentedContentPadding
import com.common.lore.feature.extensions.impl.components.ExtensionsSubPageScaffold
import com.common.lore.feature.extensions.impl.components.PendingUpdateBanner
import com.common.lore.feature.extensions.impl.components.extensionsLazyListContentPadding
import com.common.lore.feature.extensions.impl.components.extensionsSegmentedColors
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
internal fun ExtensionDetailsRoute(
    extensionId: String,
    onNavigateBack: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExtensionDetailsViewModel = hiltViewModel(
        creationCallback = { factory: ExtensionDetailsViewModel.Factory ->
            factory.create(extensionId)
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ExtensionDetailsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onVersionLongPress = viewModel::onVersionLongPress,
        onDismissUpdaterInfo = viewModel::onDismissUpdaterInfo,
        onReviewPendingUpdate = viewModel::onReviewPendingUpdate,
        onDismissPendingUpdate = viewModel::onDismissPendingUpdate,
        onOpenUrlInNewTab = onOpenUrlInNewTab,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExtensionDetailsScreen(
    uiState: ExtensionDetailsUiState,
    onNavigateBack: () -> Unit,
    onVersionLongPress: () -> Unit,
    onDismissUpdaterInfo: () -> Unit,
    onReviewPendingUpdate: () -> Unit,
    onDismissPendingUpdate: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when (uiState) {
        is ExtensionDetailsUiState.Content -> uiState.extension.displayName()
        else -> stringResource(R.string.feature_extensions_impl_details_title)
    }

    ExtensionsSubPageScaffold(
        title = title,
        subtitle = stringResource(R.string.feature_extensions_impl_details_title),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        when (uiState) {
            ExtensionDetailsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            ExtensionDetailsUiState.NotFound -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = stringResource(R.string.feature_extensions_impl_empty))
                }
            }

            is ExtensionDetailsUiState.Content -> {
                val ext = uiState.extension
                if (uiState.showUpdaterInfoDialog) {
                    UpdaterInfoDialog(
                        attempt = uiState.lastUpdateAttempt,
                        onDismiss = onDismissUpdaterInfo,
                    )
                }
                val itemColors = extensionsSegmentedColors()
                val localeTag = Locale.getDefault().toLanguageTag()
                val rawDescription = ext.displayDescription(localeTag)
                    .ifBlank { ext.displaySummary(localeTag) }
                val formattedDescription = remember(rawDescription, onOpenUrlInNewTab) {
                    parseHtmlToAnnotatedString(rawDescription, onOpenUrlInNewTab)
                }
                val rows = remember(ext) { buildDetailRows(ext) }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = extensionsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (uiState.pendingUpdate?.needsAttention == true) {
                        item(key = "pending-update-banner") {
                            PendingUpdateBanner(
                                extensionName = ext.displayName(localeTag),
                                onReviewChanges = onReviewPendingUpdate,
                                onDismiss = onDismissPendingUpdate,
                            )
                        }
                    }

                    item(key = "details-header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExtensionIcon(extension = ext, size = 48.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ext.displayName(localeTag),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                ext.author?.name?.takeIf { it.isNotBlank() }?.let { authorName ->
                                    Text(
                                        text = authorName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (formattedDescription.text.isNotBlank()) {
                        item(key = "details-description") {
                            Text(
                                text = formattedDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }

                    if (rows.isNotEmpty()) {
                        item(key = "details-rows") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                            ) {
                                rows.forEachIndexed { index, row ->
                                    val shapes = ListItemDefaults.segmentedShapes(
                                        index = index,
                                        count = rows.size,
                                    )
                                    val clickModifier = if (row is DetailRow.Version && ext.isInstalled) {
                                        Modifier.combinedClickable(
                                            onClick = {},
                                            onLongClick = onVersionLongPress,
                                        )
                                    } else {
                                        Modifier
                                    }
                                    when (row) {
                                        is DetailRow.Author -> {
                                            SegmentedListItem(
                                                onClick = { row.url?.let(onOpenUrlInNewTab) },
                                                enabled = row.url != null,
                                                shapes = shapes,
                                                colors = itemColors,
                                                contentPadding = ExtensionsSegmentedContentPadding,
                                                supportingContent = { Text(text = row.name) },
                                                trailingContent = row.url?.let {
                                                    {
                                                        Icon(
                                                            painter = painterResource(LoreIcons.SquareArrowTopRight),
                                                            contentDescription = null,
                                                        )
                                                    }
                                                },
                                            ) {
                                                Text(text = stringResource(R.string.feature_extensions_impl_details_author))
                                            }
                                        }

                                        is DetailRow.Version -> {
                                            SegmentedListItem(
                                                shapes = shapes,
                                                colors = itemColors,
                                                contentPadding = ExtensionsSegmentedContentPadding,
                                                modifier = clickModifier,
                                                supportingContent = { Text(text = row.version) },
                                            ) {
                                                Text(text = stringResource(R.string.feature_extensions_impl_details_version))
                                            }
                                        }

                                        is DetailRow.LastUpdated -> {
                                            SegmentedListItem(
                                                shapes = shapes,
                                                colors = itemColors,
                                                contentPadding = ExtensionsSegmentedContentPadding,
                                                supportingContent = { Text(text = formatIsoDate(row.rawDate)) },
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.feature_extensions_impl_details_last_updated,
                                                    ),
                                                )
                                            }
                                        }

                                        is DetailRow.Homepage -> {
                                            SegmentedListItem(
                                                onClick = { onOpenUrlInNewTab(row.url) },
                                                shapes = shapes,
                                                colors = itemColors,
                                                contentPadding = ExtensionsSegmentedContentPadding,
                                                supportingContent = { Text(text = row.url) },
                                                trailingContent = {
                                                    Icon(
                                                        painter = painterResource(LoreIcons.SquareArrowTopRight),
                                                        contentDescription = null,
                                                    )
                                                },
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.feature_extensions_impl_details_homepage,
                                                    ),
                                                )
                                            }
                                        }

                                        is DetailRow.Rating -> {
                                            SegmentedListItem(
                                                onClick = { row.ratingUrl?.let(onOpenUrlInNewTab) },
                                                enabled = row.ratingUrl != null,
                                                shapes = shapes,
                                                colors = itemColors,
                                                contentPadding = ExtensionsSegmentedContentPadding,
                                                supportingContent = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(LoreIcons.StarFilled),
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                        Text(
                                                            text = stringResource(
                                                                R.string.feature_extensions_impl_rating_reviews,
                                                                row.average,
                                                                row.reviews,
                                                            ),
                                                        )
                                                    }
                                                },
                                                trailingContent = row.ratingUrl?.let {
                                                    {
                                                        Icon(
                                                            painter = painterResource(LoreIcons.SquareArrowTopRight),
                                                            contentDescription = null,
                                                        )
                                                    }
                                                },
                                            ) {
                                                Text(text = stringResource(R.string.feature_extensions_impl_details_rating))
                                            }
                                        }

                                        is DetailRow.MoreAbout -> {
                                            SegmentedListItem(
                                                onClick = { onOpenUrlInNewTab(row.url) },
                                                shapes = shapes,
                                                colors = itemColors,
                                                contentPadding = ExtensionsSegmentedContentPadding,
                                                trailingContent = {
                                                    Icon(
                                                        painter = painterResource(LoreIcons.SquareArrowTopRight),
                                                        contentDescription = null,
                                                    )
                                                },
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.feature_extensions_impl_details_more_about,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface DetailRow {
    data class Author(val name: String, val url: String?) : DetailRow
    data class Version(val version: String) : DetailRow
    data class LastUpdated(val rawDate: String) : DetailRow
    data class Homepage(val url: String) : DetailRow
    data class Rating(val average: Float, val reviews: Int, val ratingUrl: String?) : DetailRow
    data class MoreAbout(val url: String) : DetailRow
}

private fun buildDetailRows(ext: Extension): List<DetailRow> = buildList {
    ext.author?.name?.takeIf { it.isNotBlank() }?.let { authorName ->
        add(DetailRow.Author(authorName, ext.author?.url?.takeIf { it.isNotBlank() }))
    }
    ext.version.takeIf { it.isNotBlank() }?.let { add(DetailRow.Version(it)) }
    ext.updatedAt.takeIf { it.isNotBlank() }?.let { add(DetailRow.LastUpdated(it)) }
    ext.homepageUrl.takeIf { it.isNotBlank() }?.let { add(DetailRow.Homepage(it)) }
    ext.rating?.let { rating ->
        add(
            DetailRow.Rating(
                average = rating.average,
                reviews = rating.reviews,
                ratingUrl = ext.ratingUrl.takeIf { it.isNotBlank() },
            ),
        )
    }
    ext.detailUrl.takeIf { it.isNotBlank() }?.let { add(DetailRow.MoreAbout(it)) }
}

private fun parseHtmlToAnnotatedString(
    rawHtml: String,
    onOpenUrl: (String) -> Unit,
): AnnotatedString {
    if (rawHtml.isBlank()) return AnnotatedString("")
    val spanned: Spanned = HtmlCompat.fromHtml(rawHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
    val plain = spanned.toString().trim()
    return buildAnnotatedString {
        append(plain)
        val urlSpans = spanned.getSpans(0, spanned.length, URLSpan::class.java)
        for (span in urlSpans) {
            val start = spanned.getSpanStart(span).coerceIn(0, plain.length)
            val end = spanned.getSpanEnd(span).coerceIn(start, plain.length)
            if (start < end) {
                addLink(
                    url = LinkAnnotation.Url(
                        url = span.url,
                        linkInteractionListener = { onOpenUrl(span.url) },
                    ),
                    start = start,
                    end = end,
                )
                addStyle(
                    style = SpanStyle(textDecoration = TextDecoration.Underline),
                    start = start,
                    end = end,
                )
            }
        }
    }
}

private fun formatIsoDate(raw: String): String {
    val formats = listOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd")
    for (pattern in formats) {
        val parsed = runCatching { SimpleDateFormat(pattern, Locale.US).parse(raw) }.getOrNull()
        if (parsed != null) {
            return DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(parsed)
        }
    }
    return raw
}
