package com.example

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.example.data.firebase.firestore.FirestoreRepository
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.firebase.model.PrivateDetailsDocument
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.firebase.model.UserDocument
import com.example.data.firebase.storage.FirebaseStoragePhotoUploader
import com.example.data.firebase.storage.FirebaseStorageRepository
import com.example.data.firebase.storage.FirebaseStorageResult
import com.example.data.firebase.storage.PhotoUploadResult
import com.example.data.firebase.storage.ProfilePhotoSyncManager
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.components.UserPhotoManager
import com.example.ui.screens.EditProfileScreen
import com.example.ui.theme.BandhanTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudPhotoUploadPipelineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createValidPngBytes(): ByteArray {
        val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    @Test
    fun uploaderConvertsContentUriToCompressedJpegBytesAndHttpsUrl(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val uid = "uid_content_101"
        val contentUri = Uri.parse("content://media/external/images/media/4242")
        val pngBytes = createValidPngBytes()
        Shadows.shadowOf(app.contentResolver).registerInputStream(contentUri, ByteArrayInputStream(pngBytes))

        var capturedPath = ""
        var capturedBytes: ByteArray = ByteArray(0)
        val uploader = FirebaseStoragePhotoUploader(
            authUidProvider = { uid },
            bytesUploader = { path, bytes ->
                capturedPath = path
                capturedBytes = bytes
                "https://firebasestorage.googleapis.com/v0/b/bandhan-test/o/$path?alt=media"
            }
        )

        val result = uploader.uploadPhoto(
            context = app,
            uid = uid,
            uriOrUrl = contentUri.toString(),
            slotIndex = 1
        )

        assertTrue("Upload from content:// URI must succeed", result.isSuccess)
        val httpsUrl = result.getOrThrow()
        assertTrue("Returned URL must be HTTPS", httpsUrl.startsWith("https://firebasestorage.googleapis.com/"))
        assertFalse("Must never return content://", httpsUrl.startsWith("content://"))
        assertTrue(
            "Storage path must match storage.rules users/{uid}/photos/photo_1_{ts}.jpg",
            Regex("""^users/$uid/photos/photo_1_\d+\.jpg$""").matches(capturedPath)
        )
        assertTrue("Payload must be converted to valid JPEG bytes", FirebaseStoragePhotoUploader.isJpegBytes(capturedBytes))
    }

    @Test
    fun uploaderConvertsFileUriToHttpsUrlAndPreservesExistingRemoteUrl(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val uid = "uid_file_202"
        val tempFile = File(app.cacheDir, "picked_slot_2.png")
        tempFile.writeBytes(createValidPngBytes())
        val fileUri = Uri.fromFile(tempFile)

        var uploadInvocations = 0
        val uploader = FirebaseStoragePhotoUploader(
            authUidProvider = { uid },
            bytesUploader = { path, _ ->
                uploadInvocations++
                "https://firebasestorage.googleapis.com/v0/b/bandhan-test/o/$path?alt=media"
            }
        )

        val fileUploadResult = uploader.uploadPhoto(app, uid, fileUri.toString(), slotIndex = 2)
        assertTrue(fileUploadResult.isSuccess)
        assertEquals(1, uploadInvocations)
        assertTrue(fileUploadResult.getOrThrow().startsWith("https://"))

        // Existing HTTPS URL must be returned as-is without re-uploading
        val existingUrl = "https://firebasestorage.googleapis.com/v0/b/bandhan-test/o/existing.jpg?alt=media"
        val passthroughResult = uploader.uploadPhoto(app, uid, existingUrl, slotIndex = 3)
        assertTrue(passthroughResult.isSuccess)
        assertEquals(existingUrl, passthroughResult.getOrThrow())
        assertEquals("Existing HTTPS URL must not trigger re-upload", 1, uploadInvocations)

        tempFile.delete()
    }

    @Test
    fun uploaderSurfacesErrorAndNeverReturnsLocalUriWhenReadOrUploadFails(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val uid = "uid_err_303"
        val missingFileUri = "file://${app.cacheDir.absolutePath}/does_not_exist_999.jpg"

        val failingFileUploader = FirebaseStoragePhotoUploader(
            authUidProvider = { uid },
            bytesUploader = { path, _ -> "https://firebasestorage.googleapis.com/$path" }
        )
        val missingResult = failingFileUploader.uploadPhoto(app, uid, missingFileUri, slotIndex = 1)
        assertTrue("Missing file URI must fail instead of saving local path", missingResult.isFailure)

        val contentUri = Uri.parse("content://media/external/images/media/777")
        Shadows.shadowOf(app.contentResolver).registerInputStream(contentUri, ByteArrayInputStream(createValidPngBytes()))

        val failingNetworkUploader = FirebaseStoragePhotoUploader(
            authUidProvider = { uid },
            bytesUploader = { _, _ -> throw RuntimeException("Storage quota / network timeout") }
        )
        val batchOutcome = failingNetworkUploader.uploadGallerySlots(
            context = app,
            uid = uid,
            slotUris = listOf(1 to contentUri.toString())
        )
        assertTrue("Gallery upload batch must fail when Storage upload throws", batchOutcome.isFailure)
        assertTrue(batchOutcome.exceptionOrNull()?.message?.contains("Failed to upload photo 1") == true)
    }

    @Test
    fun mappersSyncHttpsPhotosAcrossUsersAndPublicProfilesAndStripDeviceUris(): Unit = runBlocking {
        val uid = "uid_sync_404"
        val https1 = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/p1.jpg?alt=media"
        val https2 = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/p2.jpg?alt=media"
        val entity = UserProfileEntity(
            id = 1,
            authUserId = uid,
            name = "Kavya Nair",
            gender = "BRIDE",
            photo1 = https1,
            photo2 = https2,
            photo3 = "content://media/external/images/media/stale_local",
            isPhotoLocked = true,
            shieldedPhotoUrls = https2,
            allowedViewerUids = "viewer_99"
        )

        val userDoc = ProfilePartitionMapper.toUserDocument(uid, entity)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(uid, entity)

        assertEquals(https1, userDoc.profilePhotoUrl)
        assertEquals(listOf(https1, https2), userDoc.photoUrls)
        assertEquals(listOf(https1, https2), userDoc.photos)
        assertTrue(userDoc.isPhotoLocked)
        assertEquals(listOf(https2), userDoc.shieldedPhotoUrls)
        assertEquals(listOf("viewer_99"), userDoc.allowedViewerUids)

        assertEquals(https1, publicDoc.profilePhotoUrl)
        assertEquals(listOf(https1, https2), publicDoc.photoUrls)
        assertEquals(listOf(https1, https2), publicDoc.photos)
        assertTrue(publicDoc.isPhotoLocked)
        assertEquals(listOf(https2), publicDoc.shieldedPhotoUrls)
        assertEquals(listOf("viewer_99"), publicDoc.allowedViewerUids)

        // Verify ProfilePhotoSyncManager updates both users/{uid} and public_profiles/{uid}
        val fakeFirestore = InMemoryFirestoreRepo()
        val fakeStorage = object : FirebaseStorageRepository {
            override suspend fun uploadPublicPhoto(uid: String, imageBytes: ByteArray, mimeType: String) =
                FirebaseStorageResult.Success(
                    PhotoUploadResult(
                        storagePath = "users/$uid/photos/public/uploaded_slot.jpg",
                        downloadUrl = "https://firebasestorage.googleapis.com/users/$uid/photos/public/uploaded_slot.jpg",
                        fileId = "uploaded_slot",
                        sizeBytes = imageBytes.size.toLong(),
                        isPublic = true
                    )
                )
            override suspend fun uploadPrivatePhoto(uid: String, imageBytes: ByteArray, mimeType: String) =
                FirebaseStorageResult.Error(RuntimeException("unused"))
            override suspend fun uploadVerificationPhoto(uid: String, imageBytes: ByteArray, mimeType: String) =
                FirebaseStorageResult.Error(RuntimeException("unused"))
            override suspend fun deletePhoto(uid: String, storagePathOrUrl: String) =
                FirebaseStorageResult.Success(Unit)
        }
        val syncMgr = ProfilePhotoSyncManager(
            storageRepository = fakeStorage,
            firestoreRepository = fakeFirestore,
            authUidProvider = { uid }
        )
        val uploadRes = syncMgr.uploadAndSyncPhoto(
            slot = 1,
            imageBytes = createValidPngBytes(),
            declaredMimeType = "image/png",
            currentProfile = entity.copy(photo3 = "")
        )
        assertTrue(uploadRes is FirebaseStorageResult.Success)
        val savedUserDoc = fakeFirestore.users[uid]
        val savedPublicDoc = fakeFirestore.publics[uid]
        assertEquals(
            "https://firebasestorage.googleapis.com/users/$uid/photos/public/uploaded_slot.jpg",
            savedPublicDoc?.profilePhotoUrl
        )
        assertEquals(savedPublicDoc?.profilePhotoUrl, savedUserDoc?.profilePhotoUrl)
        assertEquals(savedPublicDoc?.photoUrls, savedUserDoc?.photoUrls)
        assertEquals(savedPublicDoc?.photos, savedUserDoc?.photos)
    }

    @Test
    fun userPhotoManagerShowsUploadingIndicatorAndErrorBanner() {
        composeTestRule.setContent {
            BandhanTheme {
                UserPhotoManager(
                    photo1 = "https://example.com/p1.jpg",
                    photo2 = "https://example.com/p2.jpg",
                    photo3 = "",
                    selfiePhoto = "",
                    isVerified = false,
                    photoMatchScore = 0,
                    verificationReason = "",
                    onPhotosUpdated = { _, _, _, _ -> },
                    uploadingSlots = setOf(1),
                    uploadError = "Network error while uploading Photo 1"
                )
            }
        }

        composeTestRule.onNodeWithTag("photo_slot_uploading_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Uploading...", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_upload_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Network error while uploading Photo 1").assertIsDisplayed()
    }

    @Test
    fun editProfileScreenShowsSlotUploadingIndicatorDisablesSaveAndShowsErrors() {
        composeTestRule.setContent {
            BandhanTheme {
                EditProfileScreen(
                    userProfile = UserProfileEntity(
                        id = 1,
                        name = "Riya Sen",
                        age = 26,
                        profession = "Architect",
                        bio = "Thoughtful and creative architect looking for a caring life partner.",
                        photo1 = "https://example.com/1.jpg",
                        photo2 = "https://example.com/2.jpg"
                    ),
                    onSaveProfile = {},
                    onBack = {},
                    uploadingSlots = setOf(2),
                    uploadError = "Upload failed for Slot 2"
                )
            }
        }

        composeTestRule.onNodeWithTag("save_profile_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("edit_profile_lazy_column")
            .performScrollToNode(hasTestTag("edit_profile_photo_error_banner"))
        composeTestRule.onNodeWithTag("edit_profile_photo_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_profile_lazy_column")
            .performScrollToNode(hasTestTag("edit_photo_slot_uploading_2"))
        composeTestRule.onNodeWithTag("edit_photo_slot_uploading_2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Uploading...").assertIsDisplayed()
    }

    @Test
    fun candidatePathsAnd403HelpersCoverCompliantRulesAndRejectSyntheticUids() = runBlocking {
        val uid = "firebase_real_uid_77"
        val photoPaths = FirebaseStoragePhotoUploader.buildCandidateStoragePaths(
            uid = uid,
            slotIndex = 1,
            timestamp = 12345L,
            folder = FirebaseStoragePhotoUploader.FOLDER_PHOTOS
        )
        assertEquals(
            listOf(
                "users/$uid/photos/photo_1_12345.jpg",
                "users/$uid/photos/public/photo_1_12345.jpg",
                "profile_pictures/$uid/photo_1_12345.jpg"
            ),
            photoPaths
        )

        val verificationPaths = FirebaseStoragePhotoUploader.buildCandidateStoragePaths(
            uid = uid,
            slotIndex = 4,
            timestamp = 99999L,
            folder = FirebaseStoragePhotoUploader.FOLDER_VERIFICATION
        )
        assertTrue(verificationPaths.all { it.startsWith("users/$uid/verification/") })

        assertTrue(FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid(""))
        assertTrue(FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid("user_self"))
        assertTrue(FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid("onboarding_1700000"))
        assertTrue(FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid("USER_MY_PROFILE_1"))
        assertTrue(FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid("anonymous_user"))
        assertFalse(FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid(uid))

        assertTrue(
            FirebaseStoragePhotoUploader.isPermissionDeniedError(
                RuntimeException("User does not have permission to access this object. Code: -13021 HttpResult: 403")
            )
        )
        assertFalse(
            FirebaseStoragePhotoUploader.isPermissionDeniedError(
                RuntimeException("Network timeout")
            )
        )

        val app = RuntimeEnvironment.getApplication()
        val uploader = FirebaseStoragePhotoUploader(authUidProvider = { uid })
        val syntheticRes = uploader.uploadPhoto(app, "user_self", "content://media/1", slotIndex = 1)
        assertTrue("Synthetic UID must be rejected before Storage upload", syntheticRes.isFailure)

        val selfieRepo = com.example.data.repository.DefaultSelfieVerificationRepository(context = app)
        val selfieRes = selfieRepo.uploadVerificationSelfie("onboarding_123", createValidPngBytes())
        assertTrue("Unauthenticated selfie upload must fail cleanly without hitting Storage", selfieRes.isFailure)
    }

    private class InMemoryFirestoreRepo : FirestoreRepository {
        val users = mutableMapOf<String, UserDocument>()
        val publics = mutableMapOf<String, PublicProfileDocument>()
        val detaileds = mutableMapOf<String, DetailedProfileDocument>()
        val privates = mutableMapOf<String, PrivateDetailsDocument>()

        override suspend fun getCurrentUser(uid: String) = FirestoreResult.Success(users[uid])
        override suspend fun saveCurrentUser(user: UserDocument): FirestoreResult<Unit> {
            users[user.uid] = user
            return FirestoreResult.Success(Unit)
        }
        override suspend fun getPublicProfile(uid: String) = FirestoreResult.Success(publics[uid])
        override suspend fun savePublicProfile(profile: PublicProfileDocument): FirestoreResult<Unit> {
            publics[profile.uid] = profile
            return FirestoreResult.Success(Unit)
        }
        override suspend fun getDetailedProfile(uid: String) = FirestoreResult.Success(detaileds[uid])
        override suspend fun saveDetailedProfile(profile: DetailedProfileDocument): FirestoreResult<Unit> {
            detaileds[profile.uid] = profile
            return FirestoreResult.Success(Unit)
        }
        override suspend fun getPrivateDetails(uid: String) = FirestoreResult.Success(privates[uid])
        override suspend fun savePrivateDetails(details: PrivateDetailsDocument): FirestoreResult<Unit> {
            privates[details.uid] = details
            return FirestoreResult.Success(Unit)
        }
        override suspend fun saveFullPartitionedProfile(
            user: UserDocument,
            publicProfile: PublicProfileDocument,
            detailedProfile: DetailedProfileDocument,
            privateDetails: PrivateDetailsDocument
        ): FirestoreResult<Unit> {
            users[user.uid] = user
            publics[publicProfile.uid] = publicProfile
            detaileds[detailedProfile.uid] = detailedProfile
            privates[privateDetails.uid] = privateDetails
            return FirestoreResult.Success(Unit)
        }
        override suspend fun deleteProfile(uid: String) = FirestoreResult.Success(Unit)
        override suspend fun updatePhotoLock(uid: String, isLocked: Boolean, shieldedPhotoUrls: List<String>) =
            FirestoreResult.Success(Unit)
        override suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String) =
            FirestoreResult.Success(Unit)
    }
}
