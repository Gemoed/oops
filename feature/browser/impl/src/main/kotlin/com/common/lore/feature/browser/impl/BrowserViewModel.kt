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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.data.repository.BookmarkRepository
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.data.repository.RecentSearchRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.AddressBarSuggestionsResult
import com.common.lore.core.domain.GetAddressBarSuggestionsUseCase
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.domain.ResolveNavigationInputUseCase
import com.common.lore.core.domain.SearchEngineCatalog
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.browser.NavigationInput
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.model.browser.UrlAutocompleteResult
import com.common.lore.core.model.data.OpenLinksInAppsMode
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.model.data.UserData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SearchSheetTarget {
    NEW_TAB,
    EDIT_CURRENT_TAB,
}

data class SearchSheetState(
    val target: SearchSheetTarget = SearchSheetTarget.NEW_TAB,
    val query: String = "",
    val isPrivate: Boolean = false,
    val canTogglePrivate: Boolean = true,
    val recentSearches: List<AddressBarSuggestion.RecentSearch> = emptyList(),
    val historyItems: List<HistoryEntry> = emptyList(),
    val bookmarkMatches: List<BookmarkItem> = emptyList(),
    val clipboardLink: AddressBarSuggestion.ClipboardLink? = null,
    val searchSuggestions: List<AddressBarSuggestion.SearchSuggestion> = emptyList(),
    val urlAutocomplete: UrlAutocompleteResult? = null,
    val directNavigationUrl: String? = null,
    val searchEngineName: String = "Google",
    val searchEngineFaviconUrl: String = "https://www.google.com/favicon.ico",
)

