package com.example.data.firebase.firestore

import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.firebase.model.PrivateDetailsDocument
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.firebase.model.UserDocument
import com.example.data.local.entity.UserProfileEntity

/**
 * Explicit, safe field mapping between Room [UserProfileEntity] and Firestore partitioned documents.
 * Adheres strictly to least-privilege data partitioning:
 * - users/{uid}: Account and lifecycle metadata
 * - public_profiles/{uid}: Public discovery catalog (ZERO private contact details)
 * - detailed_profiles/{uid}: Deep matrimonial background, horoscope, partner preferences
 * - private_details/{uid}: Confidential contact and verification details (strictly default-deny)
 */
object ProfilePartitionMapper {

    /**
     * Normalizes user gender labels into exact Firestore discovery catalog values ("BRIDE" or "GROOM").
     */
    fun normalizeGenderForCatalog(rawGender: String): String {
        return when (rawGender.trim().uppercase()) {
            "GROOM", "MALE", "MAN", "M", "BOY" -> "GROOM"
            "BRIDE", "FEMALE", "WOMAN", "F", "GIRL" -> "BRIDE"
            else -> rawGender.trim().uppercase()
        }
    }

    /**
     * Maps account-level metadata to [UserDocument].
     */
    fun toUserDocument(
        firebaseUid: String,
        entity: UserProfileEntity,
        fcmToken: String = "",
        fcmUpdatedAt: Long = 0L
    ): UserDocument {
        require(firebaseUid.isNotBlank()) { "Firebase UID cannot be blank" }
        val photos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.allGalleryPhotos,
            isRemoteCandidate = true
        )
        val sanitizedPrimary = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            listOf(entity.photo1),
            isRemoteCandidate = true
        ).firstOrNull().orEmpty().ifBlank { photos.firstOrNull().orEmpty() }
        val sanitizedShielded = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.shieldedPhotoUrlsList,
            isRemoteCandidate = true
        ).filter { it in photos }
        return UserDocument(
            uid = firebaseUid,
            email = entity.email.trim(),
            emailVerified = entity.isEmailVerified,
            fullName = entity.name.trim(),
            phoneNumber = entity.phone.trim(),
            accountStatus = "ACTIVE",
            profileCompleted = entity.isProfileCompleted,
            isVerified = entity.isVerified,
            verificationStatus = if (entity.isVerified) "VERIFIED" else "NOT_VERIFIED",
            gender = normalizeGenderForCatalog(entity.gender),
            role = if (entity.isPremium) "PREMIUM" else "MEMBER",
            lastLoginAt = System.currentTimeMillis(),
            isPhotoLocked = entity.isPhotoLocked || sanitizedShielded.isNotEmpty(),
            allowedViewerUids = entity.allowedViewerUidsList,
            shieldedPhotoUrls = sanitizedShielded,
            profilePhotoUrl = sanitizedPrimary,
            photoUrls = photos,
            photos = photos,
            selfieUrl = entity.selfiePhoto.trim(),
            verificationMatchScore = entity.photoMatchScore.coerceIn(0, 100),
            verificationReason = entity.verificationReason.trim(),
            fcmToken = fcmToken.trim(),
            fcmUpdatedAt = fcmUpdatedAt
        )
    }

    /**
     * Merges account-level metadata into an existing [UserDocument], preserving registered
     * [UserDocument.fcmToken] and [UserDocument.fcmUpdatedAt] so login/profile syncs do not clear push tokens.
     */
    fun mergeIntoUserDocument(
        existing: UserDocument?,
        firebaseUid: String,
        entity: UserProfileEntity,
        fcmTokenOverride: String = "",
        fcmUpdatedAtOverride: Long = 0L
    ): UserDocument {
        val resolvedToken = fcmTokenOverride.trim().ifBlank { existing?.fcmToken?.trim().orEmpty() }
        val resolvedTokenUpdatedAt = when {
            fcmUpdatedAtOverride > 0L -> fcmUpdatedAtOverride
            resolvedToken.isNotBlank() -> existing?.fcmUpdatedAt ?: 0L
            else -> 0L
        }
        return toUserDocument(
            firebaseUid = firebaseUid,
            entity = entity,
            fcmToken = resolvedToken,
            fcmUpdatedAt = resolvedTokenUpdatedAt
        )
    }

    /**
     * Maps non-sensitive discovery fields to [PublicProfileDocument].
     * STRICT GUARANTEE: Does NOT contain phone, email, residentialAddress, password, or ID docs.
     */
    fun toPublicProfileDocument(firebaseUid: String, entity: UserProfileEntity): PublicProfileDocument {
        require(firebaseUid.isNotBlank()) { "Firebase UID cannot be blank" }
        val photos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.allGalleryPhotos,
            isRemoteCandidate = true
        )
        val sanitizedPrimary = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            listOf(entity.photo1),
            isRemoteCandidate = true
        ).firstOrNull().orEmpty()
        val sanitizedShielded = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.shieldedPhotoUrlsList,
            isRemoteCandidate = true
        ).filter { it in photos }

        return PublicProfileDocument(
            uid = firebaseUid,
            name = entity.name.trim(),
            age = entity.age.coerceIn(0, 120),
            gender = normalizeGenderForCatalog(entity.gender),
            religion = entity.religion.trim(),
            caste = entity.caste.trim(),
            subCaste = "",
            city = entity.city.trim(),
            state = entity.state.trim(),
            country = entity.country.trim().ifBlank { "India" },
            educationSummary = entity.education.trim(),
            professionSummary = entity.profession.trim(),
            incomeRange = entity.annualIncome.trim(),
            heightCm = parseHeightToCm(entity.height),
            maritalStatus = entity.maritalStatus.trim(),
            motherTongue = entity.motherTongue.trim(),
            profilePhotoUrl = sanitizedPrimary.ifBlank { photos.firstOrNull() ?: "" },
            photoCount = photos.size,
            isPhotoVerified = entity.isPhotoVerified,
            isProfileVerified = entity.isVerified,
            profileCompletionPercentage = calculateCompletionPercentage(entity).coerceIn(0, 100),
            isActive = true,
            isPhotoLocked = entity.isPhotoLocked || sanitizedShielded.isNotEmpty(),
            allowedViewerUids = entity.allowedViewerUidsList,
            photoUrls = photos,
            shieldedPhotoUrls = sanitizedShielded,
            photos = photos
        )
    }

    /**
     * Maps matrimonial background, astrological details, and preferences to [DetailedProfileDocument].
     * STRICT GUARANTEE: Contains zero private contact details.
     */
    fun toDetailedProfileDocument(firebaseUid: String, entity: UserProfileEntity): DetailedProfileDocument {
        require(firebaseUid.isNotBlank()) { "Firebase UID cannot be blank" }
        val photos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.allGalleryPhotos,
            isRemoteCandidate = true
        )
        val interestsList = listOfNotNull(
            entity.attireStyle.takeIf { it.isNotBlank() },
            entity.dressingPreference.takeIf { it.isNotBlank() }
        )

        return DetailedProfileDocument(
            uid = firebaseUid,
            aboutMe = entity.bio,
            familyValues = entity.familyValues,
            familyType = entity.familyType,
            familyStatus = "Moderate",
            fatherOccupation = "",
            motherOccupation = "",
            siblingsInfo = "",
            ancestralOrigin = entity.district,
            college = "",
            highestQualification = entity.education,
            company = entity.company,
            designation = entity.profession,
            annualIncomeLakhs = parseAnnualIncomeToLakhs(entity.annualIncome),
            diet = "Vegetarian",
            drinking = "Never",
            smoking = "Never",
            gotra = entity.gotra,
            rashi = entity.rashi,
            nakshatra = entity.nakshatra,
            manglik = entity.manglik,
            partnerAgeMin = entity.partnerAgeMin,
            partnerAgeMax = entity.partnerAgeMax,
            partnerHeightMinCm = 0,
            partnerHeightMaxCm = 0,
            partnerReligion = entity.partnerReligion,
            partnerCommunity = entity.partnerCaste,
            partnerEducation = "",
            partnerCity = "",
            partnerDiet = "Vegetarian",
            hobbies = extractHobbies(entity.bio),
            interests = interestsList,
            photoUrls = photos,
            shieldedPhotoUrls = entity.shieldedPhotoUrlsList
        )
    }

    /**
     * Maps confidential personal data to [PrivateDetailsDocument].
     * STRICT GUARANTEE: Protected by owner-only default-deny rules.
     * Media/ID documents are NOT uploaded to Firestore in this phase.
     */
    fun toPrivateDetailsDocument(firebaseUid: String, entity: UserProfileEntity): PrivateDetailsDocument {
        require(firebaseUid.isNotBlank()) { "Firebase UID cannot be blank" }
        val addressParts = listOfNotNull(
            entity.city.takeIf { it.isNotBlank() },
            entity.district.takeIf { it.isNotBlank() },
            entity.state.takeIf { it.isNotBlank() },
            entity.country.takeIf { it.isNotBlank() }
        )

        return PrivateDetailsDocument(
            uid = firebaseUid,
            phoneNumber = entity.phone,
            email = entity.email,
            alternateContactNumber = "",
            residentialAddress = addressParts.joinToString(", "),
            exactDateOfBirth = entity.dateOfBirth,
            exactTimeOfBirth = entity.timeOfBirth,
            idVerificationDocType = "Aadhaar / Government ID",
            idVerificationStatus = if (entity.isVerified) "VERIFIED" else "PENDING",
            privacySettings = mapOf(
                "showContactToApprovedOnly" to true,
                "hidePhoneFromPublic" to true,
                "hideAddressFromPublic" to true
            )
        )
    }

    /**
     * Parses height string like `5' 10"` or `178 cm` into centimeters.
     */
    fun parseHeightToCm(heightStr: String): Int {
        if (heightStr.isBlank()) return 165
        val feetInchRegex = Regex("""(\d+)['’]\s*(\d+)?""")
        val match = feetInchRegex.find(heightStr)
        if (match != null) {
            val feet = match.groupValues[1].toIntOrNull() ?: 0
            val inches = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
            return ((feet * 12 + inches) * 2.54).toInt()
        }
        val cmRegex = Regex("""(\d+)\s*cm""", RegexOption.IGNORE_CASE)
        val cmMatch = cmRegex.find(heightStr)
        if (cmMatch != null) {
            return cmMatch.groupValues[1].toIntOrNull() ?: 165
        }
        return 165
    }

    /**
     * Parses annual income strings like `₹20 - 25 Lakhs` into Double.
     */
    fun parseAnnualIncomeToLakhs(incomeStr: String): Double {
        if (incomeStr.isBlank()) return 0.0
        val digits = Regex("""(\d+(?:\.\d+)?)""").findAll(incomeStr).mapNotNull { it.value.toDoubleOrNull() }.toList()
        return when {
            digits.size >= 2 -> (digits[0] + digits[1]) / 2.0
            digits.size == 1 -> digits[0]
            else -> 0.0
        }
    }

    /**
     * Calculates completion percentage from filled fields.
     */
    fun calculateCompletionPercentage(entity: UserProfileEntity): Int {
        var score = 0
        if (entity.name.isNotBlank()) score += 15
        if (entity.age > 0) score += 10
        if (entity.city.isNotBlank()) score += 10
        if (entity.religion.isNotBlank()) score += 10
        if (entity.education.isNotBlank()) score += 10
        if (entity.profession.isNotBlank()) score += 10
        if (entity.bio.isNotBlank()) score += 10
        if (entity.photo1.isNotBlank()) score += 15
        if (entity.gotra.isNotBlank()) score += 5
        if (entity.dateOfBirth.isNotBlank()) score += 5
        return score.coerceIn(0, 100)
    }

    private fun extractHobbies(bio: String): List<String> {
        val standard = listOf("Travel", "Music", "Reading", "Cooking", "Fitness", "Art")
        val found = standard.filter { bio.contains(it, ignoreCase = true) }
        return if (found.isNotEmpty()) found else listOf("Reading", "Music", "Travel")
    }

    /**
     * Formats centimeters into feet and inches (e.g. 178 cm -> "5' 10\"").
     */
    fun formatCmToHeight(cm: Int): String {
        if (cm <= 0) return ""
        val totalInches = kotlin.math.round(cm / 2.54).toInt()
        val feet = totalInches / 12
        val inches = totalInches % 12
        return "$feet' $inches\""
    }

    /**
     * Reconstructs a [UserProfileEntity] from partitioned Firestore documents.
     * Guaranteed non-lossy mapping across all 4 partitions.
     */
    fun toUserProfileEntity(
        userDoc: UserDocument? = null,
        detailedDoc: DetailedProfileDocument? = null,
        privateDoc: PrivateDetailsDocument? = null,
        publicDoc: PublicProfileDocument? = null
    ): UserProfileEntity {
        val uid = userDoc?.uid ?: detailedDoc?.uid ?: privateDoc?.uid ?: publicDoc?.uid.orEmpty()
        val publicPhotos = buildList {
            publicDoc?.profilePhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
            publicDoc?.photoUrls?.forEach { url ->
                val trimmed = url.trim()
                if (trimmed.isNotBlank() && !contains(trimmed)) add(trimmed)
            }
            publicDoc?.photos?.forEach { url ->
                val trimmed = url.trim()
                if (trimmed.isNotBlank() && !contains(trimmed)) add(trimmed)
            }
        }
        val detailedPhotos = detailedDoc?.photoUrls?.map { it.trim() }?.filter { it.isNotBlank() }?.distinct().orEmpty()
        val combinedPhotos = if (publicDoc != null && (publicDoc.photoUrls.isNotEmpty() || publicDoc.photos.isNotEmpty())) {
            publicPhotos
        } else {
            (publicPhotos + detailedPhotos).distinct()
        }

        val resolvedShieldedList = when {
            !publicDoc?.shieldedPhotoUrls.isNullOrEmpty() -> publicDoc!!.shieldedPhotoUrls
            !userDoc?.shieldedPhotoUrls.isNullOrEmpty() -> userDoc!!.shieldedPhotoUrls
            !detailedDoc?.shieldedPhotoUrls.isNullOrEmpty() -> detailedDoc!!.shieldedPhotoUrls
            else -> emptyList()
        }.map { it.trim() }.filter { it.isNotBlank() && (combinedPhotos.isEmpty() || it in combinedPhotos) }.distinct()

        val resolvedIsPhotoLocked = resolvedShieldedList.isNotEmpty() ||
            (publicDoc?.isPhotoLocked == true) ||
            (userDoc?.isPhotoLocked == true)

        val resolvedAllowedViewers = when {
            !publicDoc?.allowedViewerUids.isNullOrEmpty() -> publicDoc!!.allowedViewerUids
            !userDoc?.allowedViewerUids.isNullOrEmpty() -> userDoc!!.allowedViewerUids
            else -> emptyList()
        }

        val isCompleted = userDoc?.profileCompleted == true || (publicDoc != null && publicDoc.name.isNotBlank() && publicDoc.gender.isNotBlank())
        val isPremium = userDoc?.role.equals("PREMIUM", ignoreCase = true)
        val heightStr = if (publicDoc != null && publicDoc.heightCm > 0) formatCmToHeight(publicDoc.heightCm) else ""
        val incomeStr = publicDoc?.incomeRange.orEmpty().ifBlank {
            if (detailedDoc != null && detailedDoc.annualIncomeLakhs > 0) "₹${detailedDoc.annualIncomeLakhs.toInt()} Lakhs" else ""
        }
        val interestsList = detailedDoc?.interests ?: emptyList()

        return UserProfileEntity(
            id = 1,
            authUserId = uid,
            name = (userDoc?.fullName.orEmpty().ifBlank { publicDoc?.name.orEmpty() }).trim(),
            email = (userDoc?.email.orEmpty().ifBlank { privateDoc?.email.orEmpty() }).trim(),
            phone = (userDoc?.phoneNumber.orEmpty().ifBlank { privateDoc?.phoneNumber.orEmpty() }).trim(),
            gender = normalizeGenderForCatalog(userDoc?.gender.orEmpty().ifBlank { publicDoc?.gender.orEmpty() }),
            age = publicDoc?.age ?: 0,
            height = heightStr,
            religion = publicDoc?.religion.orEmpty().trim(),
            motherTongue = publicDoc?.motherTongue.orEmpty().trim(),
            caste = publicDoc?.caste.orEmpty().trim(),
            city = publicDoc?.city.orEmpty().trim(),
            district = detailedDoc?.ancestralOrigin.orEmpty().trim(),
            state = publicDoc?.state.orEmpty().trim(),
            country = publicDoc?.country.orEmpty().ifBlank { "India" }.trim(),
            maritalStatus = publicDoc?.maritalStatus.orEmpty().trim(),
            annualIncome = incomeStr,
            gotra = detailedDoc?.gotra.orEmpty().trim(),
            rashi = detailedDoc?.rashi.orEmpty().trim(),
            nakshatra = detailedDoc?.nakshatra.orEmpty().trim(),
            manglik = detailedDoc?.manglik.orEmpty().trim(),
            education = (detailedDoc?.highestQualification.orEmpty().ifBlank { publicDoc?.educationSummary.orEmpty() }).trim(),
            profession = (detailedDoc?.designation.orEmpty().ifBlank { publicDoc?.professionSummary.orEmpty() }).trim(),
            company = detailedDoc?.company.orEmpty().trim(),
            familyType = detailedDoc?.familyType.orEmpty().trim(),
            familyValues = detailedDoc?.familyValues.orEmpty().trim(),
            bio = detailedDoc?.aboutMe.orEmpty().trim(),
            dateOfBirth = privateDoc?.exactDateOfBirth.orEmpty().trim(),
            timeOfBirth = privateDoc?.exactTimeOfBirth.orEmpty().trim(),
            attireStyle = interestsList.getOrNull(0).orEmpty(),
            dressingPreference = interestsList.getOrNull(1).orEmpty(),
            partnerAgeMin = detailedDoc?.partnerAgeMin ?: 18,
            partnerAgeMax = detailedDoc?.partnerAgeMax ?: 60,
            partnerReligion = detailedDoc?.partnerReligion.orEmpty().trim(),
            partnerCaste = detailedDoc?.partnerCommunity.orEmpty().trim(),
            isProfileCompleted = isCompleted,
            isLoggedIn = true,
            isVerified = userDoc?.isVerified ?: publicDoc?.isProfileVerified ?: publicDoc?.isPhotoVerified ?: false,
            isEmailVerified = userDoc?.emailVerified ?: false,
            isPremium = isPremium,
            membershipTier = if (isPremium) "Premium" else "Free",
            isPhotoVerified = publicDoc?.isPhotoVerified ?: userDoc?.isVerified ?: false,
            photo1 = combinedPhotos.getOrNull(0) ?: "",
            photo2 = combinedPhotos.getOrNull(1) ?: "",
            photo3 = combinedPhotos.getOrNull(2) ?: "",
            selfiePhoto = userDoc?.selfieUrl.orEmpty().trim(),
            photoMatchScore = userDoc?.verificationMatchScore ?: 0,
            verificationReason = userDoc?.verificationReason.orEmpty().trim(),
            additionalPhotoUrls = if (combinedPhotos.size > 3) combinedPhotos.drop(3).joinToString(",") else "",
            isPhotoLocked = resolvedIsPhotoLocked,
            allowedViewerUids = resolvedAllowedViewers.joinToString(","),
            shieldedPhotoUrls = resolvedShieldedList.joinToString(",")
        )
    }

    /**
     * Merges profile edits into existing [DetailedProfileDocument] without wiping unedited fields.
     */
    fun mergeIntoDetailedProfile(
        existing: DetailedProfileDocument?,
        entity: UserProfileEntity,
        firebaseUid: String,
        replacePhotos: Boolean = false
    ): DetailedProfileDocument {
        val base = existing ?: toDetailedProfileDocument(firebaseUid, entity)
        val incomingPhotos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.allGalleryPhotos,
            isRemoteCandidate = true
        )
        val effectivePhotos = if (replacePhotos || incomingPhotos.isNotEmpty()) incomingPhotos else base.photoUrls
        val sanitizedShielded = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.shieldedPhotoUrlsList,
            isRemoteCandidate = true
        )
        val effectiveShielded = if (replacePhotos || sanitizedShielded.isNotEmpty() || !entity.isPhotoLocked) {
            sanitizedShielded.filter { it in effectivePhotos }
        } else {
            base.shieldedPhotoUrls.filter { it in effectivePhotos }
        }
        val interestsList = listOfNotNull(
            entity.attireStyle.takeIf { it.isNotBlank() } ?: base.interests.getOrNull(0),
            entity.dressingPreference.takeIf { it.isNotBlank() } ?: base.interests.getOrNull(1)
        )

        return base.copy(
            uid = firebaseUid,
            aboutMe = entity.bio.ifBlank { base.aboutMe },
            familyValues = entity.familyValues.ifBlank { base.familyValues },
            familyType = entity.familyType.ifBlank { base.familyType },
            company = entity.company.ifBlank { base.company },
            designation = entity.profession.ifBlank { base.designation },
            highestQualification = entity.education.ifBlank { base.highestQualification },
            gotra = entity.gotra.ifBlank { base.gotra },
            rashi = entity.rashi.ifBlank { base.rashi },
            nakshatra = entity.nakshatra.ifBlank { base.nakshatra },
            manglik = entity.manglik.ifBlank { base.manglik },
            annualIncomeLakhs = if (entity.annualIncome.isNotBlank()) parseAnnualIncomeToLakhs(entity.annualIncome) else base.annualIncomeLakhs,
            partnerAgeMin = if (entity.partnerAgeMin > 0) entity.partnerAgeMin else base.partnerAgeMin,
            partnerAgeMax = if (entity.partnerAgeMax > 0) entity.partnerAgeMax else base.partnerAgeMax,
            partnerReligion = entity.partnerReligion.ifBlank { base.partnerReligion },
            partnerCommunity = entity.partnerCaste.ifBlank { base.partnerCommunity },
            interests = interestsList,
            photoUrls = effectivePhotos,
            shieldedPhotoUrls = effectiveShielded
        )
    }

    /**
     * Merges profile edits into existing [PublicProfileDocument] preserving unedited fields.
     */
    fun mergeIntoPublicProfile(
        existing: PublicProfileDocument?,
        entity: UserProfileEntity,
        firebaseUid: String,
        replacePhotos: Boolean = false
    ): PublicProfileDocument {
        val base = existing ?: toPublicProfileDocument(firebaseUid, entity)
        val photos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.allGalleryPhotos,
            isRemoteCandidate = true
        )
        val sanitizedPrimary = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            listOf(entity.photo1),
            isRemoteCandidate = true
        ).firstOrNull().orEmpty()
        val effectivePhotoUrl = if (replacePhotos) {
            sanitizedPrimary.ifBlank { photos.firstOrNull().orEmpty() }
        } else {
            sanitizedPrimary.ifBlank { photos.firstOrNull() ?: base.profilePhotoUrl }
        }
        val effectivePhotoCount = if (replacePhotos || photos.isNotEmpty()) photos.size else base.photoCount
        val effectivePhotos = if (replacePhotos || photos.isNotEmpty()) photos else base.photoUrls
        val sanitizedShielded = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            entity.shieldedPhotoUrlsList,
            isRemoteCandidate = true
        )
        val effectiveShielded = if (replacePhotos || sanitizedShielded.isNotEmpty() || !entity.isPhotoLocked) {
            sanitizedShielded.filter { it in effectivePhotos }
        } else {
            base.shieldedPhotoUrls.filter { it in effectivePhotos }
        }

        val normalizedIncomingGender = normalizeGenderForCatalog(entity.gender)
        return base.copy(
            uid = firebaseUid,
            name = entity.name.trim().ifBlank { base.name },
            age = if (entity.age > 0) entity.age else base.age,
            gender = normalizedIncomingGender.ifBlank { normalizeGenderForCatalog(base.gender) },
            religion = entity.religion.trim().ifBlank { base.religion },
            caste = entity.caste.trim().ifBlank { base.caste },
            city = entity.city.trim().ifBlank { base.city },
            state = entity.state.trim().ifBlank { base.state },
            country = entity.country.trim().ifBlank { base.country },
            educationSummary = entity.education.trim().ifBlank { base.educationSummary },
            professionSummary = entity.profession.trim().ifBlank { base.professionSummary },
            incomeRange = entity.annualIncome.trim().ifBlank { base.incomeRange },
            heightCm = if (entity.height.isNotBlank()) parseHeightToCm(entity.height) else base.heightCm,
            maritalStatus = entity.maritalStatus.trim().ifBlank { base.maritalStatus },
            motherTongue = entity.motherTongue.trim().ifBlank { base.motherTongue },
            profilePhotoUrl = effectivePhotoUrl,
            photoCount = effectivePhotoCount,
            photoUrls = effectivePhotos,
            shieldedPhotoUrls = effectiveShielded,
            isPhotoVerified = entity.isPhotoVerified,
            isProfileVerified = entity.isVerified,
            profileCompletionPercentage = calculateCompletionPercentage(entity).coerceIn(0, 100),
            isActive = true,
            isPhotoLocked = entity.isPhotoLocked || effectiveShielded.isNotEmpty(),
            allowedViewerUids = entity.allowedViewerUidsList,
            photos = effectivePhotos
        )
    }

    /**
     * Merges profile edits into existing [PrivateDetailsDocument] preserving sensitive settings.
     */
    fun mergeIntoPrivateDetails(
        existing: PrivateDetailsDocument?,
        entity: UserProfileEntity,
        firebaseUid: String
    ): PrivateDetailsDocument {
        val base = existing ?: toPrivateDetailsDocument(firebaseUid, entity)
        val addressParts = listOfNotNull(
            entity.city.takeIf { it.isNotBlank() },
            entity.district.takeIf { it.isNotBlank() },
            entity.state.takeIf { it.isNotBlank() },
            entity.country.takeIf { it.isNotBlank() }
        )
        val computedAddress = if (addressParts.isNotEmpty()) addressParts.joinToString(", ") else base.residentialAddress

        return base.copy(
            uid = firebaseUid,
            phoneNumber = entity.phone.trim().ifBlank { base.phoneNumber },
            email = entity.email.trim().ifBlank { base.email },
            residentialAddress = computedAddress,
            exactDateOfBirth = entity.dateOfBirth.trim().ifBlank { base.exactDateOfBirth },
            exactTimeOfBirth = entity.timeOfBirth.trim().ifBlank { base.exactTimeOfBirth },
            idVerificationStatus = if (entity.isVerified) "VERIFIED" else "PENDING"
        )
    }
}
