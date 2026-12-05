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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.feature.browser.impl.R

/**
 * Trailing microphone / active listening / processing-stop control inside [SearchInputPill].
 *
 * Uses a Material 3 [FilledIconToggleButton] when idle or listening (filling with the active accent
 * container when listening), and transitions smoothly into a circular stop button wrapped by a
 * rotating progress ring while speech recognition is finalizing.
 */
@Composable
internal fun VoicePillActionButton(
    voiceStatus: VoiceSearchStatus,
    isPrivate: Boolean,
    hasPartialTranscript: Boolean,
    onStartVoiceSearch: () -> Unit,
    onStopVoiceSearch: () -> Unit,
    onCancelVoiceSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val activeContainerColor = if (isPrivate) cs.tertiary else cs.primary
    val activeContentColor = if (isPrivate) cs.onTertiary else cs.onPrimary
    val isProcessing = voiceStatus == VoiceSearchStatus.PROCESSING
    val isListeningOrRequesting =
        voiceStatus == VoiceSearchStatus.LISTENING || voiceStatus == VoiceSearchStatus.REQUESTING_PERMISSION

    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isProcessing,
            transitionSpec = {
                (
                    fadeIn(tween(durationMillis = 160, easing = BrowserStandardEasing)) +
                        scaleIn(
                            initialScale = 0.86f,
                            animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
                        )
                    ).togetherWith(
                    fadeOut(tween(durationMillis = 120, easing = BrowserExitEasing)) +
                        scaleOut(
                            targetScale = 0.86f,
                            animationSpec = tween(durationMillis = 130, easing = BrowserExitEasing),
                        ),
                )
            },
            contentAlignment = Alignment.Center,
            label = "VoicePillActionMode",
        ) { processing ->
            if (processing) {
                val cancelCd = stringResource(R.string.feature_browser_impl_voice_cancel_cd)
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = false, radius = 20.dp),
                            role = Role.Button,
                            onClick = onCancelVoiceSearch,
                        )
                        .semantics { contentDescription = cancelCd },
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(40.dp),
                        color = activeContainerColor,
                        trackColor = activeContainerColor.copy(alpha = 0.25f),
                        strokeWidth = 2.5.dp,
                        strokeCap = StrokeCap.Round,
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(activeContainerColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(activeContentColor),
                        )
                    }
                }
            } else {
                val cd = stringResource(
                    if (isListeningOrRequesting) {
                        R.string.feature_browser_impl_voice_stop_cd
                    } else {
                        R.string.feature_browser_impl_voice_search_cd
                    },
                )
                FilledIconToggleButton(
                    checked = isListeningOrRequesting,
                    onCheckedChange = { nextChecked ->
                        if (nextChecked) {
                            onStartVoiceSearch()
                        } else if (hasPartialTranscript) {
                            onStopVoiceSearch()
                        } else {
                            onCancelVoiceSearch()
                        }
                    },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconToggleButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = cs.onSurfaceVariant,
                        checkedContainerColor = activeContainerColor,
                        checkedContentColor = activeContentColor,
                    ),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isListeningOrRequesting) {
                                LoreIcons.MicrophoneFilled
                            } else {
                                LoreIcons.Microphone
                            },
                        ),
                        contentDescription = cd,
                    )
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun VoicePillActionButtonStatesPreview() {
    LoreTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VoicePillActionButton(
                    voiceStatus = VoiceSearchStatus.IDLE,
                    isPrivate = false,
                    hasPartialTranscript = false,
                    onStartVoiceSearch = {},
                    onStopVoiceSearch = {},
                    onCancelVoiceSearch = {},
                )
                VoicePillActionButton(
                    voiceStatus = VoiceSearchStatus.LISTENING,
                    isPrivate = false,
                    hasPartialTranscript = false,
                    onStartVoiceSearch = {},
                    onStopVoiceSearch = {},
                    onCancelVoiceSearch = {},
                )
                VoicePillActionButton(
                    voiceStatus = VoiceSearchStatus.LISTENING,
                    isPrivate = true,
                    hasPartialTranscript = false,
                    onStartVoiceSearch = {},
                    onStopVoiceSearch = {},
                    onCancelVoiceSearch = {},
                )
                VoicePillActionButton(
                    voiceStatus = VoiceSearchStatus.PROCESSING,
                    isPrivate = false,
                    hasPartialTranscript = true,
                    onStartVoiceSearch = {},
                    onStopVoiceSearch = {},
                    onCancelVoiceSearch = {},
                )
            }
        }
    }
}
