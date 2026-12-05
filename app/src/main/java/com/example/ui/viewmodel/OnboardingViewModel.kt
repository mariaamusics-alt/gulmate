package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.dao.UserProfileDao
import com.example.data.repository.DefaultImageUploadRepository
import com.example.data.repository.ImageUploadRepository
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface OnboardingNavEvent {
    object NavigateToHome : OnboardingNavEvent
}

data class OnboardingState(
    val isLoading: Boolean = false,
    val uploadProgressMessage: String = "",
    val downloadUrls: List<String> = emptyList(),
    val isPhotoLocked: Boolean = false,
    val allowedViewerUids: List<String> = emptyList(),
    val errorMessage: String? = null,
    val isSuccess: Boolean = false,
    val pendingPhotoRequests: Set<String> = emptySet()
)

/**
 * ViewModel orchestrating profile photo uploading to Firebase Storage,
 * atomic Firestore synchronization across users, public_profiles, and detailed_profiles,
 * and Photo Privacy Shield access requests.
 *
 * Ensures permanent HTTPS download URLs are saved to Firestore, preventing photo loss after app restarts.
 */
class OnboardingViewModel(
    private val imageUploadRepository: ImageUploadRepository = DefaultImageUploadRepository(),
    private val firestoreProvider: () -> FirebaseFirestore = { FirebaseFirestore.getInstance() },
    private val authProvider: () -> FirebaseAuth = { FirebaseAuth.getInstance() },
    private val userProfileDao: UserProfileDao? = null
) : ViewModel() {

    private val firestore: FirebaseFirestore by lazy { firestoreProvider() }
    private val auth: FirebaseAuth by lazy { authProvider() }

    constructor(
        imageUploadRepository: ImageUploadRepository,
        firestore: FirebaseFirestore,
        auth: FirebaseAuth,
        userProfileDao: UserProfileDao? = null
    ) : this(
        imageUploadRepository = imageUploadRepository,
        firestoreProvider = { firestore },
        authProvider = { auth },
        userProfileDao = userProfileDao
    )

    companion object {
        private const val TAG = "OnboardingViewModel"
        const val COLLECTION_USERS = "users"
        const val COLLECTION_PUBLIC_PROFILES = "public_profiles"
        const val COLLECTION_DETAILED_PROFILES = "detailed_profiles"
        const val COLLECTION_PHOTO_ACCESS_REQUESTS = "photo_access_requests"
    }

    private val _uiState = MutableStateFlow(OnboardingState())
    val uiState: StateFlow<OnboardingState> = _uiState.asStateFlow()

    private val _navigationEvent = MutableSharedFlow<OnboardingNavEvent>(replay = 0)
    val navigationEvent: SharedFlow<OnboardingNavEvent> = _navigationEvent.asSharedFlow()

    /**
     * Complete sequential flow:
     * 1. Shows loading indicator with progress message.
     * 2. Uploads local URIs to Firebase Storage and awaits permanent HTTPS download URLs.
     * 3. Executes atomic Firestore batch write to users/{userId}, public_profiles/{userId}, and detailed_profiles/{userId}.
     * 4. Updates local Room SQLite cache if available to guarantee persistence across app restarts.
     * 5. Only after batch.commit().await() succeeds, emits NavigateToHome.
     */
    fun uploadAndSaveProfilePhotos(
        userId: String,
        localUris: List<Uri>,
        context: Context,
        isPhotoLocked: Boolean = false,
        allowedViewerUids: List<String> = emptyList(),
        additionalData: Map<String, Any> = emptyMap()
    ) {
        val targetUid = userId.trim().ifBlank { auth.currentUser?.uid.orEmpty() }
        if (targetUid.isBlank()) {
            _uiState.update { it.copy(errorMessage = "User ID is required to save photos.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    uploadProgressMessage = "Uploading profile photos to Cloud Storage...",
                    errorMessage = null
                )
            }

            // Step 1: Upload photos to Firebase Storage and await permanent download URLs
            val uploadResult = imageUploadRepository.uploadProfilePhotos(targetUid, localUris, context)
            if (uploadResult.isFailure) {
                val errorMsg = uploadResult.exceptionOrNull()?.localizedMessage ?: "Failed to upload photos"
                Log.e(TAG, "Photo upload failed: $errorMsg")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = errorMsg,
                        uploadProgressMessage = ""
                    )
                }
                return@launch
            }

            val downloadUrls = uploadResult.getOrDefault(emptyList())

            _uiState.update {
                it.copy(uploadProgressMessage = "Saving permanent photo URLs to Cloud Firestore...")
            }

            // Step 2: Save to Firestore atomically using batch write
            val saveResult = savePhotosToFirestoreAtomic(
                userId = targetUid,
                downloadUrls = downloadUrls,
                isPhotoLocked = isPhotoLocked,
                allowedViewerUids = allowedViewerUids,
                additionalData = additionalData
            )

            if (saveResult.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        uploadProgressMessage = "",
                        downloadUrls = downloadUrls,
                        isPhotoLocked = isPhotoLocked,
                        allowedViewerUids = allowedViewerUids,
                        isSuccess = true
                    )
                }
                // Step 3: Only navigate to Home after batch write has fully committed
                _navigationEvent.emit(OnboardingNavEvent.NavigateToHome)
            } else {
                val errorMsg = saveResult.exceptionOrNull()?.localizedMessage ?: "Failed to save profile to Firestore"
                Log.e(TAG, "Firestore batch write failed: $errorMsg")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = errorMsg,
                        uploadProgressMessage = ""
                    )
                }
            }
        }
    }

    /**
     * Executes atomic batch write to:
     * a) users/{userId}
     * b) public_profiles/{userId}
     * c) detailed_profiles/{userId}
     *
     * Mandatory Firestore schema fields:
     * - "photos": List<String> (Permanent HTTPS URLs)
     * - "photoUrls": List<String> (Permanent HTTPS URLs)
     * - "profilePhotoUrl": String (Primary photo URL)
     * - "photoCount": Int
     * - "isPhotoLocked": Boolean (default false)
     * - "allowedViewerUids": List<String>
     * - "updatedAt": FieldValue.serverTimestamp()
     */
    suspend fun savePhotosToFirestoreAtomic(
        userId: String,
        downloadUrls: List<String>,
        isPhotoLocked: Boolean = false,
        allowedViewerUids: List<String> = emptyList(),
        additionalData: Map<String, Any> = emptyMap()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val userRef = firestore.collection(COLLECTION_USERS).document(userId)
            val publicProfileRef = firestore.collection(COLLECTION_PUBLIC_PROFILES).document(userId)
            val detailedProfileRef = firestore.collection(COLLECTION_DETAILED_PROFILES).document(userId)

            val primaryPhoto = downloadUrls.firstOrNull().orEmpty()

            val baseData = hashMapOf<String, Any>(
                "photos" to downloadUrls,
                "photoUrls" to downloadUrls,
                "profilePhotoUrl" to primaryPhoto,
                "photoCount" to downloadUrls.size,
                "isPhotoLocked" to isPhotoLocked,
                "allowedViewerUids" to allowedViewerUids,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // Merge optional profile metadata (name, age, religion, city, etc.)
            baseData.putAll(additionalData)

            val batch = firestore.batch()
            batch.set(userRef, baseData, SetOptions.merge())
            batch.set(publicProfileRef, baseData, SetOptions.merge())
            batch.set(
                detailedProfileRef,
                hashMapOf(
                    "photoUrls" to downloadUrls,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )

            // Commit atomic batch
            batch.commit().await()
            Log.d(TAG, "Atomic batch write succeeded for user: $userId with ${downloadUrls.size} photos")

            // Update local Room database cache to ensure offline/restart durability
            try {
                if (userProfileDao != null) {
                    val existing = userProfileDao.getUserProfileSync()
                    if (existing != null) {
                        val updated = existing.copy(
                            photo1 = downloadUrls.getOrNull(0) ?: "",
                            photo2 = downloadUrls.getOrNull(1) ?: "",
                            photo3 = downloadUrls.getOrNull(2) ?: "",
                            additionalPhotoUrls = if (downloadUrls.size > 3) downloadUrls.drop(3).joinToString(",") else "",
                            isPhotoLocked = isPhotoLocked,
                            allowedViewerUids = allowedViewerUids.joinToString(",")
                        )
                        userProfileDao.insertOrUpdateProfile(updated)
                        Log.d(TAG, "Room UserProfileEntity updated with permanent photo URLs")
                    }
                }
            } catch (localDbEx: Exception) {
                Log.w(TAG, "Local Room cache update warning (non-fatal): ${localDbEx.message}")
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Atomic batch write error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Handles "Request Access to View Photos":
     * Creates a document in photo_access_requests with:
     * {requestId: "${senderUid}_${receiverUid}", senderUid, receiverUid, status: "PENDING", createdAt: Timestamp.now()}
     */
    fun requestPhotoAccess(senderUid: String, receiverUid: String) {
        val sUid = senderUid.trim()
        val rUid = receiverUid.trim()
        if (sUid.isBlank() || rUid.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Invalid sender or receiver UID") }
            return
        }

        viewModelScope.launch {
            try {
                val requestId = "${sUid}_${rUid}"
                val requestData = hashMapOf(
                    "requestId" to requestId,
                    "senderUid" to sUid,
                    "receiverUid" to rUid,
                    "status" to "PENDING",
                    "createdAt" to Timestamp.now()
                )

                firestore.collection(COLLECTION_PHOTO_ACCESS_REQUESTS)
                    .document(requestId)
                    .set(requestData, SetOptions.merge())
                    .await()

                _uiState.update {
                    it.copy(pendingPhotoRequests = it.pendingPhotoRequests + rUid)
                }
                Log.d(TAG, "Created photo_access_requests doc: $requestId")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to create photo_access_requests doc: ${e.message}")
                _uiState.update {
                    it.copy(errorMessage = "Could not send photo request: ${e.localizedMessage}")
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
