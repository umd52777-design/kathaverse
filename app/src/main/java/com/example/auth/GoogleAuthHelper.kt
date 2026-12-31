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
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleAuthHelper"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatCredentialError(rawMessage: String?, fallback: String): String {
    val detail = rawMessage?.trim().orEmpty()
    val lower = detail.lowercase()
    val isShaOrConfigIssue = lower.contains("developer") ||
        lower.contains("28444") ||
        lower.contains("console") ||
        lower.contains("not set up") ||
        lower.contains("reauth") ||
        lower.contains("sha") ||
        lower.contains("fingerprint") ||
        lower.contains("signature") ||
        lower.contains("unauthorized") ||
        lower.contains("caller") ||
        lower.contains("16:") ||
        lower.contains("[16]") ||
        lower.contains("10:") ||
        lower.contains("[10]")
    return when {
        isShaOrConfigIssue -> "Google Sign-In blocked (APK SHA-1 / Firebase OAuth mismatch ya account re-auth error). Naya signed APK install karo. Detail: $detail"
        detail.isNotBlank() -> "$fallback ($detail)"
        else -> fallback
    }
}

private fun isConfigOrSystemCancellation(rawMessage: String?): Boolean {
    val lower = rawMessage?.trim()?.lowercase().orEmpty()
    if (lower.isEmpty()) return false
    return lower.contains("reauth") ||
        lower.contains("developer") ||
        lower.contains("28444") ||
        lower.contains("console") ||
        lower.contains("not set up") ||
        lower.contains("sha") ||
        lower.contains("fingerprint") ||
        lower.contains("signature") ||
        lower.contains("unauthorized") ||
        lower.contains("failed") ||
        lower.contains("error") ||
        lower.contains("timeout") ||
        lower.contains("network") ||
        lower.contains("internal") ||
        lower.contains("caller") ||
        lower.contains("16:") ||
        lower.contains("[16]") ||
        lower.contains("10:") ||
        lower.contains("[10]")
}

/**
 * Silently restores an already-authorized Google session on startup without popping UI.
 * Never runs if Firebase already holds a persisted currentUser session.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
): Job? {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in unavailable: ${e.message}")
            onUnauthenticated()
        }
    }
}

/**
 * Interactive one-time Google Sign-In flow via Jetpack Credential Manager.
 * Uses a single GetSignInWithGoogleOption per request for Android 16 compatibility.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: (String?) -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In config missing (default_web_client_id not found). Check app/google-services.json.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned by Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            val rawMsg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed (type=${e.type}): $rawMsg", e)
            if (isConfigOrSystemCancellation(rawMsg)) {
                onAuthError(formatCredentialError(rawMsg, "Google Sign-In could not complete"))
            } else {
                onAuthCancelled(rawMsg)
            }
        } catch (e: NoCredentialException) {
            val rawMsg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message
            Log.w(TAG, "No Google credentials available: $rawMsg", e)
            onAuthError(
                formatCredentialError(
                    rawMsg,
                    "Is device par Google account sign-in ready nahi hai. Settings -> Accounts mein Google account check karo.",
                )
            )
        } catch (e: GetCredentialException) {
            val rawMsg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message
            Log.e(TAG, "Credential Manager error (type=${e.type}): $rawMsg", e)
            onAuthError(formatCredentialError(rawMsg, "Google Sign-In failed"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
        }
    }
}

/**
 * Signs out cleanly inside NonCancellable so clearing credential state finishes even if UI unmounts.
 */
fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
