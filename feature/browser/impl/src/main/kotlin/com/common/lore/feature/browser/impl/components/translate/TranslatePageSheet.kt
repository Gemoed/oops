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
package com.common.lore.feature.browser.impl.components.translate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabTranslationState
import com.common.lore.core.model.browser.TranslationLanguage
import com.common.lore.core.model.browser.TranslationPhase
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.LoreBottomSheet
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranslatePageSheet(
    state: TabTranslationState,
    isPrivate: Boolean,
    onDismiss: () -> Unit,
    onTranslate: (fromCode: String, toCode: String) -> Unit,
    onRestoreOriginal: () -> Unit,
    onToggleNeverTranslateSite: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val defaultTarget = state.activeTargetLanguage ?: Locale.getDefault().language
    var selectedFrom by remember(state.detectedSourceLanguage, state.supportedFromLanguages) {
        mutableStateOf(
            state.detectedSourceLanguage
                ?: state.supportedFromLanguages.firstOrNull()?.code
                ?: "es",
        )
    }
    var selectedTo by remember(defaultTarget, state.supportedToLanguages) {
        mutableStateOf(
            state.supportedToLanguages.firstOrNull { it.code == defaultTarget }?.code
                ?: defaultTarget,
        )
    }

    val fromLabel = state.supportedFromLanguages.firstOrNull { it.code == selectedFrom }?.localizedName
        ?: Locale.forLanguageTag(selectedFrom).displayLanguage.ifBlank { selectedFrom }
    val toLabel = state.supportedToLanguages.firstOrNull { it.code == selectedTo }?.localizedName
        ?: Locale.forLanguageTag(selectedTo).displayLanguage.ifBlank { selectedTo }

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = if (isPrivate) {
            MaterialTheme.colorScheme.surfaceDim
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Translate),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = stringResource(R.string.feature_browser_impl_translate_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }

            if (state.phase == TranslationPhase.DOWNLOADING_MODEL || state.phase == TranslationPhase.TRANSLATING) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(
                            if (state.phase == TranslationPhase.DOWNLOADING_MODEL) {
                                R.string.feature_browser_impl_translate_downloading_model
                            } else {
                                R.string.feature_browser_impl_translate_in_progress
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            } else if (state.phase == TranslationPhase.TRANSLATED) {
                Text(
                    text = stringResource(
                        R.string.feature_browser_impl_translate_translated_summary,
                        fromLabel,
                        toLabel,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (state.phase == TranslationPhase.ERROR) {
                Text(
                    text = state.errorMessage
                        ?: stringResource(R.string.feature_browser_impl_translate_error_fallback),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanguagePickerButton(
                    label = stringResource(R.string.feature_browser_impl_translate_from),
                    selectedName = fromLabel,
                    languages = state.supportedFromLanguages,
                    onSelect = { selectedFrom = it.code },
                    modifier = Modifier.weight(1f),
                )
                LanguagePickerButton(
                    label = stringResource(R.string.feature_browser_impl_translate_to),
                    selectedName = toLabel,
                    languages = state.supportedToLanguages,
                    onSelect = { selectedTo = it.code },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.phase == TranslationPhase.TRANSLATED) {
                    FilledTonalButton(
                        onClick = onRestoreOriginal,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = stringResource(R.string.feature_browser_impl_translate_show_original))
                    }
                }
                Button(
                    onClick = { onTranslate(selectedFrom, selectedTo) },
                    enabled = state.phase != TranslationPhase.TRANSLATING &&
                        state.phase != TranslationPhase.DOWNLOADING_MODEL,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(R.string.feature_browser_impl_translate_action))
                }
            }

            SegmentedListItem(
                onClick = { onToggleNeverTranslateSite(!state.isNeverTranslateSite) },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                trailingContent = {
                    Switch(
                        checked = state.isNeverTranslateSite,
                        onCheckedChange = onToggleNeverTranslateSite,
                    )
                },
            ) {
                Text(text = stringResource(R.string.feature_browser_impl_translate_never_site))
            }

            Spacer(modifier = Modifier.height(12.dp + navBarBottomPadding))
        }
    }
}

@Composable
private fun LanguagePickerButton(
    label: String,
    selectedName: String,
    languages: List<TranslationLanguage>,
    onSelect: (TranslationLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { if (languages.isNotEmpty()) expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "$label: $selectedName")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            languages.forEach { lang ->
                DropdownMenuItem(
                    text = { Text(text = lang.localizedName) },
                    onClick = {
                        expanded = false
                        onSelect(lang)
                    },
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TranslatePageSheetPreview() {
    LoreTheme {
        TranslatePageSheet(
            state = TabTranslationState(
                tabId = "tab-1",
                isEngineSupported = true,
                phase = TranslationPhase.OFFER_AVAILABLE,
                detectedSourceLanguage = "es",
                activeTargetLanguage = "en",
                supportedFromLanguages = listOf(
                    TranslationLanguage("es", "Spanish"),
                    TranslationLanguage("fr", "French"),
                ),
                supportedToLanguages = listOf(
                    TranslationLanguage("en", "English"),
                    TranslationLanguage("de", "German"),
                ),
            ),
            isPrivate = false,
            onDismiss = {},
            onTranslate = { _, _ -> },
            onRestoreOriginal = {},
            onToggleNeverTranslateSite = {},
        )
    }
}

@ThemePreviews
@Composable
private fun TranslatePageSheetTranslatedPreview() {
    LoreTheme {
        TranslatePageSheet(
            state = TabTranslationState(
                tabId = "tab-1",
                isEngineSupported = true,
                phase = TranslationPhase.TRANSLATED,
                detectedSourceLanguage = "fr",
                activeTargetLanguage = "en",
            ),
            isPrivate = true,
            onDismiss = {},
            onTranslate = { _, _ -> },
            onRestoreOriginal = {},
            onToggleNeverTranslateSite = {},
        )
    }
}
