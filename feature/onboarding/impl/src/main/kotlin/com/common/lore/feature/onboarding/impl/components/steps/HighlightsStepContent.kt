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
package com.common.lore.feature.onboarding.impl.components.steps

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.onboarding.impl.OnboardingStep
import com.common.lore.feature.onboarding.impl.R
import com.common.lore.feature.onboarding.impl.components.OnboardingBackdrop
import com.common.lore.feature.onboarding.impl.components.OnboardingBottomBar

private data class HighlightFeatureRow(
    @param:DrawableRes val icon: Int,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descRes: Int,
    val badgeContainerColor: Color,
    val badgeContentColor: Color = Color.White,
)

private val HighlightRows = listOf(
    HighlightFeatureRow(
        icon = LoreIcons.ShieldCheckFilled,
        titleRes = R.string.feature_onboarding_impl_highlight_privacy_title,
        descRes = R.string.feature_onboarding_impl_highlight_privacy_desc,
        badgeContainerColor = Color(0xFFE8505B),
    ),
    HighlightFeatureRow(
        icon = LoreIcons.SearchIntelligence,
        titleRes = R.string.feature_onboarding_impl_highlight_bangs_title,
        descRes = R.string.feature_onboarding_impl_highlight_bangs_desc,
        badgeContainerColor = Color(0xFF1532F4),
    ),
    HighlightFeatureRow(
        icon = LoreIcons.CompassRoundFilled,
        titleRes = R.string.feature_onboarding_impl_highlight_navigate_title,
        descRes = R.string.feature_onboarding_impl_highlight_navigate_desc,
        badgeContainerColor = Color(0xFF56B7DB),
    ),
    HighlightFeatureRow(
        icon = LoreIcons.PuzzleFilled,
        titleRes = R.string.feature_onboarding_impl_highlight_extensions_title,
        descRes = R.string.feature_onboarding_impl_highlight_extensions_desc,
        badgeContainerColor = Color(0xFF2FA86E),
    ),
    HighlightFeatureRow(
        icon = LoreIcons.ArchiveFilled,
        titleRes = R.string.feature_onboarding_impl_highlight_archive_title,
        descRes = R.string.feature_onboarding_impl_highlight_archive_desc,
        badgeContainerColor = Color(0xFFA06498),
    ),
)

private val HighlightSegmentedContainerColor = Color(0xFFFFF6F7)
private val HighlightSegmentedContentColor = Color(0xFF161336)
private val HighlightSegmentedSupportingColor = Color(0xFF5D505A)
private val HighlightSegmentedContentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
private val HighlightSegmentedOuterCorner = CornerSize(26.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun highlightSegmentedShapes(
    index: Int,
    count: Int,
): ListItemShapes {
    val baseShapes = ListItemDefaults.segmentedShapes(index = index, count = count)
    val baseCornerShape = baseShapes.shape as? CornerBasedShape ?: return baseShapes
    val resolvedShape = when {
        count <= 1 -> baseCornerShape.copy(all = HighlightSegmentedOuterCorner)

        index == 0 -> baseCornerShape.copy(
            topStart = HighlightSegmentedOuterCorner,
            topEnd = HighlightSegmentedOuterCorner,
        )

        index == count - 1 -> baseCornerShape.copy(
            bottomStart = HighlightSegmentedOuterCorner,
            bottomEnd = HighlightSegmentedOuterCorner,
        )

        else -> baseCornerShape
    }
    return baseShapes.copy(shape = resolvedShape)
}

/**
 * Step 2 (`HIGHLIGHTS`): Centered `"Meet your new browser"` headline and blush-tinted
 * [SegmentedListItem] card stack over the coral paper backdrop.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HighlightsStepContent(
    modifier: Modifier = Modifier,
) {
    val itemColors = ListItemDefaults.segmentedColors(
        containerColor = HighlightSegmentedContainerColor,
        contentColor = HighlightSegmentedContentColor,
        supportingContentColor = HighlightSegmentedSupportingColor,
        leadingContentColor = HighlightSegmentedContentColor,
        trailingContentColor = HighlightSegmentedSupportingColor,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.feature_onboarding_impl_highlights_title),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,

                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().weight(2f),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            HighlightRows.forEachIndexed { index, row ->
                SegmentedListItem(
                    shapes = highlightSegmentedShapes(
                        index = index,
                        count = HighlightRows.size,
                    ),
                    colors = itemColors,
                    contentPadding = HighlightSegmentedContentPadding,
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(row.badgeContainerColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(row.icon),
                                contentDescription = null,
                                tint = row.badgeContentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    supportingContent = {
                        Text(
                            text = stringResource(row.descRes),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                ) {
                    Text(
                        text = stringResource(row.titleRes),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun HighlightsStepContentPreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingBackdrop(pageOffsetProvider = { 1f })
            HighlightsStepContent()
            OnboardingBottomBar(
                currentStep = OnboardingStep.HIGHLIGHTS,
                isPrimaryCtaEnabled = true,
                pageOffsetProvider = { 1f },
                onPrimaryAction = {},
                onSkip = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
