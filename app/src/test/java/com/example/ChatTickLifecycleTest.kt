package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.model.MessageDocument
import com.example.data.local.AppDatabase
import com.example.data.local.dao.MessageDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.ui.screens.ChatDetailScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h960dp")
class ChatTickLifecycleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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

    @Test
    fun messageDocumentTransitionRules_enforceReceiverOnlyForwardLifecycle() {
        assertTrue(MessageDocument.canTransition("SENT", "DELIVERED", isReceiver = true))
        assertTrue(MessageDocument.canTransition("SENT", "READ", isReceiver = true))
        assertTrue(MessageDocument.canTransition("DELIVERED", "READ", isReceiver = true))

        // Senders cannot self-mark DELIVERED or READ
        assertFalse(MessageDocument.canTransition("SENT", "DELIVERED", isReceiver = false))
        assertFalse(MessageDocument.canTransition("DELIVERED", "READ", isReceiver = false))
        // Cannot transition backwards or out of READ
        assertFalse(MessageDocument.canTransition("DELIVERED", "SENT", isReceiver = true))
        assertFalse(MessageDocument.canTransition("READ", "DELIVERED", isReceiver = true))
    }

    @Test
    fun textAndVoiceNoteMessages_startSentWithNullDeliveredAt_thenTransitionToDeliveredAndRead() = runBlocking {
        val textClientId = "client_text_101"
        val voiceClientId = "client_voice_202"
        val now = 1_700_000_000_000L

        // Optimistic inserts use real clientMessageId and null deliveredAt/readAt
        messageDao.insertMessage(
            MessageEntity(
                profileId = "match_uid_2",
                senderName = "Me",
                text = "Namaste!",
                isFromUser = true,
                messageType = "TEXT",
                timestamp = now,
                cloudMessageId = textClientId,
                conversationId = "me_match_uid_2",
                senderUid = "me",
                receiverUid = "match_uid_2",
                status = "SENT",
                deliveredAt = null,
                readAt = null
            )
        )
        messageDao.insertMessage(
            MessageEntity(
                profileId = "match_uid_2",
                senderName = "Me",
                text = "Voice Note (0:12)",
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 12,
                mediaUrl = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/voice.m4a",
                timestamp = now + 1000L,
                cloudMessageId = voiceClientId,
                conversationId = "me_match_uid_2",
                senderUid = "me",
                receiverUid = "match_uid_2",
                status = "SENT",
                deliveredAt = null,
                readAt = null
            )
        )

        val initial = messageDao.getMessagesForProfile("match_uid_2").first()
        assertEquals(2, initial.size)
        assertEquals("SENT", initial[0].status)
        assertNull(initial[0].deliveredAt)
        assertEquals("SENT", initial[1].status)
        assertNull(initial[1].deliveredAt)

        // Receiver device marks DELIVERED -> double grey tick
        val deliveredTime = now + 2000L
        messageDao.updateMessageStatus(textClientId, "DELIVERED", deliveredTime, null)
        messageDao.updateMessageStatus(voiceClientId, "DELIVERED", deliveredTime, null)

        val afterDelivered = messageDao.getMessagesForProfile("match_uid_2").first()
        assertEquals("DELIVERED", afterDelivered[0].status)
        assertEquals(deliveredTime, afterDelivered[0].deliveredAt)
        assertNull(afterDelivered[0].readAt)
        assertEquals("DELIVERED", afterDelivered[1].status)
        assertEquals(deliveredTime, afterDelivered[1].deliveredAt)
        assertNull(afterDelivered[1].readAt)

        // Receiver opens chat and marks READ -> blue double tick, preserving deliveredAt
        val readTime = now + 5000L
        messageDao.updateMessageStatus(textClientId, "READ", deliveredTime, readTime)
        messageDao.updateMessageStatus(voiceClientId, "READ", deliveredTime, readTime)

        val afterRead = messageDao.getMessagesForProfile("match_uid_2").first()
        assertEquals("READ", afterRead[0].status)
        assertEquals(deliveredTime, afterRead[0].deliveredAt)
        assertEquals(readTime, afterRead[0].readAt)
        assertEquals("READ", afterRead[1].status)
        assertEquals(deliveredTime, afterRead[1].deliveredAt)
        assertEquals(readTime, afterRead[1].readAt)
    }

    @Test
    fun insertingCloudSnapshotWithMatchingClientId_reconcilesInPlaceWithoutDuplicates() = runBlocking {
        val voiceId = "voice_shared_id_999"
        messageDao.insertMessage(
            MessageEntity(
                profileId = "peer_1",
                senderName = "Me",
                text = "Voice Note (0:08)",
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 8,
                mediaUrl = "/data/local/temp.m4a",
                timestamp = 10_000L,
                cloudMessageId = voiceId,
                status = "SENT"
            )
        )

        // Remote snapshot arrives after receiver marks READ
        messageDao.insertMessage(
            MessageEntity(
                profileId = "peer_1",
                senderName = "Me",
                text = "Voice Note (0:08)",
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 8,
                mediaUrl = "https://storage.example.com/voice_shared_id_999.m4a",
                timestamp = 10_200L,
                cloudMessageId = voiceId,
                status = "READ",
                deliveredAt = 10_500L,
                readAt = 11_000L
            )
        )

        val list = messageDao.getMessagesForProfile("peer_1").first()
        assertEquals(1, list.size)
        assertEquals("READ", list[0].status)
        assertNotNull(list[0].deliveredAt)
        assertNotNull(list[0].readAt)
        assertEquals("https://storage.example.com/voice_shared_id_999.m4a", list[0].mediaUrl)
    }

    @Test
    fun chatDetailScreen_rendersSingleDeliveredAndBlueReadTicksForTextAndVoiceNotes() {
        val peer = MatrimonyProfileEntity(
            id = "peer_uid",
            name = "Ananya Verma",
            age = 26,
            height = "5' 5\"",
            gender = "BRIDE",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Sharma",
            city = "Jaipur",
            state = "Rajasthan",
            country = "India",
            education = "MBA",
            profession = "Architect",
            company = "Studio",
            annualIncome = "18 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Hello",
            photoUrl = "https://example.com/ananya.jpg"
        )

        val messages = listOf(
            MessageEntity(
                id = 1,
                profileId = "peer_uid",
                senderName = "Me",
                text = "Hello! (Sent)",
                isFromUser = true,
                messageType = "TEXT",
                status = "SENT",
                timestamp = 1000L,
                cloudMessageId = "m1"
            ),
            MessageEntity(
                id = 2,
                profileId = "peer_uid",
                senderName = "Me",
                text = "Voice Note (0:10)",
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 10,
                mediaUrl = "https://example.com/v1.m4a",
                status = "DELIVERED",
                deliveredAt = 2000L,
                timestamp = 2000L,
                cloudMessageId = "m2"
            ),
            MessageEntity(
                id = 3,
                profileId = "peer_uid",
                senderName = "Me",
                text = "Voice Note (0:15)",
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 15,
                mediaUrl = "https://example.com/v2.m4a",
                status = "READ",
                deliveredAt = 3000L,
                readAt = 4000L,
                timestamp = 3000L,
                cloudMessageId = "m3"
            )
        )

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 412.dp, height = 892.dp)) {
                ChatDetailScreen(
                    profile = peer,
                    messages = messages,
                    icebreakers = emptyList(),
                    isGeneratingIcebreakers = false,
                    onBack = {},
                    onSendMessage = {},
                    onSendVoiceNote = { _, _ -> },
                    onLogCall = { _, _ -> },
                    onGenerateIcebreakers = {},
                    currentViewerUid = "my_uid"
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Sent", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Delivered", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Read", useUnmergedTree = true).assertExists()
        assertEquals(1, composeTestRule.onAllNodesWithContentDescription("Read", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun messageDaoInsert_preventsStatusRegressionAndPreservesRemoteMediaUrl() = runBlocking {
        val msgId = "no_regress_voice_1"
        val remoteAudioUrl = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/audio1.m4a?alt=media"
        messageDao.insertMessage(
            MessageEntity(
                profileId = "peer_99",
                senderName = "Me",
                text = "Voice Note (0:06)",
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 6,
                mediaUrl = remoteAudioUrl,
                timestamp = 20_000L,
                cloudMessageId = msgId,
                senderUid = "me",
                receiverUid = "peer_99",
                status = "READ",
                deliveredAt = 20_500L,
                readAt = 21_000L
            )
        )

        // Stale snapshot or local re-insert tries to regress READ -> DELIVERED and overwrite HTTPS url
        messageDao.insertMessage(
            MessageEntity(
                profileId = "peer_99",
                senderName = "Me",
                text = "Voice Note (0:06)",
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 6,
                mediaUrl = "/data/local/temp_audio1.m4a",
                timestamp = 20_000L,
                cloudMessageId = msgId,
                senderUid = "me",
                receiverUid = "peer_99",
                status = "DELIVERED",
                deliveredAt = 20_500L,
                readAt = null
            )
        )

        val rows = messageDao.getMessagesForProfile("peer_99").first()
        assertEquals(1, rows.size)
        assertEquals("READ", rows[0].status)
        assertEquals(20_500L, rows[0].deliveredAt)
        assertEquals(21_000L, rows[0].readAt)
        assertEquals(remoteAudioUrl, rows[0].mediaUrl)
    }

    @Test
    fun deduplicateMessages_keepsHighestLifecycleStatusAndRemoteMediaUrl() {
        val remoteAudioUrl = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/audio2.m4a?alt=media"
        val staleLocal = MessageEntity(
            id = 10,
            profileId = "peer_2",
            senderName = "Me",
            text = "Voice Note (0:09)",
            isFromUser = true,
            messageType = "VOICE_NOTE",
            mediaUrl = "/data/local/voice2.m4a",
            cloudMessageId = null,
            status = "SENT",
            timestamp = 50_000L
        )
        val cloudRead = MessageEntity(
            id = 0,
            profileId = "peer_2",
            senderName = "Me",
            text = "Voice Note (0:09)",
            isFromUser = true,
            messageType = "VOICE_NOTE",
            mediaUrl = remoteAudioUrl,
            cloudMessageId = "cloud_voice_2",
            status = "READ",
            deliveredAt = 50_300L,
            readAt = 50_800L,
            timestamp = 50_100L
        )

        val deduped = com.example.data.repository.MatrimonyRepository.deduplicateMessages(listOf(staleLocal, cloudRead))
        assertEquals(1, deduped.size)
        assertEquals("READ", deduped[0].status)
        assertEquals("cloud_voice_2", deduped[0].cloudMessageId)
        assertEquals(remoteAudioUrl, deduped[0].mediaUrl)
        assertEquals(50_300L, deduped[0].deliveredAt)
        assertEquals(50_800L, deduped[0].readAt)
    }

    @Test
    fun chatDetailScreen_invokesOnMarkMessagesReadAndHandlesLowercaseReadStatus() {
        var markReadCallCount = 0
        val peer = MatrimonyProfileEntity(
            id = "peer_uid_2",
            name = "Rohan Sharma",
            age = 28,
            height = "5' 10\"",
            gender = "GROOM",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Sharma",
            city = "Pune",
            state = "Maharashtra",
            country = "India",
            education = "B.Tech",
            profession = "Engineer",
            company = "TechCorp",
            annualIncome = "22 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Hello",
            photoUrl = "https://example.com/rohan.jpg"
        )

        val messages = listOf(
            MessageEntity(
                id = 1,
                profileId = "peer_uid_2",
                senderName = "Rohan Sharma",
                text = "Voice Note (0:05)",
                isFromUser = false,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = 5,
                mediaUrl = "https://example.com/incoming.m4a",
                status = "DELIVERED",
                timestamp = 1000L,
                cloudMessageId = "incoming_unread_1"
            ),
            MessageEntity(
                id = 2,
                profileId = "peer_uid_2",
                senderName = "Me",
                text = "Reply seen",
                isFromUser = true,
                messageType = "TEXT",
                status = "read",
                deliveredAt = 1500L,
                readAt = 2000L,
                timestamp = 2000L,
                cloudMessageId = "outgoing_read_2"
            )
        )

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 412.dp, height = 892.dp)) {
                ChatDetailScreen(
                    profile = peer,
                    messages = messages,
                    icebreakers = emptyList(),
                    isGeneratingIcebreakers = false,
                    onBack = {},
                    onSendMessage = {},
                    onSendVoiceNote = { _, _ -> },
                    onLogCall = { _, _ -> },
                    onGenerateIcebreakers = {},
                    onMarkMessagesRead = { markReadCallCount++ },
                    currentViewerUid = "my_uid"
                )
            }
        }

        composeTestRule.waitForIdle()
        assertTrue("onMarkMessagesRead should fire for unread incoming message", markReadCallCount >= 1)
        composeTestRule.onNodeWithContentDescription("Read", useUnmergedTree = true).assertExists()
    }
}
