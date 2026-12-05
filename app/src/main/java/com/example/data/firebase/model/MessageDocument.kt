package com.example.data.firebase.model

import androidx.annotation.Keep
import com.example.data.firebase.util.FirestoreTimestampParser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Firestore model for `conversations/{conversationId}/messages/{messageId}`.
 * Strictly 1-to-1 between mutually matched participants.
 * Lifecycle: SENT -> DELIVERED -> READ.
 */
@Keep
data class MessageDocument(
    @get:PropertyName("messageId")
    @set:PropertyName("messageId")
    var messageId: String = "",

    @get:PropertyName("conversationId")
    @set:PropertyName("conversationId")
    var conversationId: String = "",

    @get:PropertyName("senderUid")
    @set:PropertyName("senderUid")
    var senderUid: String = "",

    @get:PropertyName("receiverUid")
    @set:PropertyName("receiverUid")
    var receiverUid: String = "",

    @get:PropertyName("body")
    @set:PropertyName("body")
    var body: String = "",

    @get:PropertyName("status")
    @set:PropertyName("status")
    var status: String = STATUS_SENT,

    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAt: Long = 0L,

    @get:PropertyName("deliveredAt")
    @set:PropertyName("deliveredAt")
    var deliveredAt: Long? = null,

    @get:PropertyName("readAt")
    @set:PropertyName("readAt")
    var readAt: Long? = null,

    @get:PropertyName("type")
    @set:PropertyName("type")
    var type: String = TYPE_TEXT,

    @get:PropertyName("mediaUrl")
    @set:PropertyName("mediaUrl")
    var mediaUrl: String? = null,

    @get:PropertyName("audioUrl")
    @set:PropertyName("audioUrl")
    var audioUrl: String? = null,

    @get:PropertyName("durationSeconds")
    @set:PropertyName("durationSeconds")
    var durationSeconds: Int? = null
) {
    /**
     * Backward-compatible raw timestamp getter/setter for tests and external callers.
     * Excluded from Firestore POJO serialization to ensure unambiguous integer wire representation.
     */
    @get:Exclude
    @set:Exclude
    var createdAtRaw: Any?
        get() = createdAt
        set(value) {
            createdAt = FirestoreTimestampParser.toEpochMillis(value)
        }

    @get:Exclude
    @set:Exclude
    var deliveredAtRaw: Any?
        get() = deliveredAt
        set(value) {
            deliveredAt = FirestoreTimestampParser.toEpochMillisOrNull(value)
        }

    @get:Exclude
    @set:Exclude
    var readAtRaw: Any?
        get() = readAt
        set(value) {
            readAt = FirestoreTimestampParser.toEpochMillisOrNull(value)
        }

    constructor(
        messageId: String = "",
        conversationId: String = "",
        senderUid: String = "",
        receiverUid: String = "",
        body: String = "",
        status: String = STATUS_SENT,
        type: String = TYPE_TEXT,
        mediaUrl: String? = null,
        audioUrl: String? = mediaUrl,
        durationSeconds: Int? = null
    ) : this(
        messageId = messageId,
        conversationId = conversationId,
        senderUid = senderUid,
        receiverUid = receiverUid,
        body = body,
        status = status,
        createdAt = 0L,
        deliveredAt = null,
        readAt = null,
        type = type,
        mediaUrl = mediaUrl,
        audioUrl = audioUrl,
        durationSeconds = durationSeconds
    )

    companion object {
        const val STATUS_SENT = "SENT"
        const val STATUS_DELIVERED = "DELIVERED"
        const val STATUS_READ = "READ"

        const val TYPE_TEXT = "TEXT"
        const val TYPE_AUDIO = "AUDIO"

        fun isValidStatus(status: String): Boolean =
            status == STATUS_SENT || status == STATUS_DELIVERED || status == STATUS_READ

        fun canTransition(
            currentStatus: String,
            targetStatus: String,
            isReceiver: Boolean
        ): Boolean {
            if (!isReceiver) return false

            return when (currentStatus) {
                STATUS_SENT -> targetStatus == STATUS_DELIVERED || targetStatus == STATUS_READ
                STATUS_DELIVERED -> targetStatus == STATUS_READ
                STATUS_READ -> false
                else -> false
            }
        }

        fun fromDocumentSnapshot(doc: DocumentSnapshot): MessageDocument? {
            if (!doc.exists()) return null
            return parseManually(doc)
        }

        private fun parseManually(doc: DocumentSnapshot): MessageDocument? {
            return try {
                val durLong = doc.getLong("durationSeconds")
                val durInt = (doc.get("durationSeconds") as? Number)?.toInt() ?: durLong?.toInt()
                val audioOrMediaUrl = doc.getString("audioUrl")?.takeIf { it.isNotBlank() } ?: doc.getString("mediaUrl")
                val resolvedConversationId = doc.getString("conversationId")
                    ?.takeIf { it.isNotBlank() }
                    ?: doc.reference.parent.parent?.id.orEmpty()
                MessageDocument(
                    messageId = doc.id,
                    conversationId = resolvedConversationId,
                    senderUid = doc.getString("senderUid").orEmpty(),
                    receiverUid = doc.getString("receiverUid").orEmpty(),
                    body = doc.getString("body").orEmpty(),
                    status = doc.getString("status") ?: STATUS_SENT,
                    createdAt = FirestoreTimestampParser.toEpochMillis(doc.get("createdAt")),
                    deliveredAt = FirestoreTimestampParser.toEpochMillisOrNull(doc.get("deliveredAt")),
                    readAt = FirestoreTimestampParser.toEpochMillisOrNull(doc.get("readAt")),
                    type = doc.getString("type") ?: TYPE_TEXT,
                    mediaUrl = audioOrMediaUrl,
                    audioUrl = audioOrMediaUrl,
                    durationSeconds = durInt
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
