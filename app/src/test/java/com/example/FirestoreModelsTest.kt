package com.example

import com.example.data.firebase.firestore.FirestoreCollections
import com.example.data.firebase.model.BlockDocument
import com.example.data.firebase.model.ConversationDocument
import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.PrivateDetailsDocument
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.firebase.model.RequestDocument
import com.example.data.firebase.model.UserDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreModelsTest {

    @Test
    fun testUserDocumentDefaults() {
        val user = UserDocument(
            uid = "test_uid_123",
            phoneNumber = "+919876543210",
            gender = "GROOM"
        )
        assertEquals("test_uid_123", user.uid)
        assertEquals("+919876543210", user.phoneNumber)
        assertEquals("ACTIVE", user.accountStatus)
        assertEquals("MEMBER", user.role)
        assertFalse(user.profileCompleted)
    }

    @Test
    fun testPublicProfileDocumentPartitioning() {
        val publicProfile = PublicProfileDocument(
            uid = "user_456",
            name = "Priya Patel",
            age = 26,
            gender = "BRIDE",
            religion = "Hindu",
            caste = "Patel",
            city = "Ahmedabad",
            professionSummary = "Chartered Accountant",
            educationSummary = "B.Com, CA"
        )
        assertEquals("user_456", publicProfile.uid)
        assertEquals("Priya Patel", publicProfile.name)
        assertEquals(26, publicProfile.age)
        assertEquals("BRIDE", publicProfile.gender)
        assertEquals("Hindu", publicProfile.religion)
        assertEquals("Ahmedabad", publicProfile.city)
        assertTrue(publicProfile.isActive)

        // Ensure public profile does NOT leak private contact info by reflection check
        val fieldNames = PublicProfileDocument::class.java.declaredFields.map { it.name }
        assertFalse(fieldNames.contains("phoneNumber"))
        assertFalse(fieldNames.contains("email"))
        assertFalse(fieldNames.contains("residentialAddress"))
        assertFalse(fieldNames.contains("idVerificationDocType"))
    }

    @Test
    fun testPrivateDetailsDocumentConfidentiality() {
        val privateDetails = PrivateDetailsDocument(
            uid = "user_456",
            phoneNumber = "+919876543210",
            email = "priya.patel@example.com",
            residentialAddress = "101 Royal Enclave, Satellite, Ahmedabad",
            idVerificationDocType = "Aadhaar",
            idVerificationStatus = "VERIFIED"
        )
        assertEquals("user_456", privateDetails.uid)
        assertEquals("+919876543210", privateDetails.phoneNumber)
        assertEquals("priya.patel@example.com", privateDetails.email)
        assertEquals("Aadhaar", privateDetails.idVerificationDocType)
        assertEquals("VERIFIED", privateDetails.idVerificationStatus)
    }

    @Test
    fun testDeterministicConversationId() {
        val uidA = "uid_zebra_999"
        val uidB = "uid_apple_111"

        val id1 = ConversationDocument.buildDeterministicId(uidA, uidB)
        val id2 = ConversationDocument.buildDeterministicId(uidB, uidA)

        assertEquals("uid_apple_111_uid_zebra_999", id1)
        assertEquals(id1, id2)
    }

    @Test
    fun testBlockDocumentBuilder() {
        val blockId = BlockDocument.buildBlockId("userA", "userB")
        assertEquals("userA_userB", blockId)
    }

    @Test
    fun testRequestDocumentConstants() {
        assertEquals("PENDING", RequestDocument.STATUS_PENDING)
        assertEquals("ACCEPTED", RequestDocument.STATUS_ACCEPTED)
        assertEquals("DECLINED", RequestDocument.STATUS_DECLINED)
        assertEquals("CANCELLED", RequestDocument.STATUS_CANCELLED)
    }

    @Test
    fun testFirestoreCollectionsConstants() {
        assertEquals("users", FirestoreCollections.USERS)
        assertEquals("public_profiles", FirestoreCollections.PUBLIC_PROFILES)
        assertEquals("detailed_profiles", FirestoreCollections.DETAILED_PROFILES)
        assertEquals("private_details", FirestoreCollections.PRIVATE_DETAILS)
        assertEquals("requests", FirestoreCollections.REQUESTS)
        assertEquals("matches", FirestoreCollections.MATCHES)
        assertEquals("conversations", FirestoreCollections.CONVERSATIONS)
        assertEquals("blocks", FirestoreCollections.BLOCKS)
    }

    @Test
    fun testTimestampHandlingInMatchDocument() {
        val now = System.currentTimeMillis()
        val timestamp = com.google.firebase.Timestamp(java.util.Date(now))

        val match = MatchDocument(matchId = "match_123")
        match.createdAtRaw = timestamp

        assertEquals(timestamp.toDate().time, match.createdAt)

        // Also test Long number
        match.createdAtRaw = now
        assertEquals(now, match.createdAt)
    }

    @Test
    fun testTimestampHandlingInRequestDocument() {
        val now = System.currentTimeMillis()
        val timestamp = com.google.firebase.Timestamp(java.util.Date(now))

        val request = RequestDocument(requestId = "req_123")
        request.createdAtRaw = timestamp
        request.updatedAtRaw = timestamp
        request.resolvedAtRaw = timestamp

        assertEquals(timestamp.toDate().time, request.createdAt)
        assertEquals(timestamp.toDate().time, request.updatedAt)
        assertEquals(timestamp.toDate().time, request.resolvedAt)
    }

    @Test
    fun testTimestampHandlingInConversationAndMessageDocument() {
        val now = System.currentTimeMillis()
        val timestamp = com.google.firebase.Timestamp(java.util.Date(now))

        val conv = ConversationDocument(conversationId = "conv_123")
        conv.createdAtRaw = timestamp
        conv.updatedAtRaw = timestamp
        conv.lastMessageTimestampRaw = timestamp
        conv.lastMessageAtRaw = timestamp

        assertEquals(timestamp.toDate().time, conv.createdAt)
        assertEquals(timestamp.toDate().time, conv.updatedAt)
        assertEquals(timestamp.toDate().time, conv.lastMessageTimestamp)
        assertEquals(timestamp.toDate().time, conv.lastMessageAt)

        val msg = com.example.data.firebase.model.MessageDocument(messageId = "msg_123")
        msg.createdAtRaw = timestamp
        msg.deliveredAtRaw = timestamp
        msg.readAtRaw = timestamp

        assertEquals(timestamp.toDate().time, msg.createdAt)
        assertEquals(timestamp.toDate().time, msg.deliveredAt)
        assertEquals(timestamp.toDate().time, msg.readAt)
    }

    @Test
    fun testBlockDocumentConstructorAndTimestamps() {
        val now = System.currentTimeMillis()
        val timestamp = com.google.firebase.Timestamp(java.util.Date(now))

        val block = BlockDocument(
            blockId = "block_1",
            blockerUid = "u1",
            blockedUid = "u2",
            reason = "Spam",
            createdAt = now
        )
        assertEquals(now, block.createdAt)

        block.createdAtRaw = timestamp
        assertEquals(timestamp.toDate().time, block.createdAt)
    }

    @Test
    fun testFirestoreTimestampParserVariants() {
        val now = 1727350000000L
        val date = java.util.Date(now)
        val timestamp = com.google.firebase.Timestamp(date)

        // toEpochMillis
        assertEquals(now, com.example.data.firebase.util.FirestoreTimestampParser.toEpochMillis(timestamp))
        assertEquals(now, com.example.data.firebase.util.FirestoreTimestampParser.toEpochMillis(now))
        assertEquals(now, com.example.data.firebase.util.FirestoreTimestampParser.toEpochMillis(date))
        assertEquals(now, com.example.data.firebase.util.FirestoreTimestampParser.toEpochMillis("$now"))
        assertEquals(0L, com.example.data.firebase.util.FirestoreTimestampParser.toEpochMillis(null))

        // toDateOrNull
        assertEquals(date, com.example.data.firebase.util.FirestoreTimestampParser.toDateOrNull(timestamp))
        assertEquals(date, com.example.data.firebase.util.FirestoreTimestampParser.toDateOrNull(now))
        assertEquals(date, com.example.data.firebase.util.FirestoreTimestampParser.toDateOrNull(date))
        assertEquals(date, com.example.data.firebase.util.FirestoreTimestampParser.toDateOrNull("$now"))
        org.junit.Assert.assertNull(com.example.data.firebase.util.FirestoreTimestampParser.toDateOrNull(null))
    }

    @Test
    fun testMatchDocumentFullConstructor() {
        val now = System.currentTimeMillis()
        val match = MatchDocument(
            matchId = "m123",
            participantUids = listOf("u1", "u2"),
            user1Uid = "u1",
            user2Uid = "u2",
            participantUidA = "u1",
            participantUidB = "u2",
            matchScore = 85,
            kundaliGunas = 28,
            status = MatchDocument.STATUS_ACTIVE,
            isActive = true,
            createdAt = now
        )
        assertEquals("m123", match.matchId)
        assertEquals(now, match.createdAt)
        assertEquals(85, match.matchScore)
        assertEquals(28, match.kundaliGunas)
    }

    @Test
    fun testMessageDocumentSerializationAndCreatedAtProperty() {
        val now = 1727700000000L
        val msg = com.example.data.firebase.model.MessageDocument(
            messageId = "msg_test_999",
            conversationId = "user1_user2",
            senderUid = "user1",
            receiverUid = "user2",
            body = "Namaste",
            status = com.example.data.firebase.model.MessageDocument.STATUS_SENT,
            createdAt = now
        )

        // 1. Verify property values
        assertEquals("msg_test_999", msg.messageId)
        assertEquals(now, msg.createdAt)
        assertTrue("createdAt must be positive integer", msg.createdAt > 0)
        org.junit.Assert.assertNull(msg.deliveredAt)
        org.junit.Assert.assertNull(msg.readAt)

        // 2. Verify annotations via reflection: getCreatedAt MUST NOT be Excluded and MUST have PropertyName("createdAt")
        val getCreatedAtMethod = com.example.data.firebase.model.MessageDocument::class.java.getMethod("getCreatedAt")
        assertFalse(
            "getCreatedAt method MUST NOT be annotated with @Exclude",
            getCreatedAtMethod.isAnnotationPresent(com.google.firebase.firestore.Exclude::class.java)
        )
        val propNameAnnotation = getCreatedAtMethod.getAnnotation(com.google.firebase.firestore.PropertyName::class.java)
        assertNotNull("getCreatedAt must have @PropertyName annotation", propNameAnnotation)
        assertEquals("createdAt", propNameAnnotation?.value)

        // 3. Verify CustomClassMapper serialization includes createdAt as numeric Long
        val converted = com.google.firebase.firestore.util.CustomClassMapper.convertToPlainJavaTypes(msg)
        assertTrue("CustomClassMapper output must be a Map", converted is Map<*, *>)
        val map = converted as Map<*, *>
        assertTrue("Serialized map MUST contain 'createdAt'", map.containsKey("createdAt"))
        val serializedCreatedAt = map["createdAt"]
        assertNotNull("Serialized createdAt must not be null", serializedCreatedAt)
        assertTrue("Serialized createdAt must be a Number", serializedCreatedAt is Number)
        assertEquals(now, (serializedCreatedAt as Number).toLong())
    }

    @Test
    fun testAudioVoiceNoteMessageDocumentSerialization() {
        val now = 1727750000000L
        val audioMsg = com.example.data.firebase.model.MessageDocument(
            messageId = "audio_msg_001",
            conversationId = "user1_user2",
            senderUid = "user1",
            receiverUid = "user2",
            body = "🎵 Voice Note",
            status = com.example.data.firebase.model.MessageDocument.STATUS_SENT,
            createdAt = now,
            type = com.example.data.firebase.model.MessageDocument.TYPE_AUDIO,
            mediaUrl = "https://firebasestorage.googleapis.com/v0/b/bucket/o/voice_notes%2Fuser1_user2%2Faudio_msg_001.m4a?alt=media",
            durationSeconds = 15
        )

        assertEquals("audio_msg_001", audioMsg.messageId)
        assertEquals(com.example.data.firebase.model.MessageDocument.TYPE_AUDIO, audioMsg.type)
        assertEquals(15, audioMsg.durationSeconds)
        assertEquals("🎵 Voice Note", audioMsg.body)
        assertNotNull(audioMsg.mediaUrl)

        val converted = com.google.firebase.firestore.util.CustomClassMapper.convertToPlainJavaTypes(audioMsg)
        assertTrue(converted is Map<*, *>)
        val map = converted as Map<*, *>
        assertEquals("AUDIO", map["type"])
        assertEquals("https://firebasestorage.googleapis.com/v0/b/bucket/o/voice_notes%2Fuser1_user2%2Faudio_msg_001.m4a?alt=media", map["mediaUrl"])
        assertEquals(15, (map["durationSeconds"] as Number).toInt())
    }
}
