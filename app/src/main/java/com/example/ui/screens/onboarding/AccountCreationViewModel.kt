package com.example.ui.screens.onboarding

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.BiometricVerificationResult
import com.example.data.repository.DefaultSelfieVerificationRepository
import com.example.data.repository.SelfieVerificationRepository
import com.example.util.imageProxyToJpegBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService

// =========================================================================
// ONBOARDING UI STATE MACHINE
// =========================================================================

sealed interface OnboardingUiState {
    object Idle : OnboardingUiState
    data class UploadingPhotos(val progress: Float = 0f, val message: String = "Uploading images...") : OnboardingUiState
    data class VerifyingSelfie(val message: String = "Verifying biometrics...") : OnboardingUiState
    data class FinalizingProfile(val message: String = "Finalizing profile...") : OnboardingUiState
    data class Success(
        val isVerified: Boolean,
        val verificationStatus: String,
        val message: String = "Profile finalized successfully"
    ) : OnboardingUiState
    data class Error(
        val message: String,
        val canRetry: Boolean = true,
        val canSkip: Boolean = true
    ) : OnboardingUiState
}

sealed interface PhotoUploadState {
    object Idle : PhotoUploadState
    data class Selecting(val slot: Int) : PhotoUploadState
    data class Uploading(val progress: Float, val message: String = "Uploading images...") : PhotoUploadState
    data class Uploaded(val photoCount: Int) : PhotoUploadState
    data class Error(val message: String) : PhotoUploadState
}

sealed interface SelfieCaptureState {
    object NotStarted : SelfieCaptureState
    object CameraPermissionRequired : SelfieCaptureState
    object CameraPreviewActive : SelfieCaptureState
    object CapturingFrame : SelfieCaptureState
    data class Captured(val selfieBytes: ByteArray) : SelfieCaptureState
    object Skipped : SelfieCaptureState
}

sealed interface GeminiVerificationState {
    object Idle : GeminiVerificationState
    object UploadingPrimaryPhoto : GeminiVerificationState
    object UploadingSelfie : GeminiVerificationState
    data class ComparingWithGemini(val model: String = "gemini-2.5-flash") : GeminiVerificationState
    data class Verified(val confidence: Int, val reason: String, val selfieStorageUrl: String) : GeminiVerificationState
    data class Rejected(val reason: String) : GeminiVerificationState
    data class Error(val message: String) : GeminiVerificationState
}

sealed interface AccountCreationNavEvent {
    object NavigateToMain : AccountCreationNavEvent
}

data class AccountCreationUiState(
    val onboardingState: OnboardingUiState = OnboardingUiState.Idle,
    val photoUploadState: PhotoUploadState = PhotoUploadState.Idle,
    val selfieCaptureState: SelfieCaptureState = SelfieCaptureState.NotStarted,
    val verificationState: GeminiVerificationState = GeminiVerificationState.Idle,
    val isVerified: Boolean = false,
    val verificationStatus: String = "NOT_VERIFIED", // "VERIFIED", "FAILED", "NOT_VERIFIED"
    val verificationConfidence: Int = 0,
    val verificationReason: String = "",
    val selfieStorageUrl: String = "",
    val capturedSelfieBitmap: Bitmap? = null,
    val errorMessage: String? = null,
    val progressMessage: String = ""
)

/**
 * ViewModel orchestrating the final onboarding photo upload and selfie biometric verification lifecycle.
 *
 * Guarantees:
 * 1. Image conversions (Bitmap decode, rotate, mirror, JPEG compression) strictly execute on Dispatchers.IO
 *    using imageProxyToJpegBytes utility to prevent Choreographer frame drops and main-thread starvation.
 * 2. Unbroken state transitions with explicit progress messages ("Uploading images...", "Verifying biometrics...", "Finalizing profile...").
 * 3. Non-blocking skip & error recovery: if Gemini API errors out, verificationStatus is set to "FAILED" and user can retry or continue forward to Routes.MAIN.
 * 4. "Skip for Now" triggers an immediate atomic Firestore write with isVerified = false, verificationStatus = "NOT_VERIFIED",
 *    and emits NavigateToMain signal for clean onboarding backstack clearing.
 */
