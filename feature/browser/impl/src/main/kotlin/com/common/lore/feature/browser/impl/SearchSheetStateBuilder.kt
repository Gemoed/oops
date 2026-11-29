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
package com.common.lore.feature.browser.impl

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.AddressBarSuggestionsResult
import com.common.lore.core.domain.GetAddressBarSuggestionsUseCase
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.domain.ResolveNavigationInputUseCase
import com.common.lore.core.domain.SearchEngineCatalog
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.NavigationInput
import com.common.lore.core.model.data.UserData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import java.util.concurrent.atomic.AtomicReference

internal const val MIN_ZOOM_PERCENT = 30
internal const val MAX_ZOOM_PERCENT = 300
internal const val DEFAULT_ZOOM_PERCENT = 100
internal const val ZOOM_STEP_PERCENT = 10

internal data class BrowserCoreInputs(
    val session: ActiveTabNavigationState,
    val tabsSnapshot: BrowserTabsSnapshot,
    val interaction: BrowserInteractionRequest?,
    val userData: UserData,
)

internal data class BrowserOverlayInputs(
    val searchDraft: SearchDraft?,
    val isPageOptionsOpen: Boolean,
    val isBookmarked: Boolean,
    val suggestions: AddressBarSuggestionsResult,
)

internal fun composeBrowserUiState(
    core: BrowserCoreInputs,
    overlay: BrowserOverlayInputs,
    resolveNavigationInput: ResolveNavigationInputUseCase,
    getPartitionedTabs: GetPartitionedTabsUseCase,
): BrowserUiState.Active {
    val searchSheetState = overlay.searchDraft?.let { draft ->
        buildSearchSheetState(
            draft = draft,
            suggestions = overlay.suggestions,
            userData = core.userData,
            resolveNavigationInput = resolveNavigationInput,
        )
    }
    return mapToBrowserUiState(
        session = core.session,
        tabsSnapshot = core.tabsSnapshot,
        activeInteraction = core.interaction,
        userData = core.userData,
        getPartitionedTabs = getPartitionedTabs,
        isBookmarked = overlay.isBookmarked,
        searchSheet = searchSheetState,
        isPageOptionsOpen = overlay.isPageOptionsOpen,
    )
}

internal data class SearchDraft(
    val target: SearchSheetTarget,
    val query: String,
    val previousQuery: String = "",
    val isPrivate: Boolean,
)

internal fun buildSearchSheetState(
    draft: SearchDraft,
    suggestions: AddressBarSuggestionsResult,
    userData: UserData,
    resolveNavigationInput: ResolveNavigationInputUseCase,
): SearchSheetState {
    val trimmed = draft.query.trim()
    val dedupedHistory = suggestions.historyMatches.map { it.entry }
    val bookmarkMatches = if (trimmed.isEmpty() || !userData.searchBookmarks) {
        emptyList()
    } else {
        suggestions.bookmarkMatches
    }
    val directUrl = if (trimmed.isEmpty()) {
        null
    } else {
        (
            resolveNavigationInput(
                rawInput = draft.query,
                searchEngineId = userData.searchEngineId,
                customSearchUrl = userData.customSearchEngineUrl,
            ) as? NavigationInput.Url
            )?.normalizedUrl
    }
    return SearchSheetState(
        target = draft.target,
        query = draft.query,
        isPrivate = draft.isPrivate,
        canTogglePrivate = draft.target == SearchSheetTarget.NEW_TAB,
        recentSearches = suggestions.recentSearches,
        historyItems = dedupedHistory,
        bookmarkMatches = bookmarkMatches,
        clipboardLink = suggestions.clipboardLink,
        searchSuggestions = suggestions.searchSuggestions,
        urlAutocomplete = suggestions.urlAutocomplete,
        directNavigationUrl = directUrl,
        searchEngineName = userData.searchEngineId.displayName(),
        searchEngineFaviconUrl = SearchEngineCatalog.faviconUrlFor(
            searchEngineId = userData.searchEngineId,
            customSearchUrl = userData.customSearchEngineUrl,
        ),
    )
}

