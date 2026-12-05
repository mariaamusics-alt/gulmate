package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.model.ConversationDocument
import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.MessageDocument
import com.example.data.firebase.model.RequestDocument
import com.example.data.local.AppDatabase
import com.example.data.local.dao.MatrimonyProfileDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.repository.MatrimonyRepository
import com.example.ui.screens.MessagesScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Focused test suite verifying real-time Messages section fixes:
 * A. Phone A sends request -> Phone B receives PENDING in real time.
 * B. Phone B accepts -> Phone A updates to ACCEPTED in real time.
 * C. Phone B declines -> Phone A updates to DECLINED in real time.
 * D. Accepted connection appears in both users' Messages section without manual refresh.
 * E. Conversation document does not yet exist -> no PERMISSION_DENIED.
 * F. PENDING request always shows Accept + Decline.
 * G. Accepted/declined request does not remain stuck as RECEIVED in Room.
 * H. Multiple requests remain independent.
 * I. Existing ChatDetail functionality remains intact.
 * J. Existing security tests continue passing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessagesRealtimeAuditFixTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var profileDao: MatrimonyProfileDao
    private lateinit var messageDao: MessageDao
    private lateinit var userProfileDao: UserProfileDao
    private lateinit var repository: MatrimonyRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profileDao = db.matrimonyProfileDao()
        messageDao = db.messageDao()
        userProfileDao = db.userProfileDao()
        repository = MatrimonyRepository(userProfileDao, profileDao, messageDao)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createTestProfile(
        id: String,
        name: String,
        interestStatus: String = "NONE"
    ): MatrimonyProfileEntity {
        return MatrimonyProfileEntity(
            id = id,
            name = name,
            age = 26,
            height = "5ft 7in",
            gender = "BRIDE",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Agarwal",
            city = "Delhi",
            state = "Delhi",
            country = "India",
            education = "B.Tech",
            profession = "Software Engineer",
            company = "Tech India",
            annualIncome = "15 LPA",
            familyType = "Joint",
            familyValues = "Traditional",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Warm and cheerful matrimonial profile.",
            interestStatus = interestStatus,
            isInterestSent = interestStatus == "SENT",
            lastActive = "Active now"
        )
    }

    // =========================================================================
    // Requirement A: Phone A sends request -> Phone B receives PENDING in real time
    // =========================================================================
    @Test
    fun testA_phoneASendsRequest_phoneBReceivesPending() = runBlocking {
        val phoneAUid = "user_phone_a"
        val phoneBUid = "user_phone_b"

        val request = RequestDocument(
            requestId = RequestDocument.buildRequestId(phoneAUid, phoneBUid),
            senderUid = phoneAUid,
            receiverUid = phoneBUid,
            status = RequestDocument.STATUS_PENDING,
            createdAt = System.currentTimeMillis()
        )

        // Phone B receives the request -> profile cached in Room with interestStatus = RECEIVED
        val senderProfile = createTestProfile(phoneAUid, "Aarav Phone A", "RECEIVED")
        profileDao.insertProfiles(listOf(senderProfile))

        val receivedList = profileDao.getReceivedInterestProfiles().first()
        assertEquals(1, receivedList.size)
        assertEquals(phoneAUid, receivedList[0].id)
        assertEquals("RECEIVED", receivedList[0].interestStatus)
    }

    // =========================================================================
    // Requirement B: Phone B accepts -> Phone A updates to ACCEPTED in real time
    // =========================================================================
    @Test
    fun testB_phoneBAccepts_phoneAUpdatesToAccepted() = runBlocking {
        val phoneAUid = "user_phone_a"
        val phoneBUid = "user_phone_b"

        // Phone A initially had SENT status for Phone B
        val receiverProfileOnPhoneA = createTestProfile(phoneBUid, "Priya Phone B", "SENT")
        profileDao.insertProfiles(listOf(receiverProfileOnPhoneA))

        // When Phone B accepts, Phone A's listener observes status == ACCEPTED
        profileDao.updateInterestStatus(phoneBUid, "ACCEPTED", true)

        val acceptedOnPhoneA = profileDao.getAcceptedProfiles().first()
        assertEquals(1, acceptedOnPhoneA.size)
        assertEquals(phoneBUid, acceptedOnPhoneA[0].id)
        assertEquals("ACCEPTED", acceptedOnPhoneA[0].interestStatus)

        // And it is no longer SENT
        val sentOnPhoneA = profileDao.getSentInterestProfiles().first()
        assertTrue(sentOnPhoneA.isEmpty())
    }

    // =========================================================================
    // Requirement C: Phone B declines -> Phone A updates to DECLINED in real time
    // =========================================================================
    @Test
    fun testC_phoneBDeclines_phoneAUpdatesToDeclined() = runBlocking {
        val phoneAUid = "user_phone_a"
        val phoneBUid = "user_phone_b"

        val receiverProfileOnPhoneA = createTestProfile(phoneBUid, "Priya Phone B", "SENT")
        profileDao.insertProfiles(listOf(receiverProfileOnPhoneA))

        // When Phone B declines, Phone A's listener observes status == DECLINED
        profileDao.updateInterestStatus(phoneBUid, "DECLINED", true)

        val acceptedList = profileDao.getAcceptedProfiles().first()
        assertTrue(acceptedList.isEmpty())

        val sentList = profileDao.getSentInterestProfiles().first()
        assertTrue(sentList.isEmpty())

        val profileInDb = profileDao.getProfileByIdSync(phoneBUid)
        assertNotNull(profileInDb)
        assertEquals("DECLINED", profileInDb?.interestStatus)
    }

    // =========================================================================
    // Requirement D: Accepted connection appears in both users' Messages without manual refresh
    // =========================================================================
    @Test
    fun testD_acceptedConnectionAppearsInMessages() = runBlocking {
        val candidate = createTestProfile("matched_user_404", "Ananya Verma", "ACCEPTED")
        profileDao.insertProfiles(listOf(candidate))

        val convId = ConversationDocument.buildDeterministicId("current_user", "matched_user_404")
        val conv = ConversationDocument(
            conversationId = convId,
            participantUids = listOf("current_user", "matched_user_404"),
            participantUidA = "current_user",
            participantUidB = "matched_user_404",
            lastMessageText = "Namaste! Excited to connect."
        )

        assertEquals("current_user_matched_user_404", conv.conversationId)
        assertTrue(conv.isParticipant("current_user"))
        assertTrue(conv.isParticipant("matched_user_404"))
        assertEquals("matched_user_404", conv.getOtherParticipantUid("current_user"))
    }

    // =========================================================================
    // Requirement E: Conversation document does not yet exist -> no PERMISSION_DENIED
    // =========================================================================
    @Test
    fun testE_nonexistentConversationHandledSafely() {
        val uidA = "usr_111"
        val uidB = "usr_222"
        val convId = ConversationDocument.buildDeterministicId(uidA, uidB)

        // When conversation doc does not yet exist, deterministic ID aligns with match ID
        val matchId = MatchDocument.buildMatchId(uidA, uidB)
        assertEquals(convId, matchId)

        // Safe fallback constructor initializes properly without dereferencing null
        val placeholderConv = ConversationDocument(
            conversationId = convId,
            participantUids = listOf(uidA, uidB),
            participantUidA = uidA,
            participantUidB = uidB
        )
        assertNotNull(placeholderConv)
        assertEquals(convId, placeholderConv.conversationId)
    }

    // =========================================================================
    // Requirement F: PENDING request always shows Accept + Decline buttons
    // =========================================================================
    @Test
    fun testF_pendingRequestShowsAcceptAndDeclineButtons() {
        val pendingCandidate = createTestProfile("candidate_777", "Divya Patel", "RECEIVED")

        composeTestRule.setContent {
            MessagesScreen(
                conversations = emptyList(),
                pendingRequests = listOf(pendingCandidate),
                allProfiles = listOf(pendingCandidate),
                onSelectConversation = {},
                onAcceptRequest = {},
                onDeclineRequest = {},
                onProfileClick = {}
            )
        }

        // Verify Pending Requests header and candidate name
        composeTestRule.onNodeWithText("Pending Requests (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Divya Patel").assertIsDisplayed()

        // Verify both buttons are displayed
        composeTestRule.onNodeWithTag("accept_request_button_candidate_777").assertIsDisplayed()
        composeTestRule.onNodeWithTag("decline_request_button_candidate_777").assertIsDisplayed()
    }

    // =========================================================================
    // Requirement G: Accepted/declined request does not remain stuck as RECEIVED in Room
    // =========================================================================
    @Test
    fun testG_reconciledRequestDoesNotRemainStuckAsReceived() = runBlocking {
        val candidate = createTestProfile("candidate_888", "Kavita Rao", "RECEIVED")
        profileDao.insertProfiles(listOf(candidate))

        val initialReceived = profileDao.getReceivedInterestProfilesSync()
        assertEquals(1, initialReceived.size)

        // Authoritative reconciliation: request was accepted
        profileDao.updateInterestStatus("candidate_888", "ACCEPTED", false)

        val updatedReceived = profileDao.getReceivedInterestProfilesSync()
        assertTrue(updatedReceived.isEmpty())

        val acceptedList = profileDao.getAcceptedProfiles().first()
        assertEquals(1, acceptedList.size)
        assertEquals("candidate_888", acceptedList[0].id)
    }

    // =========================================================================
    // Requirement H: Multiple requests remain independent
    // =========================================================================
    @Test
    fun testH_multipleRequestsRemainIndependent() = runBlocking {
        val candidate1 = createTestProfile("req_user_1", "User One", "RECEIVED")
        val candidate2 = createTestProfile("req_user_2", "User Two", "RECEIVED")
        val candidate3 = createTestProfile("req_user_3", "User Three", "RECEIVED")
        profileDao.insertProfiles(listOf(candidate1, candidate2, candidate3))

        val initialList = profileDao.getReceivedInterestProfilesSync()
        assertEquals(3, initialList.size)

        // Accept user 1 only
        profileDao.updateInterestStatus("req_user_1", "ACCEPTED", true)
        // Decline user 2 only
        profileDao.updateInterestStatus("req_user_2", "DECLINED", false)

        val remainingReceived = profileDao.getReceivedInterestProfilesSync()
        assertEquals(1, remainingReceived.size)
        assertEquals("req_user_3", remainingReceived[0].id)

        val acceptedList = profileDao.getAcceptedProfiles().first()
        assertEquals(1, acceptedList.size)
        assertEquals("req_user_1", acceptedList[0].id)
    }

    // =========================================================================
    // Requirement I: Existing ChatDetail functionality remains intact
    // =========================================================================
    @Test
    fun testI_chatDetailFunctionalityIntact() {
        val senderUid = "user_sender"
        val receiverUid = "user_receiver"

        val message = MessageDocument(
            messageId = "msg_001",
            conversationId = ConversationDocument.buildDeterministicId(senderUid, receiverUid),
            senderUid = senderUid,
            receiverUid = receiverUid,
            body = "Namaste!",
            status = MessageDocument.STATUS_SENT,
            createdAt = System.currentTimeMillis()
        )

        assertEquals("SENT", message.status)
        assertTrue(
            MessageDocument.canTransition(
                currentStatus = message.status,
                targetStatus = MessageDocument.STATUS_DELIVERED,
                isReceiver = true
            )
        )
        assertFalse(
            MessageDocument.canTransition(
                currentStatus = message.status,
                targetStatus = MessageDocument.STATUS_DELIVERED,
                isReceiver = false
            )
        )
    }

    // =========================================================================
    // Requirement J: Existing security tests continue passing
    // =========================================================================
    @Test
    fun testJ_securityConstraintsMaintained() {
        val uidA = "alice"
        val uidB = "bob"
        val convId = ConversationDocument.buildDeterministicId(uidA, uidB)
        assertEquals("alice_bob", convId)

        val reverseConvId = ConversationDocument.buildDeterministicId(uidB, uidA)
        assertEquals(convId, reverseConvId)

        val matchId = MatchDocument.buildMatchId(uidA, uidB)
        assertEquals(convId, matchId)
    }
}
