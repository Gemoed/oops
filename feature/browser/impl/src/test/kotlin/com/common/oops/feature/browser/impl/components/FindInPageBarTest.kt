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
package com.common.oops.feature.browser.impl.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.model.browser.FindInPageState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FindInPageBarTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun clearingQueryPropagatesEmptyString() {
        val queries = mutableListOf<String>()
        composeRule.setContent {
            var state by remember {
                mutableStateOf(
                    FindInPageState(isActive = true, query = "", totalMatches = 0),
                )
            }
            OopsTheme {
                FindInPageBar(
                    state = state,
                    onQueryChanged = {
                        queries += it
                        state = state.copy(query = it)
                    },
                    onFindPrevious = {},
                    onFindNext = {},
                    onClose = {},
                )
            }
        }

        val field = composeRule.onNode(hasSetTextAction())
        field.performTextInput("e")
        composeRule.waitForIdle()
        field.performTextClearance()
        composeRule.waitForIdle()

        assertEquals(listOf("e", ""), queries)
    }
}
