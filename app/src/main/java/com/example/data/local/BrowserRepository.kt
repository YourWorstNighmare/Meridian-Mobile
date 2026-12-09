package com.example.data.local

import com.example.data.model.RuleAction
import com.example.privacy.PrivacyEngine
import kotlinx.coroutines.flow.Flow

class BrowserRepository(private val database: MeridianDatabase) {
    private val bookmarkDao = database.bookmarkDao()
    private val historyDao = database.historyDao()
    private val customRuleDao = database.customRuleDao()
    private val downloadDao = database.downloadDao()

    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val history: Flow<List<HistoryEntity>> = historyDao.observeRecent()
    val customRules: Flow<List<CustomRuleEntity>> = customRuleDao.observeAll()
    val downloads: Flow<List<DownloadEntity>> = downloadDao.observeAll()

    suspend fun seedDefaultBookmarksIfEmpty() {
        if (bookmarkDao.count() == 0) {
            val defaults = listOf(
                BookmarkEntity(
                    title = "DuckDuckGo",
                    url = "https://duckduckgo.com/",
                    isPinned = true,
                ),
                BookmarkEntity(
                    title = "Wikipedia",
                    url = "https://en.wikipedia.org/",
                    isPinned = true,
                ),
                BookmarkEntity(
                    title = "EFF Cover Your Tracks",
                    url = "https://coveryourtracks.eff.org/",
                    isPinned = true,
                ),
                BookmarkEntity(
                    title = "Mozilla Foundation",
                    url = "https://foundation.mozilla.org/",
                    isPinned = true,
                ),
            )
            defaults.forEach { bookmarkDao.upsert(it) }
        }
    }

    suspend fun toggleBookmark(title: String, url: String): BookmarkEntity? {
        val existing = bookmarkDao.findByUrl(url)
        return if (existing != null) {
            bookmarkDao.deleteById(existing.id)
            null
        } else {
            val item = BookmarkEntity(
                title = title.ifBlank { PrivacyEngine.extractHost(url).ifBlank { url } },
                url = url,
                isPinned = true,
            )
            bookmarkDao.upsert(item)
            item
        }
    }

    suspend fun findBookmarkById(id: Long): BookmarkEntity? {
        return bookmarkDao.getAllSnapshot().firstOrNull { it.id == id }
    }

    suspend fun getBookmarksSnapshot(): List<BookmarkEntity> = bookmarkDao.getAllSnapshot()

    suspend fun upsertRemoteBookmark(title: String, url: String, pinned: Boolean, createdAtMillis: Long) {
        val existing = bookmarkDao.findByUrl(url)
        if (existing == null) {
            bookmarkDao.upsert(
                BookmarkEntity(
                    title = title,
                    url = url,
                    isPinned = pinned,
                    createdAt = createdAtMillis,
                ),
            )
        } else if (existing.title != title || existing.isPinned != pinned) {
            bookmarkDao.upsert(existing.copy(title = title, isPinned = pinned))
        }
    }

    suspend fun setBookmarkPinned(id: Long, pinned: Boolean) {
        bookmarkDao.setPinned(id, pinned)
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteById(id)
    }

    suspend fun recordHistory(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        historyDao.insert(
            HistoryEntity(
                title = title.ifBlank { PrivacyEngine.extractHost(url).ifBlank { url } },
                url = url,
            ),
        )
    }

    suspend fun getRecentHistorySnapshot(): List<HistoryEntity> = historyDao.getRecentSnapshot()

    suspend fun upsertRemoteHistory(title: String, url: String, visitedAtMillis: Long) {
        val existing = historyDao.findByUrl(url)
        if (existing == null) {
            historyDao.insert(HistoryEntity(title = title, url = url, visitedAt = visitedAtMillis))
        } else if (visitedAtMillis > existing.visitedAt) {
            historyDao.insert(existing.copy(title = title, visitedAt = visitedAtMillis))
        }
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun getCustomRulesSnapshot(): List<CustomRuleEntity> = customRuleDao.getAllSnapshot()

    suspend fun upsertRemoteRule(domain: String, action: String) {
        val normalized = PrivacyEngine.normalizeDomain(domain)
        if (normalized.isBlank()) return
        customRuleDao.upsert(CustomRuleEntity(domain = normalized, action = action))
    }

    suspend fun setCustomRule(rawDomain: String, action: RuleAction) {
        val domain = PrivacyEngine.normalizeDomain(rawDomain)
        if (domain.isBlank()) return
        customRuleDao.upsert(CustomRuleEntity(domain = domain, action = action.name))
    }

    suspend fun deleteCustomRule(domain: String) {
        customRuleDao.deleteByDomain(domain)
    }

    suspend fun recordDownload(
        systemDownloadId: Long,
        fileName: String,
        url: String,
        mimeType: String,
        contentLength: Long,
    ) {
        downloadDao.insert(
            DownloadEntity(
                systemDownloadId = systemDownloadId,
                fileName = fileName,
                url = url,
                mimeType = mimeType,
                contentLength = contentLength,
            ),
        )
    }

    suspend fun deleteDownload(id: Long) {
        downloadDao.deleteById(id)
    }

    suspend fun clearDownloads() {
        downloadDao.clearAll()
    }
}
