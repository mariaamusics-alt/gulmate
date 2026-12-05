package com.example.data.firebase.model

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Firestore model for `users/{uid}`.
 * Represents high-level account lifecycle and canonical identity metadata.
 * Private contact details and candidate matching details are strictly partitioned
 * into `private_details` and `public_profiles`/`detailed_profiles`.
 */
@Keep
data class UserDocument(
    @get:PropertyName("uid")
    @set:PropertyName("uid")
    var uid: String = "",

    @get:PropertyName("email")
    @set:PropertyName("email")
    var email: String = "",

    @get:PropertyName("emailVerified")
    @set:PropertyName("emailVerified")
    var emailVerified: Boolean = false,

    @get:PropertyName("fullName")
    @set:PropertyName("fullName")
    var fullName: String = "",

    @get:PropertyName("phoneNumber")
    @set:PropertyName("phoneNumber")
    var phoneNumber: String = "",

    @get:PropertyName("accountStatus")
    @set:PropertyName("accountStatus")
    var accountStatus: String = "ACTIVE", // ACTIVE, SUSPENDED, DEACTIVATED, DELETED

    @get:PropertyName("profileCompleted")
    @set:PropertyName("profileCompleted")
    var profileCompleted: Boolean = false,

    @get:PropertyName("isVerified")
    @set:PropertyName("isVerified")
    var isVerified: Boolean = false,

    @get:PropertyName("verificationStatus")
    @set:PropertyName("verificationStatus")
    var verificationStatus: String = "NOT_VERIFIED",

    @get:PropertyName("gender")
    @set:PropertyName("gender")
    var gender: String = "", // "GROOM" or "BRIDE"

    @get:PropertyName("role")
    @set:PropertyName("role")
    var role: String = "MEMBER",

    @ServerTimestamp
    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAt: Date? = null,

    @ServerTimestamp
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    var updatedAt: Date? = null,

    @get:PropertyName("lastLoginAt")
    @set:PropertyName("lastLoginAt")
    var lastLoginAt: Long = 0L,

    @get:PropertyName("isPhotoLocked")
    @set:PropertyName("isPhotoLocked")
    var isPhotoLocked: Boolean = false,

    @get:PropertyName("allowedViewerUids")
    @set:PropertyName("allowedViewerUids")
    var allowedViewerUids: List<String> = emptyList(),

    @get:PropertyName("shieldedPhotoUrls")
    @set:PropertyName("shieldedPhotoUrls")
    var shieldedPhotoUrls: List<String> = emptyList(),

    @get:PropertyName("profilePhotoUrl")
    @set:PropertyName("profilePhotoUrl")
    var profilePhotoUrl: String = "",

    @get:PropertyName("photoUrls")
    @set:PropertyName("photoUrls")
    var photoUrls: List<String> = emptyList(),

    @get:PropertyName("photos")
    @set:PropertyName("photos")
    var photos: List<String> = emptyList(),

    @get:PropertyName("selfieUrl")
    @set:PropertyName("selfieUrl")
    var selfieUrl: String = "",

    @get:PropertyName("verificationMatchScore")
    @set:PropertyName("verificationMatchScore")
    var verificationMatchScore: Int = 0,

    @get:PropertyName("verificationReason")
    @set:PropertyName("verificationReason")
    var verificationReason: String = "",

    @get:PropertyName("fcmToken")
    @set:PropertyName("fcmToken")
    var fcmToken: String = "",

    @get:PropertyName("fcmUpdatedAt")
    @set:PropertyName("fcmUpdatedAt")
    var fcmUpdatedAt: Long = 0L
)
