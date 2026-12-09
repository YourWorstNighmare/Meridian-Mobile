package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.browser.GeckoEnginePool
import com.example.browser.GeckoEventCallbacks
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserRepository
import com.example.data.local.CustomRuleEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.MeridianDatabase
import com.example.data.local.SettingsRepository
import com.example.data.model.ActiveOverlay
import com.example.data.model.BlockedRequestLog
import com.example.data.model.BrowserSettings
import com.example.data.model.BrowserTab
import com.example.data.model.ContextMenuTarget
import com.example.data.model.MeridianThemeMode
import com.example.data.model.ReaderArticle
import com.example.data.model.RuleAction
import com.example.data.model.SearchEngine
import com.example.data.model.SecurityState
import com.example.data.model.SyncPreferences
import com.example.data.model.ToolbarPosition
import com.example.data.remote.BrowserSyncRepository
import com.example.privacy.PrivacyEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession

data class FindInPageState(
    val isActive: Boolean = false,
    val query: String = "",
    val activeIndex: Int = 0,
    val totalMatches: Int = 0,
)

data class FileChooserRequest(
    val prompt: GeckoSession.PromptDelegate.FilePrompt,
    val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>,
    val acceptTypes: Array<String>,
    val allowMultiple: Boolean,
)

data class BrowserUiState(
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String = "",
    val settings: BrowserSettings = BrowserSettings(),
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val downloads: List<DownloadEntity> = emptyList(),
    val customRules: List<CustomRuleEntity> = emptyList(),
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val findInPage: FindInPageState = FindInPageState(),
    val omniboxText: String = "",
    val isOmniboxFocused: Boolean = false,
    val statusNotice: String? = null,
    val contextMenuTarget: ContextMenuTarget? = null,
    val readerArticle: ReaderArticle? = null,
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    val settingsRepo = SettingsRepository(application)
    val browserRepo = BrowserRepository(MeridianDatabase.getInstance(application))
    val syncRepo = BrowserSyncRepository(application)

    private val initialTabId = UUID.randomUUID().toString()
    private val _tabs = MutableStateFlow(
        listOf(BrowserTab(id = initialTabId, title = "New Tab", isHomePage = true)),
    )
    private val _activeTabId = MutableStateFlow(initialTabId)
    private val _activeOverlay = MutableStateFlow(ActiveOverlay.NONE)
    private val _findInPage = MutableStateFlow(FindInPageState())
    private val _omniboxText = MutableStateFlow("")
    private val _isOmniboxFocused = MutableStateFlow(false)
    private val _statusNotice = MutableStateFlow<String?>(null)
    private val _contextMenuTarget = MutableStateFlow<ContextMenuTarget?>(null)
    private val _readerArticle = MutableStateFlow<ReaderArticle?>(null)

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _pendingFileChooser = MutableStateFlow<FileChooserRequest?>(null)
    val pendingFileChooser: StateFlow<FileChooserRequest?> = _pendingFileChooser.asStateFlow()

    private var tabsSyncJob: Job? = null

    private val syncPrefsFlow: StateFlow<SyncPreferences> = settingsRepo.syncPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SyncPreferences())

    private val callbacks = object : GeckoEventCallbacks {
        override fun onPageStarted(tabId: String, url: String) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(
                        url = url,
                        isHomePage = false,
                        isLoading = true,
                        progress = 12,
                        securityState = GeckoEnginePool.resolveSecurityState(url),
                        blockedRequests = emptyList(),
                        lastError = null,
                    )
                }
                if (_activeTabId.value == tabId && !_isOmniboxFocused.value) {
                    _omniboxText.value = url
                }
            }
        }

        override fun onPageStopped(tabId: String, url: String, success: Boolean) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(
                        url = url,
                        isHomePage = false,
                        isLoading = false,
                        progress = 100,
                        securityState = GeckoEnginePool.resolveSecurityState(url),
                    )
                }
                if (_activeTabId.value == tabId && !_isOmniboxFocused.value) {
                    _omniboxText.value = url
                }
                scheduleTabsSync()
            }
        }

        override fun onLocationChanged(tabId: String, url: String) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(
                        url = url,
                        isHomePage = false,
                        securityState = GeckoEnginePool.resolveSecurityState(url),
                    )
                }
                if (_activeTabId.value == tabId && !_isOmniboxFocused.value) {
                    _omniboxText.value = url
                }
                scheduleTabsSync()
            }
        }

        override fun onNavigationCapabilities(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(canGoBack = canGoBack, canGoForward = canGoForward)
                }
            }
        }

        override fun onSecurityChanged(
            tabId: String,
            isSecure: Boolean,
            issuer: String?,
            subject: String?,
            validUntil: String?,
        ) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    val resolved = when {
                        tab.url.isBlank() -> SecurityState.HOME
                        isSecure -> SecurityState.SECURE_HTTPS
                        else -> GeckoEnginePool.resolveSecurityState(tab.url)
                    }
                    tab.copy(
                        securityState = resolved,
                        sslIssuer = issuer,
                        sslSubject = subject,
                        sslValidUntil = validUntil,
                    )
                }
            }
        }

        override fun onProgressChanged(tabId: String, progress: Int) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(
                        progress = progress,
                        isLoading = progress in 1..99,
                    )
                }
            }
        }

        override fun onTitleReceived(tabId: String, title: String) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    if (tab.isHomePage) tab else tab.copy(title = title)
                }
            }
        }

        override fun onTrackerBlocked(tabId: String, log: BlockedRequestLog) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    val nextList = (tab.blockedRequests + log).takeLast(120)
                    tab.copy(blockedRequests = nextList)
                }
            }
        }

        override fun onUrlStripped(tabId: String, strippedCount: Int) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(strippedParamCount = tab.strippedParamCount + strippedCount)
                }
                _statusNotice.value = "Stripped $strippedCount tracking parameter${if (strippedCount > 1) "s" else ""}"
            }
        }

        override fun onNavigationError(tabId: String, description: String) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(isLoading = false, progress = 0, lastError = description)
                }
            }
        }

        override fun onRendererCrashed(tabId: String, didCrash: Boolean) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                updateTab(tabId) { tab ->
                    tab.copy(
                        isLoading = false,
                        progress = 0,
                        rendererEpoch = tab.rendererEpoch + 1,
                        lastError = if (didCrash) {
                            "Gecko content process terminated unexpectedly. Tap Retry to reload this page."
                        } else {
                            "Gecko content process was reclaimed by Android. Tap Retry to restore this page."
                        },
                    )
                }
            }
        }

        override fun onHistoryVisit(tabId: String, title: String, url: String) {
            viewModelScope.launch {
                browserRepo.recordHistory(title, url)
                val syncPrefs = syncPrefsFlow.value
                if (Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncHistory) {
                    syncRepo.pushHistoryItem(title, url, System.currentTimeMillis())
                }
            }
        }

        override fun onFindMatchesUpdated(tabId: String, activeIndex: Int, totalCount: Int) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                if (_activeTabId.value == tabId) {
                    _findInPage.update { it.copy(activeIndex = activeIndex, totalMatches = totalCount) }
                }
            }
        }

        override fun onDownloadStarted(
            systemDownloadId: Long,
            fileName: String,
            url: String,
            mimeType: String,
            contentLength: Long,
            isPrivate: Boolean,
        ) {
            viewModelScope.launch {
                if (!isPrivate) {
                    browserRepo.recordDownload(
                        systemDownloadId = systemDownloadId,
                        fileName = fileName,
                        url = url,
                        mimeType = mimeType,
                        contentLength = contentLength,
                    )
                }
                _statusNotice.value = "Downloading $fileName"
            }
        }

        override fun onContextMenuRequested(target: ContextMenuTarget) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                _contextMenuTarget.value = target
            }
        }

        override fun onFilePromptRequested(
            prompt: GeckoSession.PromptDelegate.FilePrompt,
            result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>,
            acceptTypes: Array<String>,
            allowMultiple: Boolean,
        ) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                _pendingFileChooser.value?.let { previous ->
                    previous.result.complete(previous.prompt.dismiss())
                }
                _pendingFileChooser.value = FileChooserRequest(prompt, result, acceptTypes, allowMultiple)
            }
        }

        override fun onFullscreenChanged(isFullscreen: Boolean) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                _isFullscreen.value = isFullscreen
            }
        }

        override fun onBlockedSitePermission(permissionLabel: String) {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                _statusNotice.value = "Blocked site request for $permissionLabel"
            }
        }
    }

    private val geckoPool = GeckoEnginePool(application.applicationContext, callbacks)

    val settingsFlow: StateFlow<BrowserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())

    private val bookmarksFlow = browserRepo.bookmarks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val historyFlow = browserRepo.history
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val downloadsFlow = browserRepo.downloads
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val customRulesFlow = browserRepo.customRules
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val coreBrowserFlow = combine(
        _tabs,
        _activeTabId,
        settingsFlow,
        bookmarksFlow,
        historyFlow,
    ) { tabs, activeId, settings, bookmarks, history ->
        CoreState(tabs, activeId, settings, bookmarks, history)
    }

    private val libraryFlow = combine(
        downloadsFlow,
        customRulesFlow,
        _activeOverlay,
        _findInPage,
        _omniboxText,
    ) { downloads, rules, overlay, find, omnibox ->
        LibraryOverlayState(downloads, rules, overlay, find, omnibox)
    }

    private val transientFlow = combine(
        _isOmniboxFocused,
        _statusNotice,
        _contextMenuTarget,
        _readerArticle,
    ) { focused, notice, ctx, reader ->
        TransientState(focused, notice, ctx, reader)
    }

    val uiState: StateFlow<BrowserUiState> = combine(
        coreBrowserFlow,
        libraryFlow,
        transientFlow,
    ) { core, lib, transient ->
        BrowserUiState(
            tabs = core.tabs,
            activeTabId = core.activeTabId,
            settings = core.settings,
            bookmarks = core.bookmarks,
            history = core.history,
            downloads = lib.downloads,
            customRules = lib.customRules,
            activeOverlay = lib.activeOverlay,
            findInPage = lib.findInPage,
            omniboxText = lib.omniboxText,
            isOmniboxFocused = transient.isOmniboxFocused,
            statusNotice = transient.statusNotice,
            contextMenuTarget = transient.contextMenuTarget,
            readerArticle = transient.readerArticle,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = BrowserUiState(tabs = _tabs.value, activeTabId = initialTabId),
    )

    private data class CoreState(
        val tabs: List<BrowserTab>,
        val activeTabId: String,
        val settings: BrowserSettings,
        val bookmarks: List<BookmarkEntity>,
        val history: List<HistoryEntity>,
    )

    private data class LibraryOverlayState(
        val downloads: List<DownloadEntity>,
        val customRules: List<CustomRuleEntity>,
        val activeOverlay: ActiveOverlay,
        val findInPage: FindInPageState,
        val omniboxText: String,
    )

    private data class TransientState(
        val isOmniboxFocused: Boolean,
        val statusNotice: String?,
        val contextMenuTarget: ContextMenuTarget?,
        val readerArticle: ReaderArticle?,
    )

    init {
        viewModelScope.launch {
            browserRepo.seedDefaultBookmarksIfEmpty()
        }
        viewModelScope.launch {
            settingsFlow.collect { settings ->
                geckoPool.currentSettings = settings
                _tabs.value.forEach { tab ->
                    if (!tab.isHomePage) {
                        geckoPool.applyTabSettings(tab, settings)
                    }
                }
            }
        }
        viewModelScope.launch {
            customRulesFlow.collect { rules ->
                geckoPool.customBlockedHosts = rules
                    .filter { it.action == RuleAction.BLOCK.name }
                    .map { it.domain }
                    .toSet()
                geckoPool.customAllowedHosts = rules
                    .filter { it.action == RuleAction.ALLOW.name }
                    .map { it.domain }
                    .toSet()
            }
        }
    }

    fun getOrCreateSession(tab: BrowserTab): GeckoSession {
        return geckoPool.getOrCreateSession(tab)
    }

    fun onOmniboxTextChange(text: String) {
        _omniboxText.value = text
    }

    fun onOmniboxFocusChange(focused: Boolean) {
        _isOmniboxFocused.value = focused
        val active = uiState.value.activeTab
        _omniboxText.value = if (active?.isHomePage == true) "" else active?.url.orEmpty()
    }

    fun submitOmnibox(rawInput: String) {
        val currentSettings = settingsFlow.value
        val resolved = PrivacyEngine.resolveOmniboxInput(
            rawInput = rawInput,
            searchEngine = currentSettings.searchEngine,
            httpsFirstEnabled = currentSettings.httpsFirstEnabled,
        )
        if (resolved.isBlank()) return

        _isOmniboxFocused.value = false
        val tab = uiState.value.activeTab ?: return
        loadUrlInTab(tab, resolved)
    }

    fun openUrl(url: String, inNewPrivateTab: Boolean = false, inNewTab: Boolean = false) {
        _activeOverlay.value = ActiveOverlay.NONE
        _isOmniboxFocused.value = false
        _contextMenuTarget.value = null
        if (inNewPrivateTab) {
            createTab(isPrivate = true, initialUrl = url)
        } else if (inNewTab) {
            createTab(isPrivate = false, initialUrl = url)
        } else {
            val tab = uiState.value.activeTab
            if (tab != null) {
                loadUrlInTab(tab, url)
            } else {
                createTab(isPrivate = false, initialUrl = url)
            }
        }
    }

    private fun loadUrlInTab(tab: BrowserTab, url: String) {
        val hostTitle = PrivacyEngine.extractHost(url).ifBlank { url }
        val updatedTab = tab.copy(
            url = url,
            title = hostTitle,
            isHomePage = false,
            isLoading = true,
            progress = 10,
            securityState = GeckoEnginePool.resolveSecurityState(url),
            blockedRequests = emptyList(),
            lastError = null,
        )
        updateTab(tab.id) { updatedTab }
        _omniboxText.value = url
        geckoPool.loadUrl(updatedTab, url)
    }

    fun navigateHome() {
        val tab = uiState.value.activeTab ?: return
        geckoPool.stopLoading(tab.id)
        updateTab(tab.id) {
            it.copy(
                title = if (it.isPrivate) "Private Tab" else "New Tab",
                url = "",
                isHomePage = true,
                isLoading = false,
                progress = 0,
                securityState = SecurityState.HOME,
                blockedRequests = emptyList(),
                lastError = null,
            )
        }
        _omniboxText.value = ""
        _isOmniboxFocused.value = false
        scheduleTabsSync()
    }

    fun goBack(): Boolean {
        val tab = uiState.value.activeTab ?: return false
        if (tab.isHomePage) return false
        return if (geckoPool.goBack(tab.id)) {
            true
        } else {
            navigateHome()
            true
        }
    }

    fun goForward() {
        val tab = uiState.value.activeTab ?: return
        if (!tab.isHomePage) {
            geckoPool.goForward(tab.id)
        }
    }

    fun reloadOrStop() {
        val tab = uiState.value.activeTab ?: return
        if (tab.isHomePage) return
        if (tab.isLoading) {
            geckoPool.stopLoading(tab.id)
            updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            updateTab(tab.id) { it.copy(isLoading = true, progress = 10, lastError = null) }
            geckoPool.reload(tab)
        }
    }

    fun createTab(isPrivate: Boolean, initialUrl: String? = null) {
        val newId = UUID.randomUUID().toString()
        val newTab = BrowserTab(
            id = newId,
            title = if (isPrivate) "Private Tab" else "New Tab",
            isPrivate = isPrivate,
            isHomePage = initialUrl.isNullOrBlank(),
        )
        _tabs.update { it + newTab }
        _activeTabId.value = newId
        geckoPool.activeSessionIdHint = newId
        _activeOverlay.value = ActiveOverlay.NONE
        _findInPage.value = FindInPageState()

        if (!initialUrl.isNullOrBlank()) {
            loadUrlInTab(newTab, initialUrl)
        } else {
            _omniboxText.value = ""
        }
        scheduleTabsSync()
    }

    fun selectTab(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeTabId.value = tabId
        geckoPool.activeSessionIdHint = tabId
        _activeOverlay.value = ActiveOverlay.NONE
        _findInPage.value = FindInPageState()
        _omniboxText.value = if (tab.isHomePage) "" else tab.url
    }

    fun switchAdjacentTab(step: Int) {
        val list = _tabs.value
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == _activeTabId.value }.coerceAtLeast(0)
        val nextIdx = (currentIdx + step).coerceIn(0, list.lastIndex)
        if (nextIdx != currentIdx) {
            selectTab(list[nextIdx].id)
        }
    }

    fun closeTab(tabId: String) {
        val currentList = _tabs.value
        if (currentList.none { it.id == tabId }) return
        val remaining = currentList.filterNot { it.id == tabId }

        geckoPool.destroyTabSession(tabId)

        if (remaining.isEmpty()) {
            val freshId = UUID.randomUUID().toString()
            val freshTab = BrowserTab(id = freshId, title = "New Tab", isHomePage = true)
            _tabs.value = listOf(freshTab)
            _activeTabId.value = freshId
            geckoPool.activeSessionIdHint = freshId
            _omniboxText.value = ""
            _activeOverlay.value = ActiveOverlay.NONE
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                val nextTab = remaining.last()
                _activeTabId.value = nextTab.id
                geckoPool.activeSessionIdHint = nextTab.id
                _omniboxText.value = if (nextTab.isHomePage) "" else nextTab.url
            }
        }
        scheduleTabsSync()
    }

    fun closeAllTabsAndShred() {
        shredAllBrowsingData()
        val freshId = UUID.randomUUID().toString()
        _tabs.value = listOf(BrowserTab(id = freshId, title = "New Tab", isHomePage = true))
        _activeTabId.value = freshId
        geckoPool.activeSessionIdHint = freshId
        _omniboxText.value = ""
        _activeOverlay.value = ActiveOverlay.NONE
        _statusNotice.value = "All tabs closed and local browsing data shredded"
        scheduleTabsSync()
    }

    fun shredAllBrowsingData() {
        geckoPool.shredAllBrowsingData()
        viewModelScope.launch {
            browserRepo.clearHistory()
        }
        _tabs.update { list ->
            list.map { tab ->
                tab.copy(
                    title = if (tab.isPrivate) "Private Tab" else "New Tab",
                    url = "",
                    isHomePage = true,
                    isLoading = false,
                    progress = 0,
                    canGoBack = false,
                    canGoForward = false,
                    securityState = SecurityState.HOME,
                    sslIssuer = null,
                    sslSubject = null,
                    sslValidUntil = null,
                    blockedRequests = emptyList(),
                    strippedParamCount = 0,
                    lastError = null,
                    rendererEpoch = tab.rendererEpoch + 1,
                )
            }
        }
        _omniboxText.value = ""
        _statusNotice.value = "Gecko storage, cookies, cache, and local history shredded"
    }

    fun toggleCurrentBookmark() {
        val tab = uiState.value.activeTab ?: return
        if (tab.isHomePage || tab.url.isBlank()) return
        viewModelScope.launch {
            val saved = browserRepo.toggleBookmark(tab.title, tab.url)
            _statusNotice.value = if (saved != null) "Bookmark saved" else "Bookmark removed"
            val syncPrefs = syncPrefsFlow.value
            if (Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncBookmarks) {
                if (saved != null) {
                    syncRepo.pushBookmark(saved.title, saved.url, saved.isPinned)
                } else {
                    syncRepo.deleteBookmark(tab.url)
                }
            }
        }
    }

    fun toggleBookmarkPinned(id: Long, currentlyPinned: Boolean) {
        viewModelScope.launch {
            val targetPinned = !currentlyPinned
            browserRepo.setBookmarkPinned(id, targetPinned)
            val syncPrefs = syncPrefsFlow.value
            if (Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncBookmarks) {
                browserRepo.findBookmarkById(id)?.let { bm ->
                    syncRepo.pushBookmark(bm.title, bm.url, targetPinned)
                }
            }
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            val existing = browserRepo.findBookmarkById(id)
            browserRepo.deleteBookmark(id)
            val syncPrefs = syncPrefsFlow.value
            if (existing != null && Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncBookmarks) {
                syncRepo.deleteBookmark(existing.url)
            }
        }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch {
            browserRepo.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            browserRepo.clearHistory()
            _statusNotice.value = "Local history cleared"
        }
    }

    fun deleteDownload(id: Long) {
        viewModelScope.launch {
            browserRepo.deleteDownload(id)
        }
    }

    fun clearDownloads() {
        viewModelScope.launch {
            browserRepo.clearDownloads()
            _statusNotice.value = "Download list cleared"
        }
    }

    fun downloadImageUrl(url: String) {
        val active = uiState.value.activeTab
        geckoPool.enqueueDownload(
            url = url,
            mimeType = "image/*",
            isPrivate = active?.isPrivate == true,
        )
        _contextMenuTarget.value = null
    }

    fun dismissContextMenu() {
        _contextMenuTarget.value = null
    }

    fun completeFileChooser(uris: Array<Uri>?) {
        val req = _pendingFileChooser.value ?: return
        _pendingFileChooser.value = null
        val ctx = getApplication<Application>()
        val response = if (!uris.isNullOrEmpty()) {
            if (uris.size == 1 && !req.allowMultiple) {
                req.prompt.confirm(ctx, uris[0])
            } else {
                req.prompt.confirm(ctx, uris)
            }
        } else {
            req.prompt.dismiss()
        }
        req.result.complete(response)
    }

    fun exitFullscreenVideo() {
        uiState.value.activeTab?.let { geckoPool.exitFullscreen(it.id) }
        _isFullscreen.value = false
    }

    fun openReaderMode() {
        val tab = uiState.value.activeTab ?: return
        if (tab.isHomePage) return
        _activeOverlay.value = ActiveOverlay.NONE
        geckoPool.extractReaderArticle(tab) { article ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                if (article != null && article.paragraphs.isNotEmpty()) {
                    _readerArticle.value = article
                    _activeOverlay.value = ActiveOverlay.READER
                } else {
                    _statusNotice.value = "Reader View unavailable for this page"
                }
            }
        }
    }

    fun showNotice(message: String) {
        _statusNotice.value = message
    }

    fun autofillActiveTab(username: String, password: String) {
        val tab = uiState.value.activeTab ?: return
        if (tab.isHomePage) {
            _statusNotice.value = "Open a website login page to autofill"
            return
        }
        _activeOverlay.value = ActiveOverlay.NONE
        geckoPool.autofillCredentials(tab, username, password) { filled ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                _statusNotice.value = if (filled) {
                    "Filled saved login on ${PrivacyEngine.extractHost(tab.url).ifBlank { "page" }}"
                } else {
                    "No visible login fields detected — copy from Vault instead"
                }
            }
        }
    }

    fun toggleTabDesktopMode() {
        val tab = uiState.value.activeTab ?: return
        val next = !tab.desktopMode
        val updated = tab.copy(desktopMode = next)
        updateTab(tab.id) { updated }
        if (!tab.isHomePage) {
            geckoPool.getOrCreateSession(updated)
            geckoPool.applyTabSettings(updated, settingsFlow.value)
            geckoPool.reload(updated)
        }
    }

    fun toggleTabJavaScript() {
        val tab = uiState.value.activeTab ?: return
        val currentEffective = tab.jsOverride ?: settingsFlow.value.javaScriptEnabled
        val next = !currentEffective
        val updated = tab.copy(jsOverride = next)
        updateTab(tab.id) { updated }
        if (!tab.isHomePage) {
            geckoPool.getOrCreateSession(updated)
            geckoPool.applyTabSettings(updated, settingsFlow.value)
            geckoPool.reload(updated)
        }
    }

    fun setCustomRule(domain: String, action: RuleAction) {
        viewModelScope.launch {
            browserRepo.setCustomRule(domain, action)
            val normalized = PrivacyEngine.normalizeDomain(domain)
            if (normalized.isNotBlank()) {
                _statusNotice.value = if (action == RuleAction.BLOCK) {
                    "Blocking $normalized"
                } else {
                    "Allowing $normalized"
                }
                val syncPrefs = syncPrefsFlow.value
                if (Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncRules) {
                    syncRepo.pushCustomRule(normalized, action)
                }
            }
        }
    }

    fun deleteCustomRule(domain: String) {
        viewModelScope.launch {
            browserRepo.deleteCustomRule(domain)
            val syncPrefs = syncPrefsFlow.value
            if (Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncRules) {
                syncRepo.deleteCustomRule(domain)
            }
        }
    }

    fun openFindInPage() {
        _activeOverlay.value = ActiveOverlay.NONE
        _findInPage.value = FindInPageState(isActive = true)
    }

    fun updateFindQuery(query: String) {
        _findInPage.update { it.copy(query = query) }
        val tab = uiState.value.activeTab ?: return
        geckoPool.findInPage(tab.id, query)
    }

    fun findNext(forward: Boolean) {
        val tab = uiState.value.activeTab ?: return
        geckoPool.findNext(tab.id, _findInPage.value.query, forward)
    }

    fun closeFindInPage() {
        val tab = uiState.value.activeTab
        if (tab != null) {
            geckoPool.clearFindMatches(tab.id)
        }
        _findInPage.value = FindInPageState(isActive = false)
    }

    fun setOverlay(overlay: ActiveOverlay) {
        _activeOverlay.value = overlay
    }

    fun clearStatusNotice() {
        _statusNotice.value = null
    }

    fun updateThemeMode(mode: MeridianThemeMode) {
        updateAndSyncSettings(settingsFlow.value.copy(themeMode = mode)) {
            settingsRepo.setThemeMode(mode)
        }
    }

    fun updateToolbarPosition(position: ToolbarPosition) {
        updateAndSyncSettings(settingsFlow.value.copy(toolbarPosition = position)) {
            settingsRepo.setToolbarPosition(position)
        }
    }

    fun updateCompactToolbar(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(compactToolbar = enabled)) {
            settingsRepo.setCompactToolbar(enabled)
        }
    }

    fun updateSearchEngine(engine: SearchEngine) {
        updateAndSyncSettings(settingsFlow.value.copy(searchEngine = engine)) {
            settingsRepo.setSearchEngine(engine)
        }
    }

    fun updateTrackerBlocking(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(trackerBlockingEnabled = enabled)) {
            settingsRepo.setTrackerBlocking(enabled)
        }
    }

    fun updateHttpsFirst(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(httpsFirstEnabled = enabled)) {
            settingsRepo.setHttpsFirst(enabled)
        }
    }

    fun updateBlockThirdPartyCookies(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(blockThirdPartyCookies = enabled)) {
            settingsRepo.setBlockThirdPartyCookies(enabled)
        }
    }

    fun updateJavaScriptEnabled(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(javaScriptEnabled = enabled)) {
            settingsRepo.setJavaScriptEnabled(enabled)
        }
    }

    fun updateStripTrackingParams(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(stripTrackingParams = enabled)) {
            settingsRepo.setStripTrackingParams(enabled)
        }
    }

    fun updateSendGpcAndDnt(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(sendGpcAndDnt = enabled)) {
            settingsRepo.setSendGpcAndDnt(enabled)
        }
    }

    fun updateSaveHistory(enabled: Boolean) {
        updateAndSyncSettings(settingsFlow.value.copy(saveHistory = enabled)) {
            settingsRepo.setSaveHistory(enabled)
        }
    }

    fun updateClearDataOnExit(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setClearDataOnExit(enabled) }
    }

    fun updateTextZoom(zoom: Int) {
        updateAndSyncSettings(settingsFlow.value.copy(textZoom = zoom.coerceIn(75, 175))) {
            settingsRepo.setTextZoom(zoom)
        }
    }

    private fun updateAndSyncSettings(
        nextSettings: BrowserSettings,
        localWrite: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            localWrite()
            val syncPrefs = syncPrefsFlow.value
            if (Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncSettings) {
                syncRepo.pushPreferences(nextSettings)
            }
        }
    }

    private fun scheduleTabsSync() {
        val syncPrefs = syncPrefsFlow.value
        if (Firebase.auth.currentUser == null || !syncPrefs.syncEnabled || !syncPrefs.syncTabs) return
        tabsSyncJob?.cancel()
        tabsSyncJob = viewModelScope.launch {
            delay(800L)
            if (Firebase.auth.currentUser != null && syncPrefsFlow.value.syncEnabled && syncPrefsFlow.value.syncTabs) {
                val deviceId = settingsRepo.getOrCreateDeviceId()
                syncRepo.pushDeviceTabs(deviceId, _tabs.value)
            }
        }
    }

    fun allowHttpForCurrentUrl() {
        val tab = uiState.value.activeTab ?: return
        if (tab.url.startsWith("https://", ignoreCase = true)) {
            val httpUrl = "http://" + tab.url.substring(8)
            viewModelScope.launch {
                val nextSettings = settingsFlow.value.copy(httpsFirstEnabled = false)
                settingsRepo.setHttpsFirst(false)
                geckoPool.loadUrl(tab, httpUrl)
                _statusNotice.value = "HTTPS-Only paused to load HTTP page"
                val syncPrefs = syncPrefsFlow.value
                if (Firebase.auth.currentUser != null && syncPrefs.syncEnabled && syncPrefs.syncSettings) {
                    syncRepo.pushPreferences(nextSettings)
                }
            }
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) transform(it) else it }
        }
    }

    override fun onCleared() {
        if (settingsFlow.value.clearDataOnExit) {
            geckoPool.shredAllBrowsingData()
        }
        super.onCleared()
    }
}
