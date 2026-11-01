package com.m3notes.app.auth

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class DriveAuthManager(private val context: Context) {
    companion object {
        val DRIVE_FILE = Scope("https://www.googleapis.com/auth/drive.file")
    }

    var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    private var pending: CancellableContinuation<String>? = null
    private var cachedToken: String? = null
    private var expiresAt: Long = 0

    suspend fun token(activity: Activity): String {
        cachedToken?.takeIf { System.currentTimeMillis() < expiresAt }?.let { return it }
        return suspendCancellableCoroutine { continuation ->
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(DRIVE_FILE))
                .build()
            Identity.getAuthorizationClient(activity).authorize(request)
                .addOnSuccessListener { result ->
                    if (result.hasResolution()) {
                        val pendingIntent = result.pendingIntent
                        val currentLauncher = launcher
                        if (pendingIntent == null || currentLauncher == null) {
                            continuation.resumeWithException(IllegalStateException("Autorisation Google indisponible"))
                        } else {
                            pending = continuation
                            currentLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
                        }
                    } else {
                        val token = result.accessToken
                        if (token.isNullOrBlank()) {
                            continuation.resumeWithException(IllegalStateException("Google n’a pas fourni l’autorisation Drive"))
                        } else {
                            cachedToken = token
                            expiresAt = System.currentTimeMillis() + 50 * 60 * 1000
                            continuation.resume(token)
                        }
                    }
                }
                .addOnFailureListener { continuation.resumeWithException(it) }
            continuation.invokeOnCancellation { if (pending === continuation) pending = null }
        }
    }

    fun handleResult(result: ActivityResult) {
        val continuation = pending ?: return
        pending = null
        if (result.resultCode != Activity.RESULT_OK) {
            continuation.resumeWithException(CancellationException("Autorisation Google annulée"))
            return
        }
        runCatching {
            val authorization = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data)
            val token = authorization.accessToken
            if (token.isNullOrBlank()) error("Google n’a pas fourni l’autorisation Drive")
            cachedToken = token
            expiresAt = System.currentTimeMillis() + 50 * 60 * 1000
            token
        }.onSuccess { continuation.resume(it) }
            .onFailure { continuation.resumeWithException(it) }
    }

    fun clear() {
        cachedToken = null
        expiresAt = 0
    }
}
