package com.example.data.firebase.model

import androidx.annotation.Keep
import com.example.data.firebase.util.FirestoreTimestampParser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Firestore model for `requests/{requestId}`.
 * Directional Express Interest requests between prospective matches.
 * Status lifecycle: PENDING -> ACCEPTED (triggers match creation), DECLINED, or CANCELLED.
 */
@Keep
data class RequestDocument(
    @get:PropertyName("requestId")
    @set:PropertyName("requestId")
    var requestId: String = "",

    @get:PropertyName("senderUid")
    @set:PropertyName("senderUid")
    var senderUid: String = "",

    @get:PropertyName("receiverUid")
    @set:PropertyName("receiverUid")
    var receiverUid: String = "",

    @get:PropertyName("status")
    @set:PropertyName("status")
    var status: String = STATUS_PENDING,

    @get:PropertyName("customNote")
    @set:PropertyName("customNote")
    var customNote: String = "",

    @get:PropertyName("type")
    @set:PropertyName("type")
    var type: String = TYPE_INTEREST
) {
    @get:Exclude
    @set:Exclude
    var createdAt: Long = 0L

    @get:Exclude
    @set:Exclude
    var updatedAt: Long = 0L

    @get:Exclude
    @set:Exclude
    var resolvedAt: Long? = null

    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAtRaw: Any?
        get() = createdAt
        set(value) {
            createdAt = FirestoreTimestampParser.toEpochMillis(value)
        }

    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    var updatedAtRaw: Any?
        get() = updatedAt
        set(value) {
            updatedAt = FirestoreTimestampParser.toEpochMillis(value)
        }

    @get:PropertyName("resolvedAt")
    @set:PropertyName("resolvedAt")
    var resolvedAtRaw: Any?
        get() = resolvedAt
        set(value) {
            resolvedAt = FirestoreTimestampParser.toEpochMillisOrNull(value)
        }

    constructor(
        requestId: String = "",
        senderUid: String = "",
        receiverUid: String = "",
        status: String = STATUS_PENDING,
        customNote: String = "",
        createdAt: Long = 0L,
        updatedAt: Long = 0L,
        resolvedAt: Long? = null,
        type: String = TYPE_INTEREST
    ) : this(
        requestId = requestId,
        senderUid = senderUid,
        receiverUid = receiverUid,
        status = status,
        customNote = customNote,
        type = type
    ) {
        this.createdAt = createdAt
        this.updatedAt = updatedAt
        this.resolvedAt = resolvedAt
    }

    fun isPhotoAccessRequest(): Boolean =
        type == TYPE_PHOTO_ACCESS || requestId.startsWith("photo_")

    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_ACCEPTED = "ACCEPTED"
        const val STATUS_DECLINED = "DECLINED"
        const val STATUS_CANCELLED = "CANCELLED"

        const val TYPE_INTEREST = "INTEREST"
        const val TYPE_PHOTO_ACCESS = "PHOTO_ACCESS_REQUEST"

        /**
         * Deterministic request ID for a directional request from sender to receiver.
         * Enforces that at most one active request document can exist for a given direction.
         */
        fun buildRequestId(senderUid: String, receiverUid: String): String = "${senderUid}_$receiverUid"

        fun buildPhotoAccessRequestId(senderUid: String, receiverUid: String): String = "photo_${senderUid}_$receiverUid"

        fun isValidStatus(status: String): Boolean =
            status == STATUS_PENDING || status == STATUS_ACCEPTED || status == STATUS_DECLINED || status == STATUS_CANCELLED

        fun fromDocumentSnapshot(doc: DocumentSnapshot): RequestDocument? {
            if (!doc.exists()) return null
            return parseManually(doc)
        }

        private fun parseManually(doc: DocumentSnapshot): RequestDocument? {
            return try {
                RequestDocument(
                    requestId = doc.id,
                    senderUid = doc.getString("senderUid").orEmpty(),
                    receiverUid = doc.getString("receiverUid").orEmpty(),
                    status = doc.getString("status") ?: STATUS_PENDING,
                    customNote = doc.getString("customNote").orEmpty(),
                    createdAt = FirestoreTimestampParser.toEpochMillis(doc.get("createdAt")),
                    updatedAt = FirestoreTimestampParser.toEpochMillis(doc.get("updatedAt")),
                    resolvedAt = FirestoreTimestampParser.toEpochMillisOrNull(doc.get("resolvedAt")),
                    type = doc.getString("type") ?: if (doc.id.startsWith("photo_")) TYPE_PHOTO_ACCESS else TYPE_INTEREST
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
