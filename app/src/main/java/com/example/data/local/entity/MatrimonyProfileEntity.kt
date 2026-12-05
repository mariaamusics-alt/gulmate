package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "matrimony_profiles")
data class MatrimonyProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val age: Int,
    val height: String,
    val gender: String, // "BRIDE" or "GROOM"
    val religion: String,
    val motherTongue: String,
    val caste: String,
    val city: String,
    val state: String,
    val country: String,
    val education: String,
    val profession: String,
    val company: String,
    val annualIncome: String,
    val familyType: String,
    val familyValues: String,
    val diet: String,
    val manglik: String,
    val bio: String,
    
    // Kundali Details
    val dateOfBirth: String = "1998-05-20",
    val timeOfBirth: String = "06:15 AM",
    val placeOfBirth: String = "Delhi, India",
    val rashi: String = "Kark (Cancer)",
    val nakshatra: String = "Pushya",
    val gotra: String = "Kashyap",
    
    // Attire & Dressing Sense
    val attireStyle: String = "Traditional Saree & Indo-Western",
    val dressingSense: String = "Graceful handloom sarees, elegant festive wear, and modern fusion",
    
    // Automated Algorithm Match Metrics
    val matchScore: Int = 92, // Overall weighted match %
    val kundaliGunaScore: Int = 34, // Out of 36 gunas
    val attireMatchScore: Int = 90, // Attire compatibility %
    val requirementMatchScore: Int = 95, // Candidate requirements match %
    val algorithmMatchReason: String = "🌟 34/36 Kundali Gunas • 90% Attire Match • All Criteria Met",
    
    val verificationStatus: String = "ID & Photo Verified",
    val photoUrl: String = "",
    val maritalStatus: String = "Never Married",
    val avatarColorHex: String = "#E91E63",
    val initials: String = "PS",
    val isLiked: Boolean = false,
    val isShortlisted: Boolean = false,
    val isInterestSent: Boolean = false,
    val interestStatus: String = "NONE", // "NONE", "SENT", "RECEIVED", "ACCEPTED", "DECLINED"
    val lastActive: String = "Online Now",
    val partnerExpectations: String = "",
    val hobbies: String = "",
    val isProfileCompleted: Boolean = true,
    val isPhotoLocked: Boolean = false,
    val allowedViewerUids: String = "", // comma-separated UIDs
    val additionalPhotoUrls: String = "", // comma-separated URLs
    val shieldedPhotoUrls: String = "" // comma-separated URLs that are shielded
) {
    val allowedViewerUidsList: List<String>
        get() = allowedViewerUids.split(",").map { it.trim() }.filter { it.isNotBlank() }

    val isVerified: Boolean get() = verificationStatus.contains("Verified", ignoreCase = true)

    val profileImageUrl: String? get() = photoUrl.ifBlank { null }

    val photoUrls: List<String>
        get() {
            val list = mutableListOf<String>()
            if (photoUrl.isNotBlank()) list.add(photoUrl)
            if (additionalPhotoUrls.isNotBlank()) {
                additionalPhotoUrls.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !list.contains(it) }
                    .forEach { list.add(it) }
            }
            if (bio.isNotBlank() && (bio.startsWith("http://") || bio.startsWith("https://")) && !list.contains(bio)) {
                list.add(bio)
            }
            return list
        }

    val effectivePhotos: List<String>
        get() = if (photoUrls.isNotEmpty()) photoUrls else listOfNotNull(profileImageUrl?.takeIf { it.isNotBlank() })

    val shieldedPhotoList: List<String>
        get() = shieldedPhotoUrls.split(",").map { it.trim() }.filter { it.isNotBlank() }

    fun isPhotoShielded(url: String, index: Int = -1): Boolean {
        if (shieldedPhotoList.isNotEmpty()) {
            return shieldedPhotoList.contains(url) || (index >= 0 && shieldedPhotoList.contains(index.toString()))
        }
        return isPhotoLocked
    }

    fun toUser(): com.example.data.model.User = com.example.data.model.User.fromProfileEntity(this)
}
