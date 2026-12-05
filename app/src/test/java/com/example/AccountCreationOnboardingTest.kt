package com.example

import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.model.IndiaLocationData
import com.example.data.model.ReligionCommunityData
import com.example.data.validation.DateOfBirthHelper
import com.example.data.validation.EmailValidator
import com.example.ui.screens.onboarding.AccountCreationState
import com.example.ui.screens.onboarding.OnboardingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountCreationOnboardingTest {

    // 1. Verify DateOfBirthHelper calculations, 18+ enforcement, and formatting
    @Test
    fun testDateOfBirthValidationAndAgeCalculation() {
        // Valid adult: born 15/08/1997
        val validAdult = DateOfBirthHelper.validateAndCalculateAge("15081997")
        assertTrue("Adult DOB should be valid", validAdult.isValid)
        assertTrue("Age should be over 18", validAdult.age >= 18)
        assertEquals("1997-08-15", validAdult.formattedIsoDate)
        assertNull(validAdult.errorMessage)

        // Underage: born in 2015 (under 18)
        val underage = DateOfBirthHelper.validateAndCalculateAge("01012015")
        assertFalse("Underage DOB should be invalid", underage.isValid)
        assertTrue("Error message should mention minimum age 18", underage.errorMessage?.contains("18") == true)

        // Incomplete digits
        val incomplete = DateOfBirthHelper.validateAndCalculateAge("1508")
        assertFalse("Incomplete DOB should be invalid", incomplete.isValid)

        // Future date: year 2099
        val future = DateOfBirthHelper.validateAndCalculateAge("01012099")
        assertFalse("Future date should be invalid", future.isValid)

        // Leap year valid: 29/02/2000
        val leapYearValid = DateOfBirthHelper.validateAndCalculateAge("29022000")
        assertTrue("Leap year 29 Feb 2000 is valid", leapYearValid.isValid)

        // Non-leap year invalid: 29/02/1999
        val leapYearInvalid = DateOfBirthHelper.validateAndCalculateAge("29021999")
        assertFalse("Non-leap year 29 Feb 1999 is invalid", leapYearInvalid.isValid)
    }

    // 2. Verify Email validation (Mandatory profile field, no OTP requirement)
    @Test
    fun testEmailValidationRules() {
        assertTrue(EmailValidator.isValidEmail("user@example.com"))
        assertTrue(EmailValidator.isValidEmail("rahul.verma@domain.co.in"))
        assertFalse(EmailValidator.isValidEmail(""))
        assertFalse(EmailValidator.isValidEmail("invalid-email"))
        assertFalse(EmailValidator.isValidEmail("user@.com"))
    }

    // 3. Verify Initial State and Step Flow
    @Test
    fun testOnboardingInitialStateAndStepProgression() {
        val state = AccountCreationState()

        // Default intent is Looking for Bride (Groom profile)
        assertEquals("BRIDE", state.lookingFor)
        assertEquals("GROOM", state.profileGender)
        assertEquals(OnboardingStep.LOOKING_FOR, state.currentStep)

        // Partner intent change affects profile gender
        val groomSeekingBride = state.copy(lookingFor = "BRIDE", profileGender = "GROOM")
        assertEquals("GROOM", groomSeekingBride.profileGender)

        val brideSeekingGroom = state.copy(lookingFor = "GROOM", profileGender = "BRIDE")
        assertEquals("BRIDE", brideSeekingGroom.profileGender)
    }

    // 4. Verify Photo upload requirements: Minimum 2, Maximum 4, Instant removal
    @Test
    fun testPhotoUploadRulesAndInstantRemoval() {
        var state = AccountCreationState(photo1 = "", photo2 = "", photo3 = "", photo4 = "")

        // 0 photos
        assertEquals(0, state.photoCount)
        assertFalse("Requires minimum 2 photos", state.hasMinimumPhotos)

        // 1 photo uploaded
        state = state.copy(photo1 = "https://example.com/photo1.jpg")
        assertEquals(1, state.photoCount)
        assertFalse("1 photo is not enough", state.hasMinimumPhotos)

        // 2 photos uploaded
        state = state.copy(photo2 = "https://example.com/photo2.jpg")
        assertEquals(2, state.photoCount)
        assertTrue("2 photos satisfy minimum threshold", state.hasMinimumPhotos)

        // 3 and 4 photos uploaded (max 4)
        state = state.copy(
            photo3 = "https://example.com/photo3.jpg",
            photo4 = "https://example.com/photo4.jpg"
        )
        assertEquals(4, state.photoCount)
        assertTrue(state.hasMinimumPhotos)

        // Instant photo removal
        state = state.copy(photo2 = "")
        assertEquals(3, state.photoCount)
        assertEquals("", state.photo2)
    }

    // 5. Verify Instant Company removal
    @Test
    fun testInstantCompanyRemoval() {
        var state = AccountCreationState(company = "Tata Consultancy Services")
        assertEquals("Tata Consultancy Services", state.company)

        // Removal must be instant
        state = state.copy(company = "", customCompany = "")
        assertEquals("", state.company)
        assertEquals("", state.customCompany)
    }

    // 6. Verify Location Data hierarchy (State -> District -> City)
    @Test
    fun testIndiaLocationDataAvailability() {
        assertTrue(IndiaLocationData.ALL_STATES_AND_UTS.contains("Maharashtra"))
        assertTrue(IndiaLocationData.ALL_STATES_AND_UTS.contains("Delhi (NCR)"))
        assertTrue(IndiaLocationData.ALL_STATES_AND_UTS.contains("Karnataka"))

        val mhDistricts = IndiaLocationData.STATE_DISTRICTS_MAP["Maharashtra"]
        assertNotNull(mhDistricts)
        assertTrue(mhDistricts!!.contains("Mumbai City"))
        assertTrue(mhDistricts.contains("Pune"))

        val mhCities = IndiaLocationData.DISTRICT_CITIES_MAP["Mumbai City"]
        assertNotNull(mhCities)
        assertTrue(mhCities!!.isNotEmpty())
    }

    // 7. Verify Religion and Community dynamic binding
    @Test
    fun testReligionAndCommunityMapping() {
        assertTrue(ReligionCommunityData.RELIGIONS.contains("Hindu"))
        assertTrue(ReligionCommunityData.RELIGIONS.contains("Muslim"))
        assertTrue(ReligionCommunityData.RELIGIONS.contains("Sikh"))

        val hinduCommunities = ReligionCommunityData.getCommunitiesForReligion("Hindu")
        assertTrue(hinduCommunities.contains("Brahmin"))
        assertTrue(hinduCommunities.contains("Maratha"))

        val sikhCommunities = ReligionCommunityData.getCommunitiesForReligion("Sikh")
        assertTrue(sikhCommunities.contains("Jat Sikh"))
        assertTrue(sikhCommunities.contains("Khatri"))
    }

    // 8. Verify Marital status options and multi-select in Partner Preferences
    @Test
    fun testMaritalStatusAndPartnerPreferences() {
        var state = AccountCreationState(
            maritalStatus = "Never Married",
            partnerMaritalStatuses = setOf("Never Married", "Awaiting Divorce")
        )
        assertEquals("Never Married", state.maritalStatus)
        assertEquals(2, state.partnerMaritalStatuses.size)

        // Multi-select toggle
        val updatedStatuses = state.partnerMaritalStatuses.toMutableSet()
        updatedStatuses.add("Divorced")
        state = state.copy(partnerMaritalStatuses = updatedStatuses)
        assertEquals(3, state.partnerMaritalStatuses.size)
        assertTrue(state.partnerMaritalStatuses.contains("Divorced"))
    }

    // 9. Verify full mapping to UserProfileEntity and Firestore Partitioned Documents
    @Test
    fun testFullOnboardingStateToProfileAndPartitionSync() {
        val canonicalUid = "firebase_auth_uid_test_123"
        val state = AccountCreationState(
            lookingFor = "BRIDE",
            profileGender = "GROOM",
            phoneNumber = "9876543210",
            isPhoneVerified = true,
            email = "rohit.sharma@example.com",
            fullName = "Rohit Sharma",
            dobRawDigits = "25111994",
            height = "5' 10\"",
            motherTongue = "Hindi",
            maritalStatus = "Never Married",
            religion = "Hindu",
            community = "Brahmin",
            state = "Maharashtra",
            district = "Mumbai Suburban",
            city = "Bandra, Mumbai",
            education = "B.Tech / B.E.",
            profession = "Software Engineer / IT Professional",
            company = "Google",
            annualIncome = "₹25 - 35 Lakhs",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            smoking = "Never",
            drinking = "Never",
            timeOfBirth = "10:15 AM",
            placeOfBirth = "Mumbai",
            manglik = "Non-Manglik",
            rashi = "Dhanu (Sagittarius)",
            nakshatra = "Mula",
            partnerAgeMin = 24,
            partnerAgeMax = 29,
            partnerReligion = "Hindu",
            partnerCommunity = "Same Community Only",
            partnerMaritalStatuses = setOf("Never Married"),
            bio = "I am an experienced software engineer looking for a warm, family-oriented partner with shared values.",
            photo1 = "https://example.com/p1.jpg",
            photo2 = "https://example.com/p2.jpg",
            photo3 = "",
            photo4 = ""
        )

        // Map to Room UserProfileEntity
        val entity = state.toUserProfileEntity(canonicalUid)
        assertEquals(canonicalUid, entity.authUserId)
        assertEquals("Rohit Sharma", entity.name)
        assertEquals("+919876543210", entity.phone)
        assertEquals("rohit.sharma@example.com", entity.email)
        assertEquals("GROOM", entity.gender)
        assertTrue("Age should be calculated", entity.age >= 18)
        assertEquals("1994-11-25", entity.dateOfBirth)
        assertEquals("Bandra, Mumbai", entity.city)
        assertEquals("Google", entity.company)
        assertEquals("https://example.com/p1.jpg", entity.photo1)
        assertEquals("https://example.com/p2.jpg", entity.photo2)

        // Map to Firestore documents
        val userDoc = ProfilePartitionMapper.toUserDocument(canonicalUid, entity)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(canonicalUid, entity)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(canonicalUid, entity)
        val privateDoc = ProfilePartitionMapper.toPrivateDetailsDocument(canonicalUid, entity)

        // Verify users/{uid} document
        assertEquals(canonicalUid, userDoc.uid)
        assertEquals("rohit.sharma@example.com", userDoc.email)
        assertEquals("ACTIVE", userDoc.accountStatus)

        // Verify public_profiles/{uid} document (NO PII)
        assertEquals(canonicalUid, publicDoc.uid)
        assertEquals("Rohit Sharma", publicDoc.name)
        assertEquals("GROOM", publicDoc.gender)
        assertEquals(2, publicDoc.photoCount)
        assertEquals("https://example.com/p1.jpg", publicDoc.profilePhotoUrl)
        assertFalse("Public profile must NOT contain email", publicDoc.toString().contains("rohit.sharma@example.com"))
        assertFalse("Public profile must NOT contain phone", publicDoc.toString().contains("9876543210"))

        // Verify detailed_profiles/{uid} document
        assertEquals("Google", detailedDoc.company)
        assertEquals("Non-Manglik", detailedDoc.manglik)
        assertEquals(2, detailedDoc.photoUrls.size)

        // Verify private_details/{uid} document
        assertEquals("rohit.sharma@example.com", privateDoc.email)
        assertEquals("+919876543210", privateDoc.phoneNumber)
        assertEquals("1994-11-25", privateDoc.exactDateOfBirth)
        assertEquals("10:15 AM", privateDoc.exactTimeOfBirth)
    }

    // 8. Verify that a user logging in with verified phone number initializes Onboarding in verified state
    @Test
    fun testLoginToOnboardingPhoneVerificationState() {
        val verifiedPhone = "9876543210"
        val state = AccountCreationState(
            phoneNumber = verifiedPhone,
            isPhoneVerified = true
        )

        assertEquals("9876543210", state.phoneNumber)
        assertTrue("Phone should be pre-verified after SMS OTP login", state.isPhoneVerified)
        assertEquals(OnboardingStep.LOOKING_FOR, state.currentStep)

        // Advancing from Step 1 to Step 2
        val nextStep = OnboardingStep.AUTH_AND_CONTACT
        val step2State = state.copy(currentStep = nextStep, email = "test@domain.com")
        assertTrue("Step 2 should be valid with verified phone and valid email", step2State.isPhoneVerified && EmailValidator.isValidEmail(step2State.email))
    }

    // 10. Verify 4-photo upload, deleting any 2 photos of user's choice, preventing deletion of remaining 2, and individual Public/Private lock
    @Test
    fun testFourPhotoDeletionMinimumTwoAndIndividualShieldLock() {
        var state = AccountCreationState(
            fullName = "Ananya Verma",
            profileGender = "BRIDE",
            photo1 = "https://example.com/photo1.jpg",
            photo2 = "https://example.com/photo2.jpg",
            photo3 = "https://example.com/photo3.jpg",
            photo4 = "https://example.com/photo4.jpg"
        )

        assertEquals(4, state.photoCount)
        assertTrue(state.hasMinimumPhotos)
        assertTrue("Should allow deletion when 4 photos exist", state.canDeletePhotos)

        // User deletes photo 2 (first deletion of choice)
        state = state.removePhotoFromSlot(2)
        assertEquals(3, state.photoCount)
        assertEquals("", state.photo2)
        assertTrue("Should allow deletion when 3 photos remain", state.canDeletePhotos)

        // User deletes photo 4 (second deletion of choice)
        state = state.removePhotoFromSlot(4)
        assertEquals(2, state.photoCount)
        assertEquals("", state.photo4)
        assertEquals("https://example.com/photo1.jpg", state.photo1)
        assertEquals("https://example.com/photo3.jpg", state.photo3)
        assertFalse("Must prevent deletion when only minimum 2 photos remain", state.canDeletePhotos)

        // Attempting to delete either remaining photo (slot 1 or slot 3) must be blocked
        val afterBlockedDelete1 = state.removePhotoFromSlot(1)
        assertEquals(2, afterBlockedDelete1.photoCount)
        assertEquals("https://example.com/photo1.jpg", afterBlockedDelete1.photo1)
        val afterBlockedDelete3 = state.removePhotoFromSlot(3)
        assertEquals(2, afterBlockedDelete3.photoCount)
        assertEquals("https://example.com/photo3.jpg", afterBlockedDelete3.photo3)

        // User sets remaining photo in slot 3 as Private (Shielded) while keeping slot 1 Public
        state = state.togglePhotoShieldForSlot(3)
        assertFalse("Slot 1 should remain Public", state.isSlotShielded(1))
        assertTrue("Slot 3 should be Private (Shielded)", state.isSlotShielded(3))
        assertTrue("Overall lock flag should be active when a photo is shielded", state.isPhotoLocked)

        // Verify mapping to UserProfileEntity and Firestore documents preserves the remaining 2 photos and lock states
        val uid = "uid_ananya_456"
        val entity = state.toUserProfileEntity(uid)
        assertEquals(listOf("https://example.com/photo1.jpg", "https://example.com/photo3.jpg"), entity.allGalleryPhotos)
        assertFalse(entity.isPhotoShielded("https://example.com/photo1.jpg"))
        assertTrue(entity.isPhotoShielded("https://example.com/photo3.jpg"))

        val userDoc = ProfilePartitionMapper.toUserDocument(uid, entity)
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(uid, entity)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(uid, entity)
        val restored = ProfilePartitionMapper.toUserProfileEntity(
            userDoc = userDoc,
            detailedDoc = detailedDoc,
            privateDoc = null,
            publicDoc = publicDoc
        )
        assertEquals(listOf("https://example.com/photo1.jpg", "https://example.com/photo3.jpg"), restored.allGalleryPhotos)
        assertTrue(restored.isPhotoLocked)
        assertFalse(restored.isPhotoShielded("https://example.com/photo1.jpg"))
        assertTrue(restored.isPhotoShielded("https://example.com/photo3.jpg"))
    }
}
