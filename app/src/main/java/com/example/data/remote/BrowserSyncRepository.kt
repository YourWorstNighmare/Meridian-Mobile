package com.example.data.remote

import android.content.Context
import android.os.Build
import androidx.annotation.Keep
import com.example.R
import com.example.auth.AuthHelpers
import com.example.data.model.BrowserSettings
import com.example.data.model.BrowserTab
import com.example.data.model.MeridianThemeMode
import com.example.data.model.RuleAction
import com.example.data.model.SearchEngine
import com.example.data.model.ToolbarPosition
import com.example.privacy.PrivacyEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class SyncedPreferencesDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = MeridianThemeMode.OBSIDIAN.name,
    val toolbarPosition: String = ToolbarPosition.BOTTOM.name,
    val compactToolbar: Boolean = false,
    val searchEngine: String = SearchEngine.DUCKDUCKGO.name,
    val trackerBlockingEnabled: Boolean = true,
    val httpsFirstEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val stripTrackingParams: Boolean = true,
    val sendGpcAndDnt: Boolean = true,
    val saveHistory: Boolean = true,
    val textZoom: Int = 100,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toBrowserSettings(keepLocalClearOnExit: Boolean): BrowserSettings {
        return BrowserSettings(
            themeMode = runCatching { MeridianThemeMode.valueOf(themeMode) }
                .getOrDefault(MeridianThemeMode.OBSIDIAN),
            toolbarPosition = runCatching { ToolbarPosition.valueOf(toolbarPosition) }
                .getOrDefault(ToolbarPosition.BOTTOM),
            compactToolbar = compactToolbar,
            searchEngine = runCatching { SearchEngine.valueOf(searchEngine) }
                .getOrDefault(SearchEngine.DUCKDUCKGO),
            trackerBlockingEnabled = trackerBlockingEnabled,
            httpsFirstEnabled = httpsFirstEnabled,
            blockThirdPartyCookies = blockThirdPartyCookies,
            javaScriptEnabled = javaScriptEnabled,
            stripTrackingParams = stripTrackingParams,
            sendGpcAndDnt = sendGpcAndDnt,
            saveHistory = saveHistory,
            clearDataOnExit = keepLocalClearOnExit,
            textZoom = textZoom.coerceIn(75, 175),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SyncedBookmarkDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val pinned: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SyncedCustomRuleDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val domain: String = "",
    val action: String = RuleAction.BLOCK.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SyncedHistoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val visitedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SyncedTabEntry(
    val title: String = "",
    val url: String = "",
)

@Keep
@IgnoreExtraProperties
data class SyncedDeviceSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val platform: String = "",
    val tabs: List<SyncedTabEntry> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

class BrowserSyncRepository(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to sync Meridian across devices.")
    }

    fun observeSyncedPreferences(userId: String): Flow<SyncedPreferencesDoc?> = callbackFlow {
        val reg = db.collection("users")
            .document(userId)
            .collection("sync")
            .document("preferences")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val doc = snapshot?.toObject(
                    SyncedPreferencesDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                trySend(doc)
            }
        awaitClose { reg.remove() }
    }

    fun observeSyncedBookmarks(userId: String): Flow<List<SyncedBookmarkDoc>> = callbackFlow {
        val reg = db.collection("users")
            .document(userId)
            .collection("bookmarks")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull {
                    it.toObject(
                        SyncedBookmarkDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeSyncedCustomRules(userId: String): Flow<List<SyncedCustomRuleDoc>> = callbackFlow {
        val reg = db.collection("users")
            .document(userId)
            .collection("customRules")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull {
                    it.toObject(
                        SyncedCustomRuleDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeSyncedHistory(userId: String): Flow<List<SyncedHistoryDoc>> = callbackFlow {
        val reg = db.collection("users")
            .document(userId)
            .collection("history")
            .orderBy("visitedAtMillis", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull {
                    it.toObject(
                        SyncedHistoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeDevices(userId: String): Flow<List<SyncedDeviceSessionDoc>> = callbackFlow {
        val reg = db.collection("users")
            .document(userId)
            .collection("devices")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull {
                    it.toObject(
                        SyncedDeviceSessionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun pushPreferences(settings: BrowserSettings): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users")
                .document(uid)
                .collection("sync")
                .document("preferences")
                .set(
                    mapOf(
                        "userId" to uid,
                        "themeMode" to settings.themeMode.name,
                        "toolbarPosition" to settings.toolbarPosition.name,
                        "compactToolbar" to settings.compactToolbar,
                        "searchEngine" to settings.searchEngine.name,
                        "trackerBlockingEnabled" to settings.trackerBlockingEnabled,
                        "httpsFirstEnabled" to settings.httpsFirstEnabled,
                        "blockThirdPartyCookies" to settings.blockThirdPartyCookies,
                        "javaScriptEnabled" to settings.javaScriptEnabled,
                        "stripTrackingParams" to settings.stripTrackingParams,
                        "sendGpcAndDnt" to settings.sendGpcAndDnt,
                        "saveHistory" to settings.saveHistory,
                        "textZoom" to settings.textZoom.coerceIn(75, 175),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }

    suspend fun pushBookmark(title: String, url: String, pinned: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanUrl = url.trim().take(2048)
            if (cleanUrl.isEmpty()) return Result.success(Unit)
            val cleanTitle = title.trim().ifBlank { cleanUrl }.take(160)
            val docId = docIdFor(cleanUrl)
            val ref = db.collection("users").document(uid).collection("bookmarks").document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "url" to cleanUrl,
                        "pinned" to pinned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to cleanTitle,
                        "url" to cleanUrl,
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }

    suspend fun deleteBookmark(url: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docId = docIdFor(url.trim())
            db.collection("users").document(uid).collection("bookmarks").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }

    suspend fun pushCustomRule(rawDomain: String, action: RuleAction): Result<Unit> {
        return try {
            val uid = requireUserId()
            val domain = PrivacyEngine.normalizeDomain(rawDomain).take(253)
            if (domain.isEmpty()) return Result.success(Unit)
            val docId = docIdFor(domain)
            val ref = db.collection("users").document(uid).collection("customRules").document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "domain" to domain,
                        "action" to action.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "domain" to domain,
                        "action" to action.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }

    suspend fun deleteCustomRule(domain: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val normalized = PrivacyEngine.normalizeDomain(domain)
            if (normalized.isBlank()) return Result.success(Unit)
            db.collection("users")
                .document(uid)
                .collection("customRules")
                .document(docIdFor(normalized))
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }

    suspend fun pushHistoryItem(title: String, url: String, visitedAtMillis: Long): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanUrl = url.trim().take(2048)
            if (cleanUrl.isEmpty() || cleanUrl.startsWith("about:")) return Result.success(Unit)
            val cleanTitle = title.trim().ifBlank { cleanUrl }.take(160)
            val docId = docIdFor(cleanUrl)
            val ref = db.collection("users").document(uid).collection("history").document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "url" to cleanUrl,
                        "visitedAtMillis" to visitedAtMillis.coerceAtLeast(1L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to cleanTitle,
                        "url" to cleanUrl,
                        "visitedAtMillis" to visitedAtMillis.coerceAtLeast(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }

    suspend fun pushDeviceTabs(deviceId: String, tabs: List<BrowserTab>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanTabs = tabs
                .filter { !it.isPrivate && !it.isHomePage && it.url.startsWith("http") }
                .take(25)
                .map {
                    mapOf(
                        "title" to it.title.trim().ifBlank { it.url }.take(140),
                        "url" to it.url.trim().take(2048),
                    )
                }
            val deviceName = Build.MODEL?.takeIf { it.isNotBlank() }?.take(80) ?: "Android Device"
            db.collection("users")
                .document(uid)
                .collection("devices")
                .document(deviceId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "deviceName" to deviceName,
                        "platform" to "Android • GeckoView",
                        "tabs" to cleanTabs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }

    companion object {
        fun docIdFor(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
