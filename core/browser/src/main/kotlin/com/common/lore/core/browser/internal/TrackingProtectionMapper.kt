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
package com.common.lore.core.browser.internal

import com.common.lore.core.model.data.TrackingProtectionLevel
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoSession

internal data class TrackingProtectionSpec(
    val etpLevel: Int,
    val etpCategory: Int,
    val antiTracking: Int,
    val cookieBehavior: Int,
    val cookiePurging: Boolean,
    val strictSocialTrackingProtection: Boolean,
    val useTrackingProtection: Boolean,
)

/**
 * Maps [TrackingProtectionLevel] to GeckoView [ContentBlocking.Settings] and
 * [GeckoSession.getSettings] tracking protection flags (adapted from Firefox
 * `TrackingProtectionPolicy.kt` & `GeckoEngine.kt`).
 */
internal object TrackingProtectionMapper {

    private const val STANDARD_ANTI_TRACKING =
        ContentBlocking.AntiTracking.AD or
            ContentBlocking.AntiTracking.ANALYTIC or
            ContentBlocking.AntiTracking.SOCIAL or
            ContentBlocking.AntiTracking.TEST or
            ContentBlocking.AntiTracking.CRYPTOMINING or
            ContentBlocking.AntiTracking.FINGERPRINTING

    private const val STRICT_ANTI_TRACKING =
        STANDARD_ANTI_TRACKING or ContentBlocking.AntiTracking.EMAIL

    fun specFor(level: TrackingProtectionLevel): TrackingProtectionSpec = when (level) {
        TrackingProtectionLevel.STANDARD -> TrackingProtectionSpec(
            etpLevel = ContentBlocking.EtpLevel.DEFAULT,
            etpCategory = ContentBlocking.EtpCategory.STANDARD,
            antiTracking = STANDARD_ANTI_TRACKING,
            cookieBehavior = ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS,
            cookiePurging = true,
            strictSocialTrackingProtection = false,
            useTrackingProtection = false,
        )

        TrackingProtectionLevel.STRICT -> TrackingProtectionSpec(
            etpLevel = ContentBlocking.EtpLevel.STRICT,
            etpCategory = ContentBlocking.EtpCategory.STRICT,
            antiTracking = STRICT_ANTI_TRACKING,
            cookieBehavior = ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS,
            cookiePurging = true,
            strictSocialTrackingProtection = true,
            useTrackingProtection = true,
        )

        TrackingProtectionLevel.OFF -> TrackingProtectionSpec(
            etpLevel = ContentBlocking.EtpLevel.NONE,
            etpCategory = ContentBlocking.EtpCategory.CUSTOM,
            antiTracking = ContentBlocking.AntiTracking.NONE,
            cookieBehavior = ContentBlocking.CookieBehavior.ACCEPT_ALL,
            cookiePurging = false,
            strictSocialTrackingProtection = false,
            useTrackingProtection = false,
        )
    }

    fun useTrackingProtectionForSession(
        level: TrackingProtectionLevel,
        isPrivate: Boolean,
    ): Boolean = when (level) {
        TrackingProtectionLevel.STRICT -> true
        TrackingProtectionLevel.STANDARD -> isPrivate
        TrackingProtectionLevel.OFF -> false
    }

    fun applyToRuntime(
        level: TrackingProtectionLevel,
        contentBlocking: ContentBlocking.Settings,
    ) {
        val spec = specFor(level)
        if (contentBlocking.enhancedTrackingProtectionLevel != spec.etpLevel) {
            contentBlocking.enhancedTrackingProtectionLevel = spec.etpLevel
        }
        if (contentBlocking.getEnhancedTrackingProtectionCategory() != spec.etpCategory) {
            contentBlocking.setEnhancedTrackingProtectionCategory(spec.etpCategory)
        }
        if (contentBlocking.antiTrackingCategories != spec.antiTracking) {
            contentBlocking.setAntiTracking(spec.antiTracking)
        }
        if (contentBlocking.cookieBehavior != spec.cookieBehavior) {
            contentBlocking.cookieBehavior = spec.cookieBehavior
        }
        if (contentBlocking.cookieBehaviorPrivateMode != spec.cookieBehavior) {
            contentBlocking.cookieBehaviorPrivateMode = spec.cookieBehavior
        }
        if (contentBlocking.cookiePurging != spec.cookiePurging) {
            contentBlocking.setCookiePurging(spec.cookiePurging)
        }
        if (contentBlocking.strictSocialTrackingProtection != spec.strictSocialTrackingProtection) {
            contentBlocking.strictSocialTrackingProtection = spec.strictSocialTrackingProtection
        }
    }

    fun applyToSession(
        level: TrackingProtectionLevel,
        session: GeckoSession,
    ) {
        val isPrivate = session.settings.usePrivateMode
        session.settings.useTrackingProtection = useTrackingProtectionForSession(level, isPrivate)
    }
}
