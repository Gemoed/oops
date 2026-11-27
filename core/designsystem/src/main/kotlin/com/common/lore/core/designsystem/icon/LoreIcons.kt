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
package com.common.lore.core.designsystem.icon

import androidx.annotation.DrawableRes
import com.common.lore.core.designsystem.R

/**
 * Lore icons referenced throughout the design system and feature modules.
 * All icons are backed by local vector drawable resource IDs.
 */
object LoreIcons {
    // Imported local vector drawables
    @DrawableRes
    val IconAnonymous = R.drawable.core_designsystem_icon_anonymous

    @DrawableRes
    val IconAnonymousFilled = R.drawable.core_designsystem_icon_anonymous_filled

    @DrawableRes
    val IconArchive1 = R.drawable.core_designsystem_icon_archive1

    @DrawableRes
    val IconArchive1Filled = R.drawable.core_designsystem_icon_archive1_filled

    @DrawableRes
    val IconArrowLeft = R.drawable.core_designsystem_icon_arrow_left

    @DrawableRes
    val IconBroom = R.drawable.core_designsystem_icon_broom

    @DrawableRes
    val IconBroomFilled = R.drawable.core_designsystem_icon_broom_filled

    @DrawableRes
    val IconCheckmark1 = R.drawable.core_designsystem_icon_checkmark1

    @DrawableRes
    val IconChevronTop = R.drawable.core_designsystem_icon_chevron_top

    @DrawableRes
    val IconCircleInfo = R.drawable.core_designsystem_icon_circle_info

    @DrawableRes
    val IconColorPalette3 = R.drawable.core_designsystem_icon_color_palette3

    @DrawableRes
    val IconControllerButtonX = R.drawable.core_designsystem_icon_controller_button_x

    @DrawableRes
    val IconCross = R.drawable.core_designsystem_icon_cross

    @DrawableRes
    val IconGift1 = R.drawable.core_designsystem_icon_gift1

    @DrawableRes
    val IconGift1Filled = R.drawable.core_designsystem_icon_gift1_filled

    @DrawableRes
    val IconHandshake = R.drawable.core_designsystem_icon_handshake

    @DrawableRes
    val IconPageSearch = R.drawable.core_designsystem_icon_page_search

    @DrawableRes
    val IconPin = R.drawable.core_designsystem_icon_pin

    @DrawableRes
    val IconPlus = R.drawable.core_designsystem_icon_plus

    @DrawableRes
    val IconQuestionmarkCircle2 = R.drawable.core_designsystem_icon_questionmark_circle2

    @DrawableRes
    val IconSearchIntelligence = R.drawable.core_designsystem_icon_search_intelligence

    @DrawableRes
    val IconSearchGoogle = R.drawable.core_designsystem_icon_search_google

    @DrawableRes
    val IconSearchDuckDuckGo = R.drawable.core_designsystem_icon_search_duckduckgo

    @DrawableRes
    val IconSearchKagi = R.drawable.core_designsystem_icon_search_kagi

    @DrawableRes
    val IconSearchBrave = R.drawable.core_designsystem_icon_search_brave

    @DrawableRes
    val IconSettingsGear2 = R.drawable.core_designsystem_icon_settings_gear2

    @DrawableRes
    val IconShareAndroid = R.drawable.core_designsystem_icon_share_android

    @DrawableRes
    val IconShieldCheck3 = R.drawable.core_designsystem_icon_shield_check3

    @DrawableRes
    val IconStudioDisplay = R.drawable.core_designsystem_icon_studio_display

    // Semantic aliases mapped to imported icons (or IconPlus placeholder when absent)
    @DrawableRes
    val Add = IconPlus

    @DrawableRes
    val ArrowBack = IconArrowLeft

    @DrawableRes
    val ArrowForward = IconPlus

    @DrawableRes
    val Bookmark = IconPlus

    @DrawableRes
    val BookmarkBorder = IconPlus

    @DrawableRes
    val Close = IconControllerButtonX

    @DrawableRes
    val ContentCopy = IconPlus

    @DrawableRes
    val Delete = IconBroom

    @DrawableRes
    val DeleteSweep = IconBroom

    @DrawableRes
    val DesktopWindows = IconStudioDisplay

    @DrawableRes
    val ExpandLess = IconChevronTop

    @DrawableRes
    val ExpandMore = IconPlus

    @DrawableRes
    val FindInPage = IconPageSearch

    @DrawableRes
    val GridView = IconPlus

    @DrawableRes
    val History = IconArchive1

    @DrawableRes
    val KeyboardArrowUp = IconChevronTop

    @DrawableRes
    val Language = IconPlus

    @DrawableRes
    val Link = IconPlus

    @DrawableRes
    val Lock = IconPlus

    @DrawableRes
    val MoreVert = IconPlus

    @DrawableRes
    val Public = IconPlus

    @DrawableRes
    val Refresh = IconPlus

    @DrawableRes
    val Search = IconPageSearch

    @DrawableRes
    val Security = IconShieldCheck3

    @DrawableRes
    val Settings = IconSettingsGear2

    @DrawableRes
    val Share = IconShareAndroid

    @DrawableRes
    val Shield = IconShieldCheck3

    @DrawableRes
    val Tab = IconPlus

    @DrawableRes
    val ViewCarousel = IconPlus

    @DrawableRes
    val VisibilityOff = IconAnonymous
}
