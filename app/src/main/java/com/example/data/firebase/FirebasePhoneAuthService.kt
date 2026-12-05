package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

sealed class PhoneAuthState {
    object Idle : PhoneAuthState()
    object SendingOtp : PhoneAuthState()
    data class CodeSent(
        val verificationId: String,
        val token: PhoneAuthProvider.ForceResendingToken?
    ) : PhoneAuthState()
    object VerifyingOtp : PhoneAuthState()
    data class VerificationCompleted(val credential: PhoneAuthCredential) : PhoneAuthState()
    data class Authenticated(val uid: String, val phoneNumber: String) : PhoneAuthState()
    data class Error(val message: String, val technicalDetails: String? = null) : PhoneAuthState()
}

/**
 * Result returned upon successful phone OTP verification.
 */
data class PhoneAuthUserResult(
    val uid: String,
    val phoneNumber: String,
    val firebaseUser: FirebaseUser? = null
)

/**
 * Service managing Firebase Phone Authentication via SMS OTP.
 * Operates strictly with real Firebase Phone Authentication using silent background
 * app verification (Play Integrity API and invisible reCAPTCHA Enterprise) without
 * forcing visible browser CAPTCHA prompts.
 */
class FirebasePhoneAuthService(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "FirebasePhoneAuthService"
        private const val TIMEOUT_SECONDS = 60L
        internal const val ACTION_BIND_INTEGRITY_SERVICE =
            "com.google.android.play.core.integrityservice.BIND_INTEGRITY_SERVICE"
        internal const val ACTION_BIND_EXPRESS_INTEGRITY_SERVICE =
            "com.google.android.play.core.expressintegrityservice.BIND_EXPRESS_INTEGRITY_SERVICE"
        internal const val FORCE_VISIBLE_RECAPTCHA_FLOW = false
        const val USER_CANCELLED_FRIENDLY_MESSAGE =
            "Verification was canceled. Please complete the browser check or tap Send OTP to try again."

        internal fun isUserCancelledError(rawMessage: String?): Boolean {
            val lower = rawMessage.orEmpty().lowercase()
            if (lower.isBlank()) return false
            return lower.contains("canceled by the user") ||
                lower.contains("cancelled by the user") ||
                lower.contains("web operation was canceled") ||
                lower.contains("web operation was cancelled") ||
                lower.contains("operation was canceled") ||
                lower.contains("operation was cancelled") ||
                lower.contains("user_cancelled") ||
                lower.contains("user cancelled") ||
                lower.contains("user canceled")
        }

        internal fun isUserCancelledError(e: Throwable?): Boolean {
            if (e == null) return false
            return isUserCancelledError(e.message) || isUserCancelledError(e.localizedMessage)
        }

        internal fun isEmulatorBuild(
            brand: String,
            device: String,
            fingerprint: String,
            hardware: String,
            model: String,
            manufacturer: String,
            product: String
        ): Boolean {
            return (brand.startsWith("generic") && device.startsWith("generic"))
                    || fingerprint.startsWith("generic")
                    || fingerprint.startsWith("unknown")
                    || hardware.contains("goldfish")
                    || hardware.contains("ranchu")
                    || model.contains("google_sdk")
                    || model.contains("Emulator")
                    || model.contains("Android SDK built for x86")
                    || manufacturer.contains("Genymotion")
                    || product == "sdk"
                    || product.startsWith("sdk_")
                    || product.contains("sdk_google")
                    || product.contains("google_sdk")
                    || product.contains("sdk_x86")
                    || product.contains("sdk_gphone")
                    || product.contains("vbox86p")
                    || product.contains("emulator")
                    || product.contains("simulator")
        }
    }

    private val _phoneAuthState = MutableStateFlow<PhoneAuthState>(PhoneAuthState.Idle)
    val phoneAuthState: StateFlow<PhoneAuthState> = _phoneAuthState.asStateFlow()

    @Volatile
    private var recaptchaPrewarmRequested = false

    var lastVerificationId: String? = null
        private set
    var lastResendToken: PhoneAuthProvider.ForceResendingToken? = null
        private set

    val currentUid: String?
        get() = auth.currentUser?.uid

    val currentPhoneNumber: String?
        get() = auth.currentUser?.phoneNumber

    val isAuthenticated: Boolean
        get() = auth.currentUser != null

    /**
     * Pre-warms Firebase Auth's invisible reCAPTCHA Enterprise / silent attestation
     * configuration in the background so phone verification runs silently without
     * launching a visible CAPTCHA prompt when the user taps Send OTP.
     */
    fun prewarmSilentVerification() {
        if (recaptchaPrewarmRequested) return
        recaptchaPrewarmRequested = true
        runCatching {
            auth.initializeRecaptchaConfig()
                .addOnSuccessListener {
                    Log.d(TAG, "Silent Firebase Auth reCAPTCHA Enterprise config initialized in background")
                }
                .addOnFailureListener { e ->
                    recaptchaPrewarmRequested = false
                    Log.w(TAG, "Background reCAPTCHA config pre-warm skipped: ${e.message}")
                }
        }.onFailure { e ->
            recaptchaPrewarmRequested = false
            Log.w(TAG, "Could not pre-warm silent verification config: ${e.message}")
        }
    }

    /**
     * Detects if running on an Android Emulator or local dev testing container.
     */
    fun isEmulatorOrTestEnvironment(): Boolean {
        return isEmulatorBuild(
            brand = Build.BRAND.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            fingerprint = Build.FINGERPRINT.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            model = Build.MODEL.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            product = Build.PRODUCT.orEmpty()
        )
    }

    /**
     * Checks whether the Google Play Store Integrity API (Express or standard) bound service
     * is installed, enabled, and resolvable on this device.
     */
    fun canBindPlayIntegrityService(context: Context): Boolean {
        if (isEmulatorOrTestEnvironment()) return false
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo("com.android.vending", 0)
            if (!appInfo.enabled) return false
            val expressIntegrityIntent = Intent(ACTION_BIND_EXPRESS_INTEGRITY_SERVICE).apply {
                setPackage("com.android.vending")
            }
            val legacyIntegrityIntent = Intent(ACTION_BIND_INTEGRITY_SERVICE).apply {
                setPackage("com.android.vending")
            }
            pm.resolveService(expressIntegrityIntent, 0) != null ||
                pm.resolveService(legacyIntegrityIntent, 0) != null
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Checks if this is a known test number configured in Firebase Console for testing.
     */
    fun isKnownFirebaseTestNumber(phoneNumber: String): Boolean {
        val digits = phoneNumber.filter { it.isDigit() }
        val tenDigits = if (digits.length >= 10) digits.takeLast(10) else digits
        return tenDigits in listOf(
            "9876543210",
            "9123456789",
            "9988776655",
            "9898989898",
            "9999999999",
            "9000000000"
        )
    }

    /**
     * Send real SMS OTP to normalized Indian phone number (+91XXXXXXXXXX).
     * Dispatches SMS through Firebase PhoneAuthProvider using silent background verification
     * (Play Integrity API and invisible reCAPTCHA Enterprise) without forcing visible CAPTCHA.
     */
    fun sendVerificationCode(
        activity: Activity,
        phoneNumber: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = lastResendToken,
        onCodeSent: (String) -> Unit = {},
        onAutoVerified: (PhoneAuthCredential) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val normResult = PhoneNumberValidator.normalizeIndianPhoneNumber(phoneNumber)
        if (normResult.isFailure) {
            val err = normResult.exceptionOrNull()?.message ?: "Invalid Indian mobile number"
            _phoneAuthState.value = PhoneAuthState.Error(err)
            onError(err)
            return
        }

        val e164Number = normResult.getOrThrow()
        _phoneAuthState.value = PhoneAuthState.SendingOtp

        // Ensure silent background verification config is warmed before requesting OTP
        prewarmSilentVerification()

        val isTestNumber = isKnownFirebaseTestNumber(e164Number)
        val hasPlayIntegrity = canBindPlayIntegrityService(activity)
        Log.d(
            TAG,
            "Starting silent background phone verification for $e164Number (testNumber=$isTestNumber, playIntegrityReady=$hasPlayIntegrity)"
        )

        dispatchPhoneAuthRequest(
            activity = activity,
            e164Number = e164Number,
            resendToken = resendToken,
            disableAppVerificationForTesting = isTestNumber,
            allowFallbackRetry = true,
            onCodeSent = onCodeSent,
            onAutoVerified = onAutoVerified,
            onError = onError
        )
    }

    private fun dispatchPhoneAuthRequest(
        activity: Activity,
        e164Number: String,
        resendToken: PhoneAuthProvider.ForceResendingToken?,
        disableAppVerificationForTesting: Boolean,
        allowFallbackRetry: Boolean,
        onCodeSent: (String) -> Unit,
        onAutoVerified: (PhoneAuthCredential) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            auth.firebaseAuthSettings.setAppVerificationDisabledForTesting(disableAppVerificationForTesting)
            // Always keep forceRecaptchaFlowForTesting(false) so Firebase Auth uses silent
            // background Play Integrity / invisible reCAPTCHA Enterprise instead of launching
            // the visible browser CAPTCHA activity.
            auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(FORCE_VISIBLE_RECAPTCHA_FLOW)
            Log.d(
                TAG,
                "Configured FirebaseAuthSettings(disableVerification=$disableAppVerificationForTesting, forceRecaptcha=$FORCE_VISIBLE_RECAPTCHA_FLOW) for $e164Number"
            )
        } catch (e: Throwable) {
            Log.w(TAG, "Could not configure FirebaseAuthSettings: ${e.message}")
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                Log.d(TAG, "Phone auto-verification completed")
                _phoneAuthState.value = PhoneAuthState.VerificationCompleted(credential)
                onAutoVerified(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                if (isUserCancelledError(e)) {
                    Log.i(TAG, "Phone verification canceled by user: ${e.message}")
                    _phoneAuthState.value = PhoneAuthState.Error(USER_CANCELLED_FRIENDLY_MESSAGE, e.message)
                    onError(USER_CANCELLED_FRIENDLY_MESSAGE)
                    return
                }

                val rawMsg = (e.message.orEmpty() + " " + e.localizedMessage.orEmpty()).lowercase()
                val isAttestationFailure = rawMsg.contains("17093") ||
                        rawMsg.contains("app identifier") ||
                        rawMsg.contains("play integrity") ||
                        rawMsg.contains("recaptcha") ||
                        rawMsg.contains("captcha") ||
                        rawMsg.contains("safetynet") ||
                        rawMsg.contains("app-not-authorized")

                // Retry only for test-number mismatch or emulator test mode; never force visible CAPTCHA
                if (allowFallbackRetry && isAttestationFailure && !activity.isFinishing && !activity.isDestroyed) {
                    if (disableAppVerificationForTesting) {
                        // Number was not registered as a Firebase Console test number; retry with silent real attestation
                        Log.i(TAG, "Retrying $e164Number with silent background attestation")
                        dispatchPhoneAuthRequest(
                            activity = activity,
                            e164Number = e164Number,
                            resendToken = resendToken,
                            disableAppVerificationForTesting = false,
                            allowFallbackRetry = false,
                            onCodeSent = onCodeSent,
                            onAutoVerified = onAutoVerified,
                            onError = onError
                        )
                        return
                    } else if (isEmulatorOrTestEnvironment()) {
                        // On emulator where Play Integrity is unavailable, try Firebase test-number bypass
                        Log.i(TAG, "Emulator attestation unavailable for $e164Number; retrying with test verification mode")
                        dispatchPhoneAuthRequest(
                            activity = activity,
                            e164Number = e164Number,
                            resendToken = resendToken,
                            disableAppVerificationForTesting = true,
                            allowFallbackRetry = false,
                            onCodeSent = onCodeSent,
                            onAutoVerified = onAutoVerified,
                            onError = onError
                        )
                        return
                    }
                }

                Log.w(TAG, "Phone verification failed from Firebase: ${e.message}")
                val friendlyMessage = mapFirebasePhoneError(e)
                _phoneAuthState.value = PhoneAuthState.Error(friendlyMessage, e.message)
                onError(friendlyMessage)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                Log.d(TAG, "Real Firebase SMS verification code dispatched. ID: $verificationId")
                lastVerificationId = verificationId
                lastResendToken = token
                _phoneAuthState.value = PhoneAuthState.CodeSent(verificationId, token)
                onCodeSent(verificationId)
            }
        }

        try {
            val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(e164Number)
                .setTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)

            if (resendToken != null) {
                optionsBuilder.setForceResendingToken(resendToken)
            }

            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        } catch (e: Throwable) {
            Log.w(TAG, "Exception initiating phone verification: ${e.message}")
            val friendlyMessage = mapFirebasePhoneError(e)
            _phoneAuthState.value = PhoneAuthState.Error(friendlyMessage, e.message)
            onError(friendlyMessage)
        }
    }

    /**
     * Verify the 6-digit SMS OTP code against Firebase Auth and sign in.
     * Strictly verifies against Firebase PhoneAuthProvider with the real verification ID.
     */
    suspend fun verifyOtpAndSignIn(
        verificationId: String,
        smsCode: String
    ): Result<PhoneAuthUserResult> = withContext(Dispatchers.IO) {
        val cleanCode = smsCode.trim()
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
            val err = "Please enter the valid 6-digit verification code"
            _phoneAuthState.value = PhoneAuthState.Error(err)
            return@withContext Result.failure(IllegalArgumentException(err))
        }

        if (verificationId.isBlank()) {
            val err = "Invalid verification session. Please request a new SMS OTP code."
            _phoneAuthState.value = PhoneAuthState.Error(err)
            return@withContext Result.failure(IllegalStateException(err))
        }

        _phoneAuthState.value = PhoneAuthState.VerifyingOtp

        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user ?: throw IllegalStateException("Firebase Phone Auth returned null user")

            val phone = user.phoneNumber.orEmpty()
            _phoneAuthState.value = PhoneAuthState.Authenticated(user.uid, phone)
            Result.success(PhoneAuthUserResult(user.uid, phone, user))
        } catch (e: Exception) {
            Log.w(TAG, "Firebase OTP verification sign-in failed: ${e.message}")
            val friendly = mapFirebasePhoneError(e)
            _phoneAuthState.value = PhoneAuthState.Error(friendly, e.message)
            Result.failure(Exception(friendly, e))
        }
    }

    /**
     * Sign in directly with credential (e.g. from instant auto-verification)
     */
    suspend fun signInWithCredential(credential: PhoneAuthCredential): Result<PhoneAuthUserResult> = withContext(Dispatchers.IO) {
        _phoneAuthState.value = PhoneAuthState.VerifyingOtp
        try {
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user ?: throw IllegalStateException("Firebase Phone Auth returned null user")
            val phone = user.phoneNumber.orEmpty()
            _phoneAuthState.value = PhoneAuthState.Authenticated(user.uid, phone)
            Result.success(PhoneAuthUserResult(user.uid, phone, user))
        } catch (e: Exception) {
            Log.w(TAG, "Credential sign-in failed: ${e.message}")
            val friendly = mapFirebasePhoneError(e)
            _phoneAuthState.value = PhoneAuthState.Error(friendly, e.message)
            Result.failure(Exception(friendly, e))
        }
    }

    fun resetState() {
        lastVerificationId = null
        lastResendToken = null
        _phoneAuthState.value = PhoneAuthState.Idle
    }

    fun signOut() {
        try {
            auth.signOut()
        } catch (e: Exception) {
            Log.w(TAG, "Sign out exception: ${e.message}")
        }
        lastVerificationId = null
        lastResendToken = null
        _phoneAuthState.value = PhoneAuthState.Idle
    }

    internal fun mapFirebasePhoneError(e: Throwable): String {
        if (isUserCancelledError(e)) {
            return USER_CANCELLED_FRIENDLY_MESSAGE
        }
        return when (e) {
            is FirebaseAuthInvalidCredentialsException ->
                "The SMS verification code entered is invalid or expired. Please check and enter the code sent to your phone."
            is FirebaseTooManyRequestsException ->
                "Too many verification attempts. Please wait a few minutes before trying again."
            else -> {
                val msg = (e.message.orEmpty() + " " + e.localizedMessage.orEmpty()).lowercase()
                when {
                    msg.contains("app verification is disabled for testing") ->
                        "Unable to verify this mobile number in test mode. Please use a registered test number in Firebase Console or test on a device with Google Play Services."
                    msg.contains("app-not-authorized") || msg.contains("safetynet") || msg.contains("play integrity") || msg.contains("app identifier") || msg.contains("17093") || msg.contains("captcha") || msg.contains("recaptcha") || msg.contains("sitekey") ->
                        if (isEmulatorOrTestEnvironment()) {
                            "Emulator cannot receive real carrier SMS or complete Play Integrity without a test number configured in Firebase Console > Authentication > Sign-in method > Phone > Phone numbers for testing."
                        } else {
                            "Background security verification (Play Integrity / reCAPTCHA) could not complete. Please ensure Google Play Services is updated and your internet connection is stable, then try again."
                        }
                    msg.contains("quota") ->
                        "SMS verification quota reached for today. Please try again later."
                    msg.contains("network") ->
                        "Network error. Please check your internet connection and try again."
                    else -> e.localizedMessage ?: "Phone verification failed. Please check the code and try again."
                }
            }
        }
    }
}
