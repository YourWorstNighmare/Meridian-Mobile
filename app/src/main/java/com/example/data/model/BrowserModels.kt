package com.example.data.model

enum class MeridianThemeMode(val label: String, val subtitle: String) {
    OBSIDIAN("Obsidian", "Carbon dark surface with crisp contrast"),
    VOID("Void", "Pure #000000 AMOLED black"),
    PAPER("Paper", "High-contrast daylight surface"),
}

enum class ToolbarPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
}

enum class SearchEngine(
    val displayName: String,
    val baseUrl: String,
    val domain: String,
) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=", "duckduckgo.com"),
    STARTPAGE("Startpage", "https://www.startpage.com/sp/search?query=", "startpage.com"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=", "search.brave.com"),
    QWANT("Qwant", "https://www.qwant.com/?q=", "qwant.com"),
    WIKIPEDIA("Wikipedia", "https://en.wikipedia.org/w/index.php?search=", "wikipedia.org"),
}

enum class SecurityState {
    HOME,
    SECURE_HTTPS,
    INSECURE_HTTP,
    LOCAL_OR_ABOUT,
}

data class BlockedRequestLog(
    val host: String,
    val url: String,
    val resourceType: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class BrowserTab(
    val id: String,
    val title: String = "New Tab",
    val url: String = "",
    val isPrivate: Boolean = false,
    val isHomePage: Boolean = true,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val securityState: SecurityState = SecurityState.HOME,
    val sslIssuer: String? = null,
    val sslSubject: String? = null,
    val sslValidUntil: String? = null,
    val desktopMode: Boolean = false,
    val jsOverride: Boolean? = null,
    val blockedRequests: List<BlockedRequestLog> = emptyList(),
    val strippedParamCount: Int = 0,
    val lastError: String? = null,
    val rendererEpoch: Int = 0,
)

data class BrowserSettings(
    val themeMode: MeridianThemeMode = MeridianThemeMode.OBSIDIAN,
    val toolbarPosition: ToolbarPosition = ToolbarPosition.BOTTOM,
    val compactToolbar: Boolean = false,
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val trackerBlockingEnabled: Boolean = true,
    val httpsFirstEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val stripTrackingParams: Boolean = true,
    val sendGpcAndDnt: Boolean = true,
    val saveHistory: Boolean = true,
    val clearDataOnExit: Boolean = false,
    val textZoom: Int = 100,
)

enum class ActiveOverlay {
    NONE,
    TABS,
    SHIELD,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    READER,
    SETTINGS,
    ABOUT,
    ACCOUNT_VAULT,
    TERMS,
    PRIVACY_POLICY,
}

enum class RuleAction {
    BLOCK,
    ALLOW,
}

data class ContextMenuTarget(
    val linkUrl: String? = null,
    val imageUrl: String? = null,
)

data class ReaderArticle(
    val title: String,
    val siteHost: String,
    val sourceUrl: String,
    val paragraphs: List<String>,
)

data class SyncPreferences(
    val syncEnabled: Boolean = true,
    val syncBookmarks: Boolean = true,
    val syncSettings: Boolean = true,
    val syncRules: Boolean = true,
    val syncTabs: Boolean = true,
    val syncHistory: Boolean = false,
)
