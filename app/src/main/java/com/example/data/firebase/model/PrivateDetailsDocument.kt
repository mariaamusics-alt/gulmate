package com.example.data.firebase.model

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Firestore model for `private_details/{uid}`.
 * Strictly partitioned sensitive/private information.
 * ACCESS: Strictly default-deny.
 * Only the document owner (`request.auth.uid == uid`) may read and write.
 * Cross-user access is never granted by client request.
 */
@Keep
data class PrivateDetailsDocument(
    @get:PropertyName("uid")
    @set:PropertyName("uid")
    var uid: String = "",

    @get:PropertyName("phoneNumber")
    @set:PropertyName("phoneNumber")
    var phoneNumber: String = "",

    @get:PropertyName("email")
    @set:PropertyName("email")
    var email: String = "",

    @get:PropertyName("alternateContactNumber")
    @set:PropertyName("alternateContactNumber")
    var alternateContactNumber: String = "",

    @get:PropertyName("residentialAddress")
    @set:PropertyName("residentialAddress")
    var residentialAddress: String = "",

    @get:PropertyName("exactDateOfBirth")
    @set:PropertyName("exactDateOfBirth")
    var exactDateOfBirth: String = "",

    @get:PropertyName("exactTimeOfBirth")
    @set:PropertyName("exactTimeOfBirth")
    var exactTimeOfBirth: String = "",

    @get:PropertyName("idVerificationDocType")
    @set:PropertyName("idVerificationDocType")
    var idVerificationDocType: String = "", // Aadhaar, PAN, Passport

    @get:PropertyName("idVerificationStatus")
    @set:PropertyName("idVerificationStatus")
    var idVerificationStatus: String = "UNVERIFIED", // UNVERIFIED, PENDING, VERIFIED, REJECTED

    @get:PropertyName("privacySettings")
    @set:PropertyName("privacySettings")
    var privacySettings: Map<String, Boolean> = emptyMap(),

    @ServerTimestamp
    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAt: Date? = null,

    @ServerTimestamp
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    var updatedAt: Date? = null
)
