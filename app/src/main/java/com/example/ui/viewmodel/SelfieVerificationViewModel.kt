package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.BiometricVerificationResult
import com.example.data.repository.DefaultSelfieVerificationRepository
import com.example.data.repository.SelfieVerificationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

sealed interface SelfieVerificationUiState {
    object Idle : SelfieVerificationUiState
    data class Processing(val stepDescription: String) : SelfieVerificationUiState
    data class Success(val result: BiometricVerificationResult) : SelfieVerificationUiState
    data class Failed(val result: BiometricVerificationResult) : SelfieVerificationUiState
    data class Error(val message: String) : SelfieVerificationUiState
}

class SelfieVerificationViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: SelfieVerificationRepository = DefaultSelfieVerificationRepository(application.applicationContext)
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow<SelfieVerificationUiState>(SelfieVerificationUiState.Idle)
    val uiState: StateFlow<SelfieVerificationUiState> = _uiState.asStateFlow()

    fun reportCaptureError(message: String) {
        _uiState.value = SelfieVerificationUiState.Error(message)
    }

    fun verifySelfieCapture(
        userId: String,
        profileImageUrl: String,
        rawPhotoBytes: ByteArray,
        referencePhotoUrls: List<String> = emptyList(),
        contextOverride: Context? = null,
        preserveExistingVerifiedBadge: Boolean = false
    ) {
        viewModelScope.launch {
            if (rawPhotoBytes.isEmpty()) {
                _uiState.value = SelfieVerificationUiState.Error("Captured frame is empty. Please capture again.")
                return@launch
            }

            try {
                // 1. Compress captured JPEG
                _uiState.value = SelfieVerificationUiState.Processing("Compressing live selfie frame...")
                val compressedBytes = compressJpeg(rawPhotoBytes, quality = 85)

                // 2. Pre-resolve primary photo bytes if available locally (content://, file://, or raw file path)
                val ctx = contextOverride ?: getApplication<Application>().applicationContext
                val allCandidateUrls = buildList {
                    if (profileImageUrl.isNotBlank()) add(profileImageUrl.trim())
                    referencePhotoUrls.forEach { if (it.isNotBlank() && !contains(it.trim())) add(it.trim()) }
                }

                val primaryPhotoBytes = withContext(Dispatchers.IO) {
                    var loadedBytes: ByteArray? = null
                    for (candidate in allCandidateUrls) {
                        loadedBytes = try {
                            when {
                                candidate.startsWith("content://") -> {
                                    ctx.contentResolver.openInputStream(Uri.parse(candidate))?.use { it.readBytes() }
                                }
                                candidate.startsWith("file://") -> {
                                    val path = Uri.parse(candidate).path
                                    val f = if (path != null) File(path) else null
                                    if (f != null && f.exists()) f.readBytes() else null
                                }
                                candidate.startsWith("/") -> {
                                    val f = File(candidate)
                                    if (f.exists()) f.readBytes() else null
                                }
                                else -> null
                            }
                        } catch (e: Exception) {
                            Log.w("SelfieViewModel", "Local reference photo read warning: ${e.message}")
                            null
                        }
                        if (loadedBytes != null && loadedBytes.isNotEmpty()) break
                    }
                    loadedBytes
                }

                // 3. Upload to Firebase Storage
                _uiState.value = SelfieVerificationUiState.Processing("Uploading selfie to secure Firebase Storage...")
                val uploadResult = repository.uploadVerificationSelfie(userId, compressedBytes)
                if (uploadResult.isFailure) {
                    val errMsg = uploadResult.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                        ?: "Failed to upload live selfie to secure cloud storage. Please check your connection and try again."
                    Log.e("SelfieViewModel", "Selfie cloud upload failed: $errMsg", uploadResult.exceptionOrNull())
                    _uiState.value = SelfieVerificationUiState.Error(errMsg)
                    return@launch
                }
                val storageUrl = uploadResult.getOrElse { "" }

                // 4. Biometric Face Comparison across all uploaded reference photos
                _uiState.value = SelfieVerificationUiState.Processing("Comparing live selfie with your reference profile photos...")
                val verificationResult = repository.verifySelfieWithGemini(
                    selfieBytes = compressedBytes,
                    profileImageUrl = profileImageUrl,
                    primaryPhotoBytesOverride = primaryPhotoBytes,
                    referencePhotoUrls = allCandidateUrls,
                    userId = userId
                ).copy(selfieStorageUrl = storageUrl)

                // 5. If verification service itself was unavailable (network/AppCheck/timeout), surface Error UI without marking profile FAILED (0% Match)
                if (verificationResult.isServiceUnavailable) {
                    Log.e("SelfieViewModel", "Biometric verification service unavailable for user=$userId: ${verificationResult.reason}")
                    _uiState.value = SelfieVerificationUiState.Error(verificationResult.reason)
                    return@launch
                }

                // 6. Update Firestore documents (never strip an existing verified badge on a voluntary re-check failure)
                if (!preserveExistingVerifiedBadge || verificationResult.isVerified) {
                    _uiState.value = SelfieVerificationUiState.Processing("Updating verified membership badge in Firestore...")
                    repository.updateFirestoreVerificationStatus(
                        userId = userId,
                        isVerified = verificationResult.isVerified,
                        status = verificationResult.verificationStatus
                    )
                }

                if (verificationResult.isVerified) {
                    Log.i("SelfieViewModel", "Biometric verification SUCCESS for user: $userId")
                    _uiState.value = SelfieVerificationUiState.Success(verificationResult)
                } else {
                    Log.w("SelfieViewModel", "Biometric verification FAILED for user: $userId: ${verificationResult.reason}")
                    _uiState.value = SelfieVerificationUiState.Failed(verificationResult)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SelfieViewModel", "Error in verification pipeline: ${e.message}", e)
                _uiState.value = SelfieVerificationUiState.Error(e.localizedMessage ?: "Verification error occurred")
            }
        }
    }

    fun resetState() {
        _uiState.value = SelfieVerificationUiState.Idle
    }

    private suspend fun compressJpeg(rawBytes: ByteArray, quality: Int): ByteArray = withContext(Dispatchers.Default) {
        try {
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return@withContext rawBytes
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            outputStream.toByteArray()
        } catch (_: Exception) {
            rawBytes
        }
    }
}
