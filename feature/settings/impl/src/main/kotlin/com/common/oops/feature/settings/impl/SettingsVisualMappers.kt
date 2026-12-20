/*
 * Copyright 2026 Oops Project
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
package com.common.oops.feature.settings.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.common.oops.core.model.data.UserData

@Composable
internal fun appearanceSummary(
    userData: UserData,
    supportsDynamicColor: Boolean,
): String = appearanceSummary(
    themeLabel = stringResource(userData.darkThemeConfig.labelRes()),
    useDynamicColor = userData.useDynamicColor,
    supportsDynamicColor = supportsDynamicColor,
)

@Composable
internal fun appearanceSummary(
    themeLabel: String,
    useDynamicColor: Boolean,
    supportsDynamicColor: Boolean,
): String = if (supportsDynamicColor && useDynamicColor) {
    "$themeLabel · ${stringResource(R.string.feature_settings_impl_dynamic_color)}"
} else {
    themeLabel
}
