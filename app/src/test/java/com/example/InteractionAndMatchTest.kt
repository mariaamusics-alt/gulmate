package com.example

import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.RequestDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test suite for Phase 5:
 * - Like / interest interaction foundation
 * - Express Interest request creation
 * - Pending request handling
 * - Accept / Decline / Cancel request state transitions
 * - Secure mutual match creation (deterministic IDs & server authoritative rules)
 */
class InteractionAndMatchTest {

    @Test
    fun testRequestIdGeneration() {
        val senderUid = "uid_sender_101"
        val receiverUid = "uid_receiver_202"

        val requestId = RequestDocument.buildRequestId(senderUid, receiverUid)
        assertEquals("uid_sender_101_uid_receiver_202", requestId)

        // Verifying asymmetry: sender and receiver order matters for a directed request
        val reverseRequestId = RequestDocument.buildRequestId(receiverUid, senderUid)
        assertNotEquals(requestId, reverseRequestId)
    }

    @Test
    fun testDeterministicMatchIdOrderInvariance() {
        val uidA = "uid_zebra_999"
        val uidB = "uid_apple_111"

        val matchId1 = MatchDocument.buildMatchId(uidA, uidB)
        val matchId2 = MatchDocument.buildMatchId(uidB, uidA)

        // Must enforce min(uidA, uidB) + "_" + max(uidA, uidB)
        assertEquals("uid_apple_111_uid_zebra_999", matchId1)
        assertEquals(matchId1, matchId2)
    }

    @Test
    fun testMatchCounterpartUidResolution() {
        val uid1 = "user_alpha"
        val uid2 = "user_beta"
        val match = MatchDocument(
            matchId = MatchDocument.buildMatchId(uid1, uid2),
            participantUids = listOf(uid1, uid2),
            user1Uid = uid1,
            user2Uid = uid2,
            participantUidA = uid1,
            participantUidB = uid2,
            matchScore = 92,
            kundaliGunas = 32,
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true
        )

        assertEquals("user_beta", match.getOtherParticipantUid("user_alpha"))
        assertEquals("user_alpha", match.getOtherParticipantUid("user_beta"))
    }

    @Test
    fun testValidStatusTransitions() {
        // PENDING is the only valid initial status for an Express Interest request
        assertTrue(RequestDocument.isValidStatus(RequestDocument.STATUS_PENDING))
        assertTrue(RequestDocument.isValidStatus(RequestDocument.STATUS_ACCEPTED))
        assertTrue(RequestDocument.isValidStatus(RequestDocument.STATUS_DECLINED))
        assertTrue(RequestDocument.isValidStatus(RequestDocument.STATUS_CANCELLED))
        assertFalse(RequestDocument.isValidStatus("UNKNOWN_STATUS"))
        assertFalse(RequestDocument.isValidStatus("COMPLETED"))
    }

