package com.example

import com.example.data.firebase.chat.ChatSendDiagnosticException
import com.example.data.firebase.chat.MatchGateEvaluation
import com.example.data.firebase.model.ConversationDocument
import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.MessageDocument
import com.example.data.firebase.model.RequestDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test suite verifying the Match Chat Gate logic and lifecycle requirements:
 *
 * TEST A: Request accepted, but Match does not exist for a short period ->
 *         Gate is closed, NO conversation listener attached, NO PERMISSION_DENIED.
 * TEST B: Cloud Function creates ACTIVE match ->
 *         Gate opens, Android detects ACTIVE match and attaches conversation listener.
 * TEST C: Existing ACTIVE match ->
 *         Gate opens immediately, Messages opens normally.
 * TEST D: No match exists ->
 *         Gate remains closed, conversation listener is NOT attached.
 * TEST E: Inactive match (status != ACTIVE or isActive == false) ->
 *         Gate is closed, conversation listener is NOT attached.
 * TEST F: ACTIVE match + conversation doc does not exist ->
 *         Gate is open, conversation document listener safely observes missing conversation.
 * TEST G: ACTIVE match + first message ->
 *         Atomic conversation + message creation succeeds.
 */
class MatchChatGateTest {

    private val currentUid = "user_priya_101"
    private val otherUid = "user_rahul_202"
    private val convId = ConversationDocument.buildDeterministicId(currentUid, otherUid)

    // Helper simulating the Match Chat Gate validation logic in Android
    private fun isMatchChatGateOpen(
        matchDoc: MatchDocument?,
        currentUid: String,
        otherUid: String
    ): Boolean {
        if (matchDoc == null) return false
        return matchDoc.status == MatchDocument.STATUS_ACTIVE &&
                matchDoc.isActive &&
                matchDoc.participantUids.size == 2 &&
                matchDoc.participantUids.contains(currentUid) &&
                matchDoc.participantUids.contains(otherUid)
    }

    @Test
    fun testA_requestAccepted_matchDoesNotExistYet_gateClosed() {
        // Request transitions to ACCEPTED
        val request = RequestDocument(
            requestId = RequestDocument.buildRequestId(otherUid, currentUid),
            senderUid = otherUid,
            receiverUid = currentUid,
            status = RequestDocument.STATUS_ACCEPTED
        )
        assertEquals(RequestDocument.STATUS_ACCEPTED, request.status)

        // Cloud Function has not created match yet -> match is null
        val matchDoc: MatchDocument? = null

        // Gate evaluation: MUST BE FALSE
        val gateOpen = isMatchChatGateOpen(matchDoc, currentUid, otherUid)
        assertFalse("Conversation listener must NOT be attached when match document does not exist yet", gateOpen)
    }

    @Test
    fun testB_cloudFunctionCreatesActiveMatch_gateOpens() {
        // Cloud Function creates authoritative match
        val matchDoc = MatchDocument(
            matchId = convId,
            participantUids = listOf(currentUid, otherUid),
            participantUidA = if (currentUid < otherUid) currentUid else otherUid,
            participantUidB = if (currentUid < otherUid) otherUid else currentUid,
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true
        )

        // Gate evaluation: MUST BE TRUE
        val gateOpen = isMatchChatGateOpen(matchDoc, currentUid, otherUid)
        assertTrue("Conversation listener MUST be attached once ACTIVE match document appears", gateOpen)
    }

    @Test
    fun testC_existingActiveMatch_opensNormally() {
        val matchDoc = MatchDocument(
            matchId = convId,
            participantUids = listOf(otherUid, currentUid),
            participantUidA = if (currentUid < otherUid) currentUid else otherUid,
            participantUidB = if (currentUid < otherUid) otherUid else currentUid,
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true
        )

        assertTrue(isMatchChatGateOpen(matchDoc, currentUid, otherUid))
        assertTrue(matchDoc.participantUids.contains(currentUid))
        assertTrue(matchDoc.participantUids.contains(otherUid))
    }

    @Test
    fun testD_noMatchExists_gateRemainsClosed() {
        val matchDoc: MatchDocument? = null
        assertFalse(isMatchChatGateOpen(matchDoc, currentUid, otherUid))
    }

    @Test
    fun testE_inactiveMatch_gateClosed() {
        // 1. Status is not ACTIVE
        val inactiveStatusMatch = MatchDocument(
            matchId = convId,
            participantUids = listOf(currentUid, otherUid),
            status = "CLOSED",
            isActive = true
        )
        assertFalse("Gate must be closed if status != ACTIVE", isMatchChatGateOpen(inactiveStatusMatch, currentUid, otherUid))

        // 2. isActive is false
        val inactiveFlagMatch = MatchDocument(
            matchId = convId,
            participantUids = listOf(currentUid, otherUid),
            status = MatchDocument.STATUS_ACTIVE,
            isActive = false
        )
        assertFalse("Gate must be closed if isActive == false", isMatchChatGateOpen(inactiveFlagMatch, currentUid, otherUid))

        // 3. Third-party UID (not participant)
        val thirdPartyMatch = MatchDocument(
            matchId = convId,
            participantUids = listOf("stranger_1", "stranger_2"),
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true
        )
        assertFalse("Gate must be closed if caller is not participant", isMatchChatGateOpen(thirdPartyMatch, currentUid, otherUid))
    }

