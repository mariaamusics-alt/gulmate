package com.example.data.firebase.discovery

import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.local.entity.MatrimonyProfileEntity

/**
 * Maps public Cloud Firestore candidate documents to Room cache entities.
 * STRICT PRIVACY GUARANTEE:
 * - Only approved public fields from public_profiles/{uid} are mapped.
 * - ZERO private contact info (no phone, no email, no address, no exact DOB, no government ID).
 * - Firebase Storage photo URLs/references are preserved without re-uploading.
 */
object DiscoveryCandidateMapper {

    fun toEntity(doc: PublicProfileDocument): MatrimonyProfileEntity {
        val lat = doc.latitude
        val lon = doc.longitude
        if (lat != null && lon != null && doc.uid.isNotBlank()) {
            com.example.util.LocationDistanceHelper.registerCoordinates(doc.uid, lat, lon)
        }
        val initials = doc.name.trim().split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
            .joinToString("")
            .ifBlank { "BM" }

        val heightDisplay = if (doc.heightCm > 0) {
            val totalInches = (doc.heightCm / 2.54).toInt()
            val feet = totalInches / 12
            val inches = totalInches % 12
            "$feet' $inches\" (${doc.heightCm} cm)"
        } else {
            "Not specified"
        }

        val verificationLabel = when {
            doc.isPhotoVerified && doc.isProfileVerified -> "ID & Photo Verified"
            doc.isPhotoVerified -> "Photo Verified"
            doc.isProfileVerified -> "Profile Verified"
            else -> "Member Profile"
        }

        val allCandidatePhotos = doc.allPhotos
        val authoritativePrimary = doc.profilePhotoUrl.trim().ifBlank { allCandidatePhotos.firstOrNull().orEmpty() }
        val galleryAdditional = allCandidatePhotos.filter { it.isNotBlank() && it != authoritativePrimary }.joinToString(",")

        return MatrimonyProfileEntity(
            id = doc.uid,
            name = doc.name.ifBlank { "Gulmate Member" },
            age = doc.age,
            height = heightDisplay,
            gender = doc.gender,
            religion = doc.religion,
            motherTongue = doc.motherTongue,
            caste = doc.caste,
            city = doc.city,
            state = doc.state,
            country = doc.country,
            education = doc.educationSummary,
            profession = doc.professionSummary,
            company = "", // Excluded from public summary to protect privacy
            annualIncome = doc.incomeRange,
            familyType = "Respectable Family",
            familyValues = "Traditional & Modern",
            diet = "Vegetarian",
            manglik = "Not specified",
            bio = if (doc.professionSummary.isNotBlank() && doc.city.isNotBlank()) {
                "${doc.professionSummary} based in ${doc.city}, ${doc.state}."
            } else {
                "Verified matrimonial candidate profile on Gulmate."
            },
            // Kundali details are omitted from discovery catalog to protect privacy
            dateOfBirth = "",
            timeOfBirth = "",
            placeOfBirth = doc.city,
            rashi = "",
            nakshatra = "",
            gotra = doc.subCaste,
            attireStyle = "Traditional & Contemporary",
            dressingSense = "Graceful attire for all occasions",
            matchScore = 88,
            kundaliGunaScore = 28,
            attireMatchScore = 85,
            requirementMatchScore = 90,
            algorithmMatchReason = "⭐ Cloud Discovery Profile • ${doc.city.ifBlank { "India" }}",
            verificationStatus = verificationLabel,
            photoUrl = authoritativePrimary,
            additionalPhotoUrls = galleryAdditional,
            shieldedPhotoUrls = doc.shieldedPhotoUrls.joinToString(","),
            maritalStatus = doc.maritalStatus.ifBlank { "Never Married" },
            avatarColorHex = if (doc.gender.equals("GROOM", ignoreCase = true)) "#1E88E5" else "#E91E63",
            initials = initials,
            isLiked = false,
            isShortlisted = false,
            isInterestSent = false,
            interestStatus = "NONE",
            lastActive = if (doc.isActive) "Active Member" else "Inactive",
            partnerExpectations = "",
            hobbies = "",
            isProfileCompleted = doc.profileCompletionPercentage >= 50,
            isPhotoLocked = doc.isPhotoLocked || doc.shieldedPhotoUrls.isNotEmpty(),
            allowedViewerUids = doc.allowedViewerUids.joinToString(",")
        )
    }

    fun toEntities(docs: List<PublicProfileDocument>): List<MatrimonyProfileEntity> {
        return docs.map { toEntity(it) }
    }

    fun toDocument(entity: MatrimonyProfileEntity): PublicProfileDocument {
        return PublicProfileDocument(
            uid = entity.id,
            name = entity.name,
            age = entity.age,
            gender = entity.gender,
            religion = entity.religion,
            caste = entity.caste,
            subCaste = entity.gotra,
            city = entity.city,
            state = entity.state,
            country = entity.country,
            educationSummary = entity.education,
            professionSummary = entity.profession,
            incomeRange = entity.annualIncome,
            maritalStatus = entity.maritalStatus,
            profilePhotoUrl = entity.photoUrl,
            photoUrls = entity.photoUrls,
            photoCount = entity.photoUrls.size,
            shieldedPhotoUrls = entity.shieldedPhotoList,
            profileCompletionPercentage = 100,
            isProfileVerified = entity.isVerified,
            isPhotoVerified = entity.verificationStatus.contains("Photo") || entity.isVerified,
            isActive = true,
            isPhotoLocked = entity.isPhotoLocked,
            allowedViewerUids = entity.allowedViewerUidsList,
            photos = entity.photoUrls
        )
    }
}
