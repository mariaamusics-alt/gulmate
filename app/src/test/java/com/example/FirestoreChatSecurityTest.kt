package com.example

import com.example.data.firebase.model.ConversationDocument
import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.MessageDocument
import com.example.data.local.entity.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focused test suite verifying Phase 6 Chat architecture, deterministic IDs,
 * mutual-match-only authorization rules, and SENT -> DELIVERED -> READ state machine.
 */
class FirestoreChatSecurityTest {

    // =========================================================================
    // 1. DETERMINISTIC CONVERSATION ID TESTS
    // =========================================================================

    @Test
    fun testDeterministicConversationId_isOrderIndependent() {
        val uidA = "usr_aarav_101"
        val uidB = "usr_priya_202"

        val id1 = ConversationDocument.buildDeterministicId(uidA, uidB)
        val id2 = ConversationDocument.buildDeterministicId(uidB, uidA)

        assertEquals("usr_aarav_101_usr_priya_202", id1)
        assertEquals(id1, id2)
    }

    @Test
    fun testDeterministicConversationId_matchesMatchId() {
        val uidA = "usr_deepak_555"
        val uidB = "usr_ananya_333"

        val convId = ConversationDocument.buildDeterministicId(uidA, uidB)
        val matchId = MatchDocument.buildMatchId(uidA, uidB)

        // Conversation ID and Match ID must align identically for 1-to-1 match authorization
        assertEquals(matchId, convId)
    }

    // =========================================================================
    // 2. CONVERSATION DOCUMENT PARTICIPANT RESOLUTION
    // =========================================================================

    @Test
    fun testConversationDocument_participantResolution() {
        val uidA = "user_alpha"
        val uidB = "user_beta"
        val conv = ConversationDocument(
            conversationId = ConversationDocument.buildDeterministicId(uidA, uidB),
            participantUids = listOf(uidA, uidB),
            participantUidA = uidA,
            participantUidB = uidB
        )

        assertTrue(conv.isParticipant(uidA))
        assertTrue(conv.isParticipant(uidB))
        assertFalse(conv.isParticipant("unauthorized_intruder"))

        assertEquals(uidB, conv.getOtherParticipantUid(uidA))
        assertEquals(uidA, conv.getOtherParticipantUid(uidB))
    }

    // =========================================================================
    // 3. MESSAGE STATE MACHINE (SENT -> DELIVERED -> READ)
    // =========================================================================

    @Test
    fun testMessageStateMachine_validTransitionsForReceiver() {
        // Receiver may transition SENT -> DELIVERED
        assertTrue(
            MessageDocument.canTransition(
                currentStatus = MessageDocument.STATUS_SENT,
                targetStatus = MessageDocument.STATUS_DELIVERED,
                isReceiver = true
            )
        )

        // Receiver may transition SENT -> READ directly
        assertTrue(
            MessageDocument.canTransition(
                currentStatus = MessageDocument.STATUS_SENT,
                targetStatus = MessageDocument.STATUS_READ,
                isReceiver = true
            )
        )

        // Receiver may transition DELIVERED -> READ
        assertTrue(
            MessageDocument.canTransition(
                currentStatus = MessageDocument.STATUS_DELIVERED,
                targetStatus = MessageDocument.STATUS_READ,
                isReceiver = true
            )
        )
    }

    @Test
    fun testMessageStateMachine_senderCannotAdvanceStatus() {
        // Sender MUST NOT be permitted to mark their own message as DELIVERED
        assertFalse(
            MessageDocument.canTransition(
                currentStatus = MessageDocument.STATUS_SENT,
                targetStatus = MessageDocument.STATUS_DELIVERED,
                isReceiver = false
            )
        )

        // Sender MUST NOT be permitted to mark their own message as READ
        assertFalse(
            MessageDocument.canTransition(
                currentStatus = MessageDocument.STATUS_SENT,
                targetStatus = MessageDocument.STATUS_READ,
                isReceiver = false
            )
        )
    }

    @Test
    fun testMessageStateMachine_terminalReadCannotMoveBackwards() {
        // READ status is terminal: cannot transition back to DELIVERED or SENT
        assertFalse(
            MessageDocument.canTransition(
                currentStatus = MessageDocument.STATUS_READ,
                targetStatus = MessageDocument.STATUS_SENT,
                isReceiver = true
            )
        )

        assertFalse(
            MessageDocument.canTransition(
                currentStatus = MessageDocument.STATUS_READ,
                targetStatus = MessageDocument.STATUS_DELIVERED,
                isReceiver = true
            )
        )
    }

    @Test
    fun testMessageDocument_statusValidity() {
        assertTrue(MessageDocument.isValidStatus(MessageDocument.STATUS_SENT))
        assertTrue(MessageDocument.isValidStatus(MessageDocument.STATUS_DELIVERED))
        assertTrue(MessageDocument.isValidStatus(MessageDocument.STATUS_READ))
        assertFalse(MessageDocument.isValidStatus("UNKNOWN_STATUS"))
        assertFalse(MessageDocument.isValidStatus(""))
    }

    // =========================================================================
    // 4. ROOM ENTITY ENRICHMENT & IMMUTABILITY
    // =========================================================================

    @Test
    fun testMessageEntity_roomDefaultsAndLifecycle() {
        val entity = MessageEntity(
            id = 1L,
            profileId = "target_profile_789",
            senderName = "Aarav",
            text = "Namaste! Delighted to connect with you.",
            isFromUser = true,
            cloudMessageId = "msg_cloud_12345",
            conversationId = "usr_111_usr_222",
            senderUid = "usr_111",
            receiverUid = "usr_222",
            status = MessageDocument.STATUS_SENT
        )

        assertEquals("target_profile_789", entity.profileId)
        assertEquals(MessageDocument.STATUS_SENT, entity.status)
        assertEquals("msg_cloud_12345", entity.cloudMessageId)
        assertEquals("usr_111_usr_222", entity.conversationId)
        assertTrue(entity.isFromUser)

        // Simulate delivery and read transitions
        val deliveredEntity = entity.copy(
            status = MessageDocument.STATUS_DELIVERED,
            deliveredAt = 1710000000000L
        )
        assertEquals(MessageDocument.STATUS_DELIVERED, deliveredEntity.status)
        assertNotNull(deliveredEntity.deliveredAt)

        val readEntity = deliveredEntity.copy(
            status = MessageDocument.STATUS_READ,
            readAt = 1710000060000L
        )
        assertEquals(MessageDocument.STATUS_READ, readEntity.status)
        assertNotNull(readEntity.readAt)
    }
}