sealed interface BrowserUiState {
    data class Active(
        val session: BrowserSessionState = BrowserSessionState(),
        val selectedTabId: String? = null,
        val activeInteraction: BrowserInteractionRequest? = null,
        val hasOpenTabs: Boolean = false,
        val activeTabCount: Int = 0,
        val tabPreviews: List<TabSummary> = emptyList(),
        val isCurrentPageBookmarked: Boolean = false,
        val searchSheet: SearchSheetState? = null,
        val isPageOptionsOpen: Boolean = false,
        val hasActivePage: Boolean = false,
        val pullToRefreshEnabled: Boolean = true,
        val scrollToHideToolbarEnabled: Boolean = true,
        val swipeAddressBarToSwitchTabsEnabled: Boolean = true,
        val openLinksInAppsMode: OpenLinksInAppsMode = OpenLinksInAppsMode.ASK_BEFORE_OPENING,
    ) : BrowserUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BrowserViewModel @Inject constructor(
    val controller: BrowserController,
    private val resolveNavigationInput: ResolveNavigationInputUseCase,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
    private val getAddressBarSuggestions: GetAddressBarSuggestionsUseCase,
    private val bookmarkRepository: BookmarkRepository,
    private val historyRepository: HistoryRepository,
    private val recentSearchRepository: RecentSearchRepository,
    userDataRepository: UserDataRepository,
) : ViewModel() {

    private data class SearchDraft(
        val target: SearchSheetTarget,
        val query: String,
        val isPrivate: Boolean,
    )

    private data class BrowserCoreInputs(
        val session: BrowserSessionState,
        val tabsSnapshot: BrowserTabsSnapshot,
        val interaction: BrowserInteractionRequest?,
        val userData: UserData,
    )

    private data class BrowserOverlayInputs(
        val searchDraft: SearchDraft?,
        val isPageOptionsOpen: Boolean,
        val isBookmarked: Boolean,
        val suggestions: AddressBarSuggestionsResult,
        val bookmarks: List<BookmarkItem>,
    )

    private val searchDraft = MutableStateFlow<SearchDraft?>(null)
    private val isPageOptionsOpen = MutableStateFlow(false)
    private var latestUserData = UserData()
    private var coldLaunchHandled = false

    val externalUriEvents: Flow<BrowserExternalUriEvent> = controller.externalUriEvents
    val userMessages: Flow<String> = controller.userMessages

    private val isCurrentPageBookmarkedFlow = controller.sessionState
        .map { it.currentUrl }
        .distinctUntilChanged()
        .flatMapLatest { url -> bookmarkRepository.isBookmarked(url) }
        .onStart { emit(false) }

    private val sheetSuggestionsFlow: Flow<Pair<SearchDraft?, AddressBarSuggestionsResult>> = combine(
        searchDraft,
        userDataRepository.userData.onStart { emit(latestUserData) },
    ) { draft, userData ->
        draft to userData
    }.flatMapLatest { (draft, userData) ->
        if (draft == null) {
            flowOf(null to AddressBarSuggestionsResult())
        } else {
            getAddressBarSuggestions(
                query = draft.query,
                isPrivate = draft.isPrivate,
                userData = userData,
            )
                .map { suggestions -> draft to suggestions }
                .onStart { emit(draft to AddressBarSuggestionsResult()) }
        }
    }

    private val coreInputsFlow = combine(
        controller.sessionState,
        controller.tabsState,
        controller.interactionRequest,
        userDataRepository.userData.onStart { emit(latestUserData) },
    ) { session, tabsSnapshot, interaction, userData ->
        latestUserData = userData
        BrowserCoreInputs(session, tabsSnapshot, interaction, userData)
    }

    private val overlayInputsFlow = combine(
        sheetSuggestionsFlow,
        isPageOptionsOpen,
        isCurrentPageBookmarkedFlow,
        bookmarkRepository.observeBookmarks().onStart { emit(emptyList()) },
    ) { (draft, suggestions), pageOptionsOpen, isBookmarked, bookmarks ->
        BrowserOverlayInputs(draft, pageOptionsOpen, isBookmarked, suggestions, bookmarks)
    }

    val uiState: StateFlow<BrowserUiState> = combine(
        coreInputsFlow,
        overlayInputsFlow,
    ) { core, overlay ->
        val partitioned = getPartitionedTabs(
            snapshot = core.tabsSnapshot,
            autoArchiveDuration = core.userData.autoArchiveDuration,
        )
        val hasOpenTabs = partitioned.activeTabs.isNotEmpty() || partitioned.privateTabs.isNotEmpty()
        val currentModeTabs = if (core.session.isPrivate) {
            partitioned.privateTabs
        } else {
            partitioned.activeTabs
        }
        val tabCount = currentModeTabs.size
        val tabPreviews = selectBottomBarPreviews(
            tabs = currentModeTabs,
            selectedTabId = partitioned.selectedTabId,
        )
        val searchSheetState = overlay.searchDraft?.let { draft ->
            buildSearchSheetState(
                draft = draft,
                suggestions = overlay.suggestions,
                bookmarks = overlay.bookmarks,
                userData = core.userData,
            )
        }
        BrowserUiState.Active(
            session = core.session,
            selectedTabId = core.tabsSnapshot.selectedTabId,
            activeInteraction = core.interaction,
            hasOpenTabs = hasOpenTabs,
            activeTabCount = tabCount,
            tabPreviews = tabPreviews,
            isCurrentPageBookmarked = overlay.isBookmarked,
            searchSheet = searchSheetState,
            isPageOptionsOpen = overlay.isPageOptionsOpen,
            hasActivePage = hasOpenTabs && core.session.currentUrl.isNotBlank(),
            pullToRefreshEnabled = core.userData.pullToRefreshEnabled,
            scrollToHideToolbarEnabled = core.userData.scrollToHideToolbarEnabled,
            swipeAddressBarToSwitchTabsEnabled = core.userData.swipeAddressBarToSwitchTabsEnabled,
            openLinksInAppsMode = core.userData.openLinksInAppsMode,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = initialActiveStateFromController(),
    )

    private fun initialActiveStateFromController(): BrowserUiState.Active {
        val tabsSnapshot = controller.tabsState.value
        val session = controller.sessionState.value
        val userData = latestUserData
        val partitioned = getPartitionedTabs(
            snapshot = tabsSnapshot,
            autoArchiveDuration = userData.autoArchiveDuration,
        )
        val hasOpenTabs = partitioned.activeTabs.isNotEmpty() || partitioned.privateTabs.isNotEmpty()
        val currentModeTabs = if (session.isPrivate) {
            partitioned.privateTabs
        } else {
            partitioned.activeTabs
        }
        val tabPreviews = selectBottomBarPreviews(
            tabs = currentModeTabs,
            selectedTabId = partitioned.selectedTabId,
        )
        return BrowserUiState.Active(
            session = session,
            selectedTabId = tabsSnapshot.selectedTabId,
            activeInteraction = controller.interactionRequest.value,
            hasOpenTabs = hasOpenTabs,
            activeTabCount = currentModeTabs.size,
            tabPreviews = tabPreviews,
            hasActivePage = hasOpenTabs && session.currentUrl.isNotBlank(),
            pullToRefreshEnabled = userData.pullToRefreshEnabled,
            scrollToHideToolbarEnabled = userData.scrollToHideToolbarEnabled,
            swipeAddressBarToSwitchTabsEnabled = userData.swipeAddressBarToSwitchTabsEnabled,
            openLinksInAppsMode = userData.openLinksInAppsMode,
        )
    }

    fun prepareColdLaunchSearchSheetIfNeeded(shouldAutoOpen: Boolean) {
        if (coldLaunchHandled) return
        coldLaunchHandled = true
        if (shouldAutoOpen && searchDraft.value == null) {
            onOpenNewTabSearch()
        }
    }

    fun onOpenNewTabSearch() {
        val isPrivate = controller.sessionState.value.isPrivate
        isPageOptionsOpen.value = false
        searchDraft.value = SearchDraft(
            target = SearchSheetTarget.NEW_TAB,
            query = "",
            isPrivate = isPrivate,
        )
        controller.prepareSpeculativeSession(isPrivate = isPrivate)
    }

    fun onEditCurrentUrl() {
        val session = controller.sessionState.value
        isPageOptionsOpen.value = false
        searchDraft.value = SearchDraft(
            target = SearchSheetTarget.EDIT_CURRENT_TAB,
            query = session.currentUrl,
            isPrivate = session.isPrivate,
        )
    }

    fun onStartPageOptionsUrlEdit() {
        val session = controller.sessionState.value
        searchDraft.value = SearchDraft(
            target = SearchSheetTarget.EDIT_CURRENT_TAB,
            query = session.currentUrl,
            isPrivate = session.isPrivate,
        )
    }

    fun onDismissSearchSheet() {
        searchDraft.value = null
        controller.clearSpeculativeSession()
    }

    fun onSearchQueryChanged(query: String) {
        searchDraft.update { current ->
            current?.copy(query = query)
        }
    }

    fun onClearSearchQuery() {
        searchDraft.update { current ->
            current?.copy(query = "")
        }
    }

    fun onToggleSearchPrivateMode() {
        var nextPrivate: Boolean? = null
        searchDraft.update { current ->
            if (current == null || current.target != SearchSheetTarget.NEW_TAB) {
                current
            } else {
                val toggled = !current.isPrivate
                nextPrivate = toggled
                current.copy(isPrivate = toggled)
            }
        }
        nextPrivate?.let { isPrivate ->
            controller.prepareSpeculativeSession(isPrivate = isPrivate)
        }
    }

    fun onSubmitSearchInput(rawInput: String = searchDraft.value?.query.orEmpty()) {
        val draft = searchDraft.value ?: return
        val resolved = resolveNavigationInput(
            rawInput = rawInput,
            searchEngineId = latestUserData.searchEngineId,
            customSearchUrl = latestUserData.customSearchEngineUrl,
        )
        val resolvedUrl = when (resolved) {
            is NavigationInput.Url -> resolved.normalizedUrl
            is NavigationInput.Search -> resolved.searchUrl
            NavigationInput.Empty -> return
        }
        navigateFromSheet(draft = draft, resolvedUrl = resolvedUrl)
        if (resolved is NavigationInput.Search) {
            viewModelScope.launch {
                recentSearchRepository.recordSearch(
                    query = resolved.query,
                    isPrivate = draft.isPrivate,
                )
            }
        }
    }

    fun onSelectSearchSuggestion(query: String) {
        onSubmitSearchInput(query)
    }

    fun onDeleteRecentSearch(query: String) {
        viewModelScope.launch {
            recentSearchRepository.deleteRecentSearch(query)
        }
    }

    fun onOpenHistoryItemFromSheet(entry: HistoryEntry) {
        val draft = searchDraft.value ?: return
        navigateFromSheet(draft = draft, resolvedUrl = entry.url)
    }

    fun onOpenBookmarkFromSheet(bookmark: BookmarkItem) {
        val draft = searchDraft.value ?: return
        navigateFromSheet(draft = draft, resolvedUrl = bookmark.url)
    }

    fun onOpenClipboardLink(url: String) {
        val draft = searchDraft.value ?: return
        navigateFromSheet(draft = draft, resolvedUrl = url)
    }

    fun onDeleteHistoryItemFromSheet(entry: HistoryEntry) {
        viewModelScope.launch {
            historyRepository.deleteEntry(entry.id)
        }
    }

    fun onOpenPageOptions() {
        if (searchDraft.value != null) {
            controller.clearSpeculativeSession()
        }
        searchDraft.value = null
        isPageOptionsOpen.value = true
    }

    fun onDismissPageOptions() {
        isPageOptionsOpen.value = false
        if (searchDraft.value != null) {
            controller.clearSpeculativeSession()
        }
        searchDraft.value = null
    }

    fun onToggleDesktopMode() {
        val currentDesktop = controller.sessionState.value.isDesktopMode
        isPageOptionsOpen.value = false
        controller.setDesktopMode(!currentDesktop)
    }

    fun onToggleBookmark() {
        val session = controller.sessionState.value
        val url = session.currentUrl.trim()
        if (url.isEmpty()) return
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(
                url = url,
                title = session.title.ifBlank { url },
            )
        }
    }

    fun onZoomIn() {
        val current = controller.sessionState.value.zoomPercent
        controller.setZoomPercent((current + ZOOM_STEP_PERCENT).coerceAtMost(MAX_ZOOM_PERCENT))
    }

    fun onZoomOut() {
        val current = controller.sessionState.value.zoomPercent
        controller.setZoomPercent((current - ZOOM_STEP_PERCENT).coerceAtLeast(MIN_ZOOM_PERCENT))
    }

    fun onResetZoom() {
        controller.setZoomPercent(DEFAULT_ZOOM_PERCENT)
    }

    fun onNewPrivateTab() {
        isPageOptionsOpen.value = false
        controller.openNewTab(url = null, parentTabId = null, select = true, isPrivate = true)
    }

    fun onStartFindInPage() {
        isPageOptionsOpen.value = false
        controller.startFindInPage()
    }

    fun onFindInPageQueryChanged(query: String) {
        controller.findInPage(query)
    }

    fun onFindNextInPage(forward: Boolean) {
        controller.findNextInPage(forward)
    }

    fun onClearFindInPage() {
        controller.clearFindInPage()
    }

    fun onOpenTabsRequested() {
        if (searchDraft.value != null) {
            controller.clearSpeculativeSession()
        }
        searchDraft.value = null
        isPageOptionsOpen.value = false
        controller.captureActiveThumbnail()
    }

    suspend fun prepareTabsTransition() {
        if (searchDraft.value != null) {
            controller.clearSpeculativeSession()
        }
        searchDraft.value = null
        isPageOptionsOpen.value = false
        controller.captureActiveThumbnailBeforeTransition()
    }

    fun onGoBack() {
        isPageOptionsOpen.value = false
        controller.goBack()
    }

    fun onGoForward() {
        isPageOptionsOpen.value = false
        controller.goForward()
    }

    fun onReloadOrStop() {
        isPageOptionsOpen.value = false
        if (controller.sessionState.value.isLoading) {
            controller.stopLoading()
        } else {
            controller.reload()
        }
    }

    fun onRetryLoad() {
        controller.reload()
    }

    fun onContinueToHttpSite() {
        controller.allowHttpsOnlyBypassAndReload()
    }

    fun onSwitchToAdjacentTab(next: Boolean) {
        val snapshot = controller.tabsState.value
        val partitioned = getPartitionedTabs(
            snapshot = snapshot,
            autoArchiveDuration = latestUserData.autoArchiveDuration,
        )
        val isPrivate = controller.sessionState.value.isPrivate
        val tabs = if (isPrivate) partitioned.privateTabs else partitioned.activeTabs
        if (tabs.size <= 1) return
        val currentIndex = tabs.indexOfFirst { it.id == partitioned.selectedTabId }
        if (currentIndex < 0) return
        val targetIndex = if (next) {
            (currentIndex + 1) % tabs.size
        } else {
            (currentIndex - 1 + tabs.size) % tabs.size
        }
        controller.selectTab(tabs[targetIndex].id)
    }

    fun onExitFullscreen() {
        controller.exitFullscreen()
    }

    suspend fun processBackPressed(): Boolean = controller.processBackPressed()

    fun onDismissScriptAlert(requestId: String) {
        controller.dismissScriptPrompt(requestId)
    }

    fun onConfirmScriptDialog(requestId: String, accepted: Boolean) {
        controller.confirmScriptDialog(requestId, accepted)
    }

    fun onSubmitScriptPrompt(requestId: String, value: String?) {
        controller.submitScriptPrompt(requestId, value)
    }

    fun onResolveFileUpload(requestId: String, uriStrings: List<String>) {
        controller.resolveFileUpload(requestId, uriStrings)
    }

    fun onResolveOsPermission(requestId: String, grants: Map<String, Boolean>) {
        controller.resolveOsPermission(requestId, grants)
    }

    fun onResolveSitePermission(requestId: String, allow: Boolean) {
        controller.resolveSitePermission(requestId, allow)
    }

    fun onResolveDownload(requestId: String, confirmed: Boolean) {
        controller.resolveDownload(requestId, confirmed)
    }

    fun dismissActiveInteraction() {
        val request = controller.interactionRequest.value ?: return
        when (request) {
            is BrowserInteractionRequest.ScriptAlert ->
                controller.dismissScriptPrompt(request.requestId)

            is BrowserInteractionRequest.ScriptConfirm ->
                controller.confirmScriptDialog(request.requestId, accepted = false)

            is BrowserInteractionRequest.ScriptPrompt ->
                controller.submitScriptPrompt(request.requestId, value = null)

            is BrowserInteractionRequest.FileUpload ->
                controller.resolveFileUpload(request.requestId, uriStrings = emptyList())

            is BrowserInteractionRequest.OsPermission ->
                controller.resolveOsPermission(request.requestId, grants = emptyMap())

            is BrowserInteractionRequest.SitePermission ->
                controller.resolveSitePermission(request.requestId, allow = false)

            is BrowserInteractionRequest.DownloadConfirmation ->
                controller.resolveDownload(request.requestId, confirmed = false)
        }
    }

    private fun navigateFromSheet(draft: SearchDraft, resolvedUrl: String) {
        searchDraft.value = null
        isPageOptionsOpen.value = false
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

    private fun buildSearchSheetState(
        draft: SearchDraft,
        suggestions: AddressBarSuggestionsResult,
        bookmarks: List<BookmarkItem>,
        userData: UserData,
    ): SearchSheetState {
        val trimmed = draft.query.trim()
        val dedupedHistory = suggestions.historyMatches.map { it.entry }
        val bookmarkMatches = if (trimmed.isEmpty() || !userData.searchBookmarks) {
            emptyList()
        } else {
            suggestions.bookmarkMatches.ifEmpty {
                val lowered = trimmed.lowercase()
                bookmarks.filter {
                    it.title.lowercase().contains(lowered) ||
                        it.url.lowercase().contains(lowered)
                }
            }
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

    private fun selectBottomBarPreviews(
        tabs: List<TabSummary>,
        selectedTabId: String?,
    ): List<TabSummary> {
        if (tabs.isEmpty()) return emptyList()
        if (tabs.size == 1) return listOf(tabs.first())
        val front = tabs.firstOrNull { it.id == selectedTabId } ?: tabs.last()
        val back = tabs
            .asSequence()
            .filterNot { it.id == front.id }
            .maxByOrNull { it.lastAccessedAtEpochMs }
        return listOfNotNull(back, front)
    }

    private fun SearchEngineId.displayName(): String = when (this) {
        SearchEngineId.GOOGLE -> "Google"
        SearchEngineId.DUCKDUCKGO -> "DuckDuckGo"
        SearchEngineId.KAGI -> "Kagi"
        SearchEngineId.BRAVE -> "Brave"
        SearchEngineId.PERPLEXITY -> "Perplexity"
        SearchEngineId.CUSTOM -> "Custom"
    }

    private companion object {
        const val MIN_ZOOM_PERCENT = 30
        const val MAX_ZOOM_PERCENT = 300
        const val DEFAULT_ZOOM_PERCENT = 100
        const val ZOOM_STEP_PERCENT = 10
    }
}
