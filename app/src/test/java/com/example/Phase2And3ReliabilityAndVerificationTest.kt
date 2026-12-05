package com.example

import android.Manifest
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.BiometricVerificationResult
import com.example.data.repository.DefaultSelfieVerificationRepository
import com.example.data.repository.SelfieVerificationRepository
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.SelfieCameraAvailability
import com.example.ui.screens.SelfieVerificationScreen
import com.example.ui.theme.BandhanTheme
import com.example.ui.viewmodel.MatrimonyViewModel
import com.example.ui.viewmodel.SelfieVerificationUiState
import com.example.ui.viewmodel.SelfieVerificationViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2And3ReliabilityAndVerificationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `ProfilePartitionMapper normalizes gender to exact BRIDE or GROOM across public and user documents`() {
        val femaleEntity = UserProfileEntity(
            authUserId = "uid_f",
            name = "Meera",
            gender = "Female",
            age = 26,
            photo1 = "https://example.com/m1.jpg"
        )
        val maleEntity = UserProfileEntity(
            authUserId = "uid_m",
            name = "Arjun",
            gender = "male",
            age = 29,
            photo1 = "https://example.com/a1.jpg"
        )

        val femalePublic = ProfilePartitionMapper.toPublicProfileDocument("uid_f", femaleEntity)
        val malePublic = ProfilePartitionMapper.toPublicProfileDocument("uid_m", maleEntity)
        val mergedPublic = ProfilePartitionMapper.mergeIntoPublicProfile(
            existing = femalePublic.copy(gender = "woman"),
            entity = femaleEntity.copy(gender = ""),
            firebaseUid = "uid_f"
        )

        assertEquals("BRIDE", femalePublic.gender)
        assertEquals("GROOM", malePublic.gender)
        assertEquals("BRIDE", mergedPublic.gender)
    }

    @Test
    fun `UserDocument and ProfilePartitionMapper persist and restore selfie verification fields across restarts`() {
        val verifiedEntity = UserProfileEntity(
            authUserId = "uid_verify_persist",
            name = "Kavita Sharma",
            gender = "BRIDE",
            isProfileCompleted = true,
            isVerified = true,
            isPhotoVerified = true,
            photo1 = "https://example.com/p1.jpg",
            photo2 = "https://example.com/p2.jpg",
            selfiePhoto = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/selfie_verification.jpg?alt=media",
            photoMatchScore = 91,
            verificationReason = "Matched live selfie with primary portrait via ML Kit + Gemini Vision."
        )

        val userDoc = ProfilePartitionMapper.toUserDocument("uid_verify_persist", verifiedEntity)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument("uid_verify_persist", verifiedEntity)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument("uid_verify_persist", verifiedEntity)
        val privateDoc = ProfilePartitionMapper.mergeIntoPrivateDetails(null, verifiedEntity, "uid_verify_persist")

        assertEquals("VERIFIED", userDoc.verificationStatus)
        assertEquals(verifiedEntity.selfiePhoto, userDoc.selfieUrl)
        assertEquals(91, userDoc.verificationMatchScore)
        assertEquals(verifiedEntity.verificationReason, userDoc.verificationReason)
        assertEquals("VERIFIED", privateDoc.idVerificationStatus)

        // Ensure PublicProfileDocument never adds selfie fields
        val publicFieldNames = PublicProfileDocument::class.java.declaredFields.map { it.name }
        assertFalse(publicFieldNames.contains("selfiePhoto"))
        assertFalse(publicFieldNames.contains("selfieUrl"))

        // Restore after cold start / new device login
        val restored = ProfilePartitionMapper.toUserProfileEntity(
            userDoc = userDoc,
            detailedDoc = detailedDoc,
            privateDoc = privateDoc,
            publicDoc = publicDoc
        )
        assertTrue(restored.isVerified)
        assertTrue(restored.isPhotoVerified)
        assertEquals(verifiedEntity.selfiePhoto, restored.selfiePhoto)
        assertEquals(91, restored.photoMatchScore)
        assertEquals(verifiedEntity.verificationReason, restored.verificationReason)

        // Unverified entity maps to NOT_VERIFIED and PENDING in private details
        val unverifiedPrivate = ProfilePartitionMapper.mergeIntoPrivateDetails(
            existing = privateDoc,
            entity = verifiedEntity.copy(isVerified = false),
            firebaseUid = "uid_verify_persist"
        )
        assertEquals("PENDING", unverifiedPrivate.idVerificationStatus)
        assertEquals(
            "NOT_VERIFIED",
            ProfilePartitionMapper.toUserDocument("uid_verify_persist", verifiedEntity.copy(isVerified = false)).verificationStatus
        )
    }

    @Test
    fun `uploadSinglePhotoToCloud auto-shields newly uploaded photo when Privacy Shield is active`() {
        val url1 = "https://example.com/p1.jpg"
        val url2 = "https://example.com/p2.jpg"
        val newUrl3 = "https://example.com/p3.jpg"

        val shieldedProfile = UserProfileEntity(
            authUserId = "uid_shield",
            photo1 = url1,
            photo2 = url2,
            isPhotoLocked = true,
            shieldedPhotoUrls = "$url1,$url2"
        )

        val autoShielded = MatrimonyViewModel.resolveUpdatedShieldedUrlsOnUpload(
            current = shieldedProfile,
            isGlobalPrivacyShieldActive = true,
            oldSlotUrl = "",
            downloadUrl = newUrl3,
            cleanedGallery = listOf(url1, url2, newUrl3)
        )
        assertEquals(listOf(url1, url2, newUrl3), autoShielded)

        val publicProfile = shieldedProfile.copy(isPhotoLocked = false, shieldedPhotoUrls = "")
        val remainsPublic = MatrimonyViewModel.resolveUpdatedShieldedUrlsOnUpload(
            current = publicProfile,
            isGlobalPrivacyShieldActive = false,
            oldSlotUrl = "",
            downloadUrl = newUrl3,
            cleanedGallery = listOf(url1, url2, newUrl3)
        )
        assertEquals(emptyList<String>(), remainsPublic)
    }

    @Test
    fun `markUserVerified preserves existing verified badge on failed re-check and sanitizes merged photos`() {
        val alreadyVerified = UserProfileEntity(
            authUserId = "uid_verified",
            photo1 = "https://example.com/p1.jpg",
            photo2 = "content://media/external/images/media/stale_99",
            selfiePhoto = "https://example.com/original_selfie.jpg",
            isVerified = true,
            isPhotoVerified = true,
            photoMatchScore = 93,
            verificationReason = "Original verified session"
        )

        val afterFailedRecheck = MatrimonyViewModel.resolveMarkUserVerifiedProfile(
            current = alreadyVerified,
            isVerified = false,
            confidence = 30,
            reason = "Lighting mismatch on voluntary re-check",
            repairedPrimaryPhotoUrl = "https://example.com/p1.jpg",
            resolvedPhotoUrls = listOf("https://example.com/p1.jpg", "https://example.com/p3.jpg"),
            selfieStorageUrl = "https://example.com/failed_recheck.jpg"
        )

        assertTrue("Existing verified badge must NOT be stripped", afterFailedRecheck.isVerified)
        assertTrue(afterFailedRecheck.isPhotoVerified)
        assertEquals("https://example.com/original_selfie.jpg", afterFailedRecheck.selfiePhoto)
        assertEquals(93, afterFailedRecheck.photoMatchScore)
        assertEquals("Original verified session", afterFailedRecheck.verificationReason)
        assertFalse(
            "Local content:// URI must be sanitized out when HTTPS photos exist",
            afterFailedRecheck.allGalleryPhotos.any { it.startsWith("content://") }
        )
        assertEquals(listOf("https://example.com/p1.jpg", "https://example.com/p3.jpg"), afterFailedRecheck.allGalleryPhotos)
    }

    @Test
    fun `EditProfileScreen preserves 5th and beyond gallery photos on Save`() {
        val fivePhotoUser = UserProfileEntity(
            id = 1,
            name = "Neha Kapoor",
            age = 27,
            profession = "Product Designer",
            bio = "Warm, creative designer looking for a thoughtful life partner.",
            photo1 = "https://example.com/1.jpg",
            photo2 = "https://example.com/2.jpg",
            photo3 = "https://example.com/3.jpg",
            additionalPhotoUrls = "https://example.com/4.jpg,https://example.com/5.jpg,https://example.com/6.jpg"
        )

        var savedEntity: UserProfileEntity? = null
        var backCalled = false

        composeTestRule.setContent {
            BandhanTheme {
                EditProfileScreen(
                    userProfile = fivePhotoUser,
                    onSaveProfile = { savedEntity = it },
                    onBack = { backCalled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("save_profile_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertTrue(backCalled)
        val saved = savedEntity ?: error("Expected onSaveProfile callback")
        assertEquals(
            listOf(
                "https://example.com/1.jpg",
                "https://example.com/2.jpg",
                "https://example.com/3.jpg",
                "https://example.com/4.jpg",
                "https://example.com/5.jpg",
                "https://example.com/6.jpg"
            ),
            saved.allGalleryPhotos
        )
    }

    @Test
    fun `SelfieVerificationViewModel fails cleanly when uploadVerificationSelfie fails and preserves verified Firestore badge on re-check`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val failingUploadRepo = object : SelfieVerificationRepository {
            override suspend fun uploadVerificationSelfie(userId: String, selfieBytes: ByteArray): Result<String> =
                Result.failure(RuntimeException("Storage network unreachable"))

            override suspend fun verifySelfieWithGemini(
                selfieBytes: ByteArray,
                profileImageUrl: String,
                primaryPhotoBytesOverride: ByteArray?,
                referencePhotoUrls: List<String>,
                userId: String
            ): BiometricVerificationResult = error("Should not execute Gemini comparison after upload failure")

            override suspend fun updateFirestoreVerificationStatus(userId: String, isVerified: Boolean, status: String) =
                Result.success(Unit)
        }

        val vm1 = SelfieVerificationViewModel(app, failingUploadRepo)
        vm1.verifySelfieCapture("u1", "https://example.com/p1.jpg", createSampleJpegBytes())

        val deadline = System.currentTimeMillis() + 4000L
        while (
            (vm1.uiState.value is SelfieVerificationUiState.Idle || vm1.uiState.value is SelfieVerificationUiState.Processing) &&
            System.currentTimeMillis() < deadline
        ) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        ShadowLooper.idleMainLooper()

        assertTrue(vm1.uiState.value is SelfieVerificationUiState.Error)
        assertTrue((vm1.uiState.value as SelfieVerificationUiState.Error).message.contains("Storage network unreachable"))

        var firestoreDowngraded = false
        val recheckFailRepo = object : SelfieVerificationRepository {
            override suspend fun uploadVerificationSelfie(userId: String, selfieBytes: ByteArray) =
                Result.success("https://example.com/recheck.jpg")

            override suspend fun verifySelfieWithGemini(
                selfieBytes: ByteArray,
                profileImageUrl: String,
                primaryPhotoBytesOverride: ByteArray?,
                referencePhotoUrls: List<String>,
                userId: String
            ) = BiometricVerificationResult(
                isVerified = false,
                confidence = 22,
                verificationStatus = "FAILED",
                reason = "Mismatch during optional re-check"
            )

            override suspend fun updateFirestoreVerificationStatus(userId: String, isVerified: Boolean, status: String): Result<Unit> {
                if (!isVerified) firestoreDowngraded = true
                return Result.success(Unit)
            }
        }

        val vm2 = SelfieVerificationViewModel(app, recheckFailRepo)
        vm2.verifySelfieCapture(
            userId = "u1",
            profileImageUrl = "https://example.com/p1.jpg",
            rawPhotoBytes = createSampleJpegBytes(),
            preserveExistingVerifiedBadge = true
        )
        val deadline2 = System.currentTimeMillis() + 4000L
        while (
            (vm2.uiState.value is SelfieVerificationUiState.Idle || vm2.uiState.value is SelfieVerificationUiState.Processing) &&
            System.currentTimeMillis() < deadline2
        ) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        ShadowLooper.idleMainLooper()

        assertTrue(vm2.uiState.value is SelfieVerificationUiState.Failed)
        assertFalse("Must not downgrade verified Firestore status on failed voluntary re-check", firestoreDowngraded)
    }

    @Test
    fun `SelfieVerificationScreen skips failure downgrade callback when isAlreadyVerified is true`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)

        val recheckFailRepo = object : SelfieVerificationRepository {
            override suspend fun uploadVerificationSelfie(userId: String, selfieBytes: ByteArray) =
                Result.success("https://example.com/recheck.jpg")

            override suspend fun verifySelfieWithGemini(
                selfieBytes: ByteArray,
                profileImageUrl: String,
                primaryPhotoBytesOverride: ByteArray?,
                referencePhotoUrls: List<String>,
                userId: String
            ) = BiometricVerificationResult(false, 15, "FAILED", "Re-check failed")

            override suspend fun updateFirestoreVerificationStatus(userId: String, isVerified: Boolean, status: String) =
                Result.success(Unit)
        }
        val vm = SelfieVerificationViewModel(app, recheckFailRepo)

        var downgradedResultCalled = false
        var completedIsVerified: Boolean? = null

        composeTestRule.setContent {
            SelfieVerificationScreen(
                userId = "u1",
                profileImageUrl = "https://example.com/p1.jpg",
                onBack = {},
                onVerificationComplete = { completedIsVerified = it },
                onVerificationResult = { if (!it.isVerified) downgradedResultCalled = true },
                viewModel = vm,
                initialCameraAvailabilityForTest = SelfieCameraAvailability.FRONT_CAMERA_READY,
                isAlreadyVerified = true
            )
        }

        vm.verifySelfieCapture(
            userId = "u1",
            profileImageUrl = "https://example.com/p1.jpg",
            rawPhotoBytes = createSampleJpegBytes(),
            preserveExistingVerifiedBadge = true
        )
        val uiDeadline = System.currentTimeMillis() + 5000L
        while (vm.uiState.value !is SelfieVerificationUiState.Failed && System.currentTimeMillis() < uiDeadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        ShadowLooper.idleMainLooper()
        composeTestRule.waitForIdle()
        assertTrue("Expected Failed state, got ${vm.uiState.value}", vm.uiState.value is SelfieVerificationUiState.Failed)

        assertFalse("onVerificationResult must not emit failure downgrade for already-verified user", downgradedResultCalled)
        composeTestRule.onNodeWithTag("verification_failed_back_button").performClick()
        composeTestRule.waitForIdle()

        assertFalse(downgradedResultCalled)
        assertEquals(true, completedIsVerified)
    }

    @Test
    fun `DefaultSelfieVerificationRepository uploadVerificationSelfie returns Result failure on invalid input instead of empty success`() = runBlocking {
        val repo = DefaultSelfieVerificationRepository()
        val blankUidRes = repo.uploadVerificationSelfie("", ByteArray(16))
        val emptyBytesRes = repo.uploadVerificationSelfie("user_123", ByteArray(0))

        assertTrue(blankUidRes.isFailure)
        assertTrue(emptyBytesRes.isFailure)
    }

    private fun createSampleJpegBytes(): ByteArray {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(220, 220, 220))
        val paint = Paint().apply { color = Color.rgb(200, 150, 120) }
        canvas.drawOval(RectF(24f, 20f, 104f, 110f), paint)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }
}
