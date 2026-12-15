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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator

/**
 * Creates and remembers a [NavigationState] persisting across configuration changes and process death.
 */
@Composable
fun rememberNavigationState(
    startKey: NavKey,
    topLevelKeys: Set<NavKey>,
    deepLinkKey: NavKey? = null,
): NavigationState {
    val topLevelStack = rememberNavBackStack(startKey)
    val subStacks = topLevelKeys.associateWith { key ->
        if (key == startKey && deepLinkKey != null) {
            rememberNavBackStack(key, deepLinkKey)
        } else {
            rememberNavBackStack(key)
        }
    }

    return remember(startKey, topLevelKeys) {
        NavigationState(
            startKey = startKey,
            topLevelStack = topLevelStack,
            subStacks = subStacks,
        )
    }
}

/**
 * State holder managing top-level Navigation 3 stacks and nested feature sub-stacks.
 */
@Stable
class NavigationState(
    val startKey: NavKey,
    val topLevelStack: NavBackStack<NavKey>,
    val subStacks: Map<NavKey, NavBackStack<NavKey>>,
) {
    var currentTopLevelKey: NavKey by mutableStateOf(topLevelStack.last())
        internal set

    val topLevelKeys: Set<NavKey>
        get() = subStacks.keys

    val currentSubStack: NavBackStack<NavKey>
        get() = subStacks[currentTopLevelKey]
            ?: error("Sub stack for $currentTopLevelKey does not exist")

    val currentKey: NavKey by derivedStateOf { currentSubStack.last() }

    val stacksInUse: List<NavKey> by derivedStateOf {
        if (currentTopLevelKey == startKey) {
            listOf(startKey)
        } else {
            listOf(startKey, currentTopLevelKey)
        }
    }
}

/**
 * Converts [NavigationState] back stacks into decorated [NavEntry] items for `NavDisplay`.
 */
@Composable
fun NavigationState.toEntries(
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): SnapshotStateList<NavEntry<NavKey>> {
    val keyed = toKeyedEntries(entryProvider)
    return remember(keyed) {
        keyed.map { it.second }.toMutableStateList()
    }
}

/**
 * Converts [NavigationState] back stacks into decorated [NavEntry] items paired with their source [NavKey].
 */
@Composable
fun NavigationState.toKeyedEntries(
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): List<Pair<NavKey, NavEntry<NavKey>>> {
    val decoratedEntries = subStacks.mapValues { (_, stack) ->
        val decorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
            rememberViewModelStoreNavEntryDecorator(),
        )
        rememberDecoratedNavEntries(
            backStack = stack,
            entryDecorators = decorators,
            entryProvider = entryProvider,
        )
    }

    val snapshot by remember(this, decoratedEntries) {
        derivedStateOf {
            val activeStacks = stacksInUse
            val keys = activeStacks.flatMap { subStacks[it] ?: emptyList() }
            val entries = activeStacks.flatMap { decoratedEntries[it] ?: emptyList() }
            keys.zip(entries)
        }
    }
    return snapshot
}
