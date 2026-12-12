package com.example.security

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.security.MessageDigest
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "Auth"

sealed interface AuthFailureKind {
    data class Cancelled(val diagnostic: String) : AuthFailureKind
    data class NoCredential(val message: String) : AuthFailureKind
    data class ProviderUnavailable(val message: String) : AuthFailureKind
    data class InvalidToken(val message: String) : AuthFailureKind
    data class FirebaseError(val errorCode: String, val message: String) : AuthFailureKind
    data class Unexpected(val message: String) : AuthFailureKind
}

fun extractCancellationDiagnostic(error: GetCredentialCancellationException): String {
    val rawMessage = error.errorMessage?.toString()?.trim().orEmpty()
    if (rawMessage.isNotBlank()) return rawMessage
    return error.message?.trim().orEmpty()
}

fun getInstalledSigningSha1(context: Context): String? = try {
    val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNING_CERTIFICATES
        )
        val signingInfo = pkgInfo.signingInfo
        signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            ?: signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
    } else {
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNATURES
        )
        @Suppress("DEPRECATION")
        pkgInfo.signatures?.firstOrNull()?.toByteArray()
    }
    certBytes?.let { bytes ->
        MessageDigest.getInstance("SHA-1")
            .digest(bytes)
            .joinToString(":") { "%02X".format(it) }
    }
} catch (_: Exception) {
    null
}

fun formatCancellationMessage(diagnostic: String, installedSha1: String? = null): String {
    val clean = diagnostic.trim()
    val isGenericCancel = clean.isBlank() ||
        clean.equals("activity is cancelled by the user.", ignoreCase = true) ||
        clean.equals("activity is cancelled by the user", ignoreCase = true)
    val isReauth16 = clean.contains("[16]") || clean.contains("reauth", ignoreCase = true)
    val shaSuffix = if (!installedSha1.isNullOrBlank()) " Installed APK SHA-1: $installedSha1." else ""

    return when {
        isReauth16 -> {
            "Google Play Services rejected sign-in ($clean).$shaSuffix Verify this exact SHA-1 is added in Firebase Console → Project Settings → com.aistudio.botulinum.qxkmvz (or rebuild with the registered keystore), and confirm your device Google Account has no pending sign-in/re-verification prompt."
        }
        isGenericCancel -> {
            "Google Sign-In was cancelled before selecting an account.$shaSuffix Tap Sign in again, try Alternate One-Tap Sign-In below, or verify that Play Services sign-in prompts are enabled."
        }
        else -> {
            "Google Sign-In cancelled ($clean).$shaSuffix Try Alternate Google One-Tap Sign-In below, verify Google Play Services / background popup permissions, or confirm this build's SHA-1 matches Firebase OAuth."
        }
    }
}

fun classifyAuthFailure(error: Throwable): AuthFailureKind = when (error) {
    is GetCredentialCancellationException -> AuthFailureKind.Cancelled(
        extractCancellationDiagnostic(error)
    )
    is NoCredentialException -> AuthFailureKind.NoCredential(
        "No matching Google account credential is available on this device. Add or select a Google account, enable Sign-in prompts in Google settings, and verify your OAuth SHA-1 fingerprint."
    )
    is GetCredentialProviderConfigurationException,
    is GetCredentialUnsupportedException -> AuthFailureKind.ProviderUnavailable(
        "Google Credential Manager provider is unavailable on this device. Ensure Google Play Services is installed and updated."
    )
    is GoogleIdTokenParsingException -> AuthFailureKind.InvalidToken(
        "Unable to parse Google ID token. Verify OAuth client configuration in Firebase Console."
    )
    is FirebaseAuthException -> AuthFailureKind.FirebaseError(
        errorCode = error.errorCode,
        message = "Firebase Authentication failed (${error.errorCode}): ${error.localizedMessage ?: "Check Google Sign-In provider setup."}"
    )
    is GetCredentialException -> AuthFailureKind.Unexpected(
        error.errorMessage?.toString()?.ifBlank { null } ?: error.localizedMessage ?: "Google Credential request failed (${error.type})."
    )
    else -> AuthFailureKind.Unexpected(
        error.localizedMessage ?: "Sign in failed."
    )
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        Log.w(TAG, "default_web_client_id resource missing during auto sign-in check.")
        onUnauthenticated()
        return
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    val mutableContext = MutableContextWrapper(activity)
    scope.launch {
        try {
            val response = withTimeoutOrNull(3_500L) {
                credentialManager.getCredential(mutableContext, request)
            }
            val cred = response?.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                withContext(NonCancellable) {
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.d(TAG, "Auto sign-in dismissed: ${extractCancellationDiagnostic(e)}")
            onUnauthenticated()
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No previously authorized Google credential found for silent sign-in.")
            onUnauthenticated()
        } catch (e: Exception) {
            Log.w(TAG, "Silent auto sign-in unavailable: ${e.javaClass.simpleName}: ${e.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String) -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = resolveWebClientId(context, onAuthError) ?: return
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    executeGoogleCredentialRequest(
        activity = activity,
        credentialManager = credentialManager,
        request = request,
        onAuthSuccess = onAuthSuccess,
        onAuthError = onAuthError,
        onAuthCancelled = onAuthCancelled,
        scope = scope
    )
}

fun onGoogleOneTapClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String) -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google One-Tap Sign-In without an Activity context")
        return
    }
    val clientId = resolveWebClientId(context, onAuthError) ?: return
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(false)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    executeGoogleCredentialRequest(
        activity = activity,
        credentialManager = credentialManager,
        request = request,
        onAuthSuccess = onAuthSuccess,
        onAuthError = onAuthError,
        onAuthCancelled = onAuthCancelled,
        scope = scope
    )
}

private fun resolveWebClientId(context: Context, onAuthError: (String) -> Unit): String? {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return null
    }
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In configuration invalid: default_web_client_id is blank")
        return null
    }
    return clientId
}

private fun executeGoogleCredentialRequest(
    activity: Activity,
    credentialManager: CredentialManager,
    request: GetCredentialRequest,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: (String) -> Unit,
    scope: CoroutineScope
) {
    val mutableContext = MutableContextWrapper(activity)
    scope.launch {
        try {
            val cred = credentialManager.getCredential(mutableContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idTokenCred = GoogleIdTokenCredential.createFrom(cred.data)
                withContext(NonCancellable) {
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(idTokenCred.idToken, null)
                    ).await()
                }
                onAuthSuccess()
            } else {
                Log.e(TAG, "Unexpected credential type: ${cred.type}")
                onAuthError("Unexpected credential type returned by Google Sign-In")
            }
        } catch (e: GetCredentialCancellationException) {
            val diagnostic = extractCancellationDiagnostic(e)
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed (${e.type}): $diagnostic", e)
            onAuthCancelled(diagnostic)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val classified = classifyAuthFailure(e)
            val msg = when (classified) {
                is AuthFailureKind.Cancelled -> {
                    onAuthCancelled(classified.diagnostic)
                    return@launch
                }
                is AuthFailureKind.NoCredential -> classified.message
                is AuthFailureKind.ProviderUnavailable -> classified.message
                is AuthFailureKind.InvalidToken -> classified.message
                is AuthFailureKind.FirebaseError -> classified.message
                is AuthFailureKind.Unexpected -> classified.message
            }
            Log.e(TAG, "Google Sign-In failed (${e.javaClass.simpleName}): $msg", e)
            onAuthError(msg)
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(2_000L) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
