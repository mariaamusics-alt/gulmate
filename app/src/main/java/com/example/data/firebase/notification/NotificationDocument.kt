package com.example.data.firebase.notification

import com.example.data.firebase.util.FirestoreTimestampParser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Authoritative Firestore document model for notifications in Bandhan Matrimony.
 * Stored at: notifications/{notificationId}
 *
 * All user actions (like, shortlist, connection request, acceptance, match, message)
 * create a strongly typed notification document.
 */
data class NotificationDocument(
    val notificationId: String = "",
    val recipientUid: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorPhotoUrl: String = "",
    val type: String = "", // LIKE, SHORTLIST, CONNECTION_REQUEST, CONNECTION_ACCEPTED, MATCH_CREATED, NEW_MESSAGE
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    val targetType: String = "", // PROFILE, REQUEST, MATCH, CHAT
    val targetId: String = "", // profileId or conversationId or requestId
    val profileUid: String = "",
    val conversationId: String = "",
    val requestId: String = "",
    val matchId: String = "",
    val messageId: String = "",
    val actionStatus: String = "", // PENDING, ACCEPTED, DECLINED (for actionable request notifications)
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    @ServerTimestamp
    val serverTimestamp: Date? = null
) {
    fun isActionableRequestType(): Boolean =
        type == TYPE_CONNECTION_REQUEST ||
            type == TYPE_CHAT_REQUEST ||
            type == TYPE_PHOTO_ACCESS_REQUEST

    companion object {
        const val TYPE_LIKE = "LIKE"
        const val TYPE_SHORTLIST = "SHORTLIST"
        const val TYPE_CONNECTION_REQUEST = "CONNECTION_REQUEST"
        const val TYPE_CONNECTION_ACCEPTED = "CONNECTION_ACCEPTED"
        const val TYPE_CHAT_REQUEST = "CHAT_REQUEST"
        const val TYPE_MATCH_CREATED = "MATCH_CREATED"
        const val TYPE_NEW_MESSAGE = "NEW_MESSAGE"
        const val TYPE_PHOTO_ACCESS_REQUEST = "PHOTO_ACCESS_REQUEST"
        const val TYPE_PHOTO_ACCESS_ACCEPTED = "PHOTO_ACCESS_ACCEPTED"
        const val TYPE_PHOTO_ACCESS_DECLINED = "PHOTO_ACCESS_DECLINED"

        const val TARGET_PROFILE = "PROFILE"
        const val TARGET_REQUEST = "REQUEST"
        const val TARGET_MATCH = "MATCH"
        const val TARGET_CHAT = "CHAT"
        const val TARGET_PHOTO_ACCESS = "PHOTO_ACCESS"

        /**
         * Builds a deterministic notification ID for idempotent creation,
         * preventing duplicate notifications from retries, recompositions, or reconnects.
         */
        fun buildDeterministicId(
            recipientUid: String,
            actorUid: String,
            type: String,
            sourceEventKey: String
        ): String {
            return "${recipientUid}_${type}_${actorUid}_${sourceEventKey}".replace(Regex("[^a-zA-Z0-9_]"), "_")
        }

        fun fromDocumentSnapshot(doc: DocumentSnapshot): NotificationDocument? {
            if (!doc.exists()) return null
            return parseManually(doc)
        }

        private fun parseManually(doc: DocumentSnapshot): NotificationDocument? {
            return try {
                NotificationDocument(
                    notificationId = doc.id,
                    recipientUid = doc.getString("recipientUid").orEmpty(),
                    actorUid = doc.getString("actorUid").orEmpty(),
                    actorName = doc.getString("actorName").orEmpty(),
                    actorPhotoUrl = doc.getString("actorPhotoUrl").orEmpty(),
                    type = doc.getString("type").orEmpty(),
                    title = doc.getString("title").orEmpty(),
                    body = doc.getString("body").orEmpty(),
                    read = doc.getBoolean("read") ?: false,
                    targetType = doc.getString("targetType").orEmpty(),
                    targetId = doc.getString("targetId").orEmpty(),
                    profileUid = doc.getString("profileUid").orEmpty(),
                    conversationId = doc.getString("conversationId").orEmpty(),
                    requestId = doc.getString("requestId").orEmpty(),
                    matchId = doc.getString("matchId").orEmpty(),
                    messageId = doc.getString("messageId").orEmpty(),
                    actionStatus = doc.getString("actionStatus").orEmpty(),
                    createdAtEpochMs = FirestoreTimestampParser.toEpochMillis(doc.get("createdAtEpochMs"))
                        .let { if (it > 0) it else FirestoreTimestampParser.toEpochMillis(doc.get("serverTimestamp")) },
                    serverTimestamp = doc.getDate("serverTimestamp")
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
