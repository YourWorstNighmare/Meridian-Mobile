package com.example

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthHelpers
import com.example.auth.SignInCancelledException
import com.example.data.model.ActiveOverlay
import com.example.data.model.MeridianThemeMode
import com.example.data.model.ToolbarPosition
import com.example.data.remote.PasswordVaultRepository
import com.example.privacy.PrivacyEngine
import com.example.ui.components.FindInPageBar
import com.example.ui.components.GeckoViewSurface
import com.example.ui.components.LinkContextDialog
import com.example.ui.components.MeridianBrowserBar
import com.example.ui.components.MeridianDesktopTabStrip
import com.example.ui.components.MeridianHomeScreen
import com.example.ui.components.OmniboxSuggestionsOverlay
import com.example.ui.sheets.AboutMeridianSheet
import com.example.ui.sheets.AccountVaultSheet
import com.example.ui.sheets.LegalDocumentSheet
import com.example.ui.sheets.LegalDocumentType
import com.example.ui.sheets.LibrarySheet
import com.example.ui.sheets.ReaderModeSheet
import com.example.ui.sheets.SettingsSheet
import com.example.ui.sheets.ShieldInspectorSheet
import com.example.ui.sheets.TabSwitcherOverlay
import com.example.ui.theme.MeridianTheme
import com.example.ui.viewmodel.BrowserViewModel
import com.example.ui.viewmodel.SyncViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isLight = state.settings.themeMode == MeridianThemeMode.PAPER

            LaunchedEffect(isLight) {
                if (isLight) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT,
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT,
                        ),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                    )
                }
            }

            MeridianTheme(themeMode = state.settings.themeMode) {
                MeridianAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val url = intent.dataString
            if (!url.isNullOrBlank() &&
                (url.startsWith("http://", ignoreCase = true) ||
                    url.startsWith("https://", ignoreCase = true))
            ) {
                viewModel.openUrl(url, inNewPrivateTab = false)
            }
        }
    }
}

