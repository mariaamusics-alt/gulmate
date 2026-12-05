package com.example.ui.screens.onboarding

import com.example.data.local.entity.UserProfileEntity
import com.example.data.validation.DateOfBirthHelper
import com.example.data.validation.EmailValidator
import com.example.data.firebase.PhoneNumberValidator

enum class OnboardingStep(val stepNumber: Int, val title: String) {
    LOOKING_FOR(1, "Partner Intent"),
    AUTH_AND_CONTACT(2, "Phone & Email"),
    BASIC_IDENTITY(3, "Basic Details"),
    MARITAL_STATUS(4, "Marital Background"),
    RELIGION_COMMUNITY(5, "Religion & Community"),
    LOCATION(6, "Location Details"),
    CAREER_EDUCATION(7, "Education & Profession"),
    FAMILY_DETAILS(8, "Family Background"),
    LIFESTYLE(9, "Lifestyle & Habits"),
    KUNDALI_HOROSCOPE(10, "Kundali & Horoscope"),
    PARTNER_PREFERENCES(11, "Partner Preferences"),
    BIODATA_PHOTOS(12, "Biodata & Photos"),
    FINAL_REVIEW(13, "Review & Create Account")
}

data class AccountCreationState(
    // Step 1: Partner Intent
    val lookingFor: String = "BRIDE", // "BRIDE" or "GROOM"
    val profileGender: String = "GROOM", // Default opposite of lookingFor

    // Step 2: Auth & Mandatory Email
    val phoneNumber: String = "",
    val isPhoneVerified: Boolean = false,
    val verificationId: String = "",
    val otpCode: String = "",
    val isOtpSending: Boolean = false,
    val isOtpVerifying: Boolean = false,
    val otpError: String? = null,
    val otpResendCountdown: Int = 0,
    val email: String = "",
    val emailError: String? = null,

    // Step 3: Basic Identity
    val fullName: String = "",
    val dobRawDigits: String = "", // DDMMYYYY
    val age: Int = 0,
    val height: String = "5' 8\" (173 cm)",
    val motherTongue: String = "Hindi",

    // Step 4: Marital Status & Dynamics
    val maritalStatus: String = "Never Married",
    val hasChildren: String = "No", // "Yes" or "No"
    val numberOfChildren: String = "0",
    val childrenLivingWithYou: String = "No",

    // Step 5: Religion & Community
    val religion: String = "Hindu",
    val community: String = "Brahmin",
    val customCommunity: String = "",
    val gotra: String = "",

    // Step 6: Location
    val country: String = "India",
    val state: String = "Maharashtra",
    val district: String = "Mumbai Suburban",
    val city: String = "Mumbai",

    // Step 7: Education & Profession
    val education: String = "B.Tech / B.E.",
    val customEducation: String = "",
    val profession: String = "Software Engineer / IT Professional",
    val customProfession: String = "",
    val company: String = "Tata Consultancy Services (TCS)",
    val customCompany: String = "",
    val annualIncome: String = "₹20 - 25 Lakhs",

    // Step 8: Family Details
    val familyType: String = "Nuclear Family",
    val familyValues: String = "Moderate",
    val fatherOccupation: String = "Business",
    val motherOccupation: String = "Homemaker",
    val siblings: String = "1 Brother",
    val familyOrigin: String = "Mumbai, Maharashtra",

    // Step 9: Lifestyle
    val diet: String = "Vegetarian",
    val smoking: String = "Never",
    val drinking: String = "Never",
    val dressingStyle: String = "Modern Indo-Western",
    val selectedHobbies: Set<String> = setOf("Reading", "Traveling", "Music"),

    // Step 10: Kundali / Horoscope
    val timeOfBirth: String = "08:30 AM",
    val placeOfBirth: String = "Mumbai",
    val manglik: String = "Non-Manglik",
    val rashi: String = "Mesh (Aries)",
    val nakshatra: String = "Ashwini",

    // Step 11: Partner Preferences
    val partnerAgeMin: Int = 23,
    val partnerAgeMax: Int = 29,
    val partnerReligion: String = "Hindu",
    val partnerCommunity: String = "Open to All Communities",
    val partnerMaritalStatuses: Set<String> = setOf("Never Married"),
    val partnerLocation: String = "Anywhere in India",

    // Step 12: Biodata & Photos (Separated from Selfie Verification)
    val bio: String = "",
    val photo1: String = "",
    val photo2: String = "",
    val photo3: String = "",
    val photo4: String = "",
    val isPhotoLocked: Boolean = false,
    val shieldedPhotoSlots: Set<Int> = emptySet(),
    val isVerified: Boolean = false,
    val verificationStatus: String = "NOT_VERIFIED",
    val selfiePhoto: String = "",
    val verificationConfidence: Int = 0,
    val verificationReason: String = "",

    // General UI
    val currentStep: OnboardingStep = OnboardingStep.LOOKING_FOR,
    val isCreatingAccount: Boolean = false,
    val creationError: String? = null
) {
    val photoCount: Int
        get() = listOf(photo1, photo2, photo3, photo4).count { it.isNotBlank() }

    val hasMinimumPhotos: Boolean
        get() = photoCount >= 2

    val canDeletePhotos: Boolean
        get() = photoCount > 2

    /**
     * Deletes the photo in [slot] (1..4) only when more than 2 photos are currently uploaded.
     * Prevents deletion of the remaining minimum 2 photos and cleans up [shieldedPhotoSlots].
     */
    fun removePhotoFromSlot(slot: Int): AccountCreationState {
        if (photoCount <= 2) return this
        val updatedShields = shieldedPhotoSlots - slot
        return when (slot) {
            1 -> copy(photo1 = "", shieldedPhotoSlots = updatedShields, isPhotoLocked = updatedShields.isNotEmpty())
            2 -> copy(photo2 = "", shieldedPhotoSlots = updatedShields, isPhotoLocked = updatedShields.isNotEmpty())
            3 -> copy(photo3 = "", shieldedPhotoSlots = updatedShields, isPhotoLocked = updatedShields.isNotEmpty())
            4 -> copy(photo4 = "", shieldedPhotoSlots = updatedShields, isPhotoLocked = updatedShields.isNotEmpty())
            else -> this
        }
    }

    /**
     * Toggles the individual Privacy Shield (Public vs Private/Shielded) for [slot] (1..4).
     */
    fun togglePhotoShieldForSlot(slot: Int): AccountCreationState {
        if (slot !in 1..4) return this
        val slotPhoto = when (slot) {
            1 -> photo1
            2 -> photo2
            3 -> photo3
            4 -> photo4
            else -> ""
        }
        if (slotPhoto.isBlank()) return this
        val updatedShields = shieldedPhotoSlots.toMutableSet()
        if (updatedShields.contains(slot)) {
            updatedShields.remove(slot)
        } else {
            updatedShields.add(slot)
        }
        return copy(
            shieldedPhotoSlots = updatedShields,
            isPhotoLocked = updatedShields.isNotEmpty()
        )
    }

    fun isSlotShielded(slot: Int): Boolean = shieldedPhotoSlots.contains(slot)

    val shieldedPhotoUrlsList: List<String>
        get() = listOfNotNull(
            photo1.trim().takeIf { shieldedPhotoSlots.contains(1) && it.isNotBlank() },
            photo2.trim().takeIf { shieldedPhotoSlots.contains(2) && it.isNotBlank() },
            photo3.trim().takeIf { shieldedPhotoSlots.contains(3) && it.isNotBlank() },
            photo4.trim().takeIf { shieldedPhotoSlots.contains(4) && it.isNotBlank() }
        ).distinct()

    val effectiveCommunity: String
        get() = if (community.equals("Other", ignoreCase = true) && customCommunity.isNotBlank()) customCommunity else community

    val effectiveEducation: String
        get() = if (education.equals("Other", ignoreCase = true) && customEducation.isNotBlank()) customEducation else education

    val effectiveProfession: String
        get() = if (profession.equals("Other", ignoreCase = true) && customProfession.isNotBlank()) customProfession else profession

    val effectiveCompany: String
        get() = if (company.equals("Other", ignoreCase = true) && customCompany.isNotBlank()) customCompany else company

    fun toUserProfileEntity(firebaseUid: String): UserProfileEntity {
        val dobResult = DateOfBirthHelper.validateAndCalculateAge(dobRawDigits)
        val isoDob = if (dobResult.isValid) dobResult.formattedIsoDate else ""
        val calculatedAge = if (dobResult.isValid && dobResult.age >= 18) dobResult.age else if (age >= 18) age else 21

        val galleryPhotos = listOf(photo1, photo2, photo3, photo4)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val shieldedUrls = listOfNotNull(
            photo1.trim().takeIf { shieldedPhotoSlots.contains(1) && it.isNotBlank() },
            photo2.trim().takeIf { shieldedPhotoSlots.contains(2) && it.isNotBlank() },
            photo3.trim().takeIf { shieldedPhotoSlots.contains(3) && it.isNotBlank() },
            photo4.trim().takeIf { shieldedPhotoSlots.contains(4) && it.isNotBlank() }
        ).distinct()

        return UserProfileEntity(
            id = 1,
            name = fullName.trim(),
            email = email.trim().lowercase(),
            phone = PhoneNumberValidator.normalizeIndianPhoneNumber(phoneNumber).getOrDefault(phoneNumber),
            password = "PhoneAuthAccount@${phoneNumber.takeLast(4)}",
            authUserId = firebaseUid,
            maritalStatus = maritalStatus,
            isProfileCompleted = true,
            isLoggedIn = true,
            gender = profileGender,
            age = calculatedAge,
            height = height,
            religion = religion,
            motherTongue = motherTongue,
            caste = effectiveCommunity,
            city = city.trim().ifBlank { district },
            district = district,
            state = state,
            country = country,
            education = effectiveEducation,
            profession = effectiveProfession,
            company = effectiveCompany,
            annualIncome = annualIncome,
            familyType = familyType,
            familyValues = familyValues,
            bio = bio.trim(),
            dateOfBirth = isoDob,
            timeOfBirth = timeOfBirth.trim(),
            placeOfBirth = placeOfBirth.trim().ifBlank { city },
            rashi = rashi,
            nakshatra = nakshatra,
            manglik = manglik,
            gotra = gotra,
            attireStyle = dressingStyle,
            partnerAgeMin = partnerAgeMin,
            partnerAgeMax = partnerAgeMax,
            partnerReligion = partnerReligion,
            partnerMotherTongue = motherTongue,
            partnerCaste = partnerCommunity,
            isVerified = this.isVerified,
            isPhotoVerified = this.isVerified,
            isEmailVerified = true,
            photo1 = galleryPhotos.getOrNull(0).orEmpty(),
            photo2 = galleryPhotos.getOrNull(1).orEmpty(),
            photo3 = galleryPhotos.getOrNull(2).orEmpty(),
            additionalPhotoUrls = if (galleryPhotos.size > 3) galleryPhotos.drop(3).joinToString(",") else "",
            selfiePhoto = selfiePhoto,
            isPhotoLocked = this.isPhotoLocked || shieldedUrls.isNotEmpty(),
            shieldedPhotoUrls = shieldedUrls.joinToString(",")
        )
    }
}

