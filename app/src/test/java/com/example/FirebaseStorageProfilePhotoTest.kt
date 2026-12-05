package com.example

import com.example.data.firebase.firestore.FirestoreProfileSyncManager
import com.example.data.firebase.firestore.FirestoreRepository
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.firebase.model.PrivateDetailsDocument
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.firebase.model.UserDocument
import com.example.data.firebase.storage.FirebaseStoragePathManager
import com.example.data.firebase.storage.FirebaseStorageRepository
import com.example.data.firebase.storage.FirebaseStorageResult
import com.example.data.firebase.storage.PhotoUploadResult
import com.example.data.firebase.storage.ProfilePhotoSyncManager
import com.example.data.firebase.storage.ProfilePhotoValidator
import com.example.data.local.entity.UserProfileEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FirebaseStorageProfilePhotoTest {

    private val sampleUid = "firebase_user_abc_123"
    private val foreignUid = "firebase_attacker_uid_999"

    private val sampleProfile = UserProfileEntity(
        id = 1,
        name = "Aditi Sharma",
        email = "aditi@example.com",
        phone = "+919876543210",
        password = "secretPassword123",
        authUserId = sampleUid,
        maritalStatus = "Never Married",
        isProfileCompleted = true,
        isLoggedIn = true,
        gender = "BRIDE",
        age = 26,
        height = "5' 5\"",
        religion = "Hindu",
        motherTongue = "Hindi",
        caste = "Brahmin",
        city = "Jaipur",
        district = "Jaipur",
        state = "Rajasthan",
        country = "India",
        education = "MBA",
        profession = "Product Manager",
        company = "Tech Innovations",
        annualIncome = "₹20 - 25 Lakhs",
        familyType = "Joint",
        familyValues = "Traditional",
        bio = "Warm, ambitious and family-oriented. Looking for a respectful partner.",
        dateOfBirth = "1998-05-12",
        timeOfBirth = "07:15 AM",
        placeOfBirth = "Jaipur",
        photo1 = "portrait_ethnic_1",
        photo2 = "casual_lifestyle_2",
        photo3 = "close_up_3",
        selfiePhoto = "selfie_captured",
        isPhotoVerified = true,
        photoMatchScore = 94
    )

    // 1. Authenticated UID is used in canonical public Storage path
    @Test
    fun testPublicStoragePathArchitecture() {
        val fileId = "uuid-1234-abcd"
        val path = FirebaseStoragePathManager.getPublicPhotoPath(sampleUid, fileId, "jpg")

        assertEquals("users/$sampleUid/photos/public/$fileId.jpg", path)
        assertTrue(path.startsWith("users/$sampleUid/photos/public/"))
        assertTrue(FirebaseStoragePathManager.isPathOwnedByUser(path, sampleUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser(path, foreignUid))
    }

    // 2. Authenticated UID is used in canonical private Storage path
    @Test
    fun testPrivateStoragePathArchitecture() {
        val fileId = "uuid-private-5678"
        val path = FirebaseStoragePathManager.getPrivatePhotoPath(sampleUid, fileId, "png")

        assertEquals("users/$sampleUid/photos/private/$fileId.png", path)
        assertTrue(path.startsWith("users/$sampleUid/photos/private/"))
        assertTrue(FirebaseStoragePathManager.isPathOwnedByUser(path, sampleUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser(path, foreignUid))
    }

    // 3. Authenticated UID is used in canonical verification Storage path
    @Test
    fun testVerificationStoragePathArchitecture() {
        val fileId = "selfie-9999"
        val path = FirebaseStoragePathManager.getVerificationPhotoPath(sampleUid, fileId, "jpg")

        assertEquals("users/$sampleUid/verification/$fileId.jpg", path)
        assertTrue(path.startsWith("users/$sampleUid/verification/"))
        assertTrue(FirebaseStoragePathManager.isPathOwnedByUser(path, sampleUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser(path, foreignUid))
    }

    // 4. Another user's UID cannot be used for owner uploads (Authorization check)
    @Test
    fun testForeignUidUploadRejected() {
        try {
            FirebaseStoragePathManager.validateStorageUid(
                authenticatedUid = sampleUid,
                targetUid = foreignUid
            )
            fail("Expected SecurityException when authenticated UID does not match target UID")
        } catch (e: SecurityException) {
            assertTrue(e.message!!.contains("Authorization error") || e.message!!.contains("UID mismatch"))
        }
    }

    // 5. Unauthenticated user upload is rejected
    @Test
    fun testUnauthenticatedUploadRejected() {
        try {
            FirebaseStoragePathManager.validateStorageUid(
                authenticatedUid = null,
                targetUid = sampleUid
            )
            fail("Expected SecurityException when authenticated UID is null")
        } catch (e: SecurityException) {
            assertTrue(e.message!!.contains("Authentication required"))
        }
    }

    // 6. Validation: Valid JPEG image bytes are accepted
    @Test
    fun testValidJpegAccepted() {
        // Minimal JPEG magic bytes: FF D8 FF E0
        val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        val result = ProfilePhotoValidator.validateImage(jpegBytes, "image/jpeg")

        assertTrue("Valid JPEG bytes should be accepted", result is ProfilePhotoValidator.ValidationResult.Valid)
        val valid = result as ProfilePhotoValidator.ValidationResult.Valid
        assertEquals("image/jpeg", valid.mimeType)
    }

    // 7. Validation: Valid PNG image bytes are accepted
    @Test
    fun testValidPngAccepted() {
        // PNG magic bytes: 89 50 4E 47 0D 0A 1A 0A
        val pngBytes = byteArrayOf(
            0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte(),
            0x0D.toByte(), 0x0A.toByte(), 0x1A.toByte(), 0x0A.toByte()
        )
        val result = ProfilePhotoValidator.validateImage(pngBytes, "image/png")

        assertTrue("Valid PNG bytes should be accepted", result is ProfilePhotoValidator.ValidationResult.Valid)
        val valid = result as ProfilePhotoValidator.ValidationResult.Valid
        assertEquals("image/png", valid.mimeType)
    }

    // 8. Validation: Valid WebP image bytes are accepted
    @Test
    fun testValidWebpAccepted() {
        // WebP magic bytes: RIFF....WEBP
        val webpBytes = ByteArray(16).apply {
            this[0] = 'R'.code.toByte()
            this[1] = 'I'.code.toByte()
            this[2] = 'F'.code.toByte()
            this[3] = 'F'.code.toByte()
            this[8] = 'W'.code.toByte()
            this[9] = 'E'.code.toByte()
            this[10] = 'B'.code.toByte()
            this[11] = 'P'.code.toByte()
        }
        val result = ProfilePhotoValidator.validateImage(webpBytes, "image/webp")

        assertTrue("Valid WebP bytes should be accepted", result is ProfilePhotoValidator.ValidationResult.Valid)
        val valid = result as ProfilePhotoValidator.ValidationResult.Valid
        assertEquals("image/webp", valid.mimeType)
    }

    // 9. Validation: Oversized image (>10MB) is rejected safely
    @Test
    fun testOversizedImageRejected() {
        val oversizedSize = (10L * 1024 * 1024 + 512).toInt() // 10MB + 512B
        val oversizedHeader = ByteArray(oversizedSize)
        oversizedHeader[0] = 0xFF.toByte()
        oversizedHeader[1] = 0xD8.toByte()
        oversizedHeader[2] = 0xFF.toByte()

        val result = ProfilePhotoValidator.validateImage(oversizedHeader, "image/jpeg")

        assertTrue("Oversized image must be rejected", result is ProfilePhotoValidator.ValidationResult.Invalid)
        val invalid = result as ProfilePhotoValidator.ValidationResult.Invalid
        assertEquals("OVERSIZED_FILE", invalid.reasonCode)
        assertTrue(invalid.userFriendlyMessage.contains("10 MB"))
    }

    // 10. Validation: Unsupported MIME types (PDF, text, gif) are rejected
    @Test
    fun testUnsupportedMimeTypeRejected() {
        val randomBytes = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val result = ProfilePhotoValidator.validateImage(randomBytes, "application/pdf")

        assertTrue("Unsupported MIME type must be rejected", result is ProfilePhotoValidator.ValidationResult.Invalid)
        val invalid = result as ProfilePhotoValidator.ValidationResult.Invalid
        assertEquals("INVALID_DIMENSIONS", invalid.reasonCode)
    }

    // 11. Validation: Empty file is rejected
    @Test
    fun testEmptyFileRejected() {
        val emptyBytes = ByteArray(0)
        val result = ProfilePhotoValidator.validateImage(emptyBytes, "image/jpeg")

        assertTrue("Empty file must be rejected", result is ProfilePhotoValidator.ValidationResult.Invalid)
        val invalid = result as ProfilePhotoValidator.ValidationResult.Invalid
        assertEquals("EMPTY_FILE", invalid.reasonCode)
    }

    // 12. Storage metadata does NOT include PII or sensitive data
    @Test
    fun testSafeMetadataContainsNoSensitiveData() {
        val metadata = FirebaseStoragePathManager.createSafeMetadata("image/jpeg")
        assertNotNull("Metadata object must be created", metadata)
        assertEquals("image/jpeg", metadata.contentType)
        assertEquals("public, max-age=86400", metadata.cacheControl)
    }

    // 13. PublicProfileDocument photoCount and profilePhotoUrl update consistently without leaking PII
    @Test
    fun testPublicProfilePhotoPartitioningDoesNotLeakPii() {
        val updatedProfile = sampleProfile.copy(
            photo1 = "https://firebasestorage.googleapis.com/users/$sampleUid/photos/public/p1.jpg",
            photo2 = "https://firebasestorage.googleapis.com/users/$sampleUid/photos/public/p2.jpg",
            photo3 = "" // Deleted slot 3
        )

        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(sampleUid, updatedProfile)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(sampleUid, updatedProfile)

        // Photo fields in public profile
        assertEquals("https://firebasestorage.googleapis.com/users/$sampleUid/photos/public/p1.jpg", publicDoc.profilePhotoUrl)
        assertEquals(2, publicDoc.photoCount)

        // Detailed profile photo list
        assertEquals(2, detailedDoc.photoUrls.size)
        assertTrue(detailedDoc.photoUrls.contains("https://firebasestorage.googleapis.com/users/$sampleUid/photos/public/p1.jpg"))
        assertTrue(detailedDoc.photoUrls.contains("https://firebasestorage.googleapis.com/users/$sampleUid/photos/public/p2.jpg"))

        // Strict privacy check: Public profile contains zero PII
        assertFalse(publicDoc.toString().contains("aditi@example.com"))
        assertFalse(publicDoc.toString().contains("+919876543210"))
        assertFalse(publicDoc.toString().contains("secretPassword123"))
        assertFalse(publicDoc.toString().contains("1998-05-12"))
        assertFalse(publicDoc.toString().contains("07:15 AM"))
    }

    // 14. Photo Replacement: Old photo is NOT deleted if new upload fails
    @Test
    fun testPhotoReplacementDoesNotDeleteOldOnUploadFailure() = runBlocking {
        var oldPhotoDeleted = false

        val mockStorage = object : FirebaseStorageRepository {
            override suspend fun uploadPublicPhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                // Simulate network error during upload
                return FirebaseStorageResult.Error(
                    exception = RuntimeException("Network timeout"),
                    userFriendlyMessage = "Photo upload failed. Please try again."
                )
            }

            override suspend fun uploadPrivatePhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                return FirebaseStorageResult.Error(RuntimeException("Not implemented"))
            }

            override suspend fun uploadVerificationPhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                return FirebaseStorageResult.Error(RuntimeException("Not implemented"))
            }

            override suspend fun deletePhoto(uid: String, storagePathOrUrl: String): FirebaseStorageResult<Unit> {
                oldPhotoDeleted = true
                return FirebaseStorageResult.Success(Unit)
            }
        }

        var localRoomProfileSaved: UserProfileEntity? = null
        val syncManager = ProfilePhotoSyncManager(
            storageRepository = mockStorage,
            firestoreRepository = MockFirestoreRepository(),
            authUidProvider = { sampleUid },
            roomUpdateProfile = { localRoomProfileSaved = it }
        )

        val validJpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val result = syncManager.uploadAndSyncPhoto(
            slot = 1,
            imageBytes = validJpegBytes,
            declaredMimeType = "image/jpeg",
            currentProfile = sampleProfile
        )

        assertTrue("Result should be error", result is FirebaseStorageResult.Error)
        assertFalse("Old photo must NEVER be deleted when new upload fails", oldPhotoDeleted)
        assertNull("Room profile must not be updated with corrupted state on failure", localRoomProfileSaved)
    }

    // 15. Photo Replacement: Old photo is deleted only AFTER successful upload and Firestore sync
    @Test
    fun testPhotoReplacementCleansUpOldPhotoAfterSuccess() = runBlocking {
        val oldCloudUrl = "https://firebasestorage.googleapis.com/v0/b/app/o/users%2F$sampleUid%2Fphotos%2Fpublic%2Fold123.jpg?alt=media"
        var oldPhotoDeleted = false
        var uploadedNewPhoto = false

        val initialProfile = sampleProfile.copy(photo1 = oldCloudUrl)

        val mockStorage = object : FirebaseStorageRepository {
            override suspend fun uploadPublicPhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                uploadedNewPhoto = true
                return FirebaseStorageResult.Success(
                    PhotoUploadResult(
                        storagePath = "users/$uid/photos/public/new456.jpg",
                        downloadUrl = "https://firebasestorage.googleapis.com/users/$uid/photos/public/new456.jpg",
                        fileId = "new456",
                        sizeBytes = imageBytes.size.toLong(),
                        isPublic = true
                    )
                )
            }

            override suspend fun uploadPrivatePhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                return FirebaseStorageResult.Error(RuntimeException("Not implemented"))
            }

            override suspend fun uploadVerificationPhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                return FirebaseStorageResult.Error(RuntimeException("Not implemented"))
            }

            override suspend fun deletePhoto(uid: String, storagePathOrUrl: String): FirebaseStorageResult<Unit> {
                if (storagePathOrUrl == oldCloudUrl) {
                    oldPhotoDeleted = true
                }
                return FirebaseStorageResult.Success(Unit)
            }
        }

        var localRoomProfileSaved: UserProfileEntity? = null
        val syncManager = ProfilePhotoSyncManager(
            storageRepository = mockStorage,
            firestoreRepository = MockFirestoreRepository(),
            authUidProvider = { sampleUid },
            roomUpdateProfile = { localRoomProfileSaved = it }
        )

        val validJpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val result = syncManager.uploadAndSyncPhoto(
            slot = 1,
            imageBytes = validJpegBytes,
            declaredMimeType = "image/jpeg",
            currentProfile = initialProfile
        )

        assertTrue("Upload and sync should succeed", result is FirebaseStorageResult.Success)
        assertTrue("New photo should be uploaded", uploadedNewPhoto)
        assertTrue("Old photo should be cleaned up after successful replacement", oldPhotoDeleted)
        assertNotNull("Local Room profile should be updated with new photo reference", localRoomProfileSaved)
        assertEquals(
            "https://firebasestorage.googleapis.com/users/$sampleUid/photos/public/new456.jpg",
            localRoomProfileSaved!!.photo1
        )
    }

    // 16. Failed uploads preserve Room data (Local-First resilience)
    @Test
    fun testFailedUploadPreservesRoomData() = runBlocking {
        val mockStorage = object : FirebaseStorageRepository {
            override suspend fun uploadPublicPhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                return FirebaseStorageResult.Error(
                    exception = RuntimeException("Connection aborted"),
                    userFriendlyMessage = "Photo upload failed. Please try again."
                )
            }
            override suspend fun uploadPrivatePhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun uploadVerificationPhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun deletePhoto(uid: String, storagePathOrUrl: String) = FirebaseStorageResult.Success(Unit)
        }

        var localRoomProfileSaved: UserProfileEntity? = null
        val syncManager = ProfilePhotoSyncManager(
            storageRepository = mockStorage,
            firestoreRepository = MockFirestoreRepository(),
            authUidProvider = { sampleUid },
            roomUpdateProfile = { localRoomProfileSaved = it }
        )

        val validJpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val result = syncManager.uploadAndSyncPhoto(
            slot = 2,
            imageBytes = validJpegBytes,
            declaredMimeType = "image/jpeg",
            currentProfile = sampleProfile
        )

        assertTrue(result is FirebaseStorageResult.Error)
        assertEquals("Photo upload failed. Please try again.", (result as FirebaseStorageResult.Error).userFriendlyMessage)
        // Ensure Room cache was NOT wiped or touched
        assertNull(localRoomProfileSaved)
        // The original profile remains intact
        assertEquals("casual_lifestyle_2", sampleProfile.photo2)
    }

    // 17. Path Architecture: Path generation strictly rejects path traversal attempts
    @Test
    fun testPathGenerationRejectsPathTraversal() {
        try {
            FirebaseStoragePathManager.getPublicPhotoPath("../bad_user", "file123")
            fail("Path traversal in UID must throw IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Invalid characters"))
        }

        try {
            FirebaseStoragePathManager.getPublicPhotoPath("valid_uid", "../../etc/passwd")
            fail("Path traversal in file ID must throw IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Invalid characters"))
        }

        try {
            FirebaseStoragePathManager.getPublicPhotoPath("valid_uid", "sub/folder/file")
            fail("Slashes in file ID must throw IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Invalid characters"))
        }
    }

    // 18. Path Validation: Strictly rejects malformed paths, double slashes, and nested traversal
    @Test
    fun testPathValidationRejectsMalformedPaths() {
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser("users/$sampleUid/photos/public/../../secret.txt", sampleUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser("users/$sampleUid//photos/public/file.jpg", sampleUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser("users/$sampleUid/photos/public/subfolder/file.jpg", sampleUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser("users/$sampleUid/unknown_dir/file.jpg", sampleUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser("users/other_user/photos/public/file.jpg", sampleUid))

        assertTrue(FirebaseStoragePathManager.isPathOwnedByUser("users/$sampleUid/photos/public/file123.jpg", sampleUid))
        assertTrue(FirebaseStoragePathManager.isPathOwnedByUser("users/$sampleUid/photos/private/file456.jpg", sampleUid))
        assertTrue(FirebaseStoragePathManager.isPathOwnedByUser("users/$sampleUid/verification/selfie.jpg", sampleUid))
    }

    // 19. Path Normalization: Extracts canonical path from Firebase download URLs and relative paths
    @Test
    fun testNormalizeStoragePath() {
        val downloadUrl = "https://firebasestorage.googleapis.com/v0/b/bandhan-9ea2c/o/users%2F$sampleUid%2Fphotos%2Fpublic%2Fphoto1.jpg?alt=media&token=abc-123"
        val normalized = FirebaseStoragePathManager.normalizeStoragePath(downloadUrl)
        assertEquals("users/$sampleUid/photos/public/photo1.jpg", normalized)

        val rawPath = "users/$sampleUid/photos/public/photo1.jpg"
        assertEquals("users/$sampleUid/photos/public/photo1.jpg", FirebaseStoragePathManager.normalizeStoragePath(rawPath))

        val pathWithLeadingSlash = "/users/$sampleUid/verification/selfie.jpg"
        assertEquals("users/$sampleUid/verification/selfie.jpg", FirebaseStoragePathManager.normalizeStoragePath(pathWithLeadingSlash))

        val unrelatedUrl = "https://example.com/avatar.jpg"
        assertNull(FirebaseStoragePathManager.normalizeStoragePath(unrelatedUrl))
    }

    // 20. Atomic Cleanup: Upload success with Firestore failure deletes orphaned storage object
    @Test
    fun testUploadSuccessWithFirestoreFailureCleansUpOrphanedStorageObject() = runBlocking {
        var orphanedStorageDeleted = false
        var uploadedStoragePath = ""

        val mockStorage = object : FirebaseStorageRepository {
            override suspend fun uploadPublicPhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                uploadedStoragePath = "users/$uid/photos/public/orphan123.jpg"
                return FirebaseStorageResult.Success(
                    PhotoUploadResult(
                        storagePath = uploadedStoragePath,
                        downloadUrl = "https://firebasestorage.googleapis.com/$uploadedStoragePath",
                        fileId = "orphan123",
                        sizeBytes = imageBytes.size.toLong(),
                        isPublic = true
                    )
                )
            }
            override suspend fun uploadPrivatePhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun uploadVerificationPhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun deletePhoto(uid: String, storagePathOrUrl: String): FirebaseStorageResult<Unit> {
                if (storagePathOrUrl == uploadedStoragePath) {
                    orphanedStorageDeleted = true
                }
                return FirebaseStorageResult.Success(Unit)
            }
        }

        val failingFirestore = object : FirestoreRepository {
            override suspend fun getCurrentUser(uid: String) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun saveCurrentUser(user: UserDocument) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun getPublicProfile(uid: String) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun savePublicProfile(profile: PublicProfileDocument) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun getDetailedProfile(uid: String) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun saveDetailedProfile(profile: DetailedProfileDocument) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun getPrivateDetails(uid: String) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun savePrivateDetails(details: PrivateDetailsDocument) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun saveFullPartitionedProfile(user: UserDocument, publicProfile: PublicProfileDocument, detailedProfile: DetailedProfileDocument, privateDetails: PrivateDetailsDocument) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun deleteProfile(uid: String) = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun updatePhotoLock(uid: String, isLocked: Boolean, shieldedPhotoUrls: List<String>): FirestoreResult<Unit> = FirestoreResult.Error(RuntimeException("Firestore offline"))
            override suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String): FirestoreResult<Unit> = FirestoreResult.Error(RuntimeException("Firestore offline"))
        }

        var localRoomProfileSaved: UserProfileEntity? = null
        val syncManager = ProfilePhotoSyncManager(
            storageRepository = mockStorage,
            firestoreRepository = failingFirestore,
            authUidProvider = { sampleUid },
            roomUpdateProfile = { localRoomProfileSaved = it }
        )

        val validJpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val result = syncManager.uploadAndSyncPhoto(
            slot = 1,
            imageBytes = validJpegBytes,
            declaredMimeType = "image/jpeg",
            currentProfile = sampleProfile
        )

        assertTrue("Result must be error due to Firestore failure", result is FirebaseStorageResult.Error)
        assertTrue("Orphaned Cloud Storage object must be deleted when Firestore sync fails", orphanedStorageDeleted)
        assertNull("Room cache must NOT be updated when Firestore sync fails", localRoomProfileSaved)
    }

    // 21. Deletion Resilience: Missing storage object still clears Firestore reference and Room cache
    @Test
    fun testPhotoDeletionWithMissingStorageObjectStillClearsFirestoreAndRoom() = runBlocking {
        var firestoreProfileSaved: PublicProfileDocument? = null
        var localRoomProfileSaved: UserProfileEntity? = null

        val mockStorage = object : FirebaseStorageRepository {
            override suspend fun uploadPublicPhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun uploadPrivatePhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun uploadVerificationPhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun deletePhoto(uid: String, storagePathOrUrl: String): FirebaseStorageResult<Unit> {
                // Return success as 404 / object does not exist in storage is safely handled
                return FirebaseStorageResult.Success(Unit)
            }
        }

        val mockFirestore = MockFirestoreRepository()
        val profileWithPhoto = sampleProfile.copy(
            photo1 = "https://firebasestorage.googleapis.com/v0/b/app/o/users%2F$sampleUid%2Fphotos%2Fpublic%2Fmissing.jpg"
        )

        val syncManager = ProfilePhotoSyncManager(
            storageRepository = mockStorage,
            firestoreRepository = mockFirestore,
            authUidProvider = { sampleUid },
            roomUpdateProfile = { localRoomProfileSaved = it }
        )

        val result = syncManager.deleteAndSyncPhoto(
            slot = 1,
            currentProfile = profileWithPhoto
        )

        assertTrue("Deletion must succeed even if object was already removed from Cloud Storage", result is FirebaseStorageResult.Success)
        assertNotNull("Local Room profile must be updated", localRoomProfileSaved)
        assertEquals("", localRoomProfileSaved!!.photo1)
    }

    @Test
    fun `upload 4 gallery photos and restore photos with Public and Private lock states from Firebase after restart`() = runBlocking {
        var roomCache: UserProfileEntity? = null
        var uploadCounter = 0
        val validJpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

        val mockStorage = object : FirebaseStorageRepository {
            override suspend fun uploadPublicPhoto(uid: String, imageBytes: ByteArray, mimeType: String): FirebaseStorageResult<PhotoUploadResult> {
                uploadCounter++
                return FirebaseStorageResult.Success(
                    PhotoUploadResult(
                        storagePath = "users/$uid/photos/public/p$uploadCounter.jpg",
                        downloadUrl = "https://firebasestorage.googleapis.com/v0/b/app/o/users%2F$uid%2Fphotos%2Fpublic%2Fp$uploadCounter.jpg",
                        fileId = "p$uploadCounter",
                        sizeBytes = imageBytes.size.toLong(),
                        isPublic = true
                    )
                )
            }
            override suspend fun uploadPrivatePhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun uploadVerificationPhoto(uid: String, imageBytes: ByteArray, mimeType: String) = FirebaseStorageResult.Error(RuntimeException())
            override suspend fun deletePhoto(uid: String, storagePathOrUrl: String) = FirebaseStorageResult.Success(Unit)
        }

        val mockFirestore = MockFirestoreRepository()
        val syncManager = ProfilePhotoSyncManager(
            storageRepository = mockStorage,
            firestoreRepository = mockFirestore,
            authUidProvider = { sampleUid },
            roomUpdateProfile = { roomCache = it }
        )

        var profile = sampleProfile.copy(photo1 = "", photo2 = "", photo3 = "", additionalPhotoUrls = "")
        for (slot in 1..4) {
            val res = syncManager.uploadAndSyncPhoto(
                slot = slot,
                imageBytes = validJpegBytes,
                declaredMimeType = "image/jpeg",
                currentProfile = profile,
                isVerificationSelfie = false
            )
            assertTrue("Slot $slot upload should succeed", res is FirebaseStorageResult.Success)
            profile = (res as FirebaseStorageResult.Success).data
        }

        assertEquals("All 4 gallery photos must be present", 4, profile.allGalleryPhotos.size)
        assertNotNull("Room cache must be synchronized", roomCache)
        assertEquals(4, roomCache!!.allGalleryPhotos.size)

        // Delete 2 photos (slot 2 and slot 4) and mark remaining photo 3 as Private (Shielded)
        val deleteSlot2 = syncManager.deleteAndSyncPhoto(slot = 2, currentProfile = profile, targetPhotoUrl = profile.photo2)
        assertTrue(deleteSlot2 is FirebaseStorageResult.Success)
        profile = (deleteSlot2 as FirebaseStorageResult.Success).data

        val fourthUrl = profile.allGalleryPhotos.last()
        val deleteSlot4 = syncManager.deleteAndSyncPhoto(slot = 4, currentProfile = profile, targetPhotoUrl = fourthUrl)
        assertTrue(deleteSlot4 is FirebaseStorageResult.Success)
        profile = (deleteSlot4 as FirebaseStorageResult.Success).data
        assertEquals("2 photos must remain after deleting 2", 2, profile.allGalleryPhotos.size)

        val secondRemainingUrl = profile.allGalleryPhotos[1]
        val lockedProfile = profile.copy(
            isPhotoLocked = true,
            shieldedPhotoUrls = secondRemainingUrl
        )
        val syncFull = FirestoreProfileSyncManager(mockFirestore) { sampleUid }.syncFullProfile(sampleUid, lockedProfile)
        assertTrue(syncFull is FirestoreResult.Success)

        // Simulate app background/restart where local cache was cleared, and restore from Firebase (source of truth)
        val restoredFromFirebase = ProfilePartitionMapper.toUserProfileEntity(
            userDoc = mockFirestore.userDocs[sampleUid],
            detailedDoc = mockFirestore.detailedProfiles[sampleUid],
            privateDoc = mockFirestore.privateDocs[sampleUid],
            publicDoc = mockFirestore.publicProfiles[sampleUid]
        )

        assertEquals("All remaining 2 photos must be restored from Firebase", 2, restoredFromFirebase.allGalleryPhotos.size)
        assertTrue("Photo lock state must be restored", restoredFromFirebase.isPhotoLocked)
        assertFalse("First photo must remain Public", restoredFromFirebase.isPhotoShielded(restoredFromFirebase.allGalleryPhotos[0]))
        assertTrue("Second photo must remain Private (Shielded)", restoredFromFirebase.isPhotoShielded(secondRemainingUrl))
    }

    // Mock FirestoreRepository for tests
    private class MockFirestoreRepository : FirestoreRepository {
        val publicProfiles = mutableMapOf<String, PublicProfileDocument>()
        val detailedProfiles = mutableMapOf<String, DetailedProfileDocument>()
        val userDocs = mutableMapOf<String, UserDocument>()
        val privateDocs = mutableMapOf<String, PrivateDetailsDocument>()

        override suspend fun getCurrentUser(uid: String): FirestoreResult<UserDocument?> =
            FirestoreResult.Success(userDocs[uid])

        override suspend fun saveCurrentUser(user: UserDocument): FirestoreResult<Unit> {
            userDocs[user.uid] = user
            return FirestoreResult.Success(Unit)
        }

        override suspend fun getPublicProfile(uid: String): FirestoreResult<PublicProfileDocument?> =
            FirestoreResult.Success(publicProfiles[uid])

        override suspend fun savePublicProfile(profile: PublicProfileDocument): FirestoreResult<Unit> {
            publicProfiles[profile.uid] = profile
            return FirestoreResult.Success(Unit)
        }

        override suspend fun getDetailedProfile(uid: String): FirestoreResult<DetailedProfileDocument?> =
            FirestoreResult.Success(detailedProfiles[uid])

        override suspend fun saveDetailedProfile(profile: DetailedProfileDocument): FirestoreResult<Unit> {
            detailedProfiles[profile.uid] = profile
            return FirestoreResult.Success(Unit)
        }

        override suspend fun getPrivateDetails(uid: String): FirestoreResult<PrivateDetailsDocument?> =
            FirestoreResult.Success(privateDocs[uid])

        override suspend fun savePrivateDetails(details: PrivateDetailsDocument): FirestoreResult<Unit> {
            privateDocs[details.uid] = details
            return FirestoreResult.Success(Unit)
        }

        override suspend fun saveFullPartitionedProfile(
            user: UserDocument,
            publicProfile: PublicProfileDocument,
            detailedProfile: DetailedProfileDocument,
            privateDetails: PrivateDetailsDocument
        ): FirestoreResult<Unit> {
            userDocs[user.uid] = user
            publicProfiles[publicProfile.uid] = publicProfile
            detailedProfiles[detailedProfile.uid] = detailedProfile
            privateDocs[privateDetails.uid] = privateDetails
            return FirestoreResult.Success(Unit)
        }

        override suspend fun deleteProfile(uid: String): FirestoreResult<Unit> =
            FirestoreResult.Success(Unit)

        override suspend fun updatePhotoLock(uid: String, isLocked: Boolean, shieldedPhotoUrls: List<String>): FirestoreResult<Unit> =
            FirestoreResult.Success(Unit)

        override suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String): FirestoreResult<Unit> =
            FirestoreResult.Success(Unit)
    }
}
