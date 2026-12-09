package com.example.auth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthHelpers {

    fun authStateFlow(auth: FirebaseAuth = Firebase.auth): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun attemptAutoSignIn(
        activity: ComponentActivity,
        auth: FirebaseAuth = Firebase.auth,
    ): FirebaseUser? {
        if (auth.currentUser != null) return auth.currentUser
        val serverClientId = activity.getString(R.string.default_web_client_id)
        if (serverClientId.isBlank()) return null

        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                auth.signInWithCredential(firebaseCred).await().user
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (_: NoCredentialException) {
            null
        } catch (_: GetCredentialException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInWithGoogle(
        activity: ComponentActivity,
        auth: FirebaseAuth = Firebase.auth,
    ): Result<FirebaseUser> {
        val serverClientId = activity.getString(R.string.default_web_client_id)
        if (serverClientId.isBlank()) {
            return Result.failure(IllegalStateException("Google Sign-In is not configured for this build."))
        }

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val user = auth.signInWithCredential(firebaseCred).await().user
                if (user != null) {
                    Result.success(user)
                } else {
                    Result.failure(IllegalStateException("Google Sign-In did not return an account."))
                }
            } else {
                Result.failure(IllegalStateException("Unsupported credential returned."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Result.failure(SignInCancelledException(e))
        } catch (e: NoCredentialException) {
            Result.failure(Exception("No Google account is available on this device. Add one in Android Settings.", e))
        } catch (e: GetCredentialException) {
            Result.failure(Exception(e.localizedMessage ?: "Google Sign-In failed.", e))
        } catch (e: FirebaseAuthException) {
            Result.failure(Exception(e.localizedMessage ?: "Authentication failed.", e))
        } catch (e: FirebaseNetworkException) {
            Result.failure(Exception("Network unavailable. Check your connection and try again.", e))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Sign-in failed.", e))
        }
    }

    suspend fun signOut(
        context: Context,
        auth: FirebaseAuth = Firebase.auth,
    ) {
        withContext(NonCancellable) {
            runCatching { auth.signOut() }
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }

    fun handleFirestoreError(error: Exception): String {
        return when (error) {
            is FirebaseFirestoreException -> when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Access denied. Please verify you are signed into your Meridian account."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Your session expired. Please sign in with Google again."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Cloud vault is temporarily offline. Changes will sync when reconnected."
                FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                    "One or more fields exceeded length or format limits."
                else -> error.localizedMessage ?: "Cloud vault operation failed."
            }
            is FirebaseNetworkException -> "Network error while reaching your Meridian account."
            else -> error.localizedMessage ?: "Unexpected error while syncing account data."
        }
    }
}

class SignInCancelledException(cause: Throwable? = null) : Exception("Sign-in cancelled", cause)
