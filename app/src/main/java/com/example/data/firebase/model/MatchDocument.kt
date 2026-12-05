package com.example.data.firebase.model

import androidx.annotation.Keep
import com.example.data.firebase.util.FirestoreTimestampParser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Firestore model for `matches/{matchId}`.
 * Authoritative mutual match record created when an interest request is mutually accepted.
 * Enables 1-to-1 conversation creation and authorized communication between candidates.
 *
 * NOTE: Match creation is server-authoritative. Clients must not be permitted to
 * manufacture arbitrary match records.
 */
@Keep
data class MatchDocument(
    @get:PropertyName("matchId")
    @set:PropertyName("matchId")
    var matchId: String = "",

    @get:PropertyName("participantUids")
    @set:PropertyName("participantUids")
    var participantUids: List<String> = emptyList(),

    @get:PropertyName("user1Uid")
    @set:PropertyName("user1Uid")
    var user1Uid: String = "",

    @get:PropertyName("user2Uid")
    @set:PropertyName("user2Uid")
    var user2Uid: String = "",

    @get:PropertyName("participantUidA")
    @set:PropertyName("participantUidA")
    var participantUidA: String = "",

    @get:PropertyName("participantUidB")
    @set:PropertyName("participantUidB")
    var participantUidB: String = "",

    @get:PropertyName("matchScore")
    @set:PropertyName("matchScore")
    var matchScore: Int = 0,

    @get:PropertyName("kundaliGunas")
    @set:PropertyName("kundaliGunas")
    var kundaliGunas: Int = 0,

    @get:PropertyName("status")
    @set:PropertyName("status")
    var status: String = STATUS_ACTIVE,

    @get:PropertyName("isActive")
    @set:PropertyName("isActive")
    var isActive: Boolean = true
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
        matchId: String = "",
        participantUids: List<String> = emptyList(),
        user1Uid: String = "",
        user2Uid: String = "",
        participantUidA: String = "",
        participantUidB: String = "",
        matchScore: Int = 0,
        kundaliGunas: Int = 0,
        status: String = STATUS_ACTIVE,
        isActive: Boolean = true,
        createdAt: Long = 0L
    ) : this(
        matchId = matchId,
        participantUids = participantUids,
        user1Uid = user1Uid,
        user2Uid = user2Uid,
        participantUidA = participantUidA,
        participantUidB = participantUidB,
        matchScore = matchScore,
        kundaliGunas = kundaliGunas,
        status = status,
        isActive = isActive
    ) {
        this.createdAt = createdAt
    }

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"

        /**
         * Deterministic match ID for any pair of user UIDs.
         * Enforces min(uidA, uidB) + "_" + max(uidA, uidB).
         * Guarantees a stable, collision-free single document per mutual pair.
         */
        fun buildMatchId(uidA: String, uidB: String): String =
            if (uidA < uidB) "${uidA}_$uidB" else "${uidB}_$uidA"

        /**
         * Safely parses a [DocumentSnapshot] into a [MatchDocument], resilient to
         * createdAt being stored as Timestamp, Long, or Date.
         */
        fun fromDocumentSnapshot(doc: DocumentSnapshot): MatchDocument? {
            if (!doc.exists()) return null
            return parseManually(doc)
        }

        private fun parseManually(doc: DocumentSnapshot): MatchDocument? {
            return try {
                val participantUids = (doc.get("participantUids") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                val user1Uid = doc.getString("user1Uid").orEmpty()
                val user2Uid = doc.getString("user2Uid").orEmpty()
                val participantUidA = doc.getString("participantUidA").orEmpty()
                val participantUidB = doc.getString("participantUidB").orEmpty()
                val matchScore = (doc.get("matchScore") as? Number)?.toInt() ?: 0
                val kundaliGunas = (doc.get("kundaliGunas") as? Number)?.toInt() ?: 0
                val status = doc.getString("status") ?: STATUS_ACTIVE
                val isActive = doc.getBoolean("isActive") ?: true
                val createdAt = FirestoreTimestampParser.toEpochMillis(doc.get("createdAt"))

                MatchDocument(
                    matchId = doc.id,
                    participantUids = participantUids,
                    user1Uid = user1Uid,
                    user2Uid = user2Uid,
                    participantUidA = participantUidA,
                    participantUidB = participantUidB,
                    matchScore = matchScore,
                    kundaliGunas = kundaliGunas,
                    status = status,
                    isActive = isActive,
                    createdAt = createdAt
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun getOtherParticipantUid(currentUid: String): String =
        participantUids.firstOrNull { it != currentUid } ?: if (user1Uid == currentUid) user2Uid else user1Uid
}
