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
package com.common.oops.feature.tabs.api

import androidx.navigation3.runtime.NavKey
import com.common.oops.core.navigation.Navigator
import kotlinx.serialization.Serializable

/**
 * Navigation 3 destination key for the multi-tab switcher sheet.
 */
@Serializable
data object TabsNavKey : NavKey

/**
 * Navigation 3 destination key for the relocated archived tabs manager screen.
 */
@Serializable
data object ArchivedTabsNavKey : NavKey

/**
 * Navigates to the multi-tab switcher destination.
 */
fun Navigator.navigateToTabs() = navigate(TabsNavKey)

/**
 * Navigates to the archived tabs manager destination.
 */
fun Navigator.navigateToArchivedTabs() = navigate(ArchivedTabsNavKey)
