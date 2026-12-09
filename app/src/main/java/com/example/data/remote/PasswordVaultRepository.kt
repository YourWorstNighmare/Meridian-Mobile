package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.auth.AuthHelpers
import com.example.privacy.PrivacyEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedPassword(
    @DocumentId val id: String = "",
    val userId: String = "",
    val siteHost: String = "",
    val siteTitle: String = "",
    val username: String = "",
    val passwordValue: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface VaultLoadState {
    data object Loading : VaultLoadState
    data class Success(val entries: List<SavedPassword>) : VaultLoadState
    data class Error(val message: String) : VaultLoadState
}

class PasswordVaultRepository(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your Password Vault.")
    }

    suspend fun syncUserProfile(user: FirebaseUser): Result<Unit> {
        return try {
            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            val cleanName = (user.displayName ?: "").trim().take(120)
            val cleanEmail = (user.email ?: "").trim().take(254)
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                userRef.set(
                    mapOf(
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "email" to cleanEmail,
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

    fun observePasswords(userId: String): Flow<VaultLoadState> = callbackFlow {
        trySend(VaultLoadState.Loading)
        val registration = db.collection("users")
            .document(userId)
            .collection("passwords")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(VaultLoadState.Error(AuthHelpers.handleFirestoreError(error)))
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            SavedPassword::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                    trySend(VaultLoadState.Success(items))
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun savePassword(
        entryId: String?,
        siteHost: String,
        siteTitle: String,
        username: String,
        passwordValue: String,
        notes: String,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val normalizedHost = PrivacyEngine.normalizeDomain(siteHost)
                .ifBlank { siteHost.trim().lowercase() }
                .take(253)
            val cleanTitle = siteTitle.trim().ifBlank { normalizedHost }.take(120)
            val cleanUsername = username.trim().take(254)
            val cleanPassword = passwordValue.take(512)
            val cleanNotes = notes.trim().take(500)

            if (normalizedHost.isEmpty()) {
                return Result.failure(IllegalArgumentException("Site domain cannot be empty."))
            }
            if (cleanUsername.isEmpty()) {
                return Result.failure(IllegalArgumentException("Username or email cannot be empty."))
            }
            if (cleanPassword.isEmpty()) {
                return Result.failure(IllegalArgumentException("Password cannot be empty."))
            }

            val passwordsCol = db.collection("users")
                .document(uid)
                .collection("passwords")

            if (entryId.isNullOrBlank()) {
                val docRef = passwordsCol.document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "siteHost" to normalizedHost,
                        "siteTitle" to cleanTitle,
                        "username" to cleanUsername,
                        "passwordValue" to cleanPassword,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                passwordsCol.document(entryId).update(
                    mapOf(
                        "siteHost" to normalizedHost,
                        "siteTitle" to cleanTitle,
                        "username" to cleanUsername,
                        "passwordValue" to cleanPassword,
                        "notes" to cleanNotes,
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

    suspend fun deletePassword(entryId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users")
                .document(uid)
                .collection("passwords")
                .document(entryId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AuthHelpers.handleFirestoreError(e), e))
        }
    }
}
