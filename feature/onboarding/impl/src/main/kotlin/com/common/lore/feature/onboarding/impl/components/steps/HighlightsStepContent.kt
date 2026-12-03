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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
    val badgeColor: Color,
)

private val HighlightRows = listOf(
    HighlightFeatureRow(
        icon = LoreIcons.ShieldCheckFilled,
        titleRes = R.string.feature_onboarding_impl_highlight_privacy_title,
        descRes = R.string.feature_onboarding_impl_highlight_privacy_desc,
        badgeColor = Color(0xFFE53958),
    ),
    HighlightFeatureRow(
        icon = LoreIcons.ArchiveFilled,
        titleRes = R.string.feature_onboarding_impl_highlight_archive_title,
        descRes = R.string.feature_onboarding_impl_highlight_archive_desc,
        badgeColor = Color(0xFF9C46C7),
    ),
    HighlightFeatureRow(
        icon = LoreIcons.SearchIntelligence,
        titleRes = R.string.feature_onboarding_impl_highlight_bangs_title,
        descRes = R.string.feature_onboarding_impl_highlight_bangs_desc,
        badgeColor = Color(0xFF2B46E5),
    ),
    HighlightFeatureRow(
        icon = LoreIcons.ArrowsZoom,
        titleRes = R.string.feature_onboarding_impl_highlight_navigate_title,
        descRes = R.string.feature_onboarding_impl_highlight_navigate_desc,
        badgeColor = Color(0xFF3FA8C8),
    ),
)

/**
 * Step 2 (`HIGHLIGHTS`): Centered `"Meet your new favorite browser"` headline and unified
 * stacked capability card matching Figma Page 5 `#03`.
 */
@Composable
internal fun HighlightsStepContent(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.feature_onboarding_impl_highlights_title),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(36.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.90f),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HighlightRows.forEachIndexed { index, row ->
                    HighlightRowItem(row = row)
                    if (index < HighlightRows.lastIndex) {
                        HorizontalDivider(
                            color = Color(0xFF1A153A).copy(alpha = 0.08f),
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightRowItem(
    row: HighlightFeatureRow,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(row.badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(row.icon),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(row.titleRes),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF1A153A),
            )
            Text(
                text = stringResource(row.descRes),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF5D5775),
            )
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
