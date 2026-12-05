package com.example.data.firebase.model

import androidx.annotation.Keep
import com.example.data.firebase.util.FirestoreTimestampParser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Firestore model for `conversations/{conversationId}`.
 * Metadata container for 1-to-1 conversations between verified, mutually matched users.
 * Conversation ID is deterministic: `min(uidA, uidB) + "_" + max(uidA, uidB)`.
 */
@Keep
data class ConversationDocument(
    @get:PropertyName("conversationId")
    @set:PropertyName("conversationId")
    var conversationId: String = "",

    @get:PropertyName("participantUids")
    @set:PropertyName("participantUids")
    var participantUids: List<String> = emptyList(),

    @get:PropertyName("participantUidA")
    @set:PropertyName("participantUidA")
    var participantUidA: String = "",

    @get:PropertyName("participantUidB")
    @set:PropertyName("participantUidB")
    var participantUidB: String = "",

    @get:PropertyName("lastMessageText")
    @set:PropertyName("lastMessageText")
    var lastMessageText: String = "",

    @get:PropertyName("lastMessageSenderUid")
    @set:PropertyName("lastMessageSenderUid")
    var lastMessageSenderUid: String = "",

    @get:PropertyName("unreadCounts")
    @set:PropertyName("unreadCounts")
    var unreadCounts: Map<String, Int> = emptyMap()
) {
    @get:Exclude
    @set:Exclude
    var lastMessageTimestamp: Long = 0L

    @get:Exclude
    @set:Exclude
    var lastMessageAt: Long = 0L

    @get:Exclude
    @set:Exclude
    var createdAt: Long = 0L

    @get:Exclude
    @set:Exclude
    var updatedAt: Long = 0L

    @get:PropertyName("lastMessageTimestamp")
    @set:PropertyName("lastMessageTimestamp")
    var lastMessageTimestampRaw: Any?
        get() = lastMessageTimestamp
        set(value) {
            lastMessageTimestamp = FirestoreTimestampParser.toEpochMillis(value)
        }

    @get:PropertyName("lastMessageAt")
    @set:PropertyName("lastMessageAt")
    var lastMessageAtRaw: Any?
        get() = lastMessageAt
        set(value) {
            lastMessageAt = FirestoreTimestampParser.toEpochMillis(value)
        }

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

    constructor(
        conversationId: String = "",
        participantUids: List<String> = emptyList(),
        participantUidA: String = "",
        participantUidB: String = "",
        lastMessageText: String = "",
        lastMessageSenderUid: String = "",
        lastMessageTimestamp: Long = 0L,
        lastMessageAt: Long = 0L,
        unreadCounts: Map<String, Int> = emptyMap(),
        createdAt: Long = 0L,
        updatedAt: Long = 0L
    ) : this(
        conversationId = conversationId,
        participantUids = participantUids,
        participantUidA = participantUidA,
        participantUidB = participantUidB,
        lastMessageText = lastMessageText,
        lastMessageSenderUid = lastMessageSenderUid,
        unreadCounts = unreadCounts
    ) {
        this.lastMessageTimestamp = lastMessageTimestamp
        this.lastMessageAt = lastMessageAt
        this.createdAt = createdAt
        this.updatedAt = updatedAt
    }

    /**
     * Resolves the counterpart participant UID given the current authenticated user's UID.
     */
    fun getOtherParticipantUid(currentUid: String): String {
        return participantUids.firstOrNull { it != currentUid }
            ?: if (participantUidA == currentUid) participantUidB else participantUidA
    }

    /**
     * Checks whether the specified UID is an authorized participant in this conversation.
     */
    fun isParticipant(uid: String): Boolean {
        return participantUids.contains(uid) || participantUidA == uid || participantUidB == uid
    }

    companion object {
        /**
         * Helper to construct a canonical, deterministic conversation ID from two UIDs.
         */
        fun buildDeterministicId(uidA: String, uidB: String): String {
            return if (uidA < uidB) "${uidA}_$uidB" else "${uidB}_$uidA"
        }

        fun fromDocumentSnapshot(doc: DocumentSnapshot): ConversationDocument? {
            if (!doc.exists()) return null
            return parseManually(doc)
        }

        private fun parseManually(doc: DocumentSnapshot): ConversationDocument? {
            return try {
                val participantUids = (doc.get("participantUids") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                val unreadCountsRaw = (doc.get("unreadCounts") as? Map<*, *>) ?: emptyMap<String, Any>()
                val unreadCounts = unreadCountsRaw.mapNotNull { (k, v) ->
                    val key = k?.toString() ?: return@mapNotNull null
                    val count = (v as? Number)?.toInt() ?: 0
                    key to count
                }.toMap()

                ConversationDocument(
                    conversationId = doc.id,
                    participantUids = participantUids,
                    participantUidA = doc.getString("participantUidA").orEmpty(),
                    participantUidB = doc.getString("participantUidB").orEmpty(),
                    lastMessageText = doc.getString("lastMessageText").orEmpty(),
                    lastMessageSenderUid = doc.getString("lastMessageSenderUid").orEmpty(),
                    lastMessageTimestamp = FirestoreTimestampParser.toEpochMillis(doc.get("lastMessageTimestamp")),
                    lastMessageAt = FirestoreTimestampParser.toEpochMillis(doc.get("lastMessageAt")),
                    unreadCounts = unreadCounts,
                    createdAt = FirestoreTimestampParser.toEpochMillis(doc.get("createdAt")),
                    updatedAt = FirestoreTimestampParser.toEpochMillis(doc.get("updatedAt"))
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