@Composable
fun MeridianAppRoot(viewModel: BrowserViewModel) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val coroutineScope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isFullscreen by viewModel.isFullscreen.collectAsStateWithLifecycle()
    val pendingFileChooser by viewModel.pendingFileChooser.collectAsStateWithLifecycle()
    val currentUser by remember { AuthHelpers.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val vaultRepository = remember(context) { PasswordVaultRepository(context.applicationContext) }
    var isAuthBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val syncVm: SyncViewModel? = currentUser?.let { user ->
        key(user.uid) {
            viewModel(
                key = "sync_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        SyncViewModel(
                            userId = user.uid,
                            syncRepo = viewModel.syncRepo,
                            browserRepo = viewModel.browserRepo,
                            settingsRepo = viewModel.settingsRepo,
                        )
                    }
                },
            )
        }
    }

    val activeTab = state.activeTab ?: return
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        if (activity != null && Firebase.auth.currentUser == null) {
            val user = AuthHelpers.attemptAutoSignIn(activity)
            if (user != null) {
                vaultRepository.syncUserProfile(user)
            }
        } else if (Firebase.auth.currentUser != null) {
            vaultRepository.syncUserProfile(Firebase.auth.currentUser!!)
        }
    }

    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        viewModel.completeFileChooser(uri?.let { arrayOf(it) })
    }

    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.completeFileChooser(if (uris.isEmpty()) null else uris.toTypedArray())
    }

    LaunchedEffect(pendingFileChooser) {
        val req = pendingFileChooser ?: return@LaunchedEffect
        val mimeFilters = req.acceptTypes.filter { it.contains("/") }.ifEmpty { listOf("*/*") }.toTypedArray()
        if (req.allowMultiple) {
            multiFileLauncher.launch(mimeFilters)
        } else {
            singleFileLauncher.launch(mimeFilters)
        }
    }

    LaunchedEffect(state.statusNotice) {
        val msg = state.statusNotice
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusNotice()
        }
    }

    fun shareCleanUrl(rawUrl: String) {
        if (rawUrl.isBlank()) return
        val (cleanUrl, _) = PrivacyEngine.stripTrackingParameters(rawUrl)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanUrl)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share via"))
    }

    fun copyToClipboard(text: String, label: String = "Link", isSensitive: Boolean = false) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Meridian $label", text).apply {
            if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        cm.setPrimaryClip(clip)
        viewModel.showNotice("$label copied to clipboard")
    }

    fun openSystemDownloads() {
        runCatching {
            context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        }.onFailure {
            viewModel.showNotice("Open your device Files app to view Downloads")
        }
    }

    fun openReleaseChannelsPage() {
        viewModel.openUrl(
            url = "https://github.com/search?q=Meridian+WraithForge+Studios&type=repositories",
            inNewTab = true,
        )
    }

    fun handleGoogleSignIn() {
        if (activity == null || isAuthBusy) return
        isAuthBusy = true
        authError = null
        coroutineScope.launch {
            val result = AuthHelpers.signInWithGoogle(activity)
            result.fold(
                onSuccess = { user ->
                    val syncRes = vaultRepository.syncUserProfile(user)
                    isAuthBusy = false
                    if (syncRes.isFailure) {
                        authError = syncRes.exceptionOrNull()?.message
                    } else {
                        viewModel.showNotice("Signed in as ${user.email ?: user.displayName ?: "Meridian user"}")
                    }
                },
                onFailure = { err ->
                    isAuthBusy = false
                    if (err !is SignInCancelledException) {
                        authError = err.message ?: "Google Sign-In failed."
                    }
                },
            )
        }
    }

    fun handleSignOut() {
        coroutineScope.launch {
            AuthHelpers.signOut(context)
            authError = null
            viewModel.showNotice("Signed out of Meridian Account")
        }
    }

    BackHandler(
        enabled = isFullscreen ||
            (state.activeOverlay == ActiveOverlay.NONE &&
                (state.findInPage.isActive || state.isOmniboxFocused || !activeTab.isHomePage)),
    ) {
        when {
            isFullscreen -> viewModel.exitFullscreenVideo()
            state.findInPage.isActive -> viewModel.closeFindInPage()
            state.isOmniboxFocused -> {
                focusManager.clearFocus()
                viewModel.onOmniboxFocusChange(false)
            }
            else -> viewModel.goBack()
        }
    }

    val isBookmarked = remember(state.bookmarks, activeTab.url) {
        activeTab.url.isNotBlank() && state.bookmarks.any { it.url == activeTab.url }
    }

    val pinnedBookmarks = remember(state.bookmarks) {
        state.bookmarks.filter { it.isPinned }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            val isWideScreen = maxWidth >= 600.dp

            Column(modifier = Modifier.fillMaxSize()) {
                if (!isFullscreen && isWideScreen) {
                    MeridianDesktopTabStrip(
                        tabs = state.tabs,
                        activeTabId = activeTab.id,
                        onSelectTab = viewModel::selectTab,
                        onCloseTab = viewModel::closeTab,
                        onNewStandardTab = { viewModel.createTab(isPrivate = false) },
                        onNewPrivateTab = { viewModel.createTab(isPrivate = true) },
                        modifier = Modifier.statusBarsPadding(),
                    )
                }

                val toolbarContent: @Composable () -> Unit = {
                    val toolbarInsetModifier = if (state.settings.toolbarPosition == ToolbarPosition.TOP) {
                        if (isWideScreen) Modifier else Modifier.statusBarsPadding()
                    } else {
                        Modifier.navigationBarsPadding()
                    }

                    MeridianBrowserBar(
                        tab = activeTab,
                        tabCount = state.tabs.size,
                        settings = state.settings,
                        omniboxText = state.omniboxText,
                        isOmniboxFocused = state.isOmniboxFocused,
                        isBookmarked = isBookmarked,
                        focusRequester = focusRequester,
                        onOmniboxTextChange = viewModel::onOmniboxTextChange,
                        onOmniboxFocusChange = viewModel::onOmniboxFocusChange,
                        onSubmitOmnibox = viewModel::submitOmnibox,
                        onSwipeSwitchTab = viewModel::switchAdjacentTab,
                        onBack = { viewModel.goBack() },
                        onForward = viewModel::goForward,
                        onHome = viewModel::navigateHome,
                        onReloadOrStop = viewModel::reloadOrStop,
                        onOpenShield = { viewModel.setOverlay(ActiveOverlay.SHIELD) },
                        onOpenTabs = { viewModel.setOverlay(ActiveOverlay.TABS) },
                        onToggleBookmark = viewModel::toggleCurrentBookmark,
                        onNewStandardTab = { viewModel.createTab(isPrivate = false) },
                        onNewPrivateTab = { viewModel.createTab(isPrivate = true) },
                        onOpenFindInPage = viewModel::openFindInPage,
                        onOpenReaderMode = viewModel::openReaderMode,
                        onSharePage = { shareCleanUrl(activeTab.url) },
                        onToggleDesktopMode = viewModel::toggleTabDesktopMode,
                        onOpenOverlay = viewModel::setOverlay,
                        onShredAll = viewModel::shredAllBrowsingData,
                        modifier = toolbarInsetModifier,
                    )
                }

                if (!isFullscreen && state.settings.toolbarPosition == ToolbarPosition.TOP) {
                    toolbarContent()
                }

                if (!isFullscreen) {
                    FindInPageBar(
                        state = state.findInPage,
                        onQueryChange = viewModel::updateFindQuery,
                        onPrev = { viewModel.findNext(forward = false) },
                        onNext = { viewModel.findNext(forward = true) },
                        onClose = viewModel::closeFindInPage,
                        modifier = if (state.settings.toolbarPosition == ToolbarPosition.BOTTOM && !isWideScreen) {
                            Modifier.statusBarsPadding()
                        } else {
                            Modifier
                        },
                    )
                }

                val mainContentModifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .let { mod ->
                        if (isFullscreen) {
                            mod
                        } else if (state.settings.toolbarPosition == ToolbarPosition.BOTTOM && !state.findInPage.isActive && !isWideScreen) {
                            mod.statusBarsPadding()
                        } else if (state.settings.toolbarPosition == ToolbarPosition.TOP) {
                            mod.navigationBarsPadding()
                        } else {
                            mod
                        }
                    }

                Box(modifier = mainContentModifier) {
                    if (activeTab.isHomePage && !isFullscreen) {
                        MeridianHomeScreen(
                            tab = activeTab,
                            settings = state.settings,
                            pinnedBookmarks = pinnedBookmarks,
                            isSignedIn = currentUser != null,
                            onFocusOmnibox = { focusRequester.requestFocus() },
                            onOpenUrl = { url -> viewModel.openUrl(url, inNewPrivateTab = false) },
                            onNewPrivateTab = { viewModel.createTab(isPrivate = true) },
                            onOpenAccountVault = { viewModel.setOverlay(ActiveOverlay.ACCOUNT_VAULT) },
                            onOpenSettings = { viewModel.setOverlay(ActiveOverlay.SETTINGS) },
                            onOpenAbout = { viewModel.setOverlay(ActiveOverlay.ABOUT) },
                            onOpenTerms = { viewModel.setOverlay(ActiveOverlay.TERMS) },
                            onOpenPrivacy = { viewModel.setOverlay(ActiveOverlay.PRIVACY_POLICY) },
                        )
                    } else {
                        GeckoViewSurface(
                            tab = activeTab,
                            getOrCreateSession = viewModel::getOrCreateSession,
                            onRetry = viewModel::reloadOrStop,
                            onAllowHttpFallback = viewModel::allowHttpForCurrentUrl,
                        )
                    }

                    if (state.isOmniboxFocused && !isFullscreen) {
                        OmniboxSuggestionsOverlay(
                            query = state.omniboxText,
                            settings = state.settings,
                            bookmarks = state.bookmarks,
                            history = state.history,
                            onSelectUrl = { url ->
                                focusManager.clearFocus()
                                viewModel.openUrl(url, inNewPrivateTab = false)
                            },
                            onDismiss = {
                                focusManager.clearFocus()
                                viewModel.onOmniboxFocusChange(false)
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .align(
                                    if (state.settings.toolbarPosition == ToolbarPosition.BOTTOM) {
                                        Alignment.BottomCenter
                                    } else {
                                        Alignment.TopCenter
                                    },
                                ),
                        )
                    }
                }

                if (!isFullscreen && state.settings.toolbarPosition == ToolbarPosition.BOTTOM) {
                    toolbarContent()
                }
            }

            state.contextMenuTarget?.let { target ->
                LinkContextDialog(
                    target = target,
                    onOpenInNewTab = { url -> viewModel.openUrl(url, inNewTab = true) },
                    onOpenInPrivateTab = { url -> viewModel.openUrl(url, inNewPrivateTab = true) },
                    onCopyUrl = { url ->
                        viewModel.dismissContextMenu()
                        copyToClipboard(url)
                    },
                    onShareUrl = { url ->
                        viewModel.dismissContextMenu()
                        shareCleanUrl(url)
                    },
                    onDownloadImage = viewModel::downloadImageUrl,
                    onDismiss = viewModel::dismissContextMenu,
                )
            }

            AnimatedContent(
                targetState = state.activeOverlay,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "active_overlay",
            ) { overlay ->
                val overlayInsetModifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()

                when (overlay) {
                    ActiveOverlay.NONE -> {}
                    ActiveOverlay.TABS -> {
                        TabSwitcherOverlay(
                            tabs = state.tabs,
                            activeTabId = activeTab.id,
                            onSelectTab = viewModel::selectTab,
                            onCloseTab = viewModel::closeTab,
                            onNewStandardTab = { viewModel.createTab(isPrivate = false) },
                            onNewPrivateTab = { viewModel.createTab(isPrivate = true) },
                            onCloseAllAndShred = viewModel::closeAllTabsAndShred,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                    ActiveOverlay.SHIELD -> {
                        ShieldInspectorSheet(
                            tab = activeTab,
                            settings = state.settings,
                            customRules = state.customRules,
                            onToggleTabJavaScript = viewModel::toggleTabJavaScript,
                            onToggleTabDesktopMode = viewModel::toggleTabDesktopMode,
                            onOpenFindInPage = viewModel::openFindInPage,
                            onSetCustomRule = viewModel::setCustomRule,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                    ActiveOverlay.BOOKMARKS, ActiveOverlay.HISTORY, ActiveOverlay.DOWNLOADS -> {
                        val initialTab = when (overlay) {
                            ActiveOverlay.BOOKMARKS -> 0
                            ActiveOverlay.HISTORY -> 1
                            else -> 2
                        }
                        LibrarySheet(
                            initialTab = initialTab,
                            bookmarks = state.bookmarks,
                            history = state.history,
                            downloads = state.downloads,
                            saveHistoryEnabled = state.settings.saveHistory,
                            onOpenUrl = { url, isPrivate -> viewModel.openUrl(url, inNewPrivateTab = isPrivate) },
                            onTogglePinBookmark = viewModel::toggleBookmarkPinned,
                            onDeleteBookmark = viewModel::deleteBookmark,
                            onDeleteHistoryItem = viewModel::deleteHistoryEntry,
                            onClearHistory = viewModel::clearHistory,
                            onDeleteDownload = viewModel::deleteDownload,
                            onClearDownloads = viewModel::clearDownloads,
                            onOpenSystemDownloads = ::openSystemDownloads,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                    ActiveOverlay.READER -> {
                        state.readerArticle?.let { article ->
                            ReaderModeSheet(
                                article = article,
                                onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                                modifier = overlayInsetModifier,
                            )
                        }
                    }
                    ActiveOverlay.SETTINGS -> {
                        SettingsSheet(
                            settings = state.settings,
                            customRules = state.customRules,
                            onUpdateTheme = viewModel::updateThemeMode,
                            onUpdateToolbarPosition = viewModel::updateToolbarPosition,
                            onUpdateCompactToolbar = viewModel::updateCompactToolbar,
                            onUpdateSearchEngine = viewModel::updateSearchEngine,
                            onUpdateTrackerBlocking = viewModel::updateTrackerBlocking,
                            onUpdateHttpsFirst = viewModel::updateHttpsFirst,
                            onUpdateBlockThirdPartyCookies = viewModel::updateBlockThirdPartyCookies,
                            onUpdateJavaScriptEnabled = viewModel::updateJavaScriptEnabled,
                            onUpdateStripTrackingParams = viewModel::updateStripTrackingParams,
                            onUpdateSendGpcAndDnt = viewModel::updateSendGpcAndDnt,
                            onUpdateSaveHistory = viewModel::updateSaveHistory,
                            onUpdateClearDataOnExit = viewModel::updateClearDataOnExit,
                            onUpdateTextZoom = viewModel::updateTextZoom,
                            onAddCustomRule = viewModel::setCustomRule,
                            onDeleteCustomRule = viewModel::deleteCustomRule,
                            onShredAllData = viewModel::shredAllBrowsingData,
                            signedInEmail = currentUser?.email ?: currentUser?.displayName,
                            onOpenAccountVault = { viewModel.setOverlay(ActiveOverlay.ACCOUNT_VAULT) },
                            onOpenTerms = { viewModel.setOverlay(ActiveOverlay.TERMS) },
                            onOpenPrivacy = { viewModel.setOverlay(ActiveOverlay.PRIVACY_POLICY) },
                            onCheckUpdates = ::openReleaseChannelsPage,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                    ActiveOverlay.ABOUT -> {
                        AboutMeridianSheet(
                            onOpenUrlInBrowser = { url -> viewModel.openUrl(url, inNewTab = true) },
                            onOpenTerms = { viewModel.setOverlay(ActiveOverlay.TERMS) },
                            onOpenPrivacy = { viewModel.setOverlay(ActiveOverlay.PRIVACY_POLICY) },
                            onShowMessage = viewModel::showNotice,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                    ActiveOverlay.ACCOUNT_VAULT -> {
                        val activeHost = if (activeTab.isHomePage) "" else PrivacyEngine.extractHost(activeTab.url)
                        AccountVaultSheet(
                            currentUser = currentUser,
                            syncVm = syncVm,
                            currentSettings = state.settings,
                            currentTabs = state.tabs,
                            activeTabHost = activeHost,
                            activeTabTitle = activeTab.title,
                            isLivePage = !activeTab.isHomePage && activeTab.url.isNotBlank(),
                            isAuthBusy = isAuthBusy,
                            authError = authError,
                            vaultRepository = vaultRepository,
                            onSignInClick = ::handleGoogleSignIn,
                            onSignOutClick = ::handleSignOut,
                            onOpenSyncedTab = { url -> viewModel.openUrl(url, inNewTab = true) },
                            onOpenTerms = { viewModel.setOverlay(ActiveOverlay.TERMS) },
                            onOpenPrivacy = { viewModel.setOverlay(ActiveOverlay.PRIVACY_POLICY) },
                            onCopyText = { label, value ->
                                copyToClipboard(
                                    text = value,
                                    label = label,
                                    isSensitive = label.equals("Password", ignoreCase = true),
                                )
                            },
                            onAutofillCredential = viewModel::autofillActiveTab,
                            onShowMessage = viewModel::showNotice,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                    ActiveOverlay.TERMS -> {
                        LegalDocumentSheet(
                            documentType = LegalDocumentType.TERMS,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                    ActiveOverlay.PRIVACY_POLICY -> {
                        LegalDocumentSheet(
                            documentType = LegalDocumentType.PRIVACY_POLICY,
                            onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                            modifier = overlayInsetModifier,
                        )
                    }
                }
            }
        }
    }
}
