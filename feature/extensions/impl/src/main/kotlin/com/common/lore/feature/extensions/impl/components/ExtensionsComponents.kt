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
package com.common.lore.feature.extensions.impl.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionDisabledReason
import com.common.lore.feature.extensions.impl.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExtensionsSubPageScaffold(
    title: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.exclude(WindowInsets.navigationBars),
        snackbarHost = snackbarHost,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = subtitle?.let { sub ->
                    {
                        Text(
                            text = sub,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                        FilledTonalIconButton(onClick = onNavigateBack) {
                            Icon(
                                painter = painterResource(LoreIcons.ChevronLeft),
                                contentDescription = stringResource(R.string.feature_extensions_impl_navigate_back),
                            )
                        }
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExtensionsSectionGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun extensionsSegmentedColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun extensionsPrimarySegmentedColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    supportingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    leadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    trailingContentColor = MaterialTheme.colorScheme.primary,
)

internal val ExtensionsSegmentedContentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)

@Composable
internal fun extensionsLazyListContentPadding(): PaddingValues {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(
        start = 16.dp,
        top = 12.dp,
        end = 16.dp,
        bottom = 32.dp + navBarBottom,
    )
}

@Composable
internal fun ExtensionIcon(
    extension: Extension,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp,
) {
    val model: Any? = extension.installedState?.iconBytes
        ?: extension.iconBytes
        ?: extension.iconUrl.takeIf { it.isNotBlank() }

    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(LoreIcons.PuzzleFilled),
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.55f),
                )
            }
        }
    }
}

@Composable
internal fun ExtensionsSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            Icon(
                painter = painterResource(if (checked) LoreIcons.Checkmark else LoreIcons.Cross),
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@Composable
internal fun PendingUpdateBanner(
    extensionName: String,
    onReviewChanges: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.CircleInfoFilled),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.feature_extensions_impl_banner_update_title, extensionName),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        painter = painterResource(LoreIcons.Cross),
                        contentDescription = stringResource(R.string.feature_extensions_impl_banner_dismiss),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            TextButton(
                onClick = onReviewChanges,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ),
            ) {
                Text(text = stringResource(R.string.feature_extensions_impl_banner_review_changes))
            }
        }
    }
}

@Composable
internal fun DisabledReasonBanner(
    extension: Extension,
    reason: ExtensionDisabledReason,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isError = reason != ExtensionDisabledReason.SOFT_BLOCKED
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val name = extension.displayName()
    val message = when (reason) {
        ExtensionDisabledReason.BLOCKLISTED ->
            stringResource(R.string.feature_extensions_impl_banner_blocklisted, name)

        ExtensionDisabledReason.SOFT_BLOCKED -> if (extension.isEnabled) {
            stringResource(R.string.feature_extensions_impl_banner_soft_blocked_enabled, name)
        } else {
            stringResource(R.string.feature_extensions_impl_banner_soft_blocked_disabled, name)
        }

        ExtensionDisabledReason.NOT_CORRECTLY_SIGNED ->
            stringResource(R.string.feature_extensions_impl_banner_not_signed, name)

        ExtensionDisabledReason.INCOMPATIBLE ->
            stringResource(R.string.feature_extensions_impl_banner_incompatible, name)

        ExtensionDisabledReason.UNSUPPORTED ->
            stringResource(R.string.feature_extensions_impl_banner_unsupported, name)

        ExtensionDisabledReason.USER_REQUESTED -> return
    }

    val linkLabel = when (reason) {
        ExtensionDisabledReason.BLOCKLISTED,
        ExtensionDisabledReason.SOFT_BLOCKED,
        -> stringResource(R.string.feature_extensions_impl_banner_see_details)

        ExtensionDisabledReason.NOT_CORRECTLY_SIGNED ->
            stringResource(R.string.feature_extensions_impl_banner_learn_more)

        ExtensionDisabledReason.INCOMPATIBLE,
        ExtensionDisabledReason.UNSUPPORTED,
        ExtensionDisabledReason.USER_REQUESTED,
        -> null
    }
    val linkUrl = when (reason) {
        ExtensionDisabledReason.BLOCKLISTED,
        ExtensionDisabledReason.SOFT_BLOCKED,
        -> "https://addons.mozilla.org/en-US/android/blocked-addon/${extension.id}/${extension.version}/"

        ExtensionDisabledReason.NOT_CORRECTLY_SIGNED ->
            "https://support.mozilla.org/kb/add-on-signing-in-firefox"

        else -> null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.ExclamationTriangleFilled),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (linkLabel != null && linkUrl != null) {
                TextButton(
                    onClick = { onOpenUrl(linkUrl) },
                    colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                ) {
                    Text(text = linkLabel)
                }
            }
        }
    }
}