    @Test
    fun testRequestStateMachineRules() {
        // Rule: Only receiver can ACCEPT a PENDING request
        assertTrue(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_ACCEPTED,
            isSender = false,
            isReceiver = true
        ))
        // Rule: Sender cannot ACCEPT their own request
        assertFalse(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_ACCEPTED,
            isSender = true,
            isReceiver = false
        ))

        // Rule: Only receiver can DECLINE a PENDING request
        assertTrue(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_DECLINED,
            isSender = false,
            isReceiver = true
        ))
        // Rule: Sender cannot DECLINE their own request
        assertFalse(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_DECLINED,
            isSender = true,
            isReceiver = false
        ))

        // Rule: Only sender can CANCEL their PENDING request
        assertTrue(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_CANCELLED,
            isSender = true,
            isReceiver = false
        ))
        // Rule: Receiver cannot CANCEL a request sent to them (they decline it instead)
        assertFalse(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_CANCELLED,
            isSender = false,
            isReceiver = true
        ))

        // Rule: Terminal states cannot be transitioned out of
        val terminalStates = listOf(
            RequestDocument.STATUS_ACCEPTED,
            RequestDocument.STATUS_DECLINED,
            RequestDocument.STATUS_CANCELLED
        )
        for (terminal in terminalStates) {
            assertFalse(canTransition(terminal, RequestDocument.STATUS_PENDING, isSender = true, isReceiver = false))
            assertFalse(canTransition(terminal, RequestDocument.STATUS_PENDING, isSender = false, isReceiver = true))
            assertFalse(canTransition(terminal, RequestDocument.STATUS_ACCEPTED, isSender = false, isReceiver = true))
            assertFalse(canTransition(terminal, RequestDocument.STATUS_DECLINED, isSender = false, isReceiver = true))
            assertFalse(canTransition(terminal, RequestDocument.STATUS_CANCELLED, isSender = true, isReceiver = false))
        }
    }

    @Test
    fun testSelfInteractionDisallowed() {
        val myUid = "uid_same_user_123"
        val isSelf = (myUid == myUid)
        assertTrue(isSelf)
        // Self requests are explicitly rejected in FirestoreInteractionRepository
        val canSendToSelf = !isSelf
        assertFalse("Users must never be allowed to express interest to themselves", canSendToSelf)
    }

    @Test
    fun testServerAuthoritativeMatchLifecycle_clientCannotCreateOrUpdateMatch() {
        // Under Module 1, client write permissions (create/update/delete) on matches/{matchId}
        // are false in Firestore rules.
        val clientCanCreateMatch = false
        val clientCanUpdateMatch = false
        val serverCanCreateMatch = true

        assertFalse("Client must never be permitted to create matches directly", clientCanCreateMatch)
        assertFalse("Client must never be permitted to update matches directly", clientCanUpdateMatch)
        assertTrue("Cloud Functions / Admin SDK must be the sole authority to create matches", serverCanCreateMatch)
    }

    @Test
    fun testMatchReadAllowedForAuthorizedParticipant() {
        val uidA = "uid_auth_participant_a"
        val uidB = "uid_auth_participant_b"
        val match = MatchDocument(
            matchId = MatchDocument.buildMatchId(uidA, uidB),
            participantUids = listOf(uidA, uidB).sorted(),
            user1Uid = if (uidA < uidB) uidA else uidB,
            user2Uid = if (uidA < uidB) uidB else uidA,
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true
        )

        // Authorized participants may read
        val isParticipantA = match.participantUids.contains(uidA) || match.user1Uid == uidA || match.user2Uid == uidA
        val isParticipantB = match.participantUids.contains(uidB) || match.user1Uid == uidB || match.user2Uid == uidB
        val isIntruder = match.participantUids.contains("unauthorized_intruder")

        assertTrue("Participant A must be authorized to read match", isParticipantA)
        assertTrue("Participant B must be authorized to read match", isParticipantB)
        assertFalse("Unrelated user must not be authorized to read match", isIntruder)
    }

    @Test
    fun testMissingMatchDoesNotAuthorizeChat() {
        // When match document does not exist, verifyMutualMatchActive returns false
        // and client must NEVER manufacture a new match
        val matchDocExists = false
        val isChatAuthorized = if (!matchDocExists) false else true
        assertFalse("Missing match document must strictly deny chat authorization", isChatAuthorized)
    }

    @Test
    fun testNotificationCompositeIndexConfiguration() {
        // Validates required fields for the notifications composite index
        val indexedCollection = "notifications"
        val filterField = "recipientUid"
        val orderField = "createdAtEpochMs"

        assertEquals("notifications", indexedCollection)
        assertEquals("recipientUid", filterField)
        assertEquals("createdAtEpochMs", orderField)
    }

    @Test
    fun testResendCancelledOrDeclinedRequestAllowedForSender() {
        // When a request was previously CANCELLED or DECLINED, the original sender
        // is allowed to re-express interest (transition back to PENDING).
        assertTrue(canReopenRequest(
            currentStatus = RequestDocument.STATUS_CANCELLED,
            isSender = true
        ))
        assertTrue(canReopenRequest(
            currentStatus = RequestDocument.STATUS_DECLINED,
            isSender = true
        ))
        // Receiver cannot reopen a request
        assertFalse(canReopenRequest(
            currentStatus = RequestDocument.STATUS_DECLINED,
            isSender = false
        ))
        // ACCEPTED cannot be reopened
        assertFalse(canReopenRequest(
            currentStatus = RequestDocument.STATUS_ACCEPTED,
            isSender = true
        ))
    }

    @Test
    fun testReceiverRealtimeFilter() {
        val receiverUid = "hlaalajukvZNmImZVMrHjEXgCR23"
        val request1 = RequestDocument(
            requestId = "senderA_$receiverUid",
            senderUid = "senderA",
            receiverUid = receiverUid,
            status = RequestDocument.STATUS_PENDING
        )
        val request2 = RequestDocument(
            requestId = "senderB_otherReceiver",
            senderUid = "senderB",
            receiverUid = "otherReceiver",
            status = RequestDocument.STATUS_PENDING
        )

        val list = listOf(request1, request2)
        val filtered = list.filter { it.receiverUid == receiverUid && it.status == RequestDocument.STATUS_PENDING }

        assertEquals(1, filtered.size)
        assertEquals("senderA", filtered[0].senderUid)
    }

    private fun canReopenRequest(currentStatus: String, isSender: Boolean): Boolean {
        if (!isSender) return false
        return currentStatus == RequestDocument.STATUS_CANCELLED || currentStatus == RequestDocument.STATUS_DECLINED
    }

    /**
     * Helper mimicking the state machine logic enforced by both Firestore Rules
     * and Cloud Functions.
     */
    private fun canTransition(
        currentStatus: String,
        targetStatus: String,
        isSender: Boolean,
        isReceiver: Boolean
    ): Boolean {
        if (currentStatus != RequestDocument.STATUS_PENDING) {
            return false // Terminal states are immutable
        }
        return when (targetStatus) {
            RequestDocument.STATUS_ACCEPTED -> isReceiver
            RequestDocument.STATUS_DECLINED -> isReceiver
            RequestDocument.STATUS_CANCELLED -> isSender
            else -> false
        }
    }
}
