package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val password: String = "",
    val authUserId: String = "",
    val maritalStatus: String = "",
    val isProfileCompleted: Boolean = false,
    val isLoggedIn: Boolean = false,
    val gender: String = "", // "GROOM" or "BRIDE"
    val age: Int = 0,
    val height: String = "",
    val religion: String = "",
    val motherTongue: String = "",
    val caste: String = "",
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val country: String = "India",
    val education: String = "",
    val profession: String = "",
    val company: String = "",
    val annualIncome: String = "",
    val familyType: String = "",
    val familyValues: String = "",
    val bio: String = "",
    
    // Astrological & Kundali Details
    val dateOfBirth: String = "",
    val timeOfBirth: String = "",
    val placeOfBirth: String = "",
    val rashi: String = "",
    val nakshatra: String = "",
    val manglik: String = "",
    val gotra: String = "",
    
    // Attire & Personal Dressing Style
    val attireStyle: String = "",
    val dressingPreference: String = "",
    
    // Candidate Requirement Criteria
    val partnerAgeMin: Int = 18,
    val partnerAgeMax: Int = 60,
    val partnerReligion: String = "",
    val partnerMotherTongue: String = "",
    val partnerCaste: String = "",
    val requiredAttireStyle: String = "",
    val minGunaScore: Int = 18,
    
    val isVerified: Boolean = false,
    val isEmailVerified: Boolean = false,
    val isPremium: Boolean = false,
    val membershipTier: String = "Free",
    
    // User Uploaded Photos (Max 4 Photos: 3 Normal Photos + 1 Mandatory Verification Selfie)
    val photo1: String = "",
    val photo2: String = "",
    val photo3: String = "",
    val selfiePhoto: String = "",
    val isPhotoVerified: Boolean = false,
    val photoMatchScore: Int = 0,
    val verificationReason: String = "",
    val isPhotoLocked: Boolean = false,
    val allowedViewerUids: String = "", // comma-separated UIDs
    val shieldedPhotoUrls: String = "", // comma-separated photo URLs that are shielded
    val additionalPhotoUrls: String = "" // comma-separated additional gallery photo URLs
) {
    val allowedViewerUidsList: List<String>
        get() = allowedViewerUids.split(",").map { it.trim() }.filter { it.isNotBlank() }

    val shieldedPhotoUrlsList: List<String>
        get() = shieldedPhotoUrls.split(",").map { it.trim() }.filter { it.isNotBlank() }

    fun isPhotoShielded(url: String): Boolean {
        if (shieldedPhotoUrlsList.isNotEmpty()) {
            return shieldedPhotoUrlsList.contains(url)
        }
        return isPhotoLocked
    }

    /**
     * Ordered, deduplicated list of all uploaded profile photos (Photo 1..3 + additionalPhotoUrls).
     * Never substitutes the verification selfie for profile gallery photos.
     */
    val allGalleryPhotos: List<String>
        get() = buildList {
            listOf(photo1, photo2, photo3).forEach { p ->
                val trimmed = p.trim()
                if (trimmed.isNotBlank() && !contains(trimmed)) add(trimmed)
            }
            if (additionalPhotoUrls.isNotBlank()) {
                additionalPhotoUrls.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { url ->
                        if (!contains(url)) add(url)
                    }
            }
        }

    val allPhotosList: List<String>
        get() = (allGalleryPhotos + listOfNotNull(selfiePhoto.trim().takeIf { it.isNotBlank() })).distinct()

    val effectivePrimaryPhoto: String
        get() = photo1.trim().ifBlank { allGalleryPhotos.firstOrNull().orEmpty() }
}
