package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.dao.MessageDao
import com.example.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomMessageDeduplicationTest {

    private lateinit var db: AppDatabase
    private lateinit var messageDao: MessageDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        messageDao = db.messageDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    // TEST 1: Insert Firestore message with cloudMessageId = "msg-001".
    // Expected: Exactly 1 Room row.
    @Test
    fun test1_insertSingleFirestoreMessage_createsExactlyOneRow() = runBlocking {
        val msg = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Namaste",
            isFromUser = false,
            cloudMessageId = "msg-001",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 1000L
        )

        messageDao.insertMessage(msg)

        val messages = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(1, messages.size)
        assertEquals("msg-001", messages[0].cloudMessageId)
        assertEquals("Namaste", messages[0].text)
        assertEquals("SENT", messages[0].status)
    }

    // TEST 2: Insert the SAME Firestore message again with cloudMessageId = "msg-001".
    // Expected: Still exactly 1 Room row.
    @Test
    fun test2_insertSameFirestoreMessageAgain_maintainsExactlyOneRow() = runBlocking {
        val msg1 = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Namaste",
            isFromUser = false,
            cloudMessageId = "msg-001",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 1000L
        )
        val msg2 = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Namaste",
            isFromUser = false,
            cloudMessageId = "msg-001",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 1000L
        )

        messageDao.insertMessage(msg1)
        val firstId = messageDao.getMessageByCloudId("msg-001")?.id
        assertNotNull(firstId)

        messageDao.insertMessage(msg2)

        val messages = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(1, messages.size)
        assertEquals(firstId, messages[0].id)
    }

    // TEST 3: Insert the same cloud message again with changed status: SENT → DELIVERED
    // Expected: Still exactly 1 Room row and status becomes DELIVERED.
    @Test
    fun test3_statusTransitionSentToDelivered_updatesRowWithoutDuplication() = runBlocking {
        val sentMsg = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Hello there",
            isFromUser = true,
            cloudMessageId = "msg-001",
            conversationId = "conv_1",
            senderUid = "uid_user",
            receiverUid = "uid_1",
            status = "SENT",
            timestamp = 1000L
        )
        messageDao.insertMessage(sentMsg)

        val deliveredMsg = sentMsg.copy(
            status = "DELIVERED",
            deliveredAt = 1050L
        )
        messageDao.insertMessage(deliveredMsg)

        val messages = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(1, messages.size)
        assertEquals("DELIVERED", messages[0].status)
        assertEquals(1050L, messages[0].deliveredAt)
    }

    // TEST 4: Insert the same cloud message again with: DELIVERED → READ
    // Expected: Still exactly 1 Room row and status becomes READ.
    @Test
    fun test4_statusTransitionDeliveredToRead_updatesRowWithoutDuplication() = runBlocking {
        val sentMsg = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Hello there",
            isFromUser = true,
            cloudMessageId = "msg-001",
            conversationId = "conv_1",
            senderUid = "uid_user",
            receiverUid = "uid_1",
            status = "SENT",
            timestamp = 1000L
        )
        messageDao.insertMessage(sentMsg)

        val readMsg = sentMsg.copy(
            status = "READ",
            deliveredAt = 1050L,
            readAt = 1100L
        )
        messageDao.insertMessage(readMsg)

        val messages = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(1, messages.size)
        assertEquals("READ", messages[0].status)
        assertEquals(1050L, messages[0].deliveredAt)
        assertEquals(1100L, messages[0].readAt)
    }

    // TEST 5: Insert two different cloud messages: msg-001, msg-002
    // Expected: Exactly 2 Room rows.
    @Test
    fun test5_insertDistinctCloudMessages_createsDistinctRows() = runBlocking {
        val msg1 = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "First Message",
            isFromUser = false,
            cloudMessageId = "msg-001",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 1000L
        )
        val msg2 = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Second Message",
            isFromUser = false,
            cloudMessageId = "msg-002",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 2000L
        )

        messageDao.insertMessage(msg1)
        messageDao.insertMessage(msg2)

        val messages = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(2, messages.size)
        assertEquals("msg-001", messages[0].cloudMessageId)
        assertEquals("msg-002", messages[1].cloudMessageId)
    }

    // TEST 6: Simulate repeated snapshot synchronization.
    // Example: [A, B] -> [A, B] -> [A, B, C] -> [A, B, C]
    // Expected: Exactly 3 Room rows.
    @Test
    fun test6_repeatedSnapshotSynchronization_preventsAccumulation() = runBlocking {
        val msgA = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Message A",
            isFromUser = false,
            cloudMessageId = "msg-A",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 1000L
        )
        val msgB = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Message B",
            isFromUser = false,
            cloudMessageId = "msg-B",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 2000L
        )
        val msgC = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Message C",
            isFromUser = false,
            cloudMessageId = "msg-C",
            conversationId = "conv_1",
            senderUid = "uid_1",
            receiverUid = "uid_user",
            status = "SENT",
            timestamp = 3000L
        )

        // Snapshot 1: [A, B]
        messageDao.insertMessages(listOf(msgA, msgB))
        assertEquals(2, messageDao.getMessagesForProfile("profile_1").first().size)

        // Snapshot 2: [A, B] repeated
        messageDao.insertMessages(listOf(msgA, msgB))
        assertEquals(2, messageDao.getMessagesForProfile("profile_1").first().size)

        // Snapshot 3: [A, B, C]
        messageDao.insertMessages(listOf(msgA, msgB, msgC))
        assertEquals(3, messageDao.getMessagesForProfile("profile_1").first().size)

        // Snapshot 4: [A, B, C] repeated
        messageDao.insertMessages(listOf(msgA, msgB, msgC))
        val finalMessages = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(3, finalMessages.size)
        assertEquals("msg-A", finalMessages[0].cloudMessageId)
        assertEquals("msg-B", finalMessages[1].cloudMessageId)
        assertEquals("msg-C", finalMessages[2].cloudMessageId)
    }

    // TEST 7: Multiple pending/local messages without cloudMessageId can coexist and do not collide.
    @Test
    fun test7_multipleLocalPendingMessages_coexistWithoutCollision() = runBlocking {
        val voiceNote1 = MessageEntity(
            profileId = "profile_1",
            senderName = "You",
            text = "🎤 Voice Note 1",
            isFromUser = true,
            messageType = "VOICE_NOTE",
            audioDurationSeconds = 5,
            timestamp = 1000L,
            cloudMessageId = null
        )
        val voiceNote2 = MessageEntity(
            profileId = "profile_1",
            senderName = "You",
            text = "🎤 Voice Note 2",
            isFromUser = true,
            messageType = "VOICE_NOTE",
            audioDurationSeconds = 10,
            timestamp = 2000L,
            cloudMessageId = null
        )
        val callLog = MessageEntity(
            profileId = "profile_1",
            senderName = "You",
            text = "📞 Voice Call • 01:23",
            isFromUser = true,
            messageType = "CALL_LOG",
            timestamp = 3000L,
            cloudMessageId = "" // Empty string should be safely treated as local message
        )

        messageDao.insertMessage(voiceNote1)
        messageDao.insertMessage(voiceNote2)
        messageDao.insertMessage(callLog)

        val messages = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(3, messages.size)
        assertTrue(messages.all { it.cloudMessageId == null })
    }

    // TEST 8: Verify existing message DAO queries continue to return correct chronological results.
    @Test
    fun test8_messageQueries_maintainChronologicalOrderAndUnreadCounts() = runBlocking {
        val msgOld = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "Old Message",
            isFromUser = false,
            cloudMessageId = "msg-old",
            status = "SENT",
            timestamp = 1000L
        )
        val msgNew = MessageEntity(
            profileId = "profile_1",
            senderName = "Aarav",
            text = "New Message",
            isFromUser = false,
            cloudMessageId = "msg-new",
            status = "SENT",
            timestamp = 5000L
        )
        val msgMid = MessageEntity(
            profileId = "profile_1",
            senderName = "You",
            text = "Mid Message",
            isFromUser = true,
            cloudMessageId = "msg-mid",
            status = "SENT",
            timestamp = 3000L
        )

        messageDao.insertMessages(listOf(msgNew, msgOld, msgMid))

        val ordered = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(3, ordered.size)
        assertEquals("Old Message", ordered[0].text)
        assertEquals("Mid Message", ordered[1].text)
        assertEquals("New Message", ordered[2].text)

        // Verify unread count for incoming messages (isFromUser = false)
        val unreadCount = messageDao.getUnreadCountForProfile("profile_1").first()
        assertEquals(2, unreadCount) // msgOld and msgNew are unread

        // Mark messages as read
        messageDao.markMessagesAsRead("profile_1", System.currentTimeMillis())
        val unreadAfter = messageDao.getUnreadCountForProfile("profile_1").first()
        assertEquals(0, unreadAfter)
    }

    // TEST 9: Optimistic local message is reconciled with incoming cloud message without row duplication.
    @Test
    fun test9_optimisticMessageReconciliation_preservesRowIdWithoutDuplicate() = runBlocking {
        // 1. Optimistically insert local message (no cloudMessageId yet)
        val optimisticMsg = MessageEntity(
            profileId = "profile_1",
            senderName = "You",
            text = "Sending optimistic test message",
            isFromUser = true,
            status = "SENT",
            timestamp = 1000L
        )
        val localId = messageDao.insertMessage(optimisticMsg)
        assertTrue(localId > 0)

        val beforeSync = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(1, beforeSync.size)
        assertEquals(localId, beforeSync[0].id)

        // 2. Cloud listener or dispatch returns cloud message with cloudMessageId
        val cloudMsg = MessageEntity(
            id = localId,
            profileId = "profile_1",
            senderName = "You",
            text = "Sending optimistic test message",
            isFromUser = true,
            cloudMessageId = "cloud-msg-999",
            status = "DELIVERED",
            timestamp = 1000L,
            deliveredAt = 1050L
        )
        val reconciledId = messageDao.insertMessage(cloudMsg)
        assertEquals(localId, reconciledId)

        val afterSync = messageDao.getMessagesForProfile("profile_1").first()
        assertEquals(1, afterSync.size)
        assertEquals(localId, afterSync[0].id)
        assertEquals("cloud-msg-999", afterSync[0].cloudMessageId)
        assertEquals("DELIVERED", afterSync[0].status)
    }

    // TEST 10: Failed message update marks row status as FAILED without altering primary key.
    @Test
    fun test10_failedMessageSend_updatesStatusToFailed() = runBlocking {
        val optimisticMsg = MessageEntity(
            profileId = "profile_2",
            senderName = "You",
            text = "Message that will fail",
            isFromUser = true,
            status = "SENT",
            timestamp = 2000L
        )
        val localId = messageDao.insertMessage(optimisticMsg)

        // Mark as FAILED on network/dispatch error
        messageDao.updateMessageStatusById(localId, "FAILED")

        val messages = messageDao.getMessagesForProfile("profile_2").first()
        assertEquals(1, messages.size)
        assertEquals(localId, messages[0].id)
        assertEquals("FAILED", messages[0].status)
    }

    // TEST 11: Incoming preview message (isFromUser = false) is reconciled when real cloud message arrives with id = 0.
    @Test
    fun test11_incomingPreviewMessageReconciliation_preventsDuplication() = runBlocking {
        // 1. Preview message inserted by observeConversations (cloudMessageId = preview_... or null)
        val previewMsg = MessageEntity(
            profileId = "profile_3",
            senderName = "Priya",
            text = "Hello from match!",
            isFromUser = false,
            cloudMessageId = "preview_conv123_1000",
            status = "DELIVERED",
            timestamp = 1000L
        )
        val previewId = messageDao.insertMessage(previewMsg)
        assertTrue(previewId > 0)

        // 2. Real cloud message arrives from Firestore listener with id = 0 and real cloudMessageId
        val realCloudMsg = MessageEntity(
            id = 0,
            profileId = "profile_3",
            senderName = "Priya",
            text = "Hello from match!",
            isFromUser = false,
            cloudMessageId = "real-cloud-msg-123",
            status = "DELIVERED",
            timestamp = 1000L
        )
        val reconciledId = messageDao.insertMessage(realCloudMsg)
        assertEquals(previewId, reconciledId)

        val messages = messageDao.getMessagesForProfile("profile_3").first()
        assertEquals(1, messages.size)
        assertEquals(previewId, messages[0].id)
        assertEquals("real-cloud-msg-123", messages[0].cloudMessageId)
    }

    // TEST 12: Sent message with client-assigned cloudMessageId never duplicates when snapshot listener emits
    @Test
    fun test12_clientMessageIdSentMessage_neverDuplicatesOnSnapshotArrival() = runBlocking {
        val clientMsgId = "client_uuid_abc_123"
        val localMsg = MessageEntity(
            profileId = "profile_4",
            senderName = "You",
            text = "Deterministic ID message",
            isFromUser = true,
            cloudMessageId = clientMsgId,
            status = "SENT",
            timestamp = 1500L
        )
        val localId = messageDao.insertMessage(localMsg)

        // Snapshot listener emits same cloudMessageId with id = 0
        val snapshotMsg = MessageEntity(
            id = 0,
            profileId = "profile_4",
            senderName = "You",
            text = "Deterministic ID message",
            isFromUser = true,
            cloudMessageId = clientMsgId,
            status = "SENT",
            timestamp = 1500L
        )
        val snapId = messageDao.insertMessage(snapshotMsg)
        assertEquals(localId, snapId)

        val messages = messageDao.getMessagesForProfile("profile_4").first()
        assertEquals(1, messages.size)
        assertEquals(localId, messages[0].id)
        assertEquals(clientMsgId, messages[0].cloudMessageId)
    }

    // TEST 13: MatrimonyRepository.deduplicateMessages filters out any identical content within time window
    @Test
    fun test13_deduplicateMessages_filtersDuplicates() {
        val msg1 = MessageEntity(
            id = 1,
            profileId = "p1",
            senderName = "You",
            text = "Duplicate check",
            isFromUser = true,
            cloudMessageId = null,
            timestamp = 1000L
        )
        val msg2 = MessageEntity(
            id = 2,
            profileId = "p1",
            senderName = "You",
            text = "Duplicate check",
            isFromUser = true,
            cloudMessageId = "cloud-verified-1",
            timestamp = 1050L
        )
        val list = listOf(msg1, msg2)
        val deduped = com.example.data.repository.MatrimonyRepository.deduplicateMessages(list)
        assertEquals(1, deduped.size)
        assertEquals("cloud-verified-1", deduped[0].cloudMessageId)
    }

    // TEST 14: cleanupDuplicatePendingMessages removes unassigned duplicate rows
    @Test
    fun test14_cleanupDuplicatePendingMessages_removesOrphanPendingRows() = runBlocking {
        // Confirmed row
        val confirmed = MessageEntity(
            profileId = "profile_5",
            senderName = "Aarav",
            text = "Clean me",
            isFromUser = false,
            cloudMessageId = "confirmed_id_999",
            timestamp = 2000L
        )
        messageDao.insertMessage(confirmed)

        // Orphan row
        val orphan = MessageEntity(
            profileId = "profile_5",
            senderName = "Aarav",
            text = "Clean me",
            isFromUser = false,
            cloudMessageId = null,
            timestamp = 1950L
        )
        messageDao.insertRaw(orphan)

        assertEquals(2, messageDao.getMessagesForProfile("profile_5").first().size)

        messageDao.cleanupDuplicatePendingMessages("profile_5")

        val cleaned = messageDao.getMessagesForProfile("profile_5").first()
        assertEquals(1, cleaned.size)
        assertEquals("confirmed_id_999", cleaned[0].cloudMessageId)
    }

    // TEST 15: Voice Note MessageEntity with mediaUrl and audioDurationSeconds
    @Test
    fun test15_voiceNoteEntityPersistenceAndDeduplication() = runBlocking {
        val voiceMsg = MessageEntity(
            profileId = "profile_voice",
            senderName = "You",
            text = "🎵 Voice Note",
            isFromUser = true,
            messageType = "VOICE_NOTE",
            audioDurationSeconds = 12,
            mediaUrl = "https://firebasestorage.googleapis.com/voice.m4a",
            cloudMessageId = "voice-cloud-001",
            conversationId = "conv_voice",
            senderUid = "user_me",
            receiverUid = "profile_voice",
            status = "SENT",
            timestamp = 3000L
        )

        messageDao.insertMessage(voiceMsg)

        val retrieved = messageDao.getMessagesForProfile("profile_voice").first()
        assertEquals(1, retrieved.size)
        assertEquals("VOICE_NOTE", retrieved[0].messageType)
        assertEquals(12, retrieved[0].audioDurationSeconds)
        assertEquals("https://firebasestorage.googleapis.com/voice.m4a", retrieved[0].mediaUrl)
        assertEquals("voice-cloud-001", retrieved[0].cloudMessageId)

        // Deduplication test with repository method
        val deduped = com.example.data.repository.MatrimonyRepository.deduplicateMessages(retrieved)
        assertEquals(1, deduped.size)
    }
}
