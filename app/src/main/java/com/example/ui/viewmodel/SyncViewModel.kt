package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BrowserRepository
import com.example.data.local.SettingsRepository
import com.example.data.model.BrowserSettings
import com.example.data.model.BrowserTab
import com.example.data.model.RuleAction
import com.example.data.model.SyncPreferences
import com.example.data.remote.BrowserSyncRepository
import com.example.data.remote.SyncedDeviceSessionDoc
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SyncUiState(
    val syncPreferences: SyncPreferences = SyncPreferences(),
    val localDeviceId: String = "",
    val otherDevices: List<SyncedDeviceSessionDoc> = emptyList(),
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
)

class SyncViewModel(
    private val userId: String,
    private val syncRepo: BrowserSyncRepository,
    private val browserRepo: BrowserRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _localDeviceId = MutableStateFlow("")
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncedAtMillis = MutableStateFlow<Long?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val syncPrefsFlow = settingsRepo.syncPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SyncPreferences())

    private val devicesFlow = syncRepo.observeDevices(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val statusTupleFlow = combine(
        _localDeviceId,
        _isSyncing,
        _lastSyncedAtMillis,
        _feedbackMessage,
        _errorMessage,
    ) { deviceId, syncing, lastSynced, feedback, error ->
        SyncStatusTuple(deviceId, syncing, lastSynced, feedback, error)
    }

    val uiState: StateFlow<SyncUiState> = combine(
        syncPrefsFlow,
        devicesFlow,
        statusTupleFlow,
    ) { prefs, devices, status ->
        SyncUiState(
            syncPreferences = prefs,
            localDeviceId = status.deviceId,
            otherDevices = devices.filter { it.id != status.deviceId },
            isSyncing = status.isSyncing,
            lastSyncedAtMillis = status.lastSyncedAt,
            feedbackMessage = status.feedback,
            errorMessage = status.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SyncUiState(),
    )

    private data class SyncStatusTuple(
        val deviceId: String,
        val isSyncing: Boolean,
        val lastSyncedAt: Long?,
        val feedback: String?,
        val error: String?,
    )

    init {
        viewModelScope.launch {
            val deviceId = settingsRepo.getOrCreateDeviceId()
            _localDeviceId.value = deviceId
        }

        // Reactive Settings Sync Listener (remote -> local DataStore without echo push)
        viewModelScope.launch {
            syncRepo.observeSyncedPreferences(userId).collect { remote ->
                val prefs = syncPrefsFlow.value
                if (remote != null && prefs.syncEnabled && prefs.syncSettings) {
                    val currentLocal = settingsRepo.settingsFlow.first()
                    val merged = remote.toBrowserSettings(keepLocalClearOnExit = currentLocal.clearDataOnExit)
                    if (merged != currentLocal) {
                        settingsRepo.applySyncedSettings(merged)
                    }
                    _lastSyncedAtMillis.value = remote.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                }
            }
        }

        // Reactive Bookmarks Sync Listener (remote -> local Room)
        viewModelScope.launch {
            syncRepo.observeSyncedBookmarks(userId).collect { remoteBookmarks ->
                val prefs = syncPrefsFlow.value
                if (prefs.syncEnabled && prefs.syncBookmarks) {
                    remoteBookmarks.forEach { remote ->
                        val createdMillis = remote.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        browserRepo.upsertRemoteBookmark(
                            title = remote.title,
                            url = remote.url,
                            pinned = remote.pinned,
                            createdAtMillis = createdMillis,
                        )
                    }
                    if (remoteBookmarks.isNotEmpty()) {
                        _lastSyncedAtMillis.value = System.currentTimeMillis()
                    }
                }
            }
        }

        // Reactive Custom Rules Sync Listener (remote -> local Room)
        viewModelScope.launch {
            syncRepo.observeSyncedCustomRules(userId).collect { remoteRules ->
                val prefs = syncPrefsFlow.value
                if (prefs.syncEnabled && prefs.syncRules) {
                    remoteRules.forEach { remote ->
                        browserRepo.upsertRemoteRule(
                            domain = remote.domain,
                            action = remote.action,
                        )
                    }
                }
            }
        }

        // Reactive Opt-in History Sync Listener (remote -> local Room)
        viewModelScope.launch {
            syncRepo.observeSyncedHistory(userId).collect { remoteHistory ->
                val prefs = syncPrefsFlow.value
                if (prefs.syncEnabled && prefs.syncHistory) {
                    remoteHistory.forEach { remote ->
                        browserRepo.upsertRemoteHistory(
                            title = remote.title,
                            url = remote.url,
                            visitedAtMillis = remote.visitedAtMillis,
                        )
                    }
                }
            }
        }
    }

    fun setSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSyncEnabled(enabled) }
    }

    fun setSyncBookmarks(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSyncBookmarks(enabled) }
    }

    fun setSyncSettings(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSyncSettings(enabled) }
    }

    fun setSyncRules(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSyncRules(enabled) }
    }

    fun setSyncTabs(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSyncTabs(enabled) }
    }

    fun setSyncHistory(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSyncHistory(enabled) }
    }

    fun syncNow(currentSettings: BrowserSettings, currentTabs: List<BrowserTab>) {
        if (_isSyncing.value) return
        val prefs = syncPrefsFlow.value
        if (!prefs.syncEnabled) {
            _feedbackMessage.value = "Turn on Cloud Sync to synchronize data"
            return
        }

        viewModelScope.launch {
            _isSyncing.value = true
            _errorMessage.value = null
            try {
                val deviceId = _localDeviceId.value.ifBlank {
                    settingsRepo.getOrCreateDeviceId().also { _localDeviceId.value = it }
                }

                val jobs = mutableListOf<kotlinx.coroutines.Deferred<Result<Unit>>>()
                coroutineScope {
                    if (prefs.syncSettings) {
                        jobs += async { syncRepo.pushPreferences(currentSettings) }
                    }
                    if (prefs.syncTabs) {
                        jobs += async { syncRepo.pushDeviceTabs(deviceId, currentTabs) }
                    }
                    if (prefs.syncBookmarks) {
                        val bookmarks = browserRepo.getBookmarksSnapshot()
                        bookmarks.forEach { bm ->
                            jobs += async { syncRepo.pushBookmark(bm.title, bm.url, bm.isPinned) }
                        }
                    }
                    if (prefs.syncRules) {
                        val rules = browserRepo.getCustomRulesSnapshot()
                        rules.forEach { rule ->
                            val action = runCatching { RuleAction.valueOf(rule.action) }.getOrDefault(RuleAction.BLOCK)
                            jobs += async { syncRepo.pushCustomRule(rule.domain, action) }
                        }
                    }
                    if (prefs.syncHistory) {
                        val history = browserRepo.getRecentHistorySnapshot().take(50)
                        history.forEach { item ->
                            jobs += async { syncRepo.pushHistoryItem(item.title, item.url, item.visitedAt) }
                        }
                    }
                    val results = jobs.awaitAll()
                    val firstFailure = results.firstOrNull { it.isFailure }?.exceptionOrNull()
                    if (firstFailure != null) {
                        _errorMessage.value = firstFailure.message ?: "Sync encountered an error."
                    } else {
                        _lastSyncedAtMillis.value = System.currentTimeMillis()
                        _feedbackMessage.value = "Synced bookmarks, preferences & open tabs"
                    }
                }
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Sync failed."
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun clearMessages() {
        _feedbackMessage.value = null
        _errorMessage.value = null
    }
}
