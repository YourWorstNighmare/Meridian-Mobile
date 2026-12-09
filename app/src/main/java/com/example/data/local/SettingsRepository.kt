package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BrowserSettings
import com.example.data.model.MeridianThemeMode
import com.example.data.model.SearchEngine
import com.example.data.model.SyncPreferences
import com.example.data.model.ToolbarPosition
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.meridianDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meridian_settings",
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TOOLBAR_POSITION = stringPreferencesKey("toolbar_position")
        val COMPACT_TOOLBAR = booleanPreferencesKey("compact_toolbar")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val TRACKER_BLOCKING = booleanPreferencesKey("tracker_blocking")
        val HTTPS_FIRST = booleanPreferencesKey("https_first")
        val BLOCK_3P_COOKIES = booleanPreferencesKey("block_3p_cookies")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val STRIP_TRACKING_PARAMS = booleanPreferencesKey("strip_tracking_params")
        val SEND_GPC_DNT = booleanPreferencesKey("send_gpc_dnt")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val CLEAR_DATA_ON_EXIT = booleanPreferencesKey("clear_data_on_exit")
        val TEXT_ZOOM = intPreferencesKey("text_zoom")

        val SYNC_ENABLED = booleanPreferencesKey("sync_enabled")
        val SYNC_BOOKMARKS = booleanPreferencesKey("sync_bookmarks")
        val SYNC_SETTINGS = booleanPreferencesKey("sync_settings")
        val SYNC_RULES = booleanPreferencesKey("sync_rules")
        val SYNC_TABS = booleanPreferencesKey("sync_tabs")
        val SYNC_HISTORY = booleanPreferencesKey("sync_history")
        val DEVICE_ID = stringPreferencesKey("device_sync_id")
    }

    val settingsFlow: Flow<BrowserSettings> = context.meridianDataStore.data.map { prefs ->
        BrowserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                runCatching { MeridianThemeMode.valueOf(name) }.getOrNull()
            } ?: MeridianThemeMode.OBSIDIAN,
            toolbarPosition = prefs[Keys.TOOLBAR_POSITION]?.let { name ->
                runCatching { ToolbarPosition.valueOf(name) }.getOrNull()
            } ?: ToolbarPosition.BOTTOM,
            compactToolbar = prefs[Keys.COMPACT_TOOLBAR] ?: false,
            searchEngine = prefs[Keys.SEARCH_ENGINE]?.let { name ->
                runCatching { SearchEngine.valueOf(name) }.getOrNull()
            } ?: SearchEngine.DUCKDUCKGO,
            trackerBlockingEnabled = prefs[Keys.TRACKER_BLOCKING] ?: true,
            httpsFirstEnabled = prefs[Keys.HTTPS_FIRST] ?: true,
            blockThirdPartyCookies = prefs[Keys.BLOCK_3P_COOKIES] ?: true,
            javaScriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
            stripTrackingParams = prefs[Keys.STRIP_TRACKING_PARAMS] ?: true,
            sendGpcAndDnt = prefs[Keys.SEND_GPC_DNT] ?: true,
            saveHistory = prefs[Keys.SAVE_HISTORY] ?: true,
            clearDataOnExit = prefs[Keys.CLEAR_DATA_ON_EXIT] ?: false,
            textZoom = (prefs[Keys.TEXT_ZOOM] ?: 100).coerceIn(75, 175),
        )
    }

    val syncPreferencesFlow: Flow<SyncPreferences> = context.meridianDataStore.data.map { prefs ->
        SyncPreferences(
            syncEnabled = prefs[Keys.SYNC_ENABLED] ?: true,
            syncBookmarks = prefs[Keys.SYNC_BOOKMARKS] ?: true,
            syncSettings = prefs[Keys.SYNC_SETTINGS] ?: true,
            syncRules = prefs[Keys.SYNC_RULES] ?: true,
            syncTabs = prefs[Keys.SYNC_TABS] ?: true,
            syncHistory = prefs[Keys.SYNC_HISTORY] ?: false,
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.meridianDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = "android_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        context.meridianDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun applySyncedSettings(synced: BrowserSettings) {
        context.meridianDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = synced.themeMode.name
            prefs[Keys.TOOLBAR_POSITION] = synced.toolbarPosition.name
            prefs[Keys.COMPACT_TOOLBAR] = synced.compactToolbar
            prefs[Keys.SEARCH_ENGINE] = synced.searchEngine.name
            prefs[Keys.TRACKER_BLOCKING] = synced.trackerBlockingEnabled
            prefs[Keys.HTTPS_FIRST] = synced.httpsFirstEnabled
            prefs[Keys.BLOCK_3P_COOKIES] = synced.blockThirdPartyCookies
            prefs[Keys.JAVASCRIPT_ENABLED] = synced.javaScriptEnabled
            prefs[Keys.STRIP_TRACKING_PARAMS] = synced.stripTrackingParams
            prefs[Keys.SEND_GPC_DNT] = synced.sendGpcAndDnt
            prefs[Keys.SAVE_HISTORY] = synced.saveHistory
            prefs[Keys.TEXT_ZOOM] = synced.textZoom.coerceIn(75, 175)
        }
    }

    suspend fun setThemeMode(mode: MeridianThemeMode) {
        context.meridianDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setToolbarPosition(position: ToolbarPosition) {
        context.meridianDataStore.edit { it[Keys.TOOLBAR_POSITION] = position.name }
    }

    suspend fun setCompactToolbar(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.COMPACT_TOOLBAR] = enabled }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.meridianDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setTrackerBlocking(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.TRACKER_BLOCKING] = enabled }
    }

    suspend fun setHttpsFirst(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.HTTPS_FIRST] = enabled }
    }

    suspend fun setBlockThirdPartyCookies(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.BLOCK_3P_COOKIES] = enabled }
    }

    suspend fun setJavaScriptEnabled(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.JAVASCRIPT_ENABLED] = enabled }
    }

    suspend fun setStripTrackingParams(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.STRIP_TRACKING_PARAMS] = enabled }
    }

    suspend fun setSendGpcAndDnt(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SEND_GPC_DNT] = enabled }
    }

    suspend fun setSaveHistory(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun setClearDataOnExit(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.CLEAR_DATA_ON_EXIT] = enabled }
    }

    suspend fun setTextZoom(zoom: Int) {
        context.meridianDataStore.edit { it[Keys.TEXT_ZOOM] = zoom.coerceIn(75, 175) }
    }

    suspend fun setSyncEnabled(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SYNC_ENABLED] = enabled }
    }

    suspend fun setSyncBookmarks(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SYNC_BOOKMARKS] = enabled }
    }

    suspend fun setSyncSettings(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SYNC_SETTINGS] = enabled }
    }

    suspend fun setSyncRules(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SYNC_RULES] = enabled }
    }

    suspend fun setSyncTabs(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SYNC_TABS] = enabled }
    }

    suspend fun setSyncHistory(enabled: Boolean) {
        context.meridianDataStore.edit { it[Keys.SYNC_HISTORY] = enabled }
    }
}
