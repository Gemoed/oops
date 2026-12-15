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
package com.common.oops.core.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.Serializable
import org.junit.Before
import org.junit.Test

@Serializable
private data object FirstRoute : NavKey

@Serializable
private data object SecondRoute : NavKey

@Serializable
private data object DetailRoute : NavKey

class NavigatorTest {
    private lateinit var navigationState: NavigationState
    private lateinit var navigator: Navigator

    @Before
    fun setup() {
        navigationState = NavigationState(
            startKey = FirstRoute,
            topLevelStack = NavBackStack(FirstRoute),
            subStacks = mapOf(
                FirstRoute to NavBackStack(FirstRoute),
                SecondRoute to NavBackStack(SecondRoute),
            ),
        )
        navigator = Navigator(navigationState)
    }

    @Test
    fun testStartDestination() {
        assertThat(navigationState.currentKey).isEqualTo(FirstRoute)
        assertThat(navigationState.currentTopLevelKey).isEqualTo(FirstRoute)
    }

    @Test
    fun testNavigateToTopLevel() {
        navigator.navigate(SecondRoute)
        assertThat(navigationState.currentTopLevelKey).isEqualTo(SecondRoute)
        assertThat(navigationState.currentKey).isEqualTo(SecondRoute)
    }

    @Test
    fun testNavigateToSubRouteAndGoBack() {
        navigator.navigate(DetailRoute)
        assertThat(navigationState.currentKey).isEqualTo(DetailRoute)

        navigator.goBack()
        assertThat(navigationState.currentKey).isEqualTo(FirstRoute)
    }

    @Test
    fun testGoBackFromSecondTopLevelReturnsToStart() {
        navigator.navigate(SecondRoute)
        assertThat(navigationState.currentTopLevelKey).isEqualTo(SecondRoute)

        navigator.goBack()
        assertThat(navigationState.currentTopLevelKey).isEqualTo(FirstRoute)
        assertThat(navigationState.currentKey).isEqualTo(FirstRoute)
    }

    @Test(expected = IllegalStateException::class)
    fun testGoBackFromStartRouteThrows() {
        navigator.goBack()
    }

    @Test
    fun testGoToTopLevelClearsNestedSubStack() {
        navigator.navigate(DetailRoute)
        assertThat(navigationState.currentKey).isEqualTo(DetailRoute)

        navigator.navigate(FirstRoute)
        assertThat(navigationState.currentTopLevelKey).isEqualTo(FirstRoute)
        assertThat(navigationState.currentKey).isEqualTo(FirstRoute)
        assertThat(navigationState.currentSubStack).containsExactly(FirstRoute)
    }
}