internal fun mapToBrowserUiState(
    session: ActiveTabNavigationState,
    tabsSnapshot: BrowserTabsSnapshot,
    activeInteraction: BrowserInteractionRequest?,
    userData: UserData,
    getPartitionedTabs: GetPartitionedTabsUseCase,
    isBookmarked: Boolean = false,
    searchSheet: SearchSheetState? = null,
    isPageOptionsOpen: Boolean = false,
): BrowserUiState.Active {
    val partitioned = getPartitionedTabs(
        snapshot = tabsSnapshot,
        autoArchiveDuration = userData.autoArchiveDuration,
    )
    val hasOpenTabs = partitioned.activeTabs.isNotEmpty() || partitioned.privateTabs.isNotEmpty()
    val currentModeTabs = if (session.isPrivate) partitioned.privateTabs else partitioned.activeTabs
    val tabPreviews = selectBottomBarPreviews(
        tabs = currentModeTabs,
        selectedTabId = partitioned.selectedTabId,
    )
    return BrowserUiState.Active(
        session = session,
        selectedTabId = tabsSnapshot.selectedTabId,
        activeInteraction = activeInteraction,
        hasOpenTabs = hasOpenTabs,
        activeTabCount = currentModeTabs.size,
        tabPreviews = tabPreviews,
        isCurrentPageBookmarked = isBookmarked,
        searchSheet = searchSheet,
        isPageOptionsOpen = isPageOptionsOpen,
        hasActivePage = hasOpenTabs && session.url.isNotBlank(),
        pullToRefreshEnabled = userData.pullToRefreshEnabled,
        scrollToHideToolbarEnabled = userData.scrollToHideToolbarEnabled,
        swipeAddressBarToSwitchTabsEnabled = userData.swipeAddressBarToSwitchTabsEnabled,
        openLinksInAppsMode = userData.openLinksInAppsMode,
    )
}

internal fun executeSearchDraftNavigation(
    controller: BrowserController,
    draft: SearchDraft,
    resolvedUrl: String,
) {
    when (draft.target) {
        SearchSheetTarget.NEW_TAB -> {
            controller.openNewTab(
                url = resolvedUrl,
                parentTabId = null,
                select = true,
                isPrivate = draft.isPrivate,
            )
        }

        SearchSheetTarget.EDIT_CURRENT_TAB -> {
            controller.clearSpeculativeSession()
            controller.openUrlInActiveOrNewTab(resolvedUrl)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun buildSearchSuggestionsFlow(
    searchDraft: Flow<SearchDraft?>,
    userDataRepository: UserDataRepository,
    latestUserDataProvider: () -> UserData,
    getAddressBarSuggestions: GetAddressBarSuggestionsUseCase,
): Flow<Pair<SearchDraft?, AddressBarSuggestionsResult>> {
    val retainedNonBlankSuggestions = AtomicReference(AddressBarSuggestionsResult())
    return combine(
        searchDraft,
        userDataRepository.userData.onStart { emit(latestUserDataProvider()) },
    ) { draft, userData ->
        draft to userData
    }.flatMapLatest { (draft, userData) ->
        when {
            draft == null -> {
                retainedNonBlankSuggestions.set(AddressBarSuggestionsResult())
                flowOf(null to AddressBarSuggestionsResult())
            }

            draft.query.isBlank() -> {
                retainedNonBlankSuggestions.set(AddressBarSuggestionsResult())
                getAddressBarSuggestions(
                    query = draft.query,
                    isPrivate = draft.isPrivate,
                    userData = userData,
                    previousQuery = draft.previousQuery,
                ).map { suggestions -> draft to suggestions }
            }

            else -> {
                val priorSuggestions = retainedNonBlankSuggestions.get()
                getAddressBarSuggestions(
                    query = draft.query,
                    isPrivate = draft.isPrivate,
                    userData = userData,
                    previousQuery = draft.previousQuery,
                    initialSearchSuggestions = priorSuggestions.searchSuggestions,
                )
                    .onEach { retainedNonBlankSuggestions.set(it) }
                    .map { suggestions -> draft to suggestions }
            }
        }
    }
}

internal fun resolveSearchSubmissionUrl(
    rawInput: String,
    userData: UserData,
    resolveNavigationInput: ResolveNavigationInputUseCase,
): Pair<String, String?>? {
    val resolved = resolveNavigationInput(
        rawInput = rawInput,
        searchEngineId = userData.searchEngineId,
        customSearchUrl = userData.customSearchEngineUrl,
    )
    return when (resolved) {
        is NavigationInput.Url -> resolved.normalizedUrl to null
        is NavigationInput.Search -> resolved.searchUrl to resolved.query
        NavigationInput.Empty -> null
    }
}
