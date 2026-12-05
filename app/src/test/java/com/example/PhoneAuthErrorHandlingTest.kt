package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.FirebasePhoneAuthService
import com.example.ui.screens.sanitizeAuthError
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhoneAuthErrorHandlingTest {

    private lateinit var phoneAuthService: FirebasePhoneAuthService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:abcdef123456")
                    .setApiKey("AIzaSyDummyKeyForRobolectricTestsOnly12345")
                    .setProjectId("bandhan-test-project")
                    .build()
            )
        }
        phoneAuthService = FirebasePhoneAuthService(FirebaseAuth.getInstance())
    }

    @Test
    fun isUserCancelledError_detectsBrowserAndWebOperationCancellation() {
        assertTrue(FirebasePhoneAuthService.isUserCancelledError("The web operation was canceled by the user."))
        assertTrue(FirebasePhoneAuthService.isUserCancelledError("The web operation was cancelled by the user."))
        assertTrue(FirebasePhoneAuthService.isUserCancelledError("USER_CANCELLED during reCAPTCHA flow"))
        assertTrue(FirebasePhoneAuthService.isUserCancelledError(Exception("Operation was canceled by the user")))

        assertFalse(FirebasePhoneAuthService.isUserCancelledError("reCAPTCHA verification failed due to invalid sitekey"))
        assertFalse(FirebasePhoneAuthService.isUserCancelledError("A network error has occurred"))
        assertFalse(FirebasePhoneAuthService.isUserCancelledError(null as String?))
    }

    @Test
    fun mapFirebasePhoneError_returnsFriendlyCancelMessageWithoutRecaptchaBrowserError() {
        val cancelException = Exception("The web operation was canceled by the user.")
        val mapped = phoneAuthService.mapFirebasePhoneError(cancelException)

        assertEquals(FirebasePhoneAuthService.USER_CANCELLED_FRIENDLY_MESSAGE, mapped)
        assertFalse(mapped.contains("Chrome", ignoreCase = true))
        assertFalse(mapped.contains("sitekey", ignoreCase = true))
    }

    @Test
    fun mapFirebasePhoneError_mapsRecaptchaAndNetworkErrorsAppropriately() {
        val recaptchaFailure = Exception("Missing valid app identifier or reCAPTCHA sitekey")
        val recaptchaMapped = phoneAuthService.mapFirebasePhoneError(recaptchaFailure)
        assertFalse(recaptchaMapped == FirebasePhoneAuthService.USER_CANCELLED_FRIENDLY_MESSAGE)
        assertTrue(
            recaptchaMapped.contains("reCAPTCHA", ignoreCase = true) ||
                recaptchaMapped.contains("Play Integrity", ignoreCase = true)
        )

        val networkFailure = Exception("A network error (such as timeout, interrupted connection) has occurred.")
        val networkMapped = phoneAuthService.mapFirebasePhoneError(networkFailure)
        assertTrue(networkMapped.contains("Network error", ignoreCase = true))
    }

    @Test
    fun sanitizeAuthError_prioritizesUserCancelledOverGenericRecaptchaMessage() {
        val rawWebCancel = "com.google.firebase.auth.FirebaseAuthException: The web operation was canceled by the user."
        val sanitizedCancel = sanitizeAuthError(rawWebCancel)
        assertEquals(FirebasePhoneAuthService.USER_CANCELLED_FRIENDLY_MESSAGE, sanitizedCancel)

        val sanitizedFriendlyCancel = sanitizeAuthError("Verification was canceled.")
        assertEquals(FirebasePhoneAuthService.USER_CANCELLED_FRIENDLY_MESSAGE, sanitizedFriendlyCancel)

        val sanitizedCaptcha = sanitizeAuthError("reCAPTCHA token validation failed")
        assertTrue(sanitizedCaptcha.contains("Verification service challenge", ignoreCase = true))

        val sanitizedOtp = sanitizeAuthError("The verification code you entered is invalid.")
        assertTrue(sanitizedOtp.contains("Invalid OTP", ignoreCase = true))
    }

    @Test
    fun silentBackgroundVerification_neverForcesVisibleRecaptchaAndPrewarmsSafely() {
        assertFalse(FirebasePhoneAuthService.FORCE_VISIBLE_RECAPTCHA_FLOW)
        // Must execute safely without throwing even in local unit test / offline environments
        phoneAuthService.prewarmSilentVerification()
        phoneAuthService.prewarmSilentVerification()
    }

    @Test
    fun isEmulatorBuild_doesNotMisclassifyPhysicalDevicesContainingSdkSubstring() {
        assertFalse(
            FirebasePhoneAuthService.isEmulatorBuild(
                brand = "samsung",
                device = "a54x",
                fingerprint = "samsung/a54xnsxx/a54x:14/UP1A.231005.007/A546EXXU7CXE1:user/release-keys",
                hardware = "s5e8835",
                model = "SM-A546E",
                manufacturer = "samsung",
                product = "a54x_sdk_in"
            )
        )
        assertTrue(
            FirebasePhoneAuthService.isEmulatorBuild(
                brand = "google",
                device = "emu64x",
                fingerprint = "google/sdk_gphone64_x86_64/emu64x:15/AE3A/123:userdebug/dev-keys",
                hardware = "ranchu",
                model = "sdk_gphone64_x86_64",
                manufacturer = "Google",
                product = "sdk_gphone64_x86_64"
            )
        )
    }
}
