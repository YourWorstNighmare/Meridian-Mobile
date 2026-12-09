package com.example.browser

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import com.example.data.model.BlockedRequestLog
import com.example.data.model.BrowserSettings
import com.example.data.model.BrowserTab
import com.example.data.model.ContextMenuTarget
import com.example.data.model.MeridianThemeMode
import com.example.data.model.ReaderArticle
import com.example.data.model.SecurityState
import com.example.privacy.PrivacyEngine
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse

interface GeckoEventCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageStopped(tabId: String, url: String, success: Boolean)
    fun onLocationChanged(tabId: String, url: String)
    fun onNavigationCapabilities(tabId: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onSecurityChanged(
        tabId: String,
        isSecure: Boolean,
        issuer: String?,
        subject: String?,
        validUntil: String?,
    )
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onTrackerBlocked(tabId: String, log: BlockedRequestLog)
    fun onUrlStripped(tabId: String, strippedCount: Int)
    fun onNavigationError(tabId: String, description: String)
    fun onRendererCrashed(tabId: String, didCrash: Boolean)
    fun onHistoryVisit(tabId: String, title: String, url: String)
    fun onFindMatchesUpdated(tabId: String, activeIndex: Int, totalCount: Int)
    fun onDownloadStarted(
        systemDownloadId: Long,
        fileName: String,
        url: String,
        mimeType: String,
        contentLength: Long,
        isPrivate: Boolean,
    )
    fun onContextMenuRequested(target: ContextMenuTarget)
    fun onFilePromptRequested(
        prompt: GeckoSession.PromptDelegate.FilePrompt,
        result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>,
        acceptTypes: Array<String>,
        allowMultiple: Boolean,
    )
    fun onFullscreenChanged(isFullscreen: Boolean)
    fun onBlockedSitePermission(permissionLabel: String)
}

