package com.example.data.firebase.model

import androidx.annotation.Keep
import com.example.data.firebase.util.FirestoreTimestampParser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Firestore model for `blocks/{blockId}`.
 * Persistent block record preventing discovery, interaction, matching, messaging, or calling.
 * Canonical block ID: `${blockerUid}_${blockedUid}`.
 */
@Keep
data class BlockDocument(
    @get:PropertyName("blockId")
    @set:PropertyName("blockId")
    var blockId: String = "",

    @get:PropertyName("blockerUid")
    @set:PropertyName("blockerUid")
    var blockerUid: String = "",

    @get:PropertyName("blockedUid")
    @set:PropertyName("blockedUid")
    var blockedUid: String = "",

    @get:PropertyName("reason")
    @set:PropertyName("reason")
    var reason: String = ""
) {
    @get:Exclude
    @set:Exclude
    var createdAt: Long = 0L

    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAtRaw: Any?
        get() = createdAt
        set(value) {
            createdAt = FirestoreTimestampParser.toEpochMillis(value)
        }

    constructor(
        blockId: String = "",
        blockerUid: String = "",
        blockedUid: String = "",
        reason: String = "",
        createdAt: Long = 0L
    ) : this(
        blockId = blockId,
        blockerUid = blockerUid,
        blockedUid = blockedUid,
        reason = reason
    ) {
        this.createdAt = createdAt
    }

    companion object {
        fun buildBlockId(blockerUid: String, blockedUid: String): String = "${blockerUid}_$blockedUid"

        fun fromDocumentSnapshot(doc: DocumentSnapshot): BlockDocument? {
            if (!doc.exists()) return null
            return parseManually(doc)
        }

        private fun parseManually(doc: DocumentSnapshot): BlockDocument? {
            return try {
                BlockDocument(
                    blockId = doc.id,
                    blockerUid = doc.getString("blockerUid").orEmpty(),
                    blockedUid = doc.getString("blockedUid").orEmpty(),
                    reason = doc.getString("reason").orEmpty(),
                    createdAt = FirestoreTimestampParser.toEpochMillis(doc.get("createdAt"))
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
