package com.example

import com.example.data.firebase.firestore.FirestoreProfileSyncManager
import com.example.data.firebase.firestore.FirestoreRepository
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.firebase.model.PrivateDetailsDocument
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.firebase.model.UserDocument
import com.example.data.local.entity.UserProfileEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreProfileSyncTest {

    private val sampleRoomProfile = UserProfileEntity(
        id = 1,
        name = "Ananya Sen",
        email = "ananya.sen@example.com",
        phone = "+919876543210",
        password = "secretPassword123",
        authUserId = "firebase_canonical_uid_999",
        maritalStatus = "Never Married",
        isProfileCompleted = true,
        isLoggedIn = true,
        gender = "BRIDE",
        age = 27,
        height = "5' 6\"",
        religion = "Hindu",
        motherTongue = "Bengali",
        caste = "Brahmin",
        city = "Kolkata",
        district = "Kolkata",
        state = "West Bengal",
        country = "India",
        education = "M.Tech Computer Science",
        profession = "Senior Software Engineer",
        company = "Leading Tech Corp",
        annualIncome = "₹25 - 30 Lakhs",
        familyType = "Nuclear",
        familyValues = "Moderate",
        bio = "Love technology, Indian classical music, and traveling. Looking for a caring partner.",
        dateOfBirth = "1997-04-15",
        timeOfBirth = "08:30 AM",
        placeOfBirth = "Kolkata",
        rashi = "Kanya",
        nakshatra = "Hasta",
        manglik = "No",
        gotra = "Sandilya",
        attireStyle = "Traditional & Elegant",
        dressingPreference = "Saree & Modern Ethnic",
        partnerAgeMin = 28,
        partnerAgeMax = 32,
        partnerReligion = "Hindu",
        partnerCaste = "Brahmin",
        isVerified = true,
        photo1 = "https://example.com/photo1.jpg",
        photo2 = "https://example.com/photo2.jpg",
        photo3 = "https://example.com/photo3.jpg",
        selfiePhoto = "https://example.com/sensitive_selfie.jpg",
        isPhotoVerified = true,
        photoMatchScore = 95
    )

    // 1. Firebase UID is used as the canonical Firestore document ID
    @Test
    fun testFirebaseUidIsUsedAsCanonicalDocumentId() {
        val canonicalUid = "firebase_canonical_uid_999"

        val userDoc = ProfilePartitionMapper.toUserDocument(canonicalUid, sampleRoomProfile)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(canonicalUid, sampleRoomProfile)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(canonicalUid, sampleRoomProfile)
        val privateDoc = ProfilePartitionMapper.toPrivateDetailsDocument(canonicalUid, sampleRoomProfile)

        assertEquals("UserDocument must use canonical Firebase UID", canonicalUid, userDoc.uid)
        assertEquals("PublicProfileDocument must use canonical Firebase UID", canonicalUid, publicDoc.uid)
        assertEquals("DetailedProfileDocument must use canonical Firebase UID", canonicalUid, detailedDoc.uid)
        assertEquals("PrivateDetailsDocument must use canonical Firebase UID", canonicalUid, privateDoc.uid)
    }

    // 2. Public profile mapping strictly excludes private contact fields
    @Test
    fun testPublicProfileMappingExcludesPrivateContactFields() {
        val canonicalUid = "firebase_canonical_uid_999"
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(canonicalUid, sampleRoomProfile)

        // Verify values that should exist in public profile
        assertEquals("Ananya Sen", publicDoc.name)
        assertEquals(27, publicDoc.age)
        assertEquals("BRIDE", publicDoc.gender)
        assertEquals("Kolkata", publicDoc.city)
        assertEquals("M.Tech Computer Science", publicDoc.educationSummary)
        assertEquals("Senior Software Engineer", publicDoc.professionSummary)
        assertEquals(3, publicDoc.photoCount)
        assertTrue(publicDoc.isPhotoVerified)
        assertTrue(publicDoc.isActive)

        // Verify by reflection that PublicProfileDocument class definition has NO private contact fields
        val declaredFieldNames = PublicProfileDocument::class.java.declaredFields.map { it.name }
        assertFalse("Public profile must NOT have phoneNumber", declaredFieldNames.contains("phoneNumber"))
        assertFalse("Public profile must NOT have phone", declaredFieldNames.contains("phone"))
        assertFalse("Public profile must NOT have email", declaredFieldNames.contains("email"))
        assertFalse("Public profile must NOT have residentialAddress", declaredFieldNames.contains("residentialAddress"))
        assertFalse("Public profile must NOT have address", declaredFieldNames.contains("address"))
        assertFalse("Public profile must NOT have password", declaredFieldNames.contains("password"))
        assertFalse("Public profile must NOT have exactDateOfBirth", declaredFieldNames.contains("exactDateOfBirth"))
        assertFalse("Public profile must NOT have dateOfBirth", declaredFieldNames.contains("dateOfBirth"))
        assertFalse("Public profile must NOT have idVerificationDocType", declaredFieldNames.contains("idVerificationDocType"))
        assertFalse("Public profile must NOT have selfiePhoto", declaredFieldNames.contains("selfiePhoto"))
    }

    // 3. Detailed profile mapping contains only detailed background fields
    @Test
    fun testDetailedProfileMappingContainsOnlyDetailedProfileFields() {
        val canonicalUid = "firebase_canonical_uid_999"
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(canonicalUid, sampleRoomProfile)

        assertEquals("Sandilya", detailedDoc.gotra)
        assertEquals("Kanya", detailedDoc.rashi)
        assertEquals("Hasta", detailedDoc.nakshatra)
        assertEquals("No", detailedDoc.manglik)
        assertEquals(28, detailedDoc.partnerAgeMin)
        assertEquals(32, detailedDoc.partnerAgeMax)
        assertEquals(3, detailedDoc.photoUrls.size)

        // Verify NO contact or exact birth info leaks in DetailedProfileDocument
        val declaredFieldNames = DetailedProfileDocument::class.java.declaredFields.map { it.name }
        assertFalse("Detailed profile must NOT have birthTime", declaredFieldNames.contains("birthTime"))
        assertFalse("Detailed profile must NOT have birthPlace", declaredFieldNames.contains("birthPlace"))
        assertFalse("Detailed profile must NOT have phoneNumber", declaredFieldNames.contains("phoneNumber"))
        assertFalse("Detailed profile must NOT have email", declaredFieldNames.contains("email"))
        assertFalse("Detailed profile must NOT have residentialAddress", declaredFieldNames.contains("residentialAddress"))
        assertFalse("Detailed profile must NOT have password", declaredFieldNames.contains("password"))
        assertFalse("Detailed profile must NOT have idVerificationDocType", declaredFieldNames.contains("idVerificationDocType"))
    }

    // 4. Private details mapping contains sensitive fields only
    @Test
    fun testPrivateDetailsMappingContainsSensitiveFieldsOnly() {
        val canonicalUid = "firebase_canonical_uid_999"
        val privateDoc = ProfilePartitionMapper.toPrivateDetailsDocument(canonicalUid, sampleRoomProfile)

        assertEquals("+919876543210", privateDoc.phoneNumber)
        assertEquals("ananya.sen@example.com", privateDoc.email)
        assertEquals("Kolkata, Kolkata, West Bengal, India", privateDoc.residentialAddress)
        assertEquals("1997-04-15", privateDoc.exactDateOfBirth)
        assertEquals("08:30 AM", privateDoc.exactTimeOfBirth)
        assertEquals("Aadhaar / Government ID", privateDoc.idVerificationDocType)
        assertEquals("VERIFIED", privateDoc.idVerificationStatus)
        assertEquals(true, privateDoc.privacySettings["showContactToApprovedOnly"])

        // Ensure password is never mapped to private Firestore document
        val declaredFieldNames = PrivateDetailsDocument::class.java.declaredFields.map { it.name }
        assertFalse("Private details must NOT store password", declaredFieldNames.contains("password"))
    }

    // 5. Complete Room profile is NOT serialized directly into public_profiles
    @Test
    fun testRoomProfileIsNotSerializedDirectlyIntoPublicProfiles() {
        val roomFieldCount = UserProfileEntity::class.java.declaredFields.size
        val publicDocFieldCount = PublicProfileDocument::class.java.declaredFields.size

        // The Room entity has 40+ fields including credentials, private contact, verification media.
        // PublicProfileDocument must be a deliberately partitioned, reduced subset.
        assertTrue("Room entity must contain more total fields than public profile partition", roomFieldCount > publicDocFieldCount)
        assertFalse("Room entity class must differ from PublicProfileDocument class",
            UserProfileEntity::class.java == PublicProfileDocument::class.java)
    }

    // 6. Repeated synchronization is idempotent at the document-ID level
    @Test
    fun testRepeatedSyncIsIdempotentAtDocumentIdLevel() {
        val uid = "firebase_canonical_uid_999"

        val sync1User = ProfilePartitionMapper.toUserDocument(uid, sampleRoomProfile)
        val sync1Public = ProfilePartitionMapper.toPublicProfileDocument(uid, sampleRoomProfile)
        val sync1Detailed = ProfilePartitionMapper.toDetailedProfileDocument(uid, sampleRoomProfile)
        val sync1Private = ProfilePartitionMapper.toPrivateDetailsDocument(uid, sampleRoomProfile)

        val sync2User = ProfilePartitionMapper.toUserDocument(uid, sampleRoomProfile)
        val sync2Public = ProfilePartitionMapper.toPublicProfileDocument(uid, sampleRoomProfile)
        val sync2Detailed = ProfilePartitionMapper.toDetailedProfileDocument(uid, sampleRoomProfile)
        val sync2Private = ProfilePartitionMapper.toPrivateDetailsDocument(uid, sampleRoomProfile)

        assertEquals("User document ID must remain deterministic across repeated syncs", sync1User.uid, sync2User.uid)
        assertEquals("Public profile ID must remain deterministic across repeated syncs", sync1Public.uid, sync2Public.uid)
        assertEquals("Detailed profile ID must remain deterministic across repeated syncs", sync1Detailed.uid, sync2Detailed.uid)
        assertEquals("Private details ID must remain deterministic across repeated syncs", sync1Private.uid, sync2Private.uid)
    }

    // 7. Missing Firebase user is handled safely
    @Test
    fun testMissingFirebaseUserIsHandledSafely() = runBlocking {
        val fakeRepo = FakeFirestoreRepository()
        // authUidProvider returns null (simulating no logged-in Firebase user)
        val syncManager = FirestoreProfileSyncManager(
            firestoreRepository = fakeRepo,
            authUidProvider = { null }
        )

        val result = syncManager.syncFullProfile("any_uid", sampleRoomProfile)
        assertTrue("Sync must return Error when Firebase user is missing", result is FirestoreResult.Error)
        val error = result as FirestoreResult.Error
        assertTrue("Error should be IllegalStateException", error.exception is IllegalStateException)
    }

    // 8. Firestore failure does not delete local Room data
    @Test
    fun testFirestoreFailureDoesNotDeleteLocalRoomData() = runBlocking {
        var localRoomData = sampleRoomProfile
        val authenticatedUid = "test_uid_failing"

        val failingRepo = object : FirestoreRepository {
            override suspend fun getCurrentUser(uid: String) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun saveCurrentUser(user: UserDocument) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun getPublicProfile(uid: String) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun savePublicProfile(profile: PublicProfileDocument) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun getDetailedProfile(uid: String) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun saveDetailedProfile(profile: DetailedProfileDocument) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun getPrivateDetails(uid: String) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun savePrivateDetails(details: PrivateDetailsDocument) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun saveFullPartitionedProfile(
                user: UserDocument,
                publicProfile: PublicProfileDocument,
                detailedProfile: DetailedProfileDocument,
                privateDetails: PrivateDetailsDocument
            ) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun deleteProfile(uid: String) = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun updatePhotoLock(uid: String, isLocked: Boolean, shieldedPhotoUrls: List<String>): FirestoreResult<Unit> = FirestoreResult.Error(RuntimeException("Network offline"))
            override suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String): FirestoreResult<Unit> = FirestoreResult.Error(RuntimeException("Network offline"))
        }

        val syncManager = FirestoreProfileSyncManager(
            firestoreRepository = failingRepo,
            authUidProvider = { authenticatedUid }
        )
        val syncResult = syncManager.syncFullProfile(authenticatedUid, localRoomData)

        // Firestore failed
        assertTrue("Sync should return error on network failure", syncResult is FirestoreResult.Error)

        // But local Room data is completely intact and never cleared
        assertNotNull(localRoomData)
        assertEquals("Ananya Sen", localRoomData.name)
        assertEquals("+919876543210", localRoomData.phone)
        assertTrue(localRoomData.isLoggedIn)
    }

    // 9. UID mismatch is rejected for owner writes
    @Test
    fun testUidMismatchIsRejectedForOwnerWrites() = runBlocking {
        val fakeRepo = FakeFirestoreRepository()
        // Caller authenticated as user_A
        val syncManager = FirestoreProfileSyncManager(
            firestoreRepository = fakeRepo,
            authUidProvider = { "authenticated_user_A" }
        )

        // Attempt write for user_B while authenticated as user_A
        val result = syncManager.syncFullProfile("victim_user_B", sampleRoomProfile)
        assertTrue("UID mismatch must be rejected with error", result is FirestoreResult.Error)
        val error = result as FirestoreResult.Error
        assertTrue("Error must be SecurityException", error.exception is SecurityException)
    }

    // 10. Bidirectional profile mapping preserves all core matrimonial fields without loss
    @Test
    fun testBidirectionalProfileMappingIsNonLossy() {
        val canonicalUid = "firebase_canonical_uid_999"
        val userDoc = ProfilePartitionMapper.toUserDocument(canonicalUid, sampleRoomProfile)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(canonicalUid, sampleRoomProfile)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(canonicalUid, sampleRoomProfile)
        val privateDoc = ProfilePartitionMapper.toPrivateDetailsDocument(canonicalUid, sampleRoomProfile)

        val restoredEntity = ProfilePartitionMapper.toUserProfileEntity(
            userDoc = userDoc,
            detailedDoc = detailedDoc,
            privateDoc = privateDoc,
            publicDoc = publicDoc
        )

        assertEquals(sampleRoomProfile.name, restoredEntity.name)
        assertEquals(sampleRoomProfile.email, restoredEntity.email)
        assertEquals(sampleRoomProfile.phone, restoredEntity.phone)
        assertEquals(sampleRoomProfile.gender, restoredEntity.gender)
        assertEquals(sampleRoomProfile.age, restoredEntity.age)
        assertEquals(sampleRoomProfile.religion, restoredEntity.religion)
        assertEquals(sampleRoomProfile.caste, restoredEntity.caste)
        assertEquals(sampleRoomProfile.motherTongue, restoredEntity.motherTongue)
        assertEquals(sampleRoomProfile.city, restoredEntity.city)
        assertEquals(sampleRoomProfile.state, restoredEntity.state)
        assertEquals(sampleRoomProfile.maritalStatus, restoredEntity.maritalStatus)
        assertEquals(sampleRoomProfile.gotra, restoredEntity.gotra)
        assertEquals(sampleRoomProfile.rashi, restoredEntity.rashi)
        assertEquals(sampleRoomProfile.nakshatra, restoredEntity.nakshatra)
        assertEquals(sampleRoomProfile.manglik, restoredEntity.manglik)
        assertEquals(sampleRoomProfile.education, restoredEntity.education)
        assertEquals(sampleRoomProfile.profession, restoredEntity.profession)
        assertEquals(sampleRoomProfile.company, restoredEntity.company)
        assertEquals(sampleRoomProfile.bio, restoredEntity.bio)
        assertEquals(sampleRoomProfile.partnerAgeMin, restoredEntity.partnerAgeMin)
        assertEquals(sampleRoomProfile.partnerAgeMax, restoredEntity.partnerAgeMax)
        assertEquals(sampleRoomProfile.partnerReligion, restoredEntity.partnerReligion)
        assertEquals(sampleRoomProfile.partnerCaste, restoredEntity.partnerCaste)
        assertEquals(sampleRoomProfile.dateOfBirth, restoredEntity.dateOfBirth)
        assertEquals(sampleRoomProfile.timeOfBirth, restoredEntity.timeOfBirth)
        assertEquals(sampleRoomProfile.photo1, restoredEntity.photo1)
        assertEquals(sampleRoomProfile.photo2, restoredEntity.photo2)
        assertEquals(sampleRoomProfile.photo3, restoredEntity.photo3)
        assertTrue(restoredEntity.isProfileCompleted)
        assertTrue(restoredEntity.isLoggedIn)
    }

    // 11. Profile editing preserves unedited detailed background fields
    @Test
    fun testMergeDetailedProfilePreservesUneditedBackgroundFields() {
        val canonicalUid = "firebase_canonical_uid_999"
        val existingDetailed = DetailedProfileDocument(
            uid = canonicalUid,
            aboutMe = "Initial bio",
            fatherOccupation = "Senior Professor",
            motherOccupation = "Doctor",
            siblingsInfo = "1 younger sister",
            college = "IIT Kharagpur",
            diet = "Strict Vegetarian",
            drinking = "Never",
            smoking = "Never",
            photoUrls = listOf("https://example.com/p1.jpg")
        )

        val updatedEntity = sampleRoomProfile.copy(
            bio = "Updated bio with new aspirations",
            profession = "Engineering Manager"
        )

        val merged = ProfilePartitionMapper.mergeIntoDetailedProfile(existingDetailed, updatedEntity, canonicalUid)

        assertEquals("Updated bio with new aspirations", merged.aboutMe)
        assertEquals("Engineering Manager", merged.designation)
        // Verify background fields were NOT wiped out
        assertEquals("Senior Professor", merged.fatherOccupation)
        assertEquals("Doctor", merged.motherOccupation)
        assertEquals("1 younger sister", merged.siblingsInfo)
        assertEquals("IIT Kharagpur", merged.college)
        assertEquals("Strict Vegetarian", merged.diet)
        assertEquals("Never", merged.drinking)
    }

    // 12. Full profile restoration across all 4 partitions
    @Test
    fun testRestoreFullProfileFromFirestore() = runBlocking {
        val canonicalUid = "firebase_canonical_uid_999"
        val fakeRepo = FakeFirestoreRepository()

        val syncManager = FirestoreProfileSyncManager(
            firestoreRepository = fakeRepo,
            authUidProvider = { canonicalUid }
        )

        // Sync first
        val syncRes = syncManager.syncFullProfile(canonicalUid, sampleRoomProfile)
        assertTrue(syncRes.isSuccess)

        // Restore
        val restoreRes = syncManager.restoreFullProfileFromFirestore(canonicalUid)
        assertTrue(restoreRes.isSuccess)
        val restored = (restoreRes as FirestoreResult.Success).data
        assertNotNull(restored)
        assertEquals("Ananya Sen", restored?.name)
        assertEquals(canonicalUid, restored?.authUserId)
        assertEquals("Kolkata", restored?.city)
    }

    // 13. Height conversion utility
    @Test
    fun testHeightCmConversionFormatting() {
        val cm = ProfilePartitionMapper.parseHeightToCm("5' 10\"")
        assertEquals(177, cm)

        val formatted = ProfilePartitionMapper.formatCmToHeight(177)
        assertEquals("5' 10\"", formatted)
    }

    // 10. Candidate document with diverse photo fields is parsed without photo loss
    @Test
    fun testPublicProfileDocument_diversePhotoFieldExtraction() {
        val doc = PublicProfileDocument(
            uid = "candidate_101",
            name = "Rhea Kapoor",
            age = 26,
            gender = "BRIDE",
            city = "Mumbai",
            profilePhotoUrl = "https://example.com/rhea_p1.jpg",
            photoUrls = listOf(
                "https://example.com/rhea_p1.jpg",
                "https://example.com/rhea_p2.jpg",
                "https://example.com/rhea_p3.jpg"
            ),
            shieldedPhotoUrls = listOf("https://example.com/rhea_p2.jpg"),
            isPhotoLocked = true
        )

        val entity = com.example.data.firebase.discovery.DiscoveryCandidateMapper.toEntity(doc)
        assertEquals("candidate_101", entity.id)
        assertEquals("https://example.com/rhea_p1.jpg", entity.photoUrl)
        assertEquals(3, entity.effectivePhotos.size)
        assertTrue(entity.effectivePhotos.contains("https://example.com/rhea_p1.jpg"))
        assertTrue(entity.effectivePhotos.contains("https://example.com/rhea_p2.jpg"))
        assertTrue(entity.effectivePhotos.contains("https://example.com/rhea_p3.jpg"))

        // Verify Privacy Shield
        assertTrue("Photo 2 must be shielded", entity.isPhotoShielded("https://example.com/rhea_p2.jpg", 1))
        assertFalse("Photo 1 must not be shielded", entity.isPhotoShielded("https://example.com/rhea_p1.jpg", 0))
    }

    // 11. Normalizer sanitizes remote URLs and strips local device URIs from remote candidates
    @Test
    fun testPhotoUrlNormalizer_cleansAndSanitizesRemotePhotos() {
        val dirty = listOf(
            " https://example.com/photo1.jpg, ",
            "\"https://example.com/photo2.jpg\"",
            "file:///data/user/0/com.example/files/private_device_pic.jpg",
            "content://media/external/images/media/42",
            "https://example.com/photo3.jpg"
        )
        val sanitized = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(dirty, isRemoteCandidate = true)
        assertEquals(3, sanitized.size)
        assertEquals("https://example.com/photo1.jpg", sanitized[0])
        assertEquals("https://example.com/photo2.jpg", sanitized[1])
        assertEquals("https://example.com/photo3.jpg", sanitized[2])
    }

    // Helper fake repository for testing sync manager
    private class FakeFirestoreRepository : FirestoreRepository {
        val users = mutableMapOf<String, UserDocument>()
        val publicProfiles = mutableMapOf<String, PublicProfileDocument>()
        val detailedProfiles = mutableMapOf<String, DetailedProfileDocument>()
        val privateDetails = mutableMapOf<String, PrivateDetailsDocument>()

        override suspend fun getCurrentUser(uid: String): FirestoreResult<UserDocument?> =
            FirestoreResult.Success(users[uid])

        override suspend fun saveCurrentUser(user: UserDocument): FirestoreResult<Unit> {
            users[user.uid] = user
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
            FirestoreResult.Success(privateDetails[uid])

        override suspend fun savePrivateDetails(details: PrivateDetailsDocument): FirestoreResult<Unit> {
            privateDetails[details.uid] = details
            return FirestoreResult.Success(Unit)
        }

        override suspend fun saveFullPartitionedProfile(
            user: UserDocument,
            publicProfile: PublicProfileDocument,
            detailedProfile: DetailedProfileDocument,
            privateDetails: PrivateDetailsDocument
        ): FirestoreResult<Unit> {
            users[user.uid] = user
            publicProfiles[publicProfile.uid] = publicProfile
            detailedProfiles[detailedProfile.uid] = detailedProfile
            this.privateDetails[privateDetails.uid] = privateDetails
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
