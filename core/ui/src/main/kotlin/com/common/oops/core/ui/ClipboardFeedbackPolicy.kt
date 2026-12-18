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
package com.common.oops.core.ui

/**
 * Centralizes clipboard copy confirmation behavior. Android 13+ (API 33) shows its own system
 * clipboard overlay, so the app suppresses a duplicate in-app snackbar; older releases keep the
 * in-app confirmation.
 */
object ClipboardFeedbackPolicy {
    const val SYSTEM_OVERLAY_MIN_SDK = 33

    fun shouldShowInAppConfirmation(sdkInt: Int): Boolean = sdkInt < SYSTEM_OVERLAY_MIN_SDK
}
