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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Compile-time precomputed MaterialKolor `PaletteStyle.Vibrant` primary/onPrimary pairs for
 * Settings icon badges (`0 ms` CPU, zero locks, zero allocations at composition time).
 */
@Immutable
internal data class SettingsBadgeColorPair(
    val seedColor: Color,
    val lightContainer: Color,
    val lightContent: Color,
    val darkContainer: Color,
    val darkContent: Color,
) {
    fun containerColor(isDark: Boolean): Color = if (isDark) darkContainer else lightContainer

    fun contentColor(isDark: Boolean): Color = if (isDark) darkContent else lightContent
}

internal object SettingsBadgeSeeds {
    val DefaultBrowser = Color(0xFF2E7D32)
    val Search = Color(0xFF1976D2)
    val AddressBar = Color(0xFF00838F)
    val Appearance = Color(0xFF7B1FA2)
    val AppIcon = Color(0xFF5E35B1)
    val Privacy = Color(0xFF3949AB)
    val SecureConnections = Color(0xFF1E88E5)
    val Websites = Color(0xFF00695C)
    val TabsAndLinks = Color(0xFFE65100)
    val Advanced = Color(0xFF546E7A)
    val About = Color(0xFF0277BD)
    val Extensions = Color(0xFF00897B)
    val Translations = Color(0xFF00796B)
    val Gestures = Color(0xFFC2185B)
    val TrackingProtection = Privacy
    val HttpsOnly = SecureConnections
    val Doh = Color(0xFF00838F)
    val Archive = Color(0xFFEF6C00)
    val AutoArchive = TabsAndLinks
    val ClearBrowsingData = Color(0xFFC62828)
    val OpenLinksInApps = Color(0xFF455A64)
    val DeveloperOptions = Advanced
    val HelpAndSettings = About

    val all: List<Color> = listOf(
        DefaultBrowser,
        Search,
        AddressBar,
        Appearance,
        AppIcon,
        Privacy,
        SecureConnections,
        Websites,
        TabsAndLinks,
        Advanced,
        About,
        Extensions,
        Translations,
        Gestures,
        ClearBrowsingData,
        OpenLinksInApps,
        Archive,
    )

    val pairs: List<SettingsBadgeColorPair> = listOf(
        SettingsBadgeColorPair(DefaultBrowser, Color(0xFF006B1A), Color(0xFFD1FFC8), Color(0xFF7AFE7C), Color(0xFF006016)),
        SettingsBadgeColorPair(Search, Color(0xFF005CAA), Color(0xFFEEF3FF), Color(0xFF77B0FF), Color(0xFF002F5B)),
        SettingsBadgeColorPair(AddressBar, Color(0xFF00656F), Color(0xFFD4F9FF), Color(0xFF8FF2FF), Color(0xFF005B63)),
        SettingsBadgeColorPair(Appearance, Color(0xFF8D26B9), Color(0xFFFFEDFF), Color(0xFFDF8EFF), Color(0xFF4F006D)),
        SettingsBadgeColorPair(AppIcon, Color(0xFF6C34D7), Color(0xFFF8F0FF), Color(0xFFBB9EFF), Color(0xFF3A008B)),
        SettingsBadgeColorPair(Privacy, Color(0xFF2A46E5), Color(0xFFF3F1FF), Color(0xFF9BA8FF), Color(0xFF001B8F)),
        SettingsBadgeColorPair(SecureConnections, Color(0xFF005DA4), Color(0xFFEDF3FF), Color(0xFF70B1FF), Color(0xFF002F58)),
        SettingsBadgeColorPair(Websites, Color(0xFF00675B), Color(0xFFC1FFF1), Color(0xFFB5FFEF), Color(0xFF006659)),
        SettingsBadgeColorPair(TabsAndLinks, Color(0xFFA33700), Color(0xFFFFEFEB), Color(0xFFFF9065), Color(0xFF571A00)),
        SettingsBadgeColorPair(Advanced, Color(0xFF00647F), Color(0xFFE4F5FF), Color(0xFF6CD6FF), Color(0xFF00485D)),
        SettingsBadgeColorPair(About, Color(0xFF005F99), Color(0xFFECF3FF), Color(0xFF5FB4FF), Color(0xFF003152)),
        SettingsBadgeColorPair(Extensions, Color(0xFF00675C), Color(0xFFC0FFF3), Color(0xFFB4FFF1), Color(0xFF00665B)),
        SettingsBadgeColorPair(Translations, Color(0xFF00675B), Color(0xFFC1FFF2), Color(0xFFB5FFF0), Color(0xFF00665A)),
        SettingsBadgeColorPair(Gestures, Color(0xFFAE1D53), Color(0xFFFFEFF0), Color(0xFFFF8AA7), Color(0xFF620029)),
        SettingsBadgeColorPair(ClearBrowsingData, Color(0xFFAF2524), Color(0xFFFFEFED), Color(0xFFFF8E84), Color(0xFF650007)),
        SettingsBadgeColorPair(OpenLinksInApps, Color(0xFF00637F), Color(0xFFE4F5FF), Color(0xFF63D3FF), Color(0xFF00465B)),
        SettingsBadgeColorPair(Archive, Color(0xFF984200), Color(0xFFFFF0E9), Color(0xFFFF9150), Color(0xFF512000)),
    )

    private val pairsBySeed: Map<ULong, SettingsBadgeColorPair> =
        pairs.associateBy { it.seedColor.value }

    fun pairFor(seedColor: Color): SettingsBadgeColorPair? = pairsBySeed[seedColor.value]
}