open class AccountCreationViewModel @JvmOverloads constructor(
    private val verificationRepository: SelfieVerificationRepository = DefaultSelfieVerificationRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountCreationUiState())
    val uiState: StateFlow<AccountCreationUiState> = _uiState.asStateFlow()

    private val _navigationEvents = MutableSharedFlow<AccountCreationNavEvent>(extraBufferCapacity = 1)
    val navigationEvents: SharedFlow<AccountCreationNavEvent> = _navigationEvents.asSharedFlow()

    fun onCameraPermissionGranted() {
        Log.d(TAG, "Camera permission granted. Transitioning to CameraPreviewActive.")
        _uiState.update {
            it.copy(
                selfieCaptureState = SelfieCaptureState.CameraPreviewActive,
                errorMessage = null
            )
        }
    }

    fun onCameraPermissionDenied() {
        Log.w(TAG, "Camera permission denied by user.")
        _uiState.update {
            it.copy(
                selfieCaptureState = SelfieCaptureState.CameraPermissionRequired,
                errorMessage = "Camera permission is required to capture a live verification selfie."
            )
        }
    }

    fun startLiveSelfieCapture() {
        Log.d(TAG, "Starting live selfie capture preview.")
        _uiState.update {
            it.copy(
                selfieCaptureState = SelfieCaptureState.CameraPreviewActive,
                errorMessage = null
            )
        }
    }

    fun closeLiveSelfieCapture() {
        Log.d(TAG, "Closing live selfie capture preview.")
        _uiState.update {
            it.copy(
                selfieCaptureState = SelfieCaptureState.NotStarted,
                errorMessage = null
            )
        }
    }

    /**
     * Accessible 'Skip for Now' action:
     * Sets isVerified = false, verificationStatus = "NOT_VERIFIED",
     * dispatches Firestore atomic update in background, emits NavigateToMain,
     * and immediately invokes onForward without UI frame drops.
     */
    fun skipVerification(
        userId: String = "",
        onForward: (() -> Unit)? = null,
        onVerificationStatusUpdated: ((isVerified: Boolean, status: String, selfieUrl: String) -> Unit)? = null
    ) {
        Log.i(TAG, "User invoked 'Skip for Now'. Setting NOT_VERIFIED and navigating forward.")
        _uiState.update {
            it.copy(
                onboardingState = OnboardingUiState.Success(
                    isVerified = false,
                    verificationStatus = "NOT_VERIFIED",
                    message = "Verification skipped."
                ),
                selfieCaptureState = SelfieCaptureState.Skipped,
                verificationState = GeminiVerificationState.Idle,
                isVerified = false,
                verificationStatus = "NOT_VERIFIED",
                verificationReason = "Verification skipped by user during onboarding.",
                errorMessage = null
            )
        }

        // Fire-and-forget atomic Firestore write in background on Dispatchers.IO
        val cleanUid = userId.trim()
        if (cleanUid.isNotBlank() && !cleanUid.startsWith("onboarding_")) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    verificationRepository.updateFirestoreVerificationStatus(
                        userId = cleanUid,
                        isVerified = false,
                        status = "NOT_VERIFIED"
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Background Firestore update error on skip: ${e.message}")
                }
            }
        }

        onVerificationStatusUpdated?.invoke(false, "NOT_VERIFIED", "")
        _navigationEvents.tryEmit(AccountCreationNavEvent.NavigateToMain)
        onForward?.invoke()
    }

    fun retryVerification() {
        Log.d(TAG, "Retrying live selfie biometric verification.")
        _uiState.update {
            it.copy(
                onboardingState = OnboardingUiState.Idle,
                selfieCaptureState = SelfieCaptureState.CameraPreviewActive,
                verificationState = GeminiVerificationState.Idle,
                errorMessage = null
            )
        }
    }

    /**
     * Immediately cancels any ongoing verification or progress state, returning to live preview or idle.
     */
    fun cancelVerification() {
        Log.d(TAG, "Canceling selfie biometric verification and returning to camera preview.")
        _uiState.update {
            it.copy(
                onboardingState = OnboardingUiState.Idle,
                selfieCaptureState = SelfieCaptureState.CameraPreviewActive,
                verificationState = GeminiVerificationState.Idle,
                errorMessage = null,
                progressMessage = ""
            )
        }
    }

    /**
     * Captures a live front frame via CameraX, offloads conversion to imageProxyToJpegBytes
     * strictly on Dispatchers.IO, calls Gemini 2.5 Flash multimodal endpoint,
     * and writes atomic updates to Firestore.
     */
    fun captureAndVerify(
        imageCapture: ImageCapture,
        executor: ExecutorService,
        userId: String,
        primaryPhotoUriOrUrl: String,
        context: Context,
        onVerificationFinished: (isVerified: Boolean, status: String, selfieUrl: String) -> Unit
    ) {
        if (primaryPhotoUriOrUrl.isBlank()) {
            _uiState.update {
                it.copy(
                    errorMessage = "Please upload at least 1 primary profile photo before biometric verification."
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                onboardingState = OnboardingUiState.VerifyingSelfie("Capturing selfie frame..."),
                selfieCaptureState = SelfieCaptureState.CapturingFrame,
                errorMessage = null,
                progressMessage = "Capturing live selfie frame..."
            )
        }

        imageCapture.takePicture(
            executor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    // Offload all conversion to background Dispatchers.IO immediately
                    viewModelScope.launch(Dispatchers.IO) {
                        try {
                            val processed = imageProxyToJpegBytes(
                                image = image,
                                mirrorFrontFacing = true,
                                quality = 85
                            )
                            val selfieJpegBytes = processed.jpegBytes
                            val mirroredBmp = processed.bitmap

                            withContext(Dispatchers.Main) {
                                _uiState.update {
                                    it.copy(
                                        capturedSelfieBitmap = mirroredBmp,
                                        selfieCaptureState = SelfieCaptureState.Captured(selfieJpegBytes)
                                    )
                                }
                            }

                            executeBiometricVerificationPipeline(
                                userId = userId,
                                selfieBytes = selfieJpegBytes,
                                primaryPhotoUriOrUrl = primaryPhotoUriOrUrl,
                                context = context,
                                onVerificationFinished = onVerificationFinished
                            )
                        } catch (e: Exception) {
                            Log.e(TAG, "Bitmap conversion failed on Dispatchers.IO: ${e.message}", e)
                            withContext(Dispatchers.Main) {
                                _uiState.update {
                                    it.copy(
                                        onboardingState = OnboardingUiState.Error(
                                            message = "Frame processing error: ${e.localizedMessage ?: "Unknown failure"}",
                                            canRetry = true,
                                            canSkip = true
                                        ),
                                        selfieCaptureState = SelfieCaptureState.CameraPreviewActive,
                                        verificationState = GeminiVerificationState.Error("Image processing failed: ${e.message}"),
                                        errorMessage = "Could not process captured image. You may retry or skip."
                                    )
                                }
                            }
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "CameraX takePicture failed: ${exception.message}", exception)
                    viewModelScope.launch(Dispatchers.Main) {
                        _uiState.update {
                            it.copy(
                                onboardingState = OnboardingUiState.Error(
                                    message = "Camera capture failed: ${exception.localizedMessage}",
                                    canRetry = true,
                                    canSkip = true
                                ),
                                selfieCaptureState = SelfieCaptureState.CameraPreviewActive,
                                errorMessage = "Camera capture failed: ${exception.localizedMessage}. Please retry or skip."
                            )
                        }
                    }
                }
            }
        )
    }

    private suspend fun executeBiometricVerificationPipeline(
        userId: String,
        selfieBytes: ByteArray,
        primaryPhotoUriOrUrl: String,
        context: Context,
        onVerificationFinished: (isVerified: Boolean, status: String, selfieUrl: String) -> Unit
    ) {
        val authUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        val canonicalUid = authUid.ifBlank { userId.ifBlank { "onboarding_${System.currentTimeMillis()}" } }

        // Phase 1: Reading primary profile photo in parallel
        withContext(Dispatchers.Main) {
            _uiState.update {
                it.copy(
                    onboardingState = OnboardingUiState.VerifyingSelfie("Analyzing facial landmarks..."),
                    verificationState = GeminiVerificationState.UploadingPrimaryPhoto,
                    progressMessage = "Analyzing facial landmarks..."
                )
            }
        }

        val primaryPhotoBytes = withContext(Dispatchers.IO) {
            readPhotoBytesSafely(primaryPhotoUriOrUrl, context)
        }

        // Phase 2: Non-blocking cloud selfie upload only when authenticated with Firebase
        var selfieStorageUrl = ""
        if (authUid.isNotBlank()) {
            try {
                val selfieUploadResult = verificationRepository.uploadVerificationSelfie(authUid, selfieBytes)
                selfieStorageUrl = selfieUploadResult.getOrDefault("")
            } catch (e: Exception) {
                Log.w(TAG, "Selfie cloud upload non-blocking warning: ${e.message}")
            }
        } else {
            Log.d(TAG, "Skipping cloud selfie upload before Firebase Auth session is active")
        }

        // Phase 3: Gemini 3.8 Flash Biometric Face Comparison
        withContext(Dispatchers.Main) {
            _uiState.update {
                it.copy(
                    onboardingState = OnboardingUiState.VerifyingSelfie("Verifying biometrics with Gemini AI..."),
                    verificationState = GeminiVerificationState.ComparingWithGemini("gemini-3.8-flash"),
                    progressMessage = "Verifying biometrics with Gemini AI..."
                )
            }
        }

        val comparisonResult: BiometricVerificationResult = try {
            withContext(Dispatchers.IO) {
                verificationRepository.verifySelfieWithGemini(
                    selfieBytes = selfieBytes,
                    profileImageUrl = primaryPhotoUriOrUrl,
                    primaryPhotoBytesOverride = primaryPhotoBytes,
                    userId = canonicalUid
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gemini verification service exception: ${e.message}", e)
            BiometricVerificationResult(
                isVerified = false,
                confidence = 0,
                verificationStatus = "FAILED",
                reason = "AI biometric verification service error: ${e.localizedMessage ?: "Unknown network failure"}"
            )
        }

        // Phase 4: Finalizing Profile & Atomic Firestore update
        withContext(Dispatchers.Main) {
            _uiState.update {
                it.copy(
                    onboardingState = OnboardingUiState.FinalizingProfile("Finalizing profile..."),
                    progressMessage = "Finalizing profile..."
                )
            }
        }

        val finalStatus = if (comparisonResult.isVerified) "VERIFIED" else "FAILED"
        if (!comparisonResult.isServiceUnavailable && canonicalUid.isNotBlank() && !canonicalUid.startsWith("onboarding_")) {
            withContext(Dispatchers.IO) {
                try {
                    verificationRepository.updateFirestoreVerificationStatus(
                        userId = canonicalUid,
                        isVerified = comparisonResult.isVerified,
                        status = finalStatus
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Non-fatal: could not update Firestore verification status: ${e.message}")
                }
            }
        }

        // Phase 5: Emit terminal Success or recoverable Error/Rejection
        withContext(Dispatchers.Main) {
            if (comparisonResult.isVerified) {
                Log.i(TAG, "Biometric verification SUCCESS (${comparisonResult.confidence}%). Blue tick unlocked.")
                _uiState.update {
                    it.copy(
                        onboardingState = OnboardingUiState.Success(
                            isVerified = true,
                            verificationStatus = "VERIFIED",
                            message = "Profile biometrically verified with ${comparisonResult.confidence}% confidence."
                        ),
                        verificationState = GeminiVerificationState.Verified(
                            confidence = comparisonResult.confidence,
                            reason = comparisonResult.reason,
                            selfieStorageUrl = selfieStorageUrl
                        ),
                        isVerified = true,
                        verificationStatus = "VERIFIED",
                        verificationConfidence = comparisonResult.confidence,
                        verificationReason = comparisonResult.reason,
                        selfieStorageUrl = selfieStorageUrl,
                        selfieCaptureState = SelfieCaptureState.NotStarted,
                        errorMessage = null,
                        progressMessage = "Biometric verification complete!"
                    )
                }
                onVerificationFinished(true, "VERIFIED", selfieStorageUrl)
            } else {
                Log.w(TAG, "Biometric verification REJECTED/FAILED: ${comparisonResult.reason}")
                _uiState.update {
                    it.copy(
                        onboardingState = OnboardingUiState.Error(
                            message = comparisonResult.reason,
                            canRetry = true,
                            canSkip = true
                        ),
                        verificationState = GeminiVerificationState.Rejected(comparisonResult.reason),
                        isVerified = false,
                        verificationStatus = "FAILED",
                        verificationConfidence = comparisonResult.confidence,
                        verificationReason = comparisonResult.reason,
                        selfieStorageUrl = selfieStorageUrl,
                        errorMessage = comparisonResult.reason
                    )
                }
                onVerificationFinished(false, "FAILED", selfieStorageUrl)
            }
        }
    }

    /**
     * Safely reads bytes from content://, file://, or http(s) URLs on Dispatchers.IO.
     */
    private fun readPhotoBytesSafely(uriOrUrl: String, context: Context): ByteArray? {
        return try {
            if (uriOrUrl.startsWith("content://") || uriOrUrl.startsWith("file://")) {
                val uri = Uri.parse(uriOrUrl)
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } else if (uriOrUrl.startsWith("http://") || uriOrUrl.startsWith("https://")) {
                java.net.URL(uriOrUrl).openStream().use { it.readBytes() }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read primary photo bytes: ${e.message}")
            null
        }
    }

    companion object {
        private const val TAG = "AccountCreationVM"
    }
}