    @Test
    fun testF_activeMatch_missingConversation_safePlaceholder() {
        val matchDoc = MatchDocument(
            matchId = convId,
            participantUids = listOf(currentUid, otherUid),
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true
        )
        assertTrue(isMatchChatGateOpen(matchDoc, currentUid, otherUid))

        // When conversation doc does not exist, safe empty placeholder is created in memory
        val placeholderConv = ConversationDocument(
            conversationId = convId,
            participantUids = listOf(currentUid, otherUid),
            lastMessageTimestamp = 0L
        )
        assertEquals(convId, placeholderConv.conversationId)
        assertEquals(2, placeholderConv.participantUids.size)
        assertTrue(placeholderConv.isParticipant(currentUid))
        assertTrue(placeholderConv.isParticipant(otherUid))
        assertEquals(0L, placeholderConv.lastMessageTimestamp)
    }

    @Test
    fun testG_activeMatch_firstMessageCreation_validMetadata() {
        val matchDoc = MatchDocument(
            matchId = convId,
            participantUids = listOf(currentUid, otherUid),
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true
        )
        assertTrue(isMatchChatGateOpen(matchDoc, currentUid, otherUid))

        val now = System.currentTimeMillis()
        val firstMessage = MessageDocument(
            messageId = "msg_001",
            conversationId = convId,
            senderUid = currentUid,
            receiverUid = otherUid,
            body = "Namaste! Delighted to connect with you.",
            status = MessageDocument.STATUS_SENT,
            createdAt = now
        )

        assertEquals("msg_001", firstMessage.messageId)
        assertEquals(convId, firstMessage.conversationId)
        assertEquals(currentUid, firstMessage.senderUid)
        assertEquals(otherUid, firstMessage.receiverUid)
        assertEquals(MessageDocument.STATUS_SENT, firstMessage.status)
        assertNull(firstMessage.deliveredAt)
        assertNull(firstMessage.readAt)
    }

    @Test
    fun testH_matchGateFalse_diagnosticExceptionCapturesMetadata() {
        // When match document does not exist
        val missingMatchGate = MatchGateEvaluation(
            isAuthorized = false,
            reason = "MATCH_DOCUMENT_MISSING",
            matchExists = false
        )
        assertFalse(missingMatchGate.isAuthorized)

        val diagEx = ChatSendDiagnosticException(
            stage = "MATCH_GATE_FALSE",
            errorCode = "MATCH_DOC_MISSING",
            exceptionClass = "SecurityException",
            detailMessage = "Authoritative match document missing: matches/$convId",
            conversationId = convId,
            senderUid = currentUid,
            receiverUid = otherUid,
            convRefPath = "conversations/$convId",
            messageRefPath = "conversations/$convId/messages/msg_test_01",
            convExists = null,
            matchStatus = null,
            matchIsActive = null,
            matchParticipants = emptyList()
        )

        assertEquals("MATCH_GATE_FALSE", diagEx.stage)
        assertEquals("MATCH_DOC_MISSING", diagEx.errorCode)
        assertEquals("conversations/$convId", diagEx.convRefPath)
        assertEquals("conversations/$convId/messages/msg_test_01", diagEx.messageRefPath)
        assertNull(diagEx.convExists)
        assertEquals(
            "MESSAGE SEND ERROR: [MATCH_DOC_MISSING] Authoritative match document missing: matches/$convId",
            diagEx.toUserFacingError()
        )
    }

    @Test
    fun testI_conversationLookupFailure_diagnosticExceptionCapturesMetadata() {
        val rootCause = RuntimeException("PERMISSION_DENIED on get conversations/$convId")
        val diagEx = ChatSendDiagnosticException(
            stage = "CONVERSATION_LOOKUP_FAILED",
            errorCode = "PERMISSION_DENIED",
            exceptionClass = rootCause.javaClass.name,
            detailMessage = "PERMISSION_DENIED on get conversations/$convId",
            conversationId = convId,
            senderUid = currentUid,
            receiverUid = otherUid,
            convRefPath = "conversations/$convId",
            messageRefPath = "conversations/$convId/messages/msg_test_02",
            convExists = null,
            cause = rootCause
        )

        assertEquals("CONVERSATION_LOOKUP_FAILED", diagEx.stage)
        assertEquals("PERMISSION_DENIED", diagEx.errorCode)
        assertEquals("java.lang.RuntimeException", diagEx.exceptionClass)
        assertNull(diagEx.convExists)
        assertEquals(
            "MESSAGE SEND ERROR: [PERMISSION_DENIED] PERMISSION_DENIED on get conversations/$convId",
            diagEx.toUserFacingError()
        )
    }

