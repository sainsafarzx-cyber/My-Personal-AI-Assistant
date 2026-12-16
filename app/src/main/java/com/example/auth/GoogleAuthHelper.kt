package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val AUTH_TAG = "Auth"

sealed class GoogleSignInOutcome {
    data object Success : GoogleSignInOutcome()
    data object Cancelled : GoogleSignInOutcome()
    data class Error(val message: String) : GoogleSignInOutcome()
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object GoogleAuthHelper {

    fun resolveWebClientId(context: Context): String? {
        return try {
            val appCtx = context.applicationContext ?: context
            val resId = appCtx.resources.getIdentifier(
                "default_web_client_id",
                "string",
                appCtx.packageName
            )
            if (resId == 0) return null
            appCtx.getString(resId).trim().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Silent startup auto-sign-in using previously authorized Google account.
     * Uses a single-option GetGoogleIdOption request as recommended for Android API 36+.
     */
    suspend fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager
    ): Boolean {
        val current = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (current != null) return true

        val activity = context.findActivity() ?: return false
        val clientId = resolveWebClientId(context) ?: return false

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                true
            } else {
                false
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Interactive Google Sign-In flow via Jetpack Credential Manager (`GetSignInWithGoogleOption`).
     */
    suspend fun signInWithGoogleInteractive(
        context: Context,
        credentialManager: CredentialManager
    ): GoogleSignInOutcome {
        val activity = context.findActivity()
            ?: return GoogleSignInOutcome.Error("Google लॉगिन के लिए सक्रिय स्क्रीन उपलब्ध नहीं है।")

        val clientId = resolveWebClientId(context)
            ?: return GoogleSignInOutcome.Error("Google Sign-In कॉन्फ़िगरेशन इस बिल्ड में उपलब्ध नहीं है।")

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                GoogleSignInOutcome.Success
            } else {
                GoogleSignInOutcome.Error("Unexpected Google credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google account credential found: ${e.message}", e)
            GoogleSignInOutcome.Error("इस डिवाइस पर कोई Google अकाउंट नहीं मिला — कृपया पहले डिवाइस Settings में Google अकाउंट जोड़ें।")
        } catch (ce: CancellationException) {
            // Rethrow so LeftCompositionCancellationException on screen unmount never logs as failure
            throw ce
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            GoogleSignInOutcome.Error(e.localizedMessage ?: "Google लॉगिन असफल रहा, कृपया दोबारा कोशिश करें।")
        }
    }

    suspend fun signOutGoogle(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(1_200L) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
            }
        }
    }
}
