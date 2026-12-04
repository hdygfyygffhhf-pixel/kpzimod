package com.example.kpzi.ui.auth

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
import com.example.kpzi.data.remote.CloudUserProfile
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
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

private const val AUTH_TAG = "Auth"

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.googleWebClientId(): String? {
    val resource = resources.getIdentifier("default_web_client_id", "string", packageName)
    return if (resource == 0) null else getString(resource).takeIf {
        it.endsWith(".apps.googleusercontent.com")
    }
}

fun isGoogleSignInConfigured(context: Context): Boolean =
    FirebaseApp.getApps(context).any { it.name == FirebaseApp.DEFAULT_APP_NAME } &&
        context.googleWebClientId() != null

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    isEnglish: Boolean,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val clientId = context.googleWebClientId()
    if (clientId == null || !isGoogleSignInConfigured(context)) {
        onAuthError(
            if (isEnglish) "Google sign-in is not configured for this build."
            else "แอปรุ่นนี้ยังไม่ได้ตั้งค่าการเข้าสู่ระบบ Google"
        )
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError(
                    if (isEnglish) "Unexpected credential type" else "รูปแบบข้อมูลยืนยันตัวตนไม่ถูกต้อง",
                )
            }
        } catch (e: GetCredentialCancellationException) {
            Log.d(AUTH_TAG, "Google sign-in cancelled")
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google credential is available")
            onAuthError(
                if (isEnglish) {
                    "No Google account found on this device. Please add a Google account in device Settings."
                } else {
                    "ไม่พบบัญชี Google บนอุปกรณ์ กรุณาเพิ่มบัญชี Google ในตั้งค่าเครื่องแล้วลองใหม่"
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Google sign-in failed: ${e.javaClass.simpleName}")
            onAuthError(
                if (isEnglish) "Could not sign in with Google. Try again." else "เข้าสู่ระบบด้วย Google ไม่สำเร็จ กรุณาลองใหม่",
            )
        }
    }
}

fun signOutFromGoogle(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                if (isGoogleSignInConfigured(context)) Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

sealed interface CloudProfileUiState {
    data object Loading : CloudProfileUiState
    data class Success(val profile: CloudUserProfile?) : CloudProfileUiState
    data class Error(val message: String) : CloudProfileUiState
}
