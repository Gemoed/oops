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
package com.common.lore.feature.browser.impl.components.voice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.browser.impl.R

/**
 * Compact inline status banner rendered beneath [SearchInputPill] inside [NewTabSearchBottomSheet]
 * only when voice recognition encounters a recoverable error or missing microphone permission.
 */
@Composable
internal fun VoiceSearchErrorBanner(
    status: VoiceSearchStatus,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (status) {
        VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY,
        VoiceSearchStatus.PERMISSION_DENIED_PERMANENT,
        -> stringResource(R.string.feature_browser_impl_voice_permission_denied)

        VoiceSearchStatus.ERROR_UNAVAILABLE ->
            stringResource(R.string.feature_browser_impl_voice_unavailable)

        VoiceSearchStatus.ERROR_NETWORK ->
            stringResource(R.string.feature_browser_impl_voice_network_error)

        VoiceSearchStatus.ERROR_NO_MATCH ->
            stringResource(R.string.feature_browser_impl_voice_no_match)

        else -> return
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(LoreIcons.MicrophoneOffFilled),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            when (status) {
                VoiceSearchStatus.PERMISSION_DENIED_PERMANENT -> {
                    FilledTonalButton(
                        onClick = onOpenSettings,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(text = stringResource(R.string.feature_browser_impl_voice_open_settings))
                    }
                }

                VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY,
                VoiceSearchStatus.ERROR_NO_MATCH,
                VoiceSearchStatus.ERROR_NETWORK,
                -> {
                    FilledTonalButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(text = stringResource(R.string.feature_browser_impl_voice_retry))
                    }
                }

                else -> Unit
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Cross),
                    contentDescription = stringResource(android.R.string.cancel),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private class VoiceSearchErrorBannerPreviewProvider : PreviewParameterProvider<VoiceSearchStatus> {
    override val values: Sequence<VoiceSearchStatus> = sequenceOf(
        VoiceSearchStatus.ERROR_NO_MATCH,
        VoiceSearchStatus.ERROR_NETWORK,
        VoiceSearchStatus.ERROR_UNAVAILABLE,
        VoiceSearchStatus.PERMISSION_DENIED_PERMANENT,
    )
}

@ThemePreviews
@Composable
private fun VoiceSearchErrorBannerPreview(
    @PreviewParameter(VoiceSearchErrorBannerPreviewProvider::class)
    status: VoiceSearchStatus,
) {
    LoreTheme {
        LoreBackground {
            Column(modifier = Modifier.padding(8.dp)) {
                VoiceSearchErrorBanner(
                    status = status,
                    onRetry = {},
                    onOpenSettings = {},
                    onDismiss = {},
                )
            }
        }
    }
}
