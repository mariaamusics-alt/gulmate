package com.example

import android.Manifest
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.algorithm.AiPhotoVerificationEngine
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.BiometricVerificationResult
import com.example.data.repository.DefaultSelfieVerificationRepository
import com.example.data.repository.SelfieVerificationRepository
import com.example.ui.screens.SelfieCameraAvailability
import com.example.ui.screens.SelfieVerificationScreen
import com.example.ui.screens.onboarding.AccountCreationPhotoStepViewModel
import com.example.ui.screens.onboarding.AccountCreationState
import com.example.ui.screens.onboarding.AccountCreationViewModel
import com.example.ui.viewmodel.SelfieVerificationUiState
import com.example.ui.viewmodel.SelfieVerificationViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SelfieVerificationAndPhotoGalleryTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    /**
     * Generates a synthetic human portrait bitmap with skin-tone oval face, eyes, nose, and mouth
     * parameterized by [eyeSpacingRatio], [mouthWidthRatio], and [skinColor] so we can test
     * same-person vs different-person facial geometry and appearance descriptors.
     */
    private fun createSyntheticFaceJpeg(
        eyeSpacingRatio: Float = 0.34f,
        eyeYRatio: Float = 0.40f,
        mouthWidthRatio: Float = 0.32f,
        skinR: Int = 210,
        skinG: Int = 160,
        skinB: Int = 130,
        shirtColor: Int = Color.rgb(128, 0, 32)
    ): ByteArray {
        val width = 256
        val height = 256
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Neutral background
        canvas.drawColor(Color.rgb(235, 238, 242))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Shoulders / torso
        paint.color = shirtColor
        canvas.drawOval(RectF(36f, 195f, 220f, 270f), paint)

        // Hair silhouette
        paint.color = Color.rgb(30, 22, 18)
        canvas.drawOval(RectF(56f, 28f, 200f, 180f), paint)

        // Face oval (warm human skin tone in YCbCr skin chrominance range)
        paint.color = Color.rgb(skinR, skinG, skinB)
        canvas.drawOval(RectF(64f, 44f, 192f, 196f), paint)

        // Slight cheek shading for realistic skin gradient
        paint.color = Color.rgb((skinR - 18).coerceAtLeast(0), (skinG - 16).coerceAtLeast(0), (skinB - 14).coerceAtLeast(0))
        canvas.drawOval(RectF(72f, 115f, 102f, 145f), paint)
        canvas.drawOval(RectF(154f, 115f, 184f, 145f), paint)

        // Eyebrows
        val cx = width / 2f
        val eyeHalfDist = (width * eyeSpacingRatio) / 2f
        val eyeY = height * eyeYRatio
        paint.color = Color.rgb(25, 20, 18)
        paint.strokeWidth = 4f
        canvas.drawLine(cx - eyeHalfDist - 12f, eyeY - 12f, cx - eyeHalfDist + 12f, eyeY - 14f, paint)
        canvas.drawLine(cx + eyeHalfDist - 12f, eyeY - 14f, cx + eyeHalfDist + 12f, eyeY - 12f, paint)

        // Eyes (sclera + dark iris)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(245, 245, 245)
        canvas.drawOval(RectF(cx - eyeHalfDist - 11f, eyeY - 6f, cx - eyeHalfDist + 11f, eyeY + 6f), paint)
        canvas.drawOval(RectF(cx + eyeHalfDist - 11f, eyeY - 6f, cx + eyeHalfDist + 11f, eyeY + 6f), paint)
        paint.color = Color.rgb(35, 25, 20)
        canvas.drawCircle(cx - eyeHalfDist, eyeY, 5f, paint)
        canvas.drawCircle(cx + eyeHalfDist, eyeY, 5f, paint)

        // Nose bridge & tip
        paint.color = Color.rgb((skinR - 35).coerceAtLeast(0), (skinG - 30).coerceAtLeast(0), (skinB - 25).coerceAtLeast(0))
        paint.strokeWidth = 3f
        canvas.drawLine(cx, eyeY + 6f, cx, 138f, paint)
        canvas.drawOval(RectF(cx - 10f, 132f, cx + 10f, 144f), paint)

        // Mouth / lips
        val mouthHalfWidth = (width * mouthWidthRatio) / 2f
        paint.color = Color.rgb(165, 72, 78)
        canvas.drawOval(RectF(cx - mouthHalfWidth, 156f, cx + mouthHalfWidth, 170f), paint)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        return out.toByteArray()
    }

    @Test
    fun `onboarding 4 gallery photos are all preserved in allGalleryPhotos without overwriting selfiePhoto`() {
        val state = AccountCreationState(
            fullName = "Aarav Sharma",
            phoneNumber = "9876543210",
            photo1 = "https://storage.googleapis.com/bandhan/users/u1/photos/public/p1.jpg",
            photo2 = "https://storage.googleapis.com/bandhan/users/u1/photos/public/p2.jpg",
            photo3 = "https://storage.googleapis.com/bandhan/users/u1/photos/public/p3.jpg",
            photo4 = "https://storage.googleapis.com/bandhan/users/u1/photos/public/p4.jpg",
            isVerified = false
        )

        val entity = state.toUserProfileEntity(firebaseUid = "u1")

        assertEquals(4, entity.allGalleryPhotos.size)
        assertEquals("https://storage.googleapis.com/bandhan/users/u1/photos/public/p1.jpg", entity.effectivePrimaryPhoto)
        assertEquals("https://storage.googleapis.com/bandhan/users/u1/photos/public/p4.jpg", entity.allGalleryPhotos[3])
        assertEquals("", entity.selfiePhoto)
        assertFalse(entity.isVerified)
    }

    @Test
    fun `onboarding repairs missing photo1 when user uploads photos only in slots 2 and 3`() {
        val state = AccountCreationState(
            fullName = "Priya Verma",
            phoneNumber = "9876543211",
            photo1 = "",
            photo2 = "https://storage.googleapis.com/bandhan/users/u2/photos/public/p2.jpg",
            photo3 = "https://storage.googleapis.com/bandhan/users/u2/photos/public/p3.jpg",
            photo4 = ""
        )

        val entity = state.toUserProfileEntity(firebaseUid = "u2")

        assertEquals(2, entity.allGalleryPhotos.size)
        assertEquals("https://storage.googleapis.com/bandhan/users/u2/photos/public/p2.jpg", entity.photo1)
        assertEquals("https://storage.googleapis.com/bandhan/users/u2/photos/public/p2.jpg", entity.effectivePrimaryPhoto)
    }

    @Test
    fun `verification selfie path is excluded from public gallery photos`() {
        val profile = UserProfileEntity(
            name = "Rohan Gupta",
            photo1 = "https://storage.googleapis.com/bandhan/users/u3/photos/public/p1.jpg",
            photo2 = "https://storage.googleapis.com/bandhan/users/u3/photos/public/p2.jpg",
            selfiePhoto = "https://storage.googleapis.com/bandhan/users/u3/verification/selfie_verification.jpg"
        )

        assertEquals(2, profile.allGalleryPhotos.size)
        assertFalse(profile.allGalleryPhotos.any { it.contains("verification") })
    }

    @Test
    fun `biometric verification succeeds when live selfie matches reference profile photo`() = kotlinx.coroutines.runBlocking {
        val referencePhotoBytes = createSyntheticFaceJpeg(
            eyeSpacingRatio = 0.34f,
            eyeYRatio = 0.40f,
            mouthWidthRatio = 0.32f,
            skinR = 210,
            skinG = 160,
            skinB = 130
        )
        // Slight variation simulating live camera capture of the same person
        val liveSelfieBytes = createSyntheticFaceJpeg(
            eyeSpacingRatio = 0.34f,
            eyeYRatio = 0.40f,
            mouthWidthRatio = 0.32f,
            skinR = 208,
            skinG = 158,
            skinB = 128
        )

        val result = AiPhotoVerificationEngine.verifySelfieAgainstReferencePhotos(
            context = null,
            selfieBytes = liveSelfieBytes,
            referencePhotoBytesList = listOf(referencePhotoBytes),
            referencePhotoUrls = listOf("https://storage.googleapis.com/bandhan/users/u1/photos/public/p1.jpg")
        )

        assertTrue("Expected same-person selfie to verify, got score=${result.matchScore}, report=${result.detailedReport}", result.isVerified)
        assertTrue("Expected matchScore >= 65, got ${result.matchScore}", result.matchScore >= 65)
    }

    @Test
    fun `biometric verification rejects blank or non-face image`() = kotlinx.coroutines.runBlocking {
        val referencePhotoBytes = createSyntheticFaceJpeg()

        // Create a solid blue non-face image
        val nonFaceBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        Canvas(nonFaceBitmap).drawColor(Color.BLUE)
        val nonFaceOut = ByteArrayOutputStream()
        nonFaceBitmap.compress(Bitmap.CompressFormat.JPEG, 85, nonFaceOut)

        val result = AiPhotoVerificationEngine.verifySelfieAgainstReferencePhotos(
            context = null,
            selfieBytes = nonFaceOut.toByteArray(),
            referencePhotoBytesList = listOf(referencePhotoBytes),
            referencePhotoUrls = listOf("https://storage.googleapis.com/bandhan/users/u1/photos/public/p1.jpg")
        )

        assertFalse("Non-face image must not be verified", result.isVerified)
        assertEquals(0, result.matchScore)
    }

    @Test
    fun `SelfieVerificationViewModel andRepository expose required JVM constructors and instantiate via ViewModelProvider factory`() {
        val application = ApplicationProvider.getApplicationContext<Application>()

        // 1. Verify single-arg (Application) JVM constructor exists on SelfieVerificationViewModel
        val appConstructor = SelfieVerificationViewModel::class.java.getConstructor(Application::class.java)
        assertNotNull(appConstructor)

        // 2. Verify ViewModelProvider.AndroidViewModelFactory instantiates SelfieVerificationViewModel
        val androidFactory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        val viewModel = androidFactory.create(SelfieVerificationViewModel::class.java)
        assertNotNull(viewModel)
        assertEquals(SelfieVerificationUiState.Idle, viewModel.uiState.value)

        // 3. Verify DefaultSelfieVerificationRepository no-arg and Context constructors work without crashing
        val repoNoArg = DefaultSelfieVerificationRepository::class.java.getConstructor().newInstance()
        assertNotNull(repoNoArg)
        val repoWithContext = DefaultSelfieVerificationRepository::class.java
            .getConstructor(android.content.Context::class.java)
            .newInstance(application)
        assertNotNull(repoWithContext)

        // 4. Verify AccountCreationViewModel and AccountCreationPhotoStepViewModel instantiate via NewInstanceFactory
        val newInstanceFactory = ViewModelProvider.NewInstanceFactory()
        assertNotNull(newInstanceFactory.create(AccountCreationViewModel::class.java))
        assertNotNull(newInstanceFactory.create(AccountCreationPhotoStepViewModel::class.java))
    }

    @Test
    fun `SelfieVerificationViewModel pipeline does not mark user VERIFIED merely because selfie was captured and uploaded`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val referencePhotoBytes = createSyntheticFaceJpeg()
        var firestoreUpdatedVerified: Boolean? = null
        var firestoreUpdatedStatus: String? = null

        val fakeRepository = object : SelfieVerificationRepository {
            override suspend fun uploadVerificationSelfie(userId: String, selfieBytes: ByteArray): Result<String> {
                return Result.success("https://storage.googleapis.com/bandhan/users/$userId/verification/selfie_verification.jpg")
            }

            override suspend fun verifySelfieWithGemini(
                selfieBytes: ByteArray,
                profileImageUrl: String,
                primaryPhotoBytesOverride: ByteArray?,
                referencePhotoUrls: List<String>,
                userId: String
            ): BiometricVerificationResult {
                val engineResult = AiPhotoVerificationEngine.verifySelfieAgainstReferencePhotos(
                    context = null,
                    selfieBytes = selfieBytes,
                    referencePhotoBytesList = listOf(referencePhotoBytes),
                    referencePhotoUrls = referencePhotoUrls
                )
                return BiometricVerificationResult(
                    isVerified = engineResult.isVerified,
                    confidence = engineResult.matchScore,
                    verificationStatus = if (engineResult.isVerified) "VERIFIED" else "FAILED",
                    reason = engineResult.detailedReport
                )
            }

            override suspend fun updateFirestoreVerificationStatus(
                userId: String,
                isVerified: Boolean,
                status: String
            ): Result<Unit> {
                firestoreUpdatedVerified = isVerified
                firestoreUpdatedStatus = status
                return Result.success(Unit)
            }
        }

        val viewModel = SelfieVerificationViewModel(application, fakeRepository)

        // Capture a non-face blue image: upload succeeds, but verification MUST fail
        val nonFaceBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        Canvas(nonFaceBitmap).drawColor(Color.BLUE)
        val nonFaceOut = ByteArrayOutputStream()
        nonFaceBitmap.compress(Bitmap.CompressFormat.JPEG, 85, nonFaceOut)

        viewModel.verifySelfieCapture(
            userId = "user_auth_123",
            profileImageUrl = "https://storage.googleapis.com/bandhan/users/user_auth_123/photos/public/p1.jpg",
            rawPhotoBytes = nonFaceOut.toByteArray(),
            referencePhotoUrls = listOf("https://storage.googleapis.com/bandhan/users/user_auth_123/photos/public/p1.jpg")
        )

        val deadline = System.currentTimeMillis() + 5000L
        while (
            (viewModel.uiState.value is SelfieVerificationUiState.Idle ||
                viewModel.uiState.value is SelfieVerificationUiState.Processing) &&
            System.currentTimeMillis() < deadline
        ) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        val state = viewModel.uiState.value
        assertTrue("Expected Failed state for non-face capture, got $state", state is SelfieVerificationUiState.Failed)
        val failedResult = (state as SelfieVerificationUiState.Failed).result
        assertFalse("Must not mark user verified merely because selfie uploaded", failedResult.isVerified)
        assertEquals("FAILED", failedResult.verificationStatus)
        assertEquals(false, firestoreUpdatedVerified)
        assertEquals("FAILED", firestoreUpdatedStatus)
        assertTrue(
            "Verification selfie must be stored under private verification path",
            failedResult.selfieStorageUrl.contains("/verification/selfie_verification.jpg")
        )

        // Now test with a matching face selfie: pipeline transitions to Success and updates Firestore
        viewModel.resetState()
        val matchingSelfieBytes = createSyntheticFaceJpeg(
            eyeSpacingRatio = 0.34f,
            eyeYRatio = 0.40f,
            mouthWidthRatio = 0.32f,
            skinR = 208,
            skinG = 158,
            skinB = 128
        )
        viewModel.verifySelfieCapture(
            userId = "user_auth_123",
            profileImageUrl = "https://storage.googleapis.com/bandhan/users/user_auth_123/photos/public/p1.jpg",
            rawPhotoBytes = matchingSelfieBytes,
            referencePhotoUrls = listOf("https://storage.googleapis.com/bandhan/users/user_auth_123/photos/public/p1.jpg")
        )

        val matchDeadline = System.currentTimeMillis() + 5000L
        while (
            (viewModel.uiState.value is SelfieVerificationUiState.Idle ||
                viewModel.uiState.value is SelfieVerificationUiState.Processing) &&
            System.currentTimeMillis() < matchDeadline
        ) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        val successState = viewModel.uiState.value
        assertTrue("Expected Success state for matching face capture, got $successState", successState is SelfieVerificationUiState.Success)
        val successResult = (successState as SelfieVerificationUiState.Success).result
        assertTrue(successResult.isVerified)
        assertEquals("VERIFIED", successResult.verificationStatus)
        assertEquals(true, firestoreUpdatedVerified)
        assertEquals("VERIFIED", firestoreUpdatedStatus)
    }

    @Test
    fun `SelfieVerificationScreen shows permission required state when camera permission is denied and navigates back cleanly`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).denyPermissions(Manifest.permission.CAMERA)

        var backClicked = false
        val fakeViewModel = SelfieVerificationViewModel(application, FakeNoOpVerificationRepository())

        composeTestRule.setContent {
            SelfieVerificationScreen(
                userId = "user_1",
                profileImageUrl = "https://example.com/p1.jpg",
                onBack = { backClicked = true },
                onVerificationComplete = {},
                viewModel = fakeViewModel
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("camera_permission_denied_container").assertIsDisplayed()
        composeTestRule.onNodeWithText("Camera Permission Required").assertIsDisplayed()
        composeTestRule.onNodeWithTag("grant_camera_permission_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("permission_denied_back_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected onBack to be invoked from permission denied screen", backClicked)
    }

    @Test
    fun `SelfieVerificationScreen does not silently use rear camera when front camera is unavailable and requires user confirmation`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)

        val fakeViewModel = SelfieVerificationViewModel(application, FakeNoOpVerificationRepository())

        composeTestRule.setContent {
            SelfieVerificationScreen(
                userId = "user_1",
                profileImageUrl = "https://example.com/p1.jpg",
                onBack = {},
                onVerificationComplete = {},
                viewModel = fakeViewModel,
                initialCameraAvailabilityForTest = SelfieCameraAvailability.FRONT_UNAVAILABLE_BACK_AVAILABLE
            )
        }
        composeTestRule.waitForIdle()

        // Must display explicit confirmation dialog instead of silently using rear camera
        composeTestRule.onNodeWithTag("front_camera_unavailable_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Front Selfie Camera Unavailable").assertIsDisplayed()
        // Capture button must remain disabled until user explicitly confirms rear camera
        composeTestRule.onNodeWithTag("capture_and_verify_button").assertIsNotEnabled()

        // Confirm rear camera usage
        composeTestRule.onNodeWithTag("confirm_rear_camera_button").performClick()
        composeTestRule.waitForIdle()

        // Banner clearly communicates Rear Camera Mode is active
        composeTestRule.onNodeWithTag("rear_camera_confirmed_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("capture_and_verify_button").assertIsEnabled()
    }

    @Test
    fun `SelfieVerificationScreen displays camera initialization failure and capture errors clearly`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)

        var backCalled = false
        val fakeViewModel = SelfieVerificationViewModel(application, FakeNoOpVerificationRepository())

        composeTestRule.setContent {
            SelfieVerificationScreen(
                userId = "user_1",
                profileImageUrl = "https://example.com/p1.jpg",
                onBack = { backCalled = true },
                onVerificationComplete = {},
                viewModel = fakeViewModel,
                initialCameraAvailabilityForTest = SelfieCameraAvailability.NO_CAMERA_OR_INIT_ERROR,
                initialCameraErrorMessageForTest = "No front or rear camera hardware is available on this device."
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("camera_init_error_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("Camera Unavailable").assertIsDisplayed()
        composeTestRule.onNodeWithTag("capture_and_verify_button").assertIsNotEnabled()

        // Also verify capture error reporting and dismissal
        composeTestRule.runOnUiThread {
            fakeViewModel.reportCaptureError("Simulated camera frame capture failure.")
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("verification_error_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("Simulated camera frame capture failure.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("verification_error_dismiss_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(SelfieVerificationUiState.Idle, fakeViewModel.uiState.value)

        // Return to Profile from camera error overlay
        composeTestRule.onNodeWithTag("camera_error_back_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(backCalled)
    }

    @Test
    fun `pressing Android system Back gesture on SelfieVerificationScreen returns to Profile without exiting app`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)

        val fakeViewModel = SelfieVerificationViewModel(application, FakeNoOpVerificationRepository())
        var isViewingSelfieVerification by mutableStateOf(true)
        var backToProfileCount = 0

        composeTestRule.setContent {
            if (isViewingSelfieVerification) {
                SelfieVerificationScreen(
                    userId = "user_1",
                    profileImageUrl = "https://example.com/p1.jpg",
                    onBack = {
                        backToProfileCount++
                        isViewingSelfieVerification = false
                    },
                    onVerificationComplete = {},
                    viewModel = fakeViewModel,
                    initialCameraAvailabilityForTest = SelfieCameraAvailability.FRONT_CAMERA_READY
                )
            } else {
                androidx.compose.material3.Text(
                    text = "Profile Screen Active"
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("selfie_verification_screen").assertIsDisplayed()

        // Trigger Android system Back button / gesture via OnBackPressedDispatcher
        composeTestRule.runOnUiThread {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        assertFalse("SelfieVerificationScreen should be dismissed after system Back", isViewingSelfieVerification)
        assertEquals("onBack should be invoked exactly once without duplicate navigation", 1, backToProfileCount)
        assertFalse("Activity must not finish when navigating back to Profile", composeTestRule.activity.isFinishing)
        composeTestRule.onNodeWithText("Profile Screen Active").assertIsDisplayed()
    }

    @Test
    fun `verifyPhotos fails closed instead of returning hardcoded 94 percent auto-pass for undecodable URIs`() {
        val result = AiPhotoVerificationEngine.verifyPhotos(
            photo1 = "https://storage.googleapis.com/bandhan/users/u1/photos/public/p1.jpg",
            photo2 = "",
            photo3 = "",
            selfiePhoto = "https://storage.googleapis.com/bandhan/users/u1/verification/selfie.jpg"
        )

        assertFalse("Undecodable remote URIs must NEVER auto-approve with 94%", result.isVerified)
        assertEquals(0, result.matchScore)
    }

    @Test
    fun `ML Kit normalized facial landmark geometry accepts same-person proportions and rejects different people`() {
        val personALive = com.example.data.algorithm.MlKitFacialLandmarks(
            interOcularToBoxWidth = 0.44,
            faceAspectRatio = 0.78,
            eyeToNoseRatio = 0.58,
            leftEyeToNoseRatio = 0.76,
            rightEyeToNoseRatio = 0.77,
            mouthWidthRatio = 0.74,
            noseToMouthRatio = 0.41,
            eyeToMouthRatio = 0.99,
            cheekWidthRatio = 1.32,
            earWidthRatio = 2.05
        )
        val personARef = com.example.data.algorithm.MlKitFacialLandmarks(
            interOcularToBoxWidth = 0.43,
            faceAspectRatio = 0.80,
            eyeToNoseRatio = 0.59,
            leftEyeToNoseRatio = 0.77,
            rightEyeToNoseRatio = 0.76,
            mouthWidthRatio = 0.72,
            noseToMouthRatio = 0.42,
            eyeToMouthRatio = 1.01,
            cheekWidthRatio = 1.30,
            earWidthRatio = 2.02
        )
        val personBRef = com.example.data.algorithm.MlKitFacialLandmarks(
            interOcularToBoxWidth = 0.34,
            faceAspectRatio = 0.92,
            eyeToNoseRatio = 0.86,
            leftEyeToNoseRatio = 1.02,
            rightEyeToNoseRatio = 1.01,
            mouthWidthRatio = 1.08,
            noseToMouthRatio = 0.62,
            eyeToMouthRatio = 1.45,
            cheekWidthRatio = 1.72,
            earWidthRatio = 2.48
        )

        val samePerson = AiPhotoVerificationEngine.compareFacialLandmarks(personALive, personARef)
        assertTrue("Expected same-person landmark ratios to match: ${samePerson.summary}", samePerson.isMatch)
        assertTrue("Expected high similarity score, got ${samePerson.similarityScore}", samePerson.similarityScore >= 85)

        val diffPerson = AiPhotoVerificationEngine.compareFacialLandmarks(personALive, personBRef)
        assertFalse("Expected different-person landmark ratios to fail: ${diffPerson.summary}", diffPerson.isMatch)
    }

    @Test
    fun `DefaultSelfieVerificationRepository fails closed when Gemini Vision service is unavailable even if pixel histograms match`() = kotlinx.coroutines.runBlocking {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val repo = DefaultSelfieVerificationRepository(context = application)
        // Simulate Gemini Vision network/service failure
        repo.visionComparatorOverride = { _, _ -> null }

        val refBytes = createSyntheticFaceJpeg(skinR = 210, skinG = 160, skinB = 130)
        val selfieBytes = createSyntheticFaceJpeg(skinR = 208, skinG = 158, skinB = 128)

        val result = repo.verifySelfieWithGemini(
            selfieBytes = selfieBytes,
            profileImageUrl = "https://example.com/p1.jpg",
            primaryPhotoBytesOverride = refBytes,
            referencePhotoUrls = listOf("https://example.com/p1.jpg"),
            userId = "user_1"
        )

        assertFalse("Must fail closed when Gemini Vision is unavailable", result.isVerified)
        assertTrue("Expected isServiceUnavailable=true when Gemini fails", result.isServiceUnavailable)
        assertEquals("FAILED", result.verificationStatus)
        assertEquals(0, result.confidence)
        assertTrue(
            "Expected retryable unavailable message, got: ${result.reason}",
            result.reason.contains("Verification service unavailable", ignoreCase = true)
        )

        // When comparator throws an exception (e.g., App Check 403 or network error), real reason is surfaced
        repo.visionComparatorOverride = { _, _ ->
            throw IllegalStateException("App Check token attestation failed with HTTP 403")
        }
        val appCheckErrResult = repo.verifySelfieWithGemini(
            selfieBytes = selfieBytes,
            profileImageUrl = "https://example.com/p1.jpg",
            primaryPhotoBytesOverride = refBytes,
            referencePhotoUrls = listOf("https://example.com/p1.jpg"),
            userId = "user_1"
        )
        assertFalse(appCheckErrResult.isVerified)
        assertTrue(appCheckErrResult.isServiceUnavailable)
        assertTrue(
            "Expected App Check error detail to surface, got: ${appCheckErrResult.reason}",
            appCheckErrResult.reason.contains("App Check", ignoreCase = true)
        )
    }

    @Test
    fun `SelfieVerificationViewModel routes service unavailable to Error state without 0 percent Match or Firestore FAILED write`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        var firestoreStatusWriteCalled = false
        val serviceErrorRepo = object : SelfieVerificationRepository {
            override suspend fun uploadVerificationSelfie(userId: String, selfieBytes: ByteArray): Result<String> =
                Result.success("https://storage.googleapis.com/bandhan/users/$userId/verification/selfie_verification.jpg")

            override suspend fun verifySelfieWithGemini(
                selfieBytes: ByteArray,
                profileImageUrl: String,
                primaryPhotoBytesOverride: ByteArray?,
                referencePhotoUrls: List<String>,
                userId: String
            ): BiometricVerificationResult = BiometricVerificationResult(
                isVerified = false,
                confidence = 0,
                verificationStatus = "FAILED",
                reason = "Verification service unavailable — App Check attestation failed (HTTP 403).",
                isServiceUnavailable = true
            )

            override suspend fun updateFirestoreVerificationStatus(
                userId: String,
                isVerified: Boolean,
                status: String
            ): Result<Unit> {
                firestoreStatusWriteCalled = true
                return Result.success(Unit)
            }
        }

        val vm = SelfieVerificationViewModel(application, serviceErrorRepo)
        vm.verifySelfieCapture(
            userId = "user_auth_123",
            profileImageUrl = "https://example.com/p1.jpg",
            rawPhotoBytes = createSyntheticFaceJpeg()
        )

        val deadline = System.currentTimeMillis() + 5000L
        while (
            (vm.uiState.value is SelfieVerificationUiState.Idle ||
                vm.uiState.value is SelfieVerificationUiState.Processing) &&
            System.currentTimeMillis() < deadline
        ) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        val uiState = vm.uiState.value
        assertTrue(
            "Expected Error state (not Failed 0% Match) when verification service is unavailable, got $uiState",
            uiState is SelfieVerificationUiState.Error
        )
        assertTrue(
            (uiState as SelfieVerificationUiState.Error).message.contains("App Check", ignoreCase = true)
        )
        assertFalse(
            "Must NOT write FAILED / 0% to Firestore when verification service failed to run",
            firestoreStatusWriteCalled
        )
    }

    @Test
    fun `DefaultSelfieVerificationRepository enforces strict isMatch and confidence at least 85`() = kotlinx.coroutines.runBlocking {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val repo = DefaultSelfieVerificationRepository(context = application)
        val refBytes = createSyntheticFaceJpeg()
        val selfieBytes = createSyntheticFaceJpeg()

        // 1. Sub-threshold confidence (84%) must fail even if isMatch=true in JSON
        val belowThreshold = repo.parseStructuredMatchJson(
            """{"isMatch": true, "confidence": 84, "reason": "Moderate similarity"}"""
        )
        assertNotNull(belowThreshold)
        assertFalse("Confidence 84% must not pass strict >= 85% requirement", belowThreshold!!.isVerified)
        assertEquals("FAILED", belowThreshold.verificationStatus)

        // 2. Different person (isMatch=false) must fail
        repo.visionComparatorOverride = { _, _ ->
            repo.parseStructuredMatchJson(
                """{"isMatch": false, "confidence": 28, "reason": "Different jawline, nose bridge, and eye spacing."}"""
            )
        }
        val mismatchResult = repo.verifySelfieWithGemini(
            selfieBytes = selfieBytes,
            profileImageUrl = "https://example.com/p1.jpg",
            primaryPhotoBytesOverride = refBytes,
            userId = "user_1"
        )
        assertFalse(mismatchResult.isVerified)
        assertFalse(mismatchResult.isServiceUnavailable)
        assertEquals("FAILED", mismatchResult.verificationStatus)
        assertEquals(28, mismatchResult.confidence)

        // 3. Same person with confidence >= 85 passes
        repo.visionComparatorOverride = { _, _ ->
            repo.parseStructuredMatchJson(
                """{"isMatch": true, "confidence": 92, "reason": "Same facial bone structure, eye spacing, and nose bridge."}"""
            )
        }
        val verifiedResult = repo.verifySelfieWithGemini(
            selfieBytes = selfieBytes,
            profileImageUrl = "https://example.com/p1.jpg",
            primaryPhotoBytesOverride = refBytes,
            userId = "user_1"
        )
        assertTrue(verifiedResult.isVerified)
        assertFalse(verifiedResult.isServiceUnavailable)
        assertEquals("VERIFIED", verifiedResult.verificationStatus)
        assertEquals(92, verifiedResult.confidence)
    }

    @Test
    fun `configureAppCheck runs cleanly without throwing in Robolectric`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val intent = android.content.Intent().apply {
            putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "test-debug-token-123")
        }
        com.example.util.configureAppCheck(application, intent)
    }

    private class FakeNoOpVerificationRepository : SelfieVerificationRepository {
        override suspend fun uploadVerificationSelfie(userId: String, selfieBytes: ByteArray): Result<String> =
            Result.success("")

        override suspend fun verifySelfieWithGemini(
            selfieBytes: ByteArray,
            profileImageUrl: String,
            primaryPhotoBytesOverride: ByteArray?,
            referencePhotoUrls: List<String>,
            userId: String
        ): BiometricVerificationResult = BiometricVerificationResult(
            isVerified = false,
            confidence = 0,
            verificationStatus = "FAILED",
            reason = "No-op test repository"
        )

        override suspend fun updateFirestoreVerificationStatus(
            userId: String,
            isVerified: Boolean,
            status: String
        ): Result<Unit> = Result.success(Unit)
    }
}
