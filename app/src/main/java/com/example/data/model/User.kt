package com.example.data.model

import androidx.annotation.Keep
import com.example.data.local.entity.MatrimonyProfileEntity
import com.google.firebase.firestore.PropertyName

/**
 * Matrimonial User Model representing candidates/users in the discovery feed.
 * Supports multiple profile photos with backwards compatibility for legacy single profileImageUrl.
 *
 * Requirements:
 * 1. Supports a list of photos: `val photoUrls: List<String> = emptyList()`.
 * 2. Backwards compatibility: if `photoUrls` is empty but legacy `profileImageUrl` exists,
 *    fallback to `listOfNotNull(profileImageUrl)`.
 */
@Keep
data class User(
    @get:PropertyName("id") @set:PropertyName("id")
    var id: String = "",

    @get:PropertyName("name") @set:PropertyName("name")
    var name: String = "",

    @get:PropertyName("age") @set:PropertyName("age")
    var age: Int = 0,

    @get:PropertyName("gender") @set:PropertyName("gender")
    var gender: String = "", // "BRIDE" or "GROOM"

    @get:PropertyName("religion") @set:PropertyName("religion")
    var religion: String = "",

    @get:PropertyName("caste") @set:PropertyName("caste")
    var caste: String = "",

    @get:PropertyName("motherTongue") @set:PropertyName("motherTongue")
    var motherTongue: String = "",

    @get:PropertyName("city") @set:PropertyName("city")
    var city: String = "",

    @get:PropertyName("state") @set:PropertyName("state")
    var state: String = "",

    @get:PropertyName("country") @set:PropertyName("country")
    var country: String = "India",

    @get:PropertyName("profession") @set:PropertyName("profession")
    var profession: String = "",

    @get:PropertyName("company") @set:PropertyName("company")
    var company: String = "",

    @get:PropertyName("education") @set:PropertyName("education")
    var education: String = "",

    @get:PropertyName("annualIncome") @set:PropertyName("annualIncome")
    var annualIncome: String = "",

    @get:PropertyName("height") @set:PropertyName("height")
    var height: String = "",

    @get:PropertyName("maritalStatus") @set:PropertyName("maritalStatus")
    var maritalStatus: String = "Never Married",

    @get:PropertyName("familyValues") @set:PropertyName("familyValues")
    var familyValues: String = "Traditional & Modern",

    @get:PropertyName("bio") @set:PropertyName("bio")
    var bio: String = "",

    @get:PropertyName("matchScore") @set:PropertyName("matchScore")
    var matchScore: Int = 92,

    @get:PropertyName("isVerified") @set:PropertyName("isVerified")
    var isVerified: Boolean = false,

    @get:PropertyName("verificationStatus") @set:PropertyName("verificationStatus")
    var verificationStatus: String = "ID & Photo Verified",

    // Legacy single image URL
    @get:PropertyName("profileImageUrl") @set:PropertyName("profileImageUrl")
    var profileImageUrl: String? = null,

    // Multiple profile photos support
    @get:PropertyName("photoUrls") @set:PropertyName("photoUrls")
    var photoUrls: List<String> = emptyList(),

    @get:PropertyName("initials") @set:PropertyName("initials")
    var initials: String = "BM",

    @get:PropertyName("avatarColorHex") @set:PropertyName("avatarColorHex")
    var avatarColorHex: String = "#800020",

    @get:PropertyName("isShortlisted") @set:PropertyName("isShortlisted")
    var isShortlisted: Boolean = false,

    @get:PropertyName("isInterestSent") @set:PropertyName("isInterestSent")
    var isInterestSent: Boolean = false,

    @get:PropertyName("interestStatus") @set:PropertyName("interestStatus")
    var interestStatus: String = "NONE", // NONE, SENT, RECEIVED, ACCEPTED, DECLINED

    @get:PropertyName("isPhotoLocked") @set:PropertyName("isPhotoLocked")
    var isPhotoLocked: Boolean = false,

    @get:PropertyName("allowedViewerUids") @set:PropertyName("allowedViewerUids")
    var allowedViewerUids: List<String> = emptyList(),

    @get:PropertyName("shieldedPhotoUrls") @set:PropertyName("shieldedPhotoUrls")
    var shieldedPhotoUrls: List<String> = emptyList()
) {
    val fullName: String get() = name

    /**
     * Resolves the list of photos with backwards compatibility:
     * - If [photoUrls] is non-empty, use [photoUrls].
     * - Otherwise if legacy [profileImageUrl] exists and is not blank,
     *   fallback to `listOfNotNull(profileImageUrl)`.
     * - Otherwise empty list.
     */
    val effectivePhotos: List<String>
        get() = if (photoUrls.isNotEmpty()) {
            photoUrls.filter { it.isNotBlank() }
        } else {
            listOfNotNull(profileImageUrl?.takeIf { it.isNotBlank() })
        }

    fun isPhotoShielded(url: String, index: Int = -1): Boolean {
        if (shieldedPhotoUrls.isNotEmpty()) {
            return shieldedPhotoUrls.contains(url) || (index >= 0 && shieldedPhotoUrls.contains(index.toString()))
        }
        return isPhotoLocked
    }

    fun toProfileEntity(): MatrimonyProfileEntity {
        val photos = effectivePhotos
        val primary = photos.firstOrNull() ?: ""
        val additional = photos.drop(1).joinToString(",")
        return MatrimonyProfileEntity(
            id = id,
            name = name,
            age = age,
            height = height,
            gender = gender,
            religion = religion,
            motherTongue = motherTongue,
            caste = caste,
            city = city,
            state = state,
            country = country,
            education = education,
            profession = profession,
            company = company,
            annualIncome = annualIncome,
            familyType = "Respectable Family",
            familyValues = familyValues,
            diet = "Vegetarian",
            manglik = "Not specified",
            bio = bio,
            matchScore = matchScore,
            verificationStatus = verificationStatus,
            photoUrl = primary,
            additionalPhotoUrls = additional,
            shieldedPhotoUrls = shieldedPhotoUrls.joinToString(","),
            maritalStatus = maritalStatus,
            avatarColorHex = avatarColorHex,
            initials = initials,
            isShortlisted = isShortlisted,
            isInterestSent = isInterestSent,
            interestStatus = interestStatus,
            isPhotoLocked = isPhotoLocked || shieldedPhotoUrls.isNotEmpty(),
            allowedViewerUids = allowedViewerUids.joinToString(",")
        )
    }

    companion object {
        fun fromProfileEntity(entity: MatrimonyProfileEntity): User {
            val photos = entity.effectivePhotos

            return User(
                id = entity.id,
                name = entity.name,
                age = entity.age,
                gender = entity.gender,
                religion = entity.religion,
                motherTongue = entity.motherTongue,
                caste = entity.caste,
                city = entity.city,
                state = entity.state,
                country = entity.country,
                education = entity.education,
                profession = entity.profession,
                company = entity.company,
                annualIncome = entity.annualIncome,
                height = entity.height,
                maritalStatus = entity.maritalStatus,
                familyValues = entity.familyValues,
                bio = entity.bio,
                matchScore = entity.matchScore,
                isVerified = entity.isVerified,
                verificationStatus = entity.verificationStatus,
                profileImageUrl = entity.photoUrl.takeIf { it.isNotBlank() },
                photoUrls = photos,
                shieldedPhotoUrls = entity.shieldedPhotoList,
                initials = entity.initials,
                avatarColorHex = entity.avatarColorHex,
                isShortlisted = entity.isShortlisted,
                isInterestSent = entity.isInterestSent,
                interestStatus = entity.interestStatus,
                isPhotoLocked = entity.isPhotoLocked,
                allowedViewerUids = entity.allowedViewerUidsList
            )
        }
    }
}
