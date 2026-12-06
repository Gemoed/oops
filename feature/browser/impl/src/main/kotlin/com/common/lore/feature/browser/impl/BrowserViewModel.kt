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
import com.common.lore.core.data.repository.BangRepository
import com.common.lore.core.data.repository.BookmarkRepository
import com.common.lore.core.data.repository.ClipboardRepository
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.data.repository.RecentSearchRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.domain.CleanLinkUrlUseCase
import com.common.lore.core.domain.GetAddressBarSuggestionsUseCase
import com.common.lore.core.domain.GetPartitionedTabsUseCase
import com.common.lore.core.domain.ResolveNavigationInputUseCase
import com.common.lore.core.domain.SearchEngineCatalog
import com.common.lore.core.domain.extensions.InstallExtensionUseCase
import com.common.lore.core.domain.extensions.ObserveExtensionsOverviewUseCase
import com.common.lore.core.domain.extensions.ObservePageOptionsExtensionsUseCase
import com.common.lore.core.domain.extensions.PageOptionsExtensionsState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BookmarkItem
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.HistoryEntry
import com.common.lore.core.model.data.BangCatalogSnapshot
import com.common.lore.core.model.data.BangShortcut
import com.common.lore.core.model.data.Extension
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

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BrowserViewModel private constructor(
    val controller: BrowserController,
    private val resolveNavigationInput: ResolveNavigationInputUseCase,
    private val getPartitionedTabs: GetPartitionedTabsUseCase,
    private val getAddressBarSuggestions: GetAddressBarSuggestionsUseCase,
    private val bookmarkRepository: BookmarkRepository,
    private val historyRepository: HistoryRepository,
    private val recentSearchRepository: RecentSearchRepository,
    userDataRepository: UserDataRepository,
    private val clipboardRepository: ClipboardRepository?,
    private val observePageOptionsExtensions: ObservePageOptionsExtensionsUseCase?,
    private val observeExtensionsOverview: ObserveExtensionsOverviewUseCase?,
    private val installExtensionUseCase: InstallExtensionUseCase?,
    private val cleanLinkUrlUseCase: CleanLinkUrlUseCase,
    private val bangRepository: BangRepository?,
    @Suppress("UNUSED_PARAMETER") diMarker: Boolean,
) : ViewModel() {

    @Inject
    constructor(
        controller: BrowserController,
        resolveNavigationInput: ResolveNavigationInputUseCase,
        getPartitionedTabs: GetPartitionedTabsUseCase,
        getAddressBarSuggestions: GetAddressBarSuggestionsUseCase,
        bookmarkRepository: BookmarkRepository,
        historyRepository: HistoryRepository,
        recentSearchRepository: RecentSearchRepository,
        userDataRepository: UserDataRepository,
        clipboardRepository: ClipboardRepository,
        observePageOptionsExtensions: ObservePageOptionsExtensionsUseCase,
        observeExtensionsOverview: ObserveExtensionsOverviewUseCase,
        installExtensionUseCase: InstallExtensionUseCase,
        cleanLinkUrlUseCase: CleanLinkUrlUseCase,
        bangRepository: BangRepository,
    ) : this(
        controller = controller,
        resolveNavigationInput = resolveNavigationInput,
        getPartitionedTabs = getPartitionedTabs,
        getAddressBarSuggestions = getAddressBarSuggestions,
        bookmarkRepository = bookmarkRepository,
        historyRepository = historyRepository,
        recentSearchRepository = recentSearchRepository,
        userDataRepository = userDataRepository,
        clipboardRepository = clipboardRepository,
        observePageOptionsExtensions = observePageOptionsExtensions,
        observeExtensionsOverview = observeExtensionsOverview,
        installExtensionUseCase = installExtensionUseCase,
        cleanLinkUrlUseCase = cleanLinkUrlUseCase,
        bangRepository = bangRepository,
        diMarker = true,
    )

    constructor(
        controller: BrowserController,
        resolveNavigationInput: ResolveNavigationInputUseCase,
        getPartitionedTabs: GetPartitionedTabsUseCase,
        getAddressBarSuggestions: GetAddressBarSuggestionsUseCase,
        bookmarkRepository: BookmarkRepository,
        historyRepository: HistoryRepository,
        recentSearchRepository: RecentSearchRepository,
        userDataRepository: UserDataRepository,
        bangRepository: BangRepository? = null,
    ) : this(
        controller = controller,
        resolveNavigationInput = resolveNavigationInput,
        getPartitionedTabs = getPartitionedTabs,
        getAddressBarSuggestions = getAddressBarSuggestions,
        bookmarkRepository = bookmarkRepository,
        historyRepository = historyRepository,
        recentSearchRepository = recentSearchRepository,
        userDataRepository = userDataRepository,
        clipboardRepository = null,
        observePageOptionsExtensions = null,
        observeExtensionsOverview = null,
        installExtensionUseCase = null,
        cleanLinkUrlUseCase = CleanLinkUrlUseCase(),
        bangRepository = bangRepository,
        diMarker = false,
    )

    private val searchDraft = MutableStateFlow<SearchDraft?>(null)
    private val isPageOptionsOpen = MutableStateFlow(false)
    private var latestUserData = UserData()
    private var latestBangCatalog = bangRepository?.catalog?.value ?: BangCatalogSnapshot.EmptyDisabled
    private var coldLaunchHandled = false

    val activeProgressState: StateFlow<ActiveTabProgressState> = controller.activeProgressState
    val externalUriEvents: Flow<BrowserExternalUriEvent> = controller.externalUriEvents
    val userMessages: Flow<String> = controller.userMessages
    internal val siteSecurityCoordinator = SiteSecurityActionCoordinator(
        controller = controller,
        scope = viewModelScope,
        onDismissPageOptions = { isPageOptionsOpen.value = false },
    )
    internal val contextMenuCoordinator = ContextMenuActionCoordinator(
        controller = controller,
        clipboardRepository = clipboardRepository,
        cleanLinkUrlUseCase = cleanLinkUrlUseCase,
        scope = viewModelScope,
    )
    internal val translationCoordinator = TranslationActionCoordinator(
        controller = controller,
        onDismissPageOptions = { isPageOptionsOpen.value = false },
    )

    val pageOptionsExtensionsState: StateFlow<PageOptionsExtensionsState> = (
        observePageOptionsExtensions?.invoke(
            controller.activeNavigationState.map { it.isPrivate }.distinctUntilChanged(),
        ) ?: kotlinx.coroutines.flow.flowOf(PageOptionsExtensionsState())
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PageOptionsExtensionsState(),
    )

    fun onTriggerExtensionAction(extensionId: String, isPageAction: Boolean) {
        observePageOptionsExtensions?.triggerAction(extensionId, isPageAction)
    }

    fun onQuickInstallExtension(extension: Extension) {
        installExtensionUseCase?.fromCatalog(extension)
    }

    fun onEnsureExtensionCatalogLoaded() {
        val overview = observeExtensionsOverview ?: return
        viewModelScope.launch {
            overview.refreshCatalog(allowCache = true)
        }
    }

    private val isCurrentPageBookmarkedFlow = controller.activeNavigationState
        .map { it.url }
        .distinctUntilChanged()
        .flatMapLatest { url -> bookmarkRepository.isBookmarked(url) }
        .onStart { emit(false) }

    private val sheetSuggestionsFlow = buildSearchSuggestionsFlow(
        searchDraft = searchDraft,
        userDataRepository = userDataRepository,
        latestUserDataProvider = { latestUserData },
        getAddressBarSuggestions = getAddressBarSuggestions,
    )

    private val bangCatalogFlow: Flow<BangCatalogSnapshot> =
        bangRepository?.catalog ?: flowOf(BangCatalogSnapshot.EmptyDisabled)

    private val coreInputsFlow = combine(
        controller.activeNavigationState,
        controller.tabsState,
        controller.interactionRequest,
        userDataRepository.userData.onStart { emit(latestUserData) },
        bangCatalogFlow,
    ) { session, tabsSnapshot, interaction, userData, bangCatalog ->
        latestUserData = userData
        latestBangCatalog = bangCatalog
        BrowserCoreInputs(
            session = session,
            tabsSnapshot = tabsSnapshot,
            interaction = interaction,
            userData = userData,
            bangCatalog = bangCatalog,
        )
    }

    private val overlayInputsFlow = combine(
        sheetSuggestionsFlow,
        isPageOptionsOpen,
        isCurrentPageBookmarkedFlow,
    ) { (draft, suggestions), pageOptionsOpen, isBookmarked ->
        BrowserOverlayInputs(draft, pageOptionsOpen, isBookmarked, suggestions)
    }

    val uiState: StateFlow<BrowserUiState> = combine(
        coreInputsFlow,
        overlayInputsFlow,
    ) { core, overlay ->
        composeBrowserUiState(core, overlay, resolveNavigationInput, getPartitionedTabs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = mapToBrowserUiState(
            session = controller.activeNavigationState.value,
            tabsSnapshot = controller.tabsState.value,
            activeInteraction = controller.interactionRequest.value,
            userData = latestUserData,
            getPartitionedTabs = getPartitionedTabs,
        ),
    )

    fun prepareColdLaunchSearchSheetIfNeeded(shouldAutoOpen: Boolean) {
        if (coldLaunchHandled) return
        coldLaunchHandled = true
        if (shouldAutoOpen && searchDraft.value == null) {
            onOpenNewTabSearch()
        }
    }

    fun onOpenNewTabSearch() {
        val isPrivate = controller.activeNavigationState.value.isPrivate
        isPageOptionsOpen.value = false
        searchDraft.value = SearchDraft(
            target = SearchSheetTarget.NEW_TAB,
            query = "",
            isPrivate = isPrivate,
        )
        controller.prepareSpeculativeSession(isPrivate = isPrivate)
    }

    fun onEditCurrentUrl() {
        val session = controller.activeNavigationState.value
        isPageOptionsOpen.value = false
        searchDraft.value = SearchDraft(
            target = SearchSheetTarget.EDIT_CURRENT_TAB,
            query = resolveEditSeedQuery(session.url),
            isPrivate = session.isPrivate,
        )
    }

    fun onStartPageOptionsUrlEdit() {
        val session = controller.activeNavigationState.value
        searchDraft.value = SearchDraft(
            target = SearchSheetTarget.EDIT_CURRENT_TAB,
            query = resolveEditSeedQuery(session.url),
            isPrivate = session.isPrivate,
        )
    }

    private fun resolveEditSeedQuery(url: String): String {
        val parsed = SearchEngineCatalog.parseSearchUrl(
            url = url,
            searchEngineId = latestUserData.searchEngineId,
            customSearchUrl = latestUserData.customSearchEngineUrl,
        )
        return parsed?.query ?: url
    }

    fun onDismissSearchSheet() {
        searchDraft.value = null
        controller.clearSpeculativeSession()
    }

    fun onSearchQueryChanged(query: String) {
        val catalog = effectiveBangCatalog()
        val bangsEnabled = latestUserData.bangsEnabled
        searchDraft.update { current ->
            current?.let { applySearchQueryChange(it, query, bangsEnabled, catalog) }
        }
    }

    fun onClearSearchQuery() {
        searchDraft.update { current ->
            current?.copy(previousQuery = current.query, query = "", activeBang = null)
        }
    }

    fun onSelectBangSuggestion(shortcut: BangShortcut) {
        if (!latestUserData.bangsEnabled) return
        searchDraft.update { current ->
            current?.let { applyBangSelection(it, shortcut) }
        }
    }

    fun onClearActiveBang() {
        searchDraft.update { current ->
            current?.copy(activeBang = null)
        }
    }

    fun onToggleSearchPrivateMode() {
        var nextPrivate: Boolean? = null
        searchDraft.update { current ->
            if (current == null) {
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
        val trimmed = rawInput.trim()
        val catalog = effectiveBangCatalog()
        if (draft.activeBang == null &&
            latestUserData.bangsEnabled &&
            trimmed.startsWith('!') &&
            trimmed.length > 1 &&
            trimmed.none { it.isWhitespace() }
        ) {
            val trigger = trimmed.substring(1).lowercase()
            val standaloneBang = catalog.byTrigger[trigger]
            if (standaloneBang != null) {
                onSelectBangSuggestion(standaloneBang)
                return
            }
        }
        val (resolvedUrl, searchQuery) = resolveSearchSubmissionUrl(
            rawInput = rawInput,
            userData = latestUserData,
            resolveNavigationInput = resolveNavigationInput,
            activeBang = draft.activeBang,
            bangCatalog = catalog,
        ) ?: return
        navigateFromSheet(draft = draft, resolvedUrl = resolvedUrl)
        if (searchQuery != null) {
            val engineId = latestUserData.searchEngineId
            val engineFaviconUrl = SearchEngineCatalog.faviconUrlFor(
                searchEngineId = engineId,
                customSearchUrl = latestUserData.customSearchEngineUrl,
            )
            viewModelScope.launch {
                recentSearchRepository.recordSearch(
                    query = searchQuery,
                    isPrivate = draft.isPrivate,
                    searchEngineId = engineId,
                    faviconUrl = engineFaviconUrl,
                )
            }
        }
    }

    fun onSubmitVoiceQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val (resolvedUrl, searchQuery) = resolveSearchSubmissionUrl(
            rawInput = trimmed,
            userData = latestUserData,
            resolveNavigationInput = resolveNavigationInput,
            activeBang = null,
            bangCatalog = effectiveBangCatalog(),
        ) ?: return
        val isPrivate = controller.activeNavigationState.value.isPrivate
        controller.openUrlInActiveOrNewTab(resolvedUrl)
        if (searchQuery != null) {
            val engineId = latestUserData.searchEngineId
            val engineFaviconUrl = SearchEngineCatalog.faviconUrlFor(
                searchEngineId = engineId,
                customSearchUrl = latestUserData.customSearchEngineUrl,
            )
            viewModelScope.launch {
                recentSearchRepository.recordSearch(
                    query = searchQuery,
                    isPrivate = isPrivate,
                    searchEngineId = engineId,
                    faviconUrl = engineFaviconUrl,
                )
            }
        }
    }

    private fun effectiveBangCatalog(): BangCatalogSnapshot = if (latestUserData.bangsEnabled) {
        bangRepository?.catalog?.value ?: latestBangCatalog
    } else {
        BangCatalogSnapshot.EmptyDisabled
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

    fun onCopyCurrentUrl(): Boolean {
        val url = controller.activeNavigationState.value.url.trim()
        isPageOptionsOpen.value = false
        if (url.isEmpty()) return false
        viewModelScope.launch {
            clipboardRepository?.copyText("URL", url)
        }
        return true
    }

    fun onToggleDesktopMode() {
        val currentDesktop = controller.activeNavigationState.value.isDesktopMode
        isPageOptionsOpen.value = false
        controller.setDesktopMode(!currentDesktop)
    }

    fun onToggleBookmark() {
        val session = controller.activeNavigationState.value
        val url = session.url.trim()
        if (url.isEmpty()) return
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(
                url = url,
                title = session.title.ifBlank { url },
            )
        }
    }

    fun onZoomIn() {
        val current = controller.activeNavigationState.value.zoomLevel
        controller.setZoomPercent((current + ZOOM_STEP_PERCENT).coerceAtMost(MAX_ZOOM_PERCENT))
    }

    fun onZoomOut() {
        val current = controller.activeNavigationState.value.zoomLevel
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
        if (controller.activeProgressState.value.isLoading) {
            controller.stopLoading()
        } else {
            controller.reload()
        }
    }

    fun onRetryLoad() = controller.reload()
    fun onContinueToHttpSite() = controller.allowHttpsOnlyBypassAndReload()

    fun onSwitchToAdjacentTab(next: Boolean) {
        selectAdjacentTabId(
            snapshot = controller.tabsState.value,
            autoArchiveDuration = latestUserData.autoArchiveDuration,
            isPrivate = controller.activeNavigationState.value.isPrivate,
            next = next,
            getPartitionedTabs = getPartitionedTabs,
        )?.let(controller::selectTab)
    }

    fun onExitFullscreen() = controller.exitFullscreen()
    suspend fun processBackPressed(): Boolean = controller.processBackPressed()
    fun onDismissScriptAlert(requestId: String) = controller.dismissScriptPrompt(requestId)
    fun onConfirmScriptDialog(requestId: String, accepted: Boolean) = controller.confirmScriptDialog(requestId, accepted)
    fun onSubmitScriptPrompt(requestId: String, value: String?) = controller.submitScriptPrompt(requestId, value)
    fun onResolveFileUpload(requestId: String, uriStrings: List<String>) = controller.resolveFileUpload(requestId, uriStrings)
    fun onResolveOsPermission(requestId: String, grants: Map<String, Boolean>) = controller.resolveOsPermission(requestId, grants)
    fun onResolveSitePermission(requestId: String, allow: Boolean) = controller.resolveSitePermission(requestId, allow)
    fun onResolveDownload(requestId: String, confirmed: Boolean) = controller.resolveDownload(requestId, confirmed)
    fun dismissActiveInteraction() = controller.dismissActiveInteractionRequest()

    private fun navigateFromSheet(draft: SearchDraft, resolvedUrl: String) {
        searchDraft.value = null
        isPageOptionsOpen.value = false
        executeSearchDraftNavigation(
            controller = controller,
            draft = draft,
            resolvedUrl = resolvedUrl,
        )
    }
}
