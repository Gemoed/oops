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
package com.common.lore.feature.settings.impl

import android.graphics.drawable.AdaptiveIconDrawable
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import com.common.lore.core.model.data.UserData

internal object SettingsBadgeSeeds {
    val DefaultBrowser = Color(0xFF2E7D32)
    val Search = Color(0xFF1976D2)
    val Appearance = Color(0xFF7B1FA2)
    val AppIcon = Color(0xFF5E35B1)
    val Extensions = Color(0xFF00897B)
    val Translations = Color(0xFF00796B)
    val Gestures = Color(0xFFC2185B)
    val TrackingProtection = Color(0xFF3949AB)
    val HttpsOnly = Color(0xFF1E88E5)
    val Doh = Color(0xFF00838F)
    val SiteSettings = Color(0xFF00695C)
    val Archive = Color(0xFFEF6C00)
    val AutoArchive = Color(0xFFE65100)
    val ClearBrowsingData = Color(0xFFC62828)
    val OpenLinksInApps = Color(0xFF455A64)
    val DeveloperOptions = Color(0xFF546E7A)
    val HelpAndSettings = Color(0xFF0277BD)

    val all: List<Color> = listOf(
        DefaultBrowser,
        Search,
        Appearance,
        AppIcon,
        Extensions,
        Translations,
        Gestures,
        TrackingProtection,
        HttpsOnly,
        Doh,
        SiteSettings,
        Archive,
        AutoArchive,
        ClearBrowsingData,
        OpenLinksInApps,
        DeveloperOptions,
        HelpAndSettings,
    )
}

@Composable
internal fun appearanceSummary(
    userData: UserData,
    supportsDynamicColor: Boolean,
): String {
    val themeLabel = stringResource(userData.darkThemeConfig.labelRes())
    return if (supportsDynamicColor && userData.useDynamicColor) {
        "$themeLabel · ${stringResource(R.string.feature_settings_impl_dynamic_color)}"
    } else {
        themeLabel
    }
}

@Composable
internal fun adaptiveIconPainterResource(@DrawableRes id: Int): Painter {
    val context = LocalContext.current
    val res = context.resources
    val theme = context.theme
    val drawable = remember(id, res, theme) {
        ResourcesCompat.getDrawable(res, id, theme)
    }
    return if (drawable is AdaptiveIconDrawable) {
        remember(drawable) {
            BitmapPainter(drawable.toBitmap().asImageBitmap())
        }
    } else {
        painterResource(id)
    }
}
