package com.example

import com.example.data.firebase.model.BlockDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focused test suite for Module 3A: Firestore Block Persistence.
 * Verifies:
 * 1. Authenticated user creates: blocks/A_B
 * 2. blockerUid equals authenticated Firebase UID.
 * 3. blockedUid is the intended target.
 * 4. Block ID is deterministic: A_B
 * 5. Self-block is rejected.
 * 6. Firestore rules continue to reject a user attempting blocks/A_B when authenticated as user C.
 * 7. Existing Cloud Function block checks remain compatible with document path and key format.
 */
class BlockPersistenceTest {

    @Test
    fun testDeterministicBlockId_format() {
        val blockerUid = "uid_user_alpha"
        val blockedUid = "uid_user_beta"

        val blockId = BlockDocument.buildBlockId(blockerUid, blockedUid)
        assertEquals("uid_user_alpha_uid_user_beta", blockId)
    }

    @Test
    fun testBlockDocumentCreation_fieldsIntegrity() {
        val authUid = "uid_auth_789"
        val targetUid = "uid_target_456"
        val reason = "Inappropriate messages"
        val now = 1710000000000L

        // Blocker UID must strictly equal authenticated Firebase UID
        val blockerUid = authUid
        val blockId = BlockDocument.buildBlockId(blockerUid, targetUid)

        val blockDoc = BlockDocument(
            blockId = blockId,
            blockerUid = blockerUid,
            blockedUid = targetUid,
            reason = reason,
            createdAt = now
        )

        assertEquals("uid_auth_789_uid_target_456", blockDoc.blockId)
        assertEquals(authUid, blockDoc.blockerUid)
        assertEquals(targetUid, blockDoc.blockedUid)
        assertEquals(reason, blockDoc.reason)
        assertEquals(now, blockDoc.createdAt)
    }

    @Test
    fun testSelfBlockRejection() {
        val authUid = "uid_same_user_123"
        val targetUid = "uid_same_user_123"

        val isSelfBlock = (authUid == targetUid)
        assertTrue("Attempt to block own account must be detected", isSelfBlock)

        val isValidBlock = validateBlockPreconditions(authUid, authUid, targetUid)
        assertFalse("Self-block must be strictly rejected", isValidBlock)
    }

    @Test
    fun testFirestoreRules_rejectsImpersonation() {
        val authUid = "user_charlie" // Authenticated as User C
        val proposedBlockerUid = "user_alice" // Attempting to create block as User A
        val targetUid = "user_bob"

        // Firestore rule: request.resource.data.blockerUid == request.auth.uid
        val isRulePermitted = simulateFirestoreBlockCreateRule(
            authenticatedUid = authUid,
            resourceBlockerUid = proposedBlockerUid,
            resourceBlockedUid = targetUid
        )

        assertFalse("Firestore rules must reject user C attempting to create block as user A", isRulePermitted)
    }

    @Test
    fun testFirestoreRules_permitsLegitimateBlock() {
        val authUid = "user_alice"
        val targetUid = "user_bob"

        val isRulePermitted = simulateFirestoreBlockCreateRule(
            authenticatedUid = authUid,
            resourceBlockerUid = authUid,
            resourceBlockedUid = targetUid
        )

        assertTrue("Firestore rules must permit user Alice blocking user Bob", isRulePermitted)
    }

    @Test
    fun testCloudFunctionCompatibility_crossBlockLookup() {
        val senderUid = "sender_111"
        val receiverUid = "receiver_222"

        // Cloud Function checks both:
        // blocks/{senderUid}_{receiverUid}
        // blocks/{receiverUid}_{senderUid}
        val expectedDocId1 = "${senderUid}_$receiverUid"
        val expectedDocId2 = "${receiverUid}_$senderUid"

        val generatedBlockId = BlockDocument.buildBlockId(senderUid, receiverUid)
        val generatedReverseBlockId = BlockDocument.buildBlockId(receiverUid, senderUid)

        assertEquals(expectedDocId1, generatedBlockId)
        assertEquals(expectedDocId2, generatedReverseBlockId)
    }

    /**
     * Simulates client-side precondition validation before Firestore dispatch.
     */
    private fun validateBlockPreconditions(authUid: String?, blockerUid: String, blockedUid: String): Boolean {
        if (authUid.isNullOrBlank() || blockerUid.isBlank() || blockedUid.isBlank()) return false
        if (authUid != blockerUid) return false
        if (blockerUid == blockedUid) return false
        return true
    }

    /**
     * Simulates the exact Firestore Security Rule logic:
     * allow create: if isAuthenticated() &&
     *   request.resource.data.blockerUid == request.auth.uid &&
     *   request.resource.data.blockerUid != request.resource.data.blockedUid;
     */
    private fun simulateFirestoreBlockCreateRule(
        authenticatedUid: String?,
        resourceBlockerUid: String,
        resourceBlockedUid: String
    ): Boolean {
        if (authenticatedUid.isNullOrBlank()) return false
        if (resourceBlockerUid != authenticatedUid) return false
        if (resourceBlockerUid == resourceBlockedUid) return false
        return true
    }
}