class GeckoEnginePool(
    private val appContext: Context,
    private val callbacks: GeckoEventCallbacks,
) {
    private data class SessionRecord(
        val session: GeckoSession,
        var currentUrl: String = "",
        var currentTitle: String = "",
        var canGoBack: Boolean = false,
        var canGoForward: Boolean = false,
        val isPrivate: Boolean = false,
    )

    private val sessions = ConcurrentHashMap<String, SessionRecord>()
    private val pendingReaderRequests = ConcurrentHashMap<String, Pair<String, (ReaderArticle?) -> Unit>>()
    private val pendingAutofillRequests = ConcurrentHashMap<String, (Boolean) -> Unit>()

    @Volatile
    var currentSettings: BrowserSettings = BrowserSettings()
        set(value) {
            field = value
            applyRuntimeSettings(value)
        }

    @Volatile
    var customBlockedHosts: Set<String> = emptySet()
        set(value) {
            field = value
            pushRulesToExtension()
        }

    @Volatile
    var customAllowedHosts: Set<String> = emptySet()
        set(value) {
            field = value
            pushRulesToExtension()
        }

    @Volatile
    private var bridgePort: WebExtension.Port? = null

    private val runtime: GeckoRuntime by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        getOrCreateRuntime(appContext, currentSettings).also { rt ->
            installBridgeExtensionIfNeeded(rt)
        }
    }

    private fun installBridgeExtensionIfNeeded(rt: GeckoRuntime) {
        val portDelegate = object : WebExtension.PortDelegate {
            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                val json = message as? JSONObject ?: return
                when (json.optString("type")) {
                    "custom_blocked" -> {
                        val host = json.optString("host")
                        val url = json.optString("url")
                        val resourceType = json.optString("resourceType", "subresource")
                        val activeTabId = activeSessionIdHint
                        if (activeTabId != null && host.isNotBlank()) {
                            callbacks.onTrackerBlocked(
                                activeTabId,
                                BlockedRequestLog(host = host, url = url, resourceType = resourceType),
                            )
                        }
                    }
                    "extract_reader_result" -> {
                        val reqId = json.optString("requestId")
                        val entry = pendingReaderRequests.remove(reqId) ?: return
                        val (sourceUrl, callback) = entry
                        if (!json.optBoolean("ok", false)) {
                            callback(null)
                            return
                        }
                        val payload = json.optJSONObject("payload")
                        val title = payload?.optString("title").orEmpty().ifBlank { sourceUrl }
                        val arr = payload?.optJSONArray("paragraphs") ?: JSONArray()
                        val paragraphs = buildList {
                            for (i in 0 until arr.length()) {
                                val text = arr.optString(i).trim()
                                if (text.isNotEmpty()) add(text)
                            }
                        }
                        if (paragraphs.isEmpty()) {
                            callback(null)
                        } else {
                            callback(
                                ReaderArticle(
                                    title = title,
                                    siteHost = PrivacyEngine.extractHost(sourceUrl).ifBlank { sourceUrl },
                                    sourceUrl = sourceUrl,
                                    paragraphs = paragraphs,
                                ),
                            )
                        }
                    }
                    "autofill_result" -> {
                        val reqId = json.optString("requestId")
                        val cb = pendingAutofillRequests.remove(reqId) ?: return
                        val filled = json.optBoolean("ok", false) &&
                            (json.optJSONObject("payload")?.optBoolean("filled", false) == true)
                        cb(filled)
                    }
                }
            }

            override fun onDisconnect(port: WebExtension.Port) {
                if (bridgePort === port) {
                    bridgePort = null
                }
            }
        }

        val messageDelegate = object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                bridgePort = port
                port.setDelegate(portDelegate)
                pushRulesToExtension()
            }
        }

        rt.webExtensionController
            .ensureBuiltIn(BRIDGE_EXTENSION_URI, BRIDGE_EXTENSION_ID)
            .accept(
                { extension ->
                    extension?.setMessageDelegate(messageDelegate, BRIDGE_APP_NAME)
                },
                { /* Ignore bridge failure cleanly without crashing browser */ },
            )
    }

    @Volatile
    var activeSessionIdHint: String? = null

    private fun pushRulesToExtension() {
        val port = bridgePort ?: return
        val msg = JSONObject().apply {
            put("type", "update_rules")
            put("blocked", JSONArray(customBlockedHosts.toList()))
            put("allowed", JSONArray(customAllowedHosts.toList()))
        }
        runCatching { port.postMessage(msg) }
    }

    fun getOrCreateSession(tab: BrowserTab): GeckoSession {
        activeSessionIdHint = tab.id
        sessions[tab.id]?.let { return it.session }

        val sessionSettings = GeckoSessionSettings.Builder()
            .usePrivateMode(tab.isPrivate)
            .allowJavascript(tab.jsOverride ?: currentSettings.javaScriptEnabled)
            .userAgentMode(
                if (tab.desktopMode) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                },
            )
            .build()

        val record = SessionRecord(
            session = GeckoSession(sessionSettings),
            isPrivate = tab.isPrivate,
        )
        attachDelegates(tab.id, record)
        record.session.open(runtime)
        sessions[tab.id] = record
        return record.session
    }

    fun applyRuntimeSettings(settings: BrowserSettings) {
        val rt = runtimeInstance ?: return
        rt.settings.apply {
            javaScriptEnabled = settings.javaScriptEnabled
            fontSizeFactor = (settings.textZoom / 100f).coerceIn(0.75f, 1.75f)
            setGlobalPrivacyControl(settings.sendGpcAndDnt)
            allowInsecureConnections = if (settings.httpsFirstEnabled) {
                GeckoRuntimeSettings.HTTPS_ONLY
            } else {
                GeckoRuntimeSettings.ALLOW_ALL
            }
            preferredColorScheme = if (settings.themeMode == MeridianThemeMode.PAPER) {
                GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
            } else {
                GeckoRuntimeSettings.COLOR_SCHEME_DARK
            }
            contentBlocking.setAntiTracking(
                if (settings.trackerBlockingEnabled) {
                    ContentBlocking.AntiTracking.STRICT
                } else {
                    ContentBlocking.AntiTracking.NONE
                },
            )
            contentBlocking.setCookieBehavior(
                if (settings.blockThirdPartyCookies) {
                    ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                } else {
                    ContentBlocking.CookieBehavior.ACCEPT_ALL
                },
            )
        }
    }

    fun applyTabSettings(tab: BrowserTab, settings: BrowserSettings) {
        val session = sessions[tab.id]?.session ?: return
        session.settings.allowJavascript = tab.jsOverride ?: settings.javaScriptEnabled
        session.settings.userAgentMode = if (tab.desktopMode) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
    }

    fun loadUrl(tab: BrowserTab, rawUrl: String) {
        val session = getOrCreateSession(tab)
        val settings = currentSettings
        var targetUrl = rawUrl
        if (settings.httpsFirstEnabled && targetUrl.startsWith("http://", ignoreCase = true)) {
            targetUrl = "https://" + targetUrl.substring(7)
        }
        if (settings.stripTrackingParams) {
            val (cleaned, strippedCount) = PrivacyEngine.stripTrackingParameters(targetUrl)
            targetUrl = cleaned
            if (strippedCount > 0) {
                callbacks.onUrlStripped(tab.id, strippedCount)
            }
        }
        session.loadUri(targetUrl)
    }

    fun reload(tab: BrowserTab) {
        val record = sessions[tab.id]
        if (record != null && record.currentUrl.isNotBlank()) {
            record.session.reload()
        } else if (tab.url.isNotBlank()) {
            loadUrl(tab, tab.url)
        }
    }

    fun stopLoading(tabId: String) {
        sessions[tabId]?.session?.stop()
    }

    fun goBack(tabId: String): Boolean {
        val record = sessions[tabId] ?: return false
        return if (record.canGoBack) {
            record.session.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(tabId: String): Boolean {
        val record = sessions[tabId] ?: return false
        return if (record.canGoForward) {
            record.session.goForward()
            true
        } else {
            false
        }
    }

    fun findInPage(tabId: String, query: String) {
        val session = sessions[tabId]?.session ?: return
        if (query.isBlank()) {
            session.finder.clear()
            callbacks.onFindMatchesUpdated(tabId, 0, 0)
        } else {
            session.finder.find(query, GeckoSession.FINDER_DISPLAY_DIM_PAGE).accept { res ->
                if (res != null) {
                    callbacks.onFindMatchesUpdated(
                        tabId = tabId,
                        activeIndex = if (res.total > 0) (res.current - 1).coerceAtLeast(0) else 0,
                        totalCount = res.total,
                    )
                }
            }
        }
    }

    fun findNext(tabId: String, query: String, forward: Boolean) {
        val session = sessions[tabId]?.session ?: return
        if (query.isBlank()) return
        val flags = if (forward) {
            GeckoSession.FINDER_DISPLAY_DIM_PAGE
        } else {
            GeckoSession.FINDER_FIND_BACKWARDS or GeckoSession.FINDER_DISPLAY_DIM_PAGE
        }
        session.finder.find(query, flags).accept { res ->
            if (res != null) {
                callbacks.onFindMatchesUpdated(
                    tabId = tabId,
                    activeIndex = if (res.total > 0) (res.current - 1).coerceAtLeast(0) else 0,
                    totalCount = res.total,
                )
            }
        }
    }

    fun clearFindMatches(tabId: String) {
        sessions[tabId]?.session?.finder?.clear()
        callbacks.onFindMatchesUpdated(tabId, 0, 0)
    }

    fun extractReaderArticle(tab: BrowserTab, onResult: (ReaderArticle?) -> Unit) {
        val port = bridgePort
        if (port == null || tab.url.isBlank()) {
            onResult(null)
            return
        }
        val reqId = UUID.randomUUID().toString()
        pendingReaderRequests[reqId] = tab.url to onResult
        val msg = JSONObject().apply {
            put("type", "extract_reader")
            put("requestId", reqId)
            put("targetUrl", tab.url)
        }
        runCatching { port.postMessage(msg) }.onFailure {
            pendingReaderRequests.remove(reqId)
            onResult(null)
        }
    }

    fun autofillCredentials(
        tab: BrowserTab,
        username: String,
        password: String,
        onResult: (Boolean) -> Unit,
    ) {
        val port = bridgePort
        if (port == null || tab.url.isBlank()) {
            onResult(false)
            return
        }
        val reqId = UUID.randomUUID().toString()
        pendingAutofillRequests[reqId] = onResult
        val msg = JSONObject().apply {
            put("type", "autofill")
            put("requestId", reqId)
            put("targetUrl", tab.url)
            put("username", username)
            put("password", password)
        }
        runCatching { port.postMessage(msg) }.onFailure {
            pendingAutofillRequests.remove(reqId)
            onResult(false)
        }
    }

    fun enqueueDownload(
        url: String,
        mimeType: String,
        contentLength: Long = -1L,
        isPrivate: Boolean,
    ) {
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            return
        }
        val guessedName = URLUtil.guessFileName(url, null, mimeType).ifBlank { "meridian_download" }
        runCatching {
            val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(guessedName)
                setDescription("Downloaded via Meridian")
                setMimeType(mimeType.ifBlank { "*/*" })
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, guessedName)
                setVisibleInDownloadsUi(!isPrivate)
            }
            val downloadId = dm.enqueue(request)
            callbacks.onDownloadStarted(
                systemDownloadId = downloadId,
                fileName = guessedName,
                url = url,
                mimeType = mimeType.ifBlank { "*/*" },
                contentLength = contentLength,
                isPrivate = isPrivate,
            )
        }
    }

    fun exitFullscreen(tabId: String) {
        sessions[tabId]?.session?.exitFullScreen()
    }

    fun destroyTabSession(tabId: String) {
        sessions.remove(tabId)?.session?.close()
    }

    fun shredAllBrowsingData() {
        sessions.values.forEach { it.session.close() }
        sessions.clear()
        runtimeInstance?.storageController?.clearData(StorageController.ClearFlags.ALL)
    }

    private fun attachDelegates(tabId: String, record: SessionRecord) {
        val session = record.session

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest,
            ): GeckoResult<AllowOrDeny>? {
                val reqUrl = request.uri
                if (!reqUrl.startsWith("http://", ignoreCase = true) &&
                    !reqUrl.startsWith("https://", ignoreCase = true) &&
                    !reqUrl.startsWith("about:", ignoreCase = true)
                ) {
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                val host = PrivacyEngine.extractHost(reqUrl)
                if (PrivacyEngine.isHostBlocked(
                        host = host,
                        trackerBlockingEnabled = false,
                        customBlockedHosts = customBlockedHosts,
                        customAllowedHosts = customAllowedHosts,
                    )
                ) {
                    callbacks.onNavigationError(tabId, "Blocked $host by your custom shield rule.")
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                if (currentSettings.stripTrackingParams &&
                    (reqUrl.startsWith("http://", ignoreCase = true) || reqUrl.startsWith("https://", ignoreCase = true))
                ) {
                    val (cleaned, count) = PrivacyEngine.stripTrackingParameters(reqUrl)
                    if (count > 0 && cleaned != reqUrl) {
                        callbacks.onUrlStripped(tabId, count)
                        session.loadUri(cleaned)
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                }

                if (request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW) {
                    session.loadUri(reqUrl)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                val cleanUrl = url ?: return
                if (cleanUrl == "about:blank") return
                record.currentUrl = cleanUrl
                callbacks.onLocationChanged(tabId, cleanUrl)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                record.canGoBack = canGoBack
                callbacks.onNavigationCapabilities(tabId, record.canGoBack, record.canGoForward)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                record.canGoForward = canGoForward
                callbacks.onNavigationCapabilities(tabId, record.canGoBack, record.canGoForward)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError,
            ): GeckoResult<String>? {
                val msg = when (error.category) {
                    WebRequestError.ERROR_CATEGORY_SECURITY -> "TLS certificate or HTTPS-Only check blocked this connection."
                    WebRequestError.ERROR_CATEGORY_NETWORK -> "Network connection could not reach ${uri ?: "host"}."
                    WebRequestError.ERROR_CATEGORY_URI -> "Invalid address: ${uri.orEmpty()}"
                    else -> "Unable to load ${uri ?: "page"} (Gecko error ${error.code})."
                }
                callbacks.onNavigationError(tabId, msg)
                return null
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (url == "about:blank") return
                record.currentUrl = url
                callbacks.onPageStarted(tabId, url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                val url = record.currentUrl
                if (url.isBlank() || url == "about:blank") return
                callbacks.onPageStopped(tabId, url, success)
                if (success && !record.isPrivate && currentSettings.saveHistory) {
                    val title = record.currentTitle.ifBlank { PrivacyEngine.extractHost(url).ifBlank { url } }
                    callbacks.onHistoryVisit(tabId, title, url)
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                callbacks.onProgressChanged(tabId, progress)
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
            ) {
                val cert = securityInfo.certificate
                callbacks.onSecurityChanged(
                    tabId = tabId,
                    isSecure = securityInfo.isSecure,
                    issuer = cert?.issuerX500Principal?.name,
                    subject = cert?.subjectX500Principal?.name,
                    validUntil = formatCertDate(cert),
                )
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank() && title != "about:blank") {
                    record.currentTitle = title
                    callbacks.onTitleReceived(tabId, title)
                }
            }

            override fun onContextMenu(
                session: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement,
            ) {
                val link = element.linkUri?.takeIf { it.startsWith("http") }
                val image = element.srcUri?.takeIf { it.startsWith("http") }
                if (link != null || image != null) {
                    callbacks.onContextMenuRequested(ContextMenuTarget(linkUrl = link, imageUrl = image))
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                callbacks.onFullscreenChanged(fullScreen)
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val mime = response.headers["content-type"]
                    ?: response.headers["Content-Type"]
                    ?: "*/*"
                val len = (response.headers["content-length"] ?: response.headers["Content-Length"])
                    ?.toLongOrNull() ?: -1L
                enqueueDownload(
                    url = response.uri,
                    mimeType = mime,
                    contentLength = len,
                    isPrivate = record.isPrivate,
                )
            }

            override fun onCrash(session: GeckoSession) {
                sessions.remove(tabId)?.session?.close()
                callbacks.onRendererCrashed(tabId, didCrash = true)
            }

            override fun onKill(session: GeckoSession) {
                sessions.remove(tabId)?.session?.close()
                callbacks.onRendererCrashed(tabId, didCrash = false)
            }
        }

        session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent,
            ) {
                val host = PrivacyEngine.extractHost(event.uri).ifBlank { event.uri }
                val category = when {
                    event.antiTrackingCategory != 0 -> "tracker"
                    event.cookieBehaviorCategory != 0 -> "cookie"
                    else -> "etp"
                }
                callbacks.onTrackerBlocked(
                    tabId,
                    BlockedRequestLog(
                        host = host,
                        url = event.uri,
                        resourceType = category,
                    ),
                )
            }
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt,
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val acceptTypes = prompt.mimeTypes?.toList()?.toTypedArray() ?: arrayOf("*/*")
                val allowMultiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
                callbacks.onFilePromptRequested(prompt, result, acceptTypes, allowMultiple)
                return result
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission,
            ): GeckoResult<Int> {
                val label = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "Location"
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "Notifications"
                    GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "DRM"
                    else -> "Site Permission"
                }
                callbacks.onBlockedSitePermission(label)
                return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback,
            ) {
                callback.reject()
                callbacks.onBlockedSitePermission("Camera / Microphone")
            }
        }
    }

    companion object {
        private const val BRIDGE_EXTENSION_ID = "meridian-bridge@wraithforge.studios"
        private const val BRIDGE_EXTENSION_URI = "resource://android/assets/meridian_bridge/"
        private const val BRIDGE_APP_NAME = "meridian_bridge"

        @Volatile
        private var runtimeInstance: GeckoRuntime? = null

        private fun getOrCreateRuntime(
            context: Context,
            initialSettings: BrowserSettings,
        ): GeckoRuntime {
            return runtimeInstance ?: synchronized(this) {
                runtimeInstance ?: run {
                    val cbSettings = ContentBlocking.Settings.Builder()
                        .antiTracking(
                            if (initialSettings.trackerBlockingEnabled) {
                                ContentBlocking.AntiTracking.STRICT
                            } else {
                                ContentBlocking.AntiTracking.NONE
                            },
                        )
                        .cookieBehavior(
                            if (initialSettings.blockThirdPartyCookies) {
                                ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                            } else {
                                ContentBlocking.CookieBehavior.ACCEPT_ALL
                            },
                        )
                        .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
                        .build()

                    val rtSettings = GeckoRuntimeSettings.Builder()
                        .javaScriptEnabled(initialSettings.javaScriptEnabled)
                        .fontSizeFactor((initialSettings.textZoom / 100f).coerceIn(0.75f, 1.75f))
                        .globalPrivacyControlEnabled(initialSettings.sendGpcAndDnt)
                        .allowInsecureConnections(
                            if (initialSettings.httpsFirstEnabled) {
                                GeckoRuntimeSettings.HTTPS_ONLY
                            } else {
                                GeckoRuntimeSettings.ALLOW_ALL
                            },
                        )
                        .preferredColorScheme(
                            if (initialSettings.themeMode == MeridianThemeMode.PAPER) {
                                GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
                            } else {
                                GeckoRuntimeSettings.COLOR_SCHEME_DARK
                            },
                        )
                        .contentBlocking(cbSettings)
                        .build()

                    GeckoRuntime.create(context.applicationContext, rtSettings).also {
                        runtimeInstance = it
                    }
                }
            }
        }

        fun formatCertDate(cert: X509Certificate?): String? {
            val date = cert?.notAfter ?: return null
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
        }

        fun resolveSecurityState(url: String): SecurityState {
            return when {
                url.isBlank() -> SecurityState.HOME
                url.startsWith("https://", ignoreCase = true) -> SecurityState.SECURE_HTTPS
                url.startsWith("http://", ignoreCase = true) -> SecurityState.INSECURE_HTTP
                else -> SecurityState.LOCAL_OR_ABOUT
            }
        }
    }
}
