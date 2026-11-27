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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.BrowserError
import com.common.lore.core.model.browser.BrowserErrorType
import com.common.lore.feature.browser.impl.BrowserPreviewData
import com.common.lore.feature.browser.impl.R

/**
 * Recoverable error surface displayed over the viewport when a top-level load fails.
 */
@Composable
internal fun BrowserErrorOverlay(
    error: BrowserError,
    onRetry: () -> Unit,
    onContinueToHttpSite: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isHttpsOnly = error.type == BrowserErrorType.HTTPS_ONLY
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(
                    if (isHttpsOnly) {
                        R.string.feature_browser_impl_https_only_error_title
                    } else {
                        R.string.feature_browser_impl_error_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            if (error.failingUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error.failingUrl,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            val detailText = if (isHttpsOnly) {
                stringResource(R.string.feature_browser_impl_https_only_error_detail)
            } else {
                error.detail
            }
            if (detailText.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onRetry) {
                Text(text = stringResource(R.string.feature_browser_impl_retry))
            }
            if (isHttpsOnly) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onContinueToHttpSite) {
                    Text(text = stringResource(R.string.feature_browser_impl_continue_to_http))
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserErrorOverlayPreview() {
    LoreTheme {
        BrowserErrorOverlay(
            error = BrowserPreviewData.sampleError,
            onRetry = {},
        )
    }
}