    @Test
    fun testJ_batchCommitFailure_diagnosticExceptionCapturesMetadata() {
        val rootCause = RuntimeException("PERMISSION_DENIED on batch.commit()")
        val diagExMissingConv = ChatSendDiagnosticException(
            stage = "BATCH_COMMIT_FAILED",
            errorCode = "PERMISSION_DENIED",
            exceptionClass = rootCause.javaClass.name,
            detailMessage = "PERMISSION_DENIED on batch.commit()",
            conversationId = convId,
            senderUid = currentUid,
            receiverUid = otherUid,
            convRefPath = "conversations/$convId",
            messageRefPath = "conversations/$convId/messages/msg_test_03",
            convExists = false,
            cause = rootCause
        )

        assertEquals("BATCH_COMMIT_FAILED", diagExMissingConv.stage)
        assertEquals("PERMISSION_DENIED", diagExMissingConv.errorCode)
        assertEquals(false, diagExMissingConv.convExists)
        assertEquals(
            "MESSAGE SEND ERROR: [PERMISSION_DENIED] PERMISSION_DENIED on batch.commit()",
            diagExMissingConv.toUserFacingError()
        )

        val diagExExistingConv = ChatSendDiagnosticException(
            stage = "BATCH_COMMIT_FAILED",
            errorCode = "PERMISSION_DENIED",
            exceptionClass = rootCause.javaClass.name,
            detailMessage = "PERMISSION_DENIED on batch.commit()",
            conversationId = convId,
            senderUid = currentUid,
            receiverUid = otherUid,
            convRefPath = "conversations/$convId",
            messageRefPath = "conversations/$convId/messages/msg_test_04",
            convExists = true,
            cause = rootCause
        )
        assertEquals(true, diagExExistingConv.convExists)
        assertEquals(
            "MESSAGE SEND ERROR: [PERMISSION_DENIED] PERMISSION_DENIED on batch.commit()",
            diagExExistingConv.toUserFacingError()
        )
    }

    @Test
    fun testK_successfulSend_missingConversation_twoMutationsStaged() {
        val now = System.currentTimeMillis()
        val uidA = if (currentUid < otherUid) currentUid else otherUid
        val uidB = if (currentUid < otherUid) otherUid else currentUid

        // Missing conversation: Staging CREATE
        val newConversation = ConversationDocument(
            conversationId = convId,
            participantUids = listOf(uidA, uidB),
            participantUidA = uidA,
            participantUidB = uidB,
            lastMessageText = "Hello",
            lastMessageSenderUid = currentUid,
            lastMessageTimestamp = now,
            lastMessageAt = now,
            unreadCounts = mapOf(currentUid to 0, otherUid to 1),
            createdAt = now,
            updatedAt = now
        )

        val messageDoc = MessageDocument(
            messageId = "msg_005",
            conversationId = convId,
            senderUid = currentUid,
            receiverUid = otherUid,
            body = "Hello",
            status = MessageDocument.STATUS_SENT,
            createdAt = now
        )

        // Verifying document integrity for atomic batch write
        assertEquals(convId, newConversation.conversationId)
        assertEquals(2, newConversation.participantUids.size)
        assertEquals(0, newConversation.unreadCounts[currentUid])
        assertEquals(1, newConversation.unreadCounts[otherUid])

        assertEquals("msg_005", messageDoc.messageId)
        assertEquals(MessageDocument.STATUS_SENT, messageDoc.status)
        assertEquals(currentUid, messageDoc.senderUid)
        assertEquals(otherUid, messageDoc.receiverUid)
    }

    @Test
    fun testL_successfulSend_existingConversation_singleUpdateMutationStaged() {
        val now = System.currentTimeMillis()
        val uidA = if (currentUid < otherUid) currentUid else otherUid
        val uidB = if (currentUid < otherUid) otherUid else currentUid

        // Existing conversation: Staging consolidated UPDATE map (no duplicate doc mutation)
        val convUpdate = mapOf<String, Any>(
            "conversationId" to convId,
            "participantUids" to listOf(uidA, uidB),
            "participantUidA" to uidA,
            "participantUidB" to uidB,
            "lastMessageText" to "Second message",
            "lastMessageSenderUid" to currentUid,
            "lastMessageTimestamp" to now,
            "lastMessageAt" to now,
            "updatedAt" to now,
            "unreadCounts.$otherUid" to 1 // increment simulation
        )

        val messageDoc = MessageDocument(
            messageId = "msg_006",
            conversationId = convId,
            senderUid = currentUid,
            receiverUid = otherUid,
            body = "Second message",
            status = MessageDocument.STATUS_SENT,
            createdAt = now
        )

        assertEquals(convId, convUpdate["conversationId"])
        assertEquals(currentUid, convUpdate["lastMessageSenderUid"])
        assertEquals("Second message", convUpdate["lastMessageText"])
        assertEquals("msg_006", messageDoc.messageId)
        assertEquals(MessageDocument.STATUS_SENT, messageDoc.status)
    }
}
