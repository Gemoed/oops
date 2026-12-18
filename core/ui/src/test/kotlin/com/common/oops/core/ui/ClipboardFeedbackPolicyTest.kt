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

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClipboardFeedbackPolicyTest {

    @Test
    fun `pre API 33 shows in-app confirmation`() {
        assertTrue(ClipboardFeedbackPolicy.shouldShowInAppConfirmation(26))
        assertTrue(ClipboardFeedbackPolicy.shouldShowInAppConfirmation(32))
    }

    @Test
    fun `API 33 and above relies on system clipboard overlay`() {
        assertFalse(ClipboardFeedbackPolicy.shouldShowInAppConfirmation(33))
        assertFalse(ClipboardFeedbackPolicy.shouldShowInAppConfirmation(34))
        assertFalse(ClipboardFeedbackPolicy.shouldShowInAppConfirmation(37))
    }
}
