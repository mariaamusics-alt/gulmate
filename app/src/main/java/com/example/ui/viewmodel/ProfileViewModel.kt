package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.ProfileRepository
import com.example.data.repository.ProfileRepositoryResult
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One-off UI Events for the Profile Screen.
 */
sealed interface ProfileUiEvent {
    object RequiresReAuthentication : ProfileUiEvent
    object AccountDeleted : ProfileUiEvent
    data class ShowToast(val message: String) : ProfileUiEvent
    data class Error(val message: String) : ProfileUiEvent
}

/**
 * UI State for Profile Screen and Photo Privacy.
 */
data class ProfileUiState(
    val userProfile: UserProfileEntity? = null,
    val isPhotoLocked: Boolean = false,
    val allowedViewerUids: List<String> = emptyList(),
    val isAccessGranted: Boolean = true,
    val isLoading: Boolean = false,
    val showDeleteAccountDialog: Boolean = false,
    val showReAuthenticationDialog: Boolean = false,
    val error: String? = null
)

/**
 * ViewModel responsible for Profile Privacy Shield synchronization,
 * Account Deletion, and Re-Authentication dialog state management.
 */
class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val userProfileDao: UserProfileDao? = null,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<ProfileUiEvent>(Channel.BUFFERED)
    val uiEvents = _uiEvents.receiveAsFlow()

    init {
        loadUserProfile()
    }

    fun loadUserProfile() {
        viewModelScope.launch {
            try {
                val profile = userProfileDao?.getUserProfileSync()
                if (profile != null) {
                    _uiState.update {
                        it.copy(
                            userProfile = profile,
                            isPhotoLocked = profile.isPhotoLocked,
                            allowedViewerUids = profile.allowedViewerUidsList
                        )
                    }
                }
            } catch (e: Exception) {
                _uiEvents.send(ProfileUiEvent.Error("Failed to load profile: ${e.message}"))
            }
        }
    }

    /**
     * Atomically toggles photo lock in both Firestore documents and local cache.
     */
    fun togglePhotoLock(isLocked: Boolean) {
        val uid = auth.currentUser?.uid ?: _uiState.value.userProfile?.authUserId.orEmpty()
        if (uid.isBlank()) {
            viewModelScope.launch {
                _uiEvents.send(ProfileUiEvent.Error("Authentication required to update privacy settings"))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = profileRepository.setPhotoLockAtomic(uid, isLocked)) {
                is ProfileRepositoryResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isPhotoLocked = isLocked,
                            isLoading = false,
                            userProfile = it.userProfile?.copy(isPhotoLocked = isLocked)
                        )
                    }
                    _uiEvents.send(
                        ProfileUiEvent.ShowToast(
                            if (isLocked) "Photo Privacy Shield Enabled (Photos Blurred to Members)"
                            else "Photo Privacy Shield Disabled (Photos Visible Clearly)"
                        )
                    )
                }
                is ProfileRepositoryResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _uiEvents.send(ProfileUiEvent.Error(result.message))
                }
                is ProfileRepositoryResult.RequiresRecentLogin -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun showDeleteAccountDialog(show: Boolean) {
        _uiState.update { it.copy(showDeleteAccountDialog = show) }
    }

    fun showReAuthenticationDialog(show: Boolean) {
        _uiState.update { it.copy(showReAuthenticationDialog = show) }
    }

    /**
     * Initiates account deletion. Catches [FirebaseAuthRecentLoginRequiredException] via repository
     * and triggers [ProfileUiEvent.RequiresReAuthentication] with the dialog.
     */
    fun deleteAccount() {
        val uid = auth.currentUser?.uid ?: _uiState.value.userProfile?.authUserId.orEmpty()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, showDeleteAccountDialog = false) }
            when (val result = profileRepository.deleteAccountAndData(uid)) {
                is ProfileRepositoryResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, userProfile = null) }
                    _uiEvents.send(ProfileUiEvent.AccountDeleted)
                    _uiEvents.send(ProfileUiEvent.ShowToast("Account and data permanently deleted"))
                }
                is ProfileRepositoryResult.RequiresRecentLogin -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            showReAuthenticationDialog = true
                        )
                    }
                    _uiEvents.send(ProfileUiEvent.RequiresReAuthentication)
                    _uiEvents.send(ProfileUiEvent.ShowToast(result.message))
                }
                is ProfileRepositoryResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _uiEvents.send(ProfileUiEvent.Error("Account deletion failed: ${result.message}"))
                }
            }
        }
    }

    /**
     * Re-authenticates with user credentials and re-triggers complete atomic deletion.
     */
    fun confirmReAuthenticationAndDelete(password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, showReAuthenticationDialog = false) }
            when (val result = profileRepository.reAuthenticateAndDelete(password)) {
                is ProfileRepositoryResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, userProfile = null) }
                    _uiEvents.send(ProfileUiEvent.AccountDeleted)
                    _uiEvents.send(ProfileUiEvent.ShowToast("Account and data permanently deleted after verification"))
                }
                is ProfileRepositoryResult.RequiresRecentLogin -> {
                    _uiState.update { it.copy(isLoading = false, showReAuthenticationDialog = true) }
                    _uiEvents.send(ProfileUiEvent.RequiresReAuthentication)
                }
                is ProfileRepositoryResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _uiEvents.send(ProfileUiEvent.Error("Re-authentication failed: ${result.message}"))
                }
            }
        }
    }
}
