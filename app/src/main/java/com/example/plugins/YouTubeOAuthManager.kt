package com.example.plugins

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.security.CryptoManager
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "YouTubeOAuthManager"

data class YouTubeAuthState(
    val isAuthorized: Boolean = false,
    val grantedScopes: List<String> = emptyList(),
    val statusDetail: String = "Connect your Google / YouTube account to upload videos and edit metadata, settings & captions."
)

class YouTubeOAuthManager(
    private val context: Context,
    private val cryptoManager: CryptoManager
) {
    companion object {
        const val SCOPE_YOUTUBE_FULL = "https://www.googleapis.com/auth/youtube"
        const val SCOPE_YOUTUBE_UPLOAD = "https://www.googleapis.com/auth/youtube.upload"
        const val SCOPE_YOUTUBE_FORCE_SSL = "https://www.googleapis.com/auth/youtube.force-ssl"

        val FULL_YOUTUBE_SCOPES: List<String> = listOf(
            SCOPE_YOUTUBE_FULL,
            SCOPE_YOUTUBE_UPLOAD,
            SCOPE_YOUTUBE_FORCE_SSL
        )
    }

    private var encryptedSessionToken: String = ""

    private val _authState = MutableStateFlow(YouTubeAuthState())
    val authState: StateFlow<YouTubeAuthState> = _authState.asStateFlow()

    fun currentAccessToken(): String? {
        if (encryptedSessionToken.isBlank()) return null
        return cryptoManager.decrypt(encryptedSessionToken).takeIf { it.isNotBlank() }
    }

    fun requestYouTubeFullAuthorization(
        activity: Activity,
        consentLauncher: ActivityResultLauncher<IntentSenderRequest>,
        onAuthorized: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val requestedScopes = FULL_YOUTUBE_SCOPES.map { Scope(it) }
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
            .build()

        Identity.getAuthorizationClient(activity)
            .authorize(request)
            .addOnSuccessListener { result ->
                val pendingIntent = result.pendingIntent
                if (result.hasResolution() && pendingIntent != null) {
                    try {
                        consentLauncher.launch(
                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to launch OAuth consent prompt", e)
                        onError(e.localizedMessage ?: "Unable to open Google OAuth consent screen.")
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        saveSessionToken(token, result.grantedScopes)
                        onAuthorized(token)
                    } else {
                        onError("Google OAuth did not return an access token. Ensure SHA-1 & OAuth consent are configured.")
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Authorization failed", e)
                val hint = if (e is ApiException) {
                    "OAuth error (${e.statusCode}): Check Google Sign-In & Play Services."
                } else {
                    e.localizedMessage ?: "Authorization failed."
                }
                _authState.value = YouTubeAuthState(isAuthorized = false, statusDetail = hint)
                onError(hint)
            }
    }

    fun handleConsentActivityResult(
        data: Intent?,
        onAuthorized: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (data == null) {
            onError("YouTube authorization was cancelled.")
            return
        }
        try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                saveSessionToken(token, result.grantedScopes)
                onAuthorized(token)
            } else {
                onError("Authorization completed without an access token.")
            }
        } catch (e: ApiException) {
            Log.e(TAG, "Consent intent error: ${e.statusCode}", e)
            onError("YouTube OAuth cancelled or denied (code ${e.statusCode}).")
        } catch (e: Exception) {
            Log.e(TAG, "Consent intent parse failure", e)
            onError(e.localizedMessage ?: "YouTube OAuth failed.")
        }
    }

    suspend fun clearSessionToken() {
        encryptedSessionToken = ""
        _authState.value = YouTubeAuthState(
            isAuthorized = false,
            grantedScopes = emptyList(),
            statusDetail = "YouTube OAuth session disconnected."
        )
    }

    private fun saveSessionToken(token: String, scopes: List<String>) {
        encryptedSessionToken = cryptoManager.encrypt(token)
        _authState.value = YouTubeAuthState(
            isAuthorized = true,
            grantedScopes = scopes.ifEmpty { FULL_YOUTUBE_SCOPES },
            statusDetail = "Full YouTube Studio OAuth access active (upload, edit, settings & captions)."
        )
    }
}
