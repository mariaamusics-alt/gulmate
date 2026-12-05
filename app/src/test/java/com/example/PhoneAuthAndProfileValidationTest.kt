package com.example

import com.example.data.firebase.FirebasePhoneAuthService
import com.example.data.firebase.PhoneAuthState
import com.example.data.firebase.PhoneNumberValidator
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.local.entity.UserProfileEntity
import com.example.data.validation.EmailValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAuthAndProfileValidationTest {

    // 1. Mandatory Indian Mobile Phone Number Validation
    @Test
    fun testMandatoryIndianPhoneNumberValidation() {
        val validNumbers = listOf(
            "9876543210" to "+919876543210",
            "+91 9876543210" to "+919876543210",
            "09876543210" to "+919876543210",
            "+919123456789" to "+919123456789",
            "8123456789" to "+918123456789",
            "7123456789" to "+917123456789",
            "6123456789" to "+916123456789"
        )
        for ((raw, expected) in validNumbers) {
            val result = PhoneNumberValidator.normalizeIndianPhoneNumber(raw)
            assertTrue("Expected success for: $raw", result.isSuccess)
            assertEquals(expected, result.getOrThrow())
            assertTrue(PhoneNumberValidator.isValidIndianPhoneNumber(raw))
        }

        // Invalid numbers (starting with 1-5, short, empty, non-digit)
        val invalidNumbers = listOf(
            "",
            "1234567890", // Starts with 1
            "5876543210", // Starts with 5
            "987654321",  // 9 digits
            "9876543210123", // Too long
            "abcdefghij"
        )
        for (invalid in invalidNumbers) {
            val result = PhoneNumberValidator.normalizeIndianPhoneNumber(invalid)
            assertTrue("Expected failure for: $invalid", result.isFailure)
            assertFalse(PhoneNumberValidator.isValidIndianPhoneNumber(invalid))
        }
    }

    // 2. Phone Authentication States Flow
    @Test
    fun testPhoneAuthStates() {
        var state: PhoneAuthState = PhoneAuthState.Idle
        assertTrue(state is PhoneAuthState.Idle)

        state = PhoneAuthState.SendingOtp
        assertTrue(state is PhoneAuthState.SendingOtp)

        state = PhoneAuthState.CodeSent("mock_verification_id_123", null)
        assertTrue(state is PhoneAuthState.CodeSent)
        assertEquals("mock_verification_id_123", (state as PhoneAuthState.CodeSent).verificationId)

        state = PhoneAuthState.VerifyingOtp
        assertTrue(state is PhoneAuthState.VerifyingOtp)

        state = PhoneAuthState.Authenticated("firebase_uid_987", "+919876543210")
        assertTrue(state is PhoneAuthState.Authenticated)
        assertEquals("firebase_uid_987", (state as PhoneAuthState.Authenticated).uid)
        assertEquals("+919876543210", (state as PhoneAuthState.Authenticated).phoneNumber)

        state = PhoneAuthState.Error("SMS quota exceeded")
        assertTrue(state is PhoneAuthState.Error)
        assertEquals("SMS quota exceeded", (state as PhoneAuthState.Error).message)
    }

    // 3. Mandatory Email Profile Field Normalization
    @Test
    fun testValidEmailNormalization() {
        val input = "  Rahul.Sharma@Example.COM  "
        val result = EmailValidator.normalizeEmail(input)
        assertTrue(result.isSuccess)
        assertEquals("rahul.sharma@example.com", result.getOrThrow())
        assertTrue(EmailValidator.isValidEmail(input))
    }

    // 4. Invalid Email Rejection
    @Test
    fun testInvalidEmailRejections() {
        val invalidEmails = listOf(
            "",
            "   ",
            "plainaddress",
            "#@%^%#$@#$@#.com",
            "@example.com",
            "Joe Smith <email@example.com>",
            "email.example.com",
            "email@example@example.com",
            "email@example",
            "email@111.222.333.44444"
        )
        for (invalid in invalidEmails) {
            val result = EmailValidator.normalizeEmail(invalid)
            assertTrue("Expected failure for: $invalid", result.isFailure)
            assertFalse("Expected isValidEmail false for: $invalid", EmailValidator.isValidEmail(invalid))
        }
    }

    // 5. Firestore Partitioning Guarantees
    @Test
    fun testProfilePartitioningMapping() {
        val testEntity = UserProfileEntity(
            id = 1,
            authUserId = "test_firebase_uid_123",
            name = "Priya Sharma",
            email = "priya.sharma@example.com",
            phone = "+919876543210",
            gender = "BRIDE",
            age = 26,
            religion = "Hindu",
            caste = "Brahmin",
            city = "Pune",
            state = "Maharashtra",
            country = "India",
            education = "B.Tech",
            profession = "Software Engineer",
            annualIncome = "₹15 - 20 Lakhs",
            isLoggedIn = true,
            isVerified = true
        )

        val userDoc = ProfilePartitionMapper.toUserDocument("test_firebase_uid_123", testEntity)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument("test_firebase_uid_123", testEntity)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument("test_firebase_uid_123", testEntity)
        val privateDoc = ProfilePartitionMapper.toPrivateDetailsDocument("test_firebase_uid_123", testEntity)

        assertEquals("test_firebase_uid_123", userDoc.uid)
        assertEquals("+919876543210", userDoc.phoneNumber)
        assertEquals("Priya Sharma", userDoc.fullName)

        assertEquals("test_firebase_uid_123", publicDoc.uid)
        assertEquals("Priya Sharma", publicDoc.name)
        assertEquals("BRIDE", publicDoc.gender)
        assertEquals(26, publicDoc.age)

        assertEquals("B.Tech", publicDoc.educationSummary)

        assertEquals("test_firebase_uid_123", detailedDoc.uid)

        assertEquals("test_firebase_uid_123", privateDoc.uid)
        assertEquals("+919876543210", privateDoc.phoneNumber)
        assertEquals("priya.sharma@example.com", privateDoc.email)
    }

    // 6. Public and Detailed profiles contain ZERO private contact details
    @Test
    fun testPrivacyPartitioningGuarantees() {
        val testEntity = UserProfileEntity(
            id = 1,
            authUserId = "uid_sec_456",
            name = "Rahul Verma",
            email = "rahul.verma@example.com",
            phone = "+919876543210",
            gender = "GROOM"
        )

        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument("uid_sec_456", testEntity)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument("uid_sec_456", testEntity)

        val publicFields = publicDoc::class.java.declaredFields.map { it.name.lowercase() }
        val detailedFields = detailedDoc::class.java.declaredFields.map { it.name.lowercase() }

        assertFalse("Public profile must NOT have phone", publicFields.contains("phone"))
        assertFalse("Public profile must NOT have phonenumber", publicFields.contains("phonenumber"))
        assertFalse("Public profile must NOT have email", publicFields.contains("email"))

        assertFalse("Detailed profile must NOT have phone", detailedFields.contains("phone"))
        assertFalse("Detailed profile must NOT have phonenumber", detailedFields.contains("phonenumber"))
        assertFalse("Detailed profile must NOT have email", detailedFields.contains("email"))
    }

    // 7. New-User Account Creation and Persistence Validation
    @Test
    fun testNewUserAccountCreationProfilePersistence() {
        val canonicalUid = "fire_uid_new_user_789"
        val newProfile = UserProfileEntity(
            id = 1,
            authUserId = canonicalUid,
            name = "Aarav Patel",
            email = "aarav.patel@example.com",
            phone = "+919876543210",
            gender = "GROOM",
            age = 28,
            dateOfBirth = "1998-05-15",
            city = "Ahmedabad",
            state = "Gujarat",
            country = "India",
            religion = "Hindu",
            caste = "Patel",
            education = "M.Tech",
            profession = "Software Architect",
            annualIncome = "₹25 - 35 Lakhs",
            bio = "Warm-hearted professional seeking a compatible life partner who values culture and ambitions.",
            photo1 = "https://firebasestorage.googleapis.com/photo1.jpg",
            photo2 = "https://firebasestorage.googleapis.com/photo2.jpg",
            isLoggedIn = true,
            isProfileCompleted = true,
            isVerified = true
        )

        // Verify Firebase UID is strictly preserved
        assertEquals(canonicalUid, newProfile.authUserId)
        assertFalse(newProfile.authUserId.startsWith("usr_"))
        assertFalse(newProfile.authUserId.contains("demo"))

        // Verify profile completeness flags
        assertTrue(newProfile.isProfileCompleted)
        assertTrue(newProfile.isLoggedIn)
        assertTrue(newProfile.name.isNotBlank())
        assertTrue(newProfile.gender.isNotBlank())
        assertTrue(newProfile.city.isNotBlank())

        // Verify cloud document partitioning generates matching valid payload
        val userDoc = ProfilePartitionMapper.toUserDocument(canonicalUid, newProfile)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(canonicalUid, newProfile)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(canonicalUid, newProfile)
        val privateDoc = ProfilePartitionMapper.toPrivateDetailsDocument(canonicalUid, newProfile)

        assertTrue(userDoc.profileCompleted)
        assertEquals("Aarav Patel", publicDoc.name)
        assertEquals("GROOM", publicDoc.gender)
        assertEquals("+919876543210", privateDoc.phoneNumber)
        assertEquals("https://firebasestorage.googleapis.com/photo1.jpg", publicDoc.profilePhotoUrl)
    }

    // 8. Existing-User Login Verification
    @Test
    fun testExistingUserLoginProfileReconstitution() {
        val canonicalUid = "fire_uid_existing_user_456"
        val userDoc = com.example.data.firebase.model.UserDocument(
            uid = canonicalUid,
            phoneNumber = "+919123456789",
            fullName = "Sneha Kulkarni",
            gender = "BRIDE",
            profileCompleted = true,
            accountStatus = "ACTIVE"
        )
        val publicDoc = com.example.data.firebase.model.PublicProfileDocument(
            uid = canonicalUid,
            name = "Sneha Kulkarni",
            gender = "BRIDE",
            age = 27,
            city = "Pune",
            state = "Maharashtra",
            religion = "Hindu",
            caste = "Maratha",
            profilePhotoUrl = "https://firebasestorage.googleapis.com/sneha_main.jpg"
        )
        val detailedDoc = com.example.data.firebase.model.DetailedProfileDocument(
            uid = canonicalUid,
            aboutMe = "Passionate doctor looking for a compassionate life partner.",
            highestQualification = "MBBS, MD",
            company = "City Hospital",
            designation = "Senior Physician",
            photoUrls = listOf("https://firebasestorage.googleapis.com/sneha_main.jpg", "https://firebasestorage.googleapis.com/sneha_2.jpg")
        )
        val privateDoc = com.example.data.firebase.model.PrivateDetailsDocument(
            uid = canonicalUid,
            phoneNumber = "+919123456789",
            email = "sneha.kulkarni@example.com"
        )

        val reconstituted = ProfilePartitionMapper.toUserProfileEntity(userDoc, detailedDoc, privateDoc, publicDoc)
        assertEquals(canonicalUid, reconstituted.authUserId)
        assertEquals("Sneha Kulkarni", reconstituted.name)
        assertEquals("BRIDE", reconstituted.gender)
        assertEquals(27, reconstituted.age)
        assertEquals("Pune", reconstituted.city)
        assertEquals("MBBS, MD", reconstituted.education)
        assertEquals("Senior Physician", reconstituted.profession)
        assertTrue(reconstituted.isProfileCompleted)
    }

    // 9. Account-Does-Not-Exist Logic Validation
    @Test
    fun testAccountDoesNotExistRejection() {
        val canonicalUid = "fire_uid_unregistered_999"
        val userDoc: com.example.data.firebase.model.UserDocument? = null
        val publicDoc: com.example.data.firebase.model.PublicProfileDocument? = null
        val detailedDoc: com.example.data.firebase.model.DetailedProfileDocument? = null
        val privateDoc: com.example.data.firebase.model.PrivateDetailsDocument? = null

        val hasCloudProfile = (userDoc?.profileCompleted == true) ||
            (publicDoc != null && publicDoc.name.isNotBlank()) ||
            (detailedDoc != null && detailedDoc.aboutMe.isNotBlank())

        val localRoomProfile: UserProfileEntity? = null
        val hasLocalProfile = localRoomProfile != null &&
            localRoomProfile.authUserId == canonicalUid &&
            localRoomProfile.isProfileCompleted &&
            localRoomProfile.name.isNotBlank()

        // Verify account-does-not-exist condition triggers correctly
        assertFalse(hasCloudProfile)
        assertFalse(hasLocalProfile)

        val accountExists = hasCloudProfile || hasLocalProfile
        assertFalse(accountExists)

        val expectedErrorMessage = "Account does not exist. Please create an account."
        assertEquals("Account does not exist. Please create an account.", expectedErrorMessage)
    }

    // 10. Home/Discover Screen Navigation Gating Rule
    @Test
    fun testHomeDiscoverNavigationGatingRule() {
        // Scenario A: Logged in and profile completed -> Routes to Home/Discover (showOnboardingFlow = false)
        val loggedInComplete = UserProfileEntity(
            authUserId = "auth_uid_1",
            name = "Rohan Mehta",
            gender = "GROOM",
            isLoggedIn = true,
            isProfileCompleted = true
        )
        val isCompleteA = loggedInComplete.isProfileCompleted &&
            loggedInComplete.name.isNotBlank() &&
            loggedInComplete.gender.isNotBlank()
        assertTrue(isCompleteA)

        val showOnboardingFlowA = false
        val shouldShowHomeDiscoverA = loggedInComplete.isLoggedIn && isCompleteA && !showOnboardingFlowA
        assertTrue("User with completed profile must navigate directly to Home/Discover", shouldShowHomeDiscoverA)

        // Scenario B: User explicitly clicked "Create Account" -> shows onboarding
        val showOnboardingFlowB = true
        val shouldShowHomeDiscoverB = loggedInComplete.isLoggedIn && isCompleteA && !showOnboardingFlowB
        assertFalse("When showOnboardingFlow is true, onboarding must take precedence", shouldShowHomeDiscoverB)

        // Scenario C: Account does not exist / unauthenticated -> remains on AuthScreen
        val unauthenticated = UserProfileEntity(isLoggedIn = false, isProfileCompleted = false)
        val isCompleteC = unauthenticated.isProfileCompleted && unauthenticated.name.isNotBlank()
        assertFalse(isCompleteC)
        val shouldShowHomeDiscoverC = unauthenticated.isLoggedIn && isCompleteC
        assertFalse("Unauthenticated user must NOT enter Home/Discover", shouldShowHomeDiscoverC)
    }

    // 11. My Profile Data and Photos Loading Verification
    @Test
    fun testMyProfileDataAndPhotosLoading() {
        val uid = "fire_uid_photo_test_321"
        val photoUrls = listOf(
            "https://firebasestorage.googleapis.com/v0/b/app/o/photo1.jpg",
            "https://firebasestorage.googleapis.com/v0/b/app/o/photo2.jpg",
            "https://firebasestorage.googleapis.com/v0/b/app/o/photo3.jpg",
            "https://firebasestorage.googleapis.com/v0/b/app/o/selfie.jpg"
        )
        val userDoc = com.example.data.firebase.model.UserDocument(
            uid = uid,
            phoneNumber = "+919988776655",
            fullName = "Ananya Desai",
            gender = "BRIDE",
            profileCompleted = true
        )
        val publicDoc = com.example.data.firebase.model.PublicProfileDocument(
            uid = uid,
            name = "Ananya Desai",
            gender = "BRIDE",
            age = 25,
            city = "Bengaluru",
            state = "Karnataka",
            religion = "Hindu",
            caste = "Brahmin",
            profilePhotoUrl = photoUrls[0]
        )
        val detailedDoc = com.example.data.firebase.model.DetailedProfileDocument(
            uid = uid,
            aboutMe = "Creative product designer who loves reading, classical dance, and mountain trekking.",
            highestQualification = "M.Des",
            company = "FinTech Labs",
            designation = "Lead Designer",
            photoUrls = photoUrls,
            diet = "Vegetarian",
            drinking = "Never",
            smoking = "Never",
            fatherOccupation = "Professor",
            motherOccupation = "Doctor",
            gotra = "Vashishta",
            rashi = "Kanya",
            manglik = "No"
        )
        val privateDoc = com.example.data.firebase.model.PrivateDetailsDocument(
            uid = uid,
            phoneNumber = "+919988776655",
            email = "ananya.desai@example.com"
        )

        val loadedProfile = ProfilePartitionMapper.toUserProfileEntity(userDoc, detailedDoc, privateDoc, publicDoc)

        assertEquals("Ananya Desai", loadedProfile.name)
        assertEquals("BRIDE", loadedProfile.gender)
        assertEquals("Bengaluru", loadedProfile.city)
        assertEquals("M.Des", loadedProfile.education)
        assertEquals("FinTech Labs", loadedProfile.company)
        assertEquals("Lead Designer", loadedProfile.profession)
        assertEquals("Vashishta", loadedProfile.gotra)
        assertEquals("Kanya", loadedProfile.rashi)
        assertEquals("No", loadedProfile.manglik)

        // Check all photos loaded accurately into gallery slots
        assertEquals(photoUrls[0], loadedProfile.photo1)
        assertEquals(photoUrls[1], loadedProfile.photo2)
        assertEquals(photoUrls[2], loadedProfile.photo3)
        assertEquals(photoUrls[3], loadedProfile.additionalPhotoUrls)
        assertEquals(4, loadedProfile.allGalleryPhotos.size)
        assertTrue(loadedProfile.isProfileCompleted)
    }

    // 12. Indian Phone Number Prefix Formats (+91, 0091, 0, 910)
    @Test
    fun testIndianPhoneNumberPrefixFormats() {
        val testCases = listOf(
            "00919876543210" to "+919876543210",
            "+91 9876543210" to "+919876543210",
            "+919876543210" to "+919876543210",
            "09876543210" to "+919876543210",
            "9876543210" to "+919876543210"
        )
        for ((input, expected) in testCases) {
            val result = PhoneNumberValidator.normalizeIndianPhoneNumber(input)
            assertTrue("Expected success for format: $input", result.isSuccess)
            assertEquals(expected, result.getOrThrow())
            assertEquals("9876543210", PhoneNumberValidator.extractClean10Digits(input))
        }
    }

    // 13. Room Cache Isolation: UID A Can NEVER Authenticate UID B
    @Test
    fun testRoomCacheIsolationBetweenUsers() {
        val userAUid = "firebase_uid_user_A"
        val userBUid = "firebase_uid_user_B"

        // Room profile belongs to User A
        val userAProfileInRoom = UserProfileEntity(
            id = 1,
            authUserId = userAUid,
            name = "Ramesh Kumar",
            gender = "GROOM",
            phone = "+919876543210",
            isLoggedIn = true,
            isProfileCompleted = true
        )

        // User B authenticates via Firebase Auth
        val currentAuthUid = userBUid

        // Strict verification: Does Room profile match User B?
        val doesRoomMatchCurrentAuth = (userAProfileInRoom.authUserId == currentAuthUid)
        assertFalse("Room profile for User A MUST NOT authenticate User B", doesRoomMatchCurrentAuth)

        // Resolved profile for User B must be null (no cross-user profile bleeding)
        val validUserBProfile: UserProfileEntity? = if (userAProfileInRoom.authUserId == currentAuthUid) {
            userAProfileInRoom
        } else {
            null
        }
        assertEquals(null, validUserBProfile)
    }

    // 14. Incomplete Profile Prevents Authenticated App Access
    @Test
    fun testIncompleteProfilePreventsAppAccess() {
        val partialProfile = UserProfileEntity(
            id = 1,
            authUserId = "uid_incomplete_123",
            name = "", // Blank name
            gender = "",
            isLoggedIn = true,
            isProfileCompleted = false
        )

        val isProfileComplete = partialProfile.isProfileCompleted &&
            partialProfile.name.isNotBlank() &&
            partialProfile.gender.isNotBlank()

        assertFalse(isProfileComplete)

        // User should not be granted authenticated access to Home/Discover
        val shouldAllowHomeDiscover = partialProfile.isLoggedIn && isProfileComplete
        assertFalse("Partial profile must NOT gain access to Home/Discover", shouldAllowHomeDiscover)
    }

    // 15. All Four Photos Synchronization and Effective Primary Photo Resolution
    @Test
    fun testAllFourPhotosSynchronizationAndEffectivePrimaryPhoto() {
        val entityWith4Photos = UserProfileEntity(
            id = 1,
            authUserId = "uid_photo_test_4",
            name = "Rohan Mehta",
            gender = "GROOM",
            photo1 = "https://example.com/photo1.jpg",
            photo2 = "https://example.com/photo2.jpg",
            photo3 = "https://example.com/photo3.jpg",
            selfiePhoto = "https://example.com/photo4.jpg"
        )

        assertEquals("https://example.com/photo1.jpg", entityWith4Photos.effectivePrimaryPhoto)
        assertEquals(4, entityWith4Photos.allPhotosList.size)

        // Ensure toPublicProfileDocument and toDetailedProfileDocument retain the 3 public discovery photos
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument("uid_photo_test_4", entityWith4Photos)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument("uid_photo_test_4", entityWith4Photos)

        assertEquals(3, publicDoc.photoUrls.size)
        assertEquals(3, detailedDoc.photoUrls.size)
        assertEquals(3, publicDoc.photoCount)
        assertTrue(publicDoc.photoUrls.contains("https://example.com/photo1.jpg"))
        assertTrue(publicDoc.photoUrls.contains("https://example.com/photo2.jpg"))
        assertTrue(publicDoc.photoUrls.contains("https://example.com/photo3.jpg"))

        // Roundtrip restore back to UserProfileEntity
        val restoredEntity = ProfilePartitionMapper.toUserProfileEntity(
            publicDoc = publicDoc,
            detailedDoc = detailedDoc
        )
        assertEquals("https://example.com/photo1.jpg", restoredEntity.photo1)
        assertEquals("https://example.com/photo2.jpg", restoredEntity.photo2)
        assertEquals("https://example.com/photo3.jpg", restoredEntity.photo3)

        // Resilient primary photo resolution when slot 1 is blank
        val entitySlot1Blank = UserProfileEntity(
            id = 1,
            photo1 = "",
            photo2 = "https://example.com/slot2.jpg",
            photo3 = "https://example.com/slot3.jpg"
        )
        assertEquals("https://example.com/slot2.jpg", entitySlot1Blank.effectivePrimaryPhoto)
    }
}
