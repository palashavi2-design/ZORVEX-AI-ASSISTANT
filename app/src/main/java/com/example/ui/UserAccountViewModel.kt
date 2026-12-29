package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.UserCloudProfile
import com.example.auth.UserProfileRepository
import com.example.core.AiPersonality
import com.example.core.SupportedLanguage
import com.example.data.preferences.ZorvexPreferences
import com.example.data.preferences.ZorvexSettingsState
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "UserAccountVM"

sealed interface CloudProfileUiState {
    data object Loading : CloudProfileUiState
    data class Success(val profile: UserCloudProfile?) : CloudProfileUiState
    data class Error(val message: String) : CloudProfileUiState
}

class UserAccountViewModel(
    private val repository: UserProfileRepository,
    private val preferences: ZorvexPreferences,
    private val currentUserId: String
) : ViewModel() {

    val cloudProfileState: StateFlow<CloudProfileUiState> = repository.observeUserProfile(currentUserId)
        .map<UserCloudProfile?, CloudProfileUiState> { CloudProfileUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user cloud profile", rootError)
            emit(CloudProfileUiState.Error(rootError.localizedMessage ?: "Failed to sync cloud profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudProfileUiState.Loading
        )

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun syncOnSignIn(user: FirebaseUser) {
        viewModelScope.launch {
            val currentSettings = preferences.settingsFlow.first()
            val googleName = user.displayName?.takeIf { it.isNotBlank() }
            if (googleName != null && (currentSettings.userName == "Commander" || currentSettings.userName.isBlank())) {
                preferences.updateProfile(
                    name = googleName,
                    role = currentSettings.userRole,
                    customInstructions = currentSettings.customInstructions
                )
            }
            val result = repository.syncProfileOnSignIn(user, preferences.settingsFlow.first())
            result.onFailure { err ->
                _syncMessage.value = err.localizedMessage ?: "Cloud sync pending"
            }
        }
    }

    fun pushProfileUpdate(
        displayName: String,
        userRole: String,
        personality: AiPersonality,
        language: SupportedLanguage,
        customInstructions: String
    ) {
        viewModelScope.launch {
            val res = repository.updateCloudProfile(
                userId = currentUserId,
                displayName = displayName,
                userRole = userRole,
                personalityId = personality.id,
                languageCode = language.code,
                customInstructions = customInstructions
            )
            _syncMessage.value = res.fold(
                onSuccess = { "Synced with Google Cloud profile" },
                onFailure = { it.localizedMessage ?: "Saved locally; cloud sync failed" }
            )
        }
    }

    fun syncSettingsSnapshot(settings: ZorvexSettingsState) {
        viewModelScope.launch {
            repository.updateCloudProfile(
                userId = currentUserId,
                displayName = settings.userName,
                userRole = settings.userRole,
                personalityId = settings.personality.id,
                languageCode = settings.language.code,
                customInstructions = settings.customInstructions
            )
        }
    }
}
