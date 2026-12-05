package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.dao.MatrimonyProfileDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.UserProfileEntity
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessageRequestFlowTest {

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

    private fun createTestCandidate(
        id: String,
        name: String,
        interestStatus: String = "RECEIVED"
    ): MatrimonyProfileEntity {
        return MatrimonyProfileEntity(
            id = id,
            name = name,
            age = 27,
            height = "5ft 8in",
            gender = "GROOM",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Sharma",
            city = "Jaipur",
            state = "Rajasthan",
            country = "India",
            education = "MBA",
            profession = "Product Manager",
            company = "Tech Corp",
            annualIncome = "18 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Cultured and ambitious professional.",
            interestStatus = interestStatus,
            isInterestSent = false,
            lastActive = "Active today"
        )
    }

    @Test
    fun test1_messagesScreen_displaysPendingRequestsAndConversations() {
        val candidate = createTestCandidate("sender_101", "Aarav Sharma", "RECEIVED")
        var acceptedCandidate: MatrimonyProfileEntity? = null
        var declinedCandidate: MatrimonyProfileEntity? = null

        composeTestRule.setContent {
            MessagesScreen(
                conversations = emptyList(),
                pendingRequests = listOf(candidate),
                allProfiles = listOf(candidate),
                onSelectConversation = {},
                onAcceptRequest = { acceptedCandidate = it },
                onDeclineRequest = { declinedCandidate = it },
                onProfileClick = {}
            )
        }

        // Verify pending request header and candidate details are shown
        composeTestRule.onNodeWithText("Pending Requests (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aarav Sharma").assertIsDisplayed()
        composeTestRule.onNodeWithText("27 yrs • Product Manager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accept_request_button_sender_101").assertIsDisplayed()
        composeTestRule.onNodeWithTag("decline_request_button_sender_101").assertIsDisplayed()

        // Tap Accept button
        composeTestRule.onNodeWithTag("accept_request_button_sender_101").performClick()
        assertEquals("sender_101", acceptedCandidate?.id)
    }

    @Test
    fun test2_messagesScreen_declineActionTriggersCallback() {
        val candidate = createTestCandidate("sender_202", "Vikram Rathore", "RECEIVED")
        var declinedCandidate: MatrimonyProfileEntity? = null

        composeTestRule.setContent {
            MessagesScreen(
                conversations = emptyList(),
                pendingRequests = listOf(candidate),
                allProfiles = listOf(candidate),
                onSelectConversation = {},
                onAcceptRequest = {},
                onDeclineRequest = { declinedCandidate = it }
            )
        }

        composeTestRule.onNodeWithTag("decline_request_button_sender_202").performClick()
        assertEquals("sender_202", declinedCandidate?.id)
    }

    @Test
    fun test3_acceptInterestPipeline_createsActiveMatchAndInitialConversation() = runBlocking {
        // Step 1: Insert received proposal into Room
        val candidate = createTestCandidate("candidate_303", "Rohan Verma", "RECEIVED")
        profileDao.insertProfiles(listOf(candidate))

        val initialReceived = profileDao.getReceivedInterestProfiles().first()
        assertEquals(1, initialReceived.size)
        assertEquals("candidate_303", initialReceived[0].id)

        // Step 2: Accept interest via repository
        repository.acceptInterest("candidate_303")

        // Step 3: Verify candidate moved from RECEIVED to ACCEPTED
        val updatedReceived = profileDao.getReceivedInterestProfiles().first()
        assertTrue(updatedReceived.isEmpty())

        val acceptedList = profileDao.getAcceptedProfiles().first()
        assertEquals(1, acceptedList.size)
        assertEquals("candidate_303", acceptedList[0].id)
        assertEquals("ACCEPTED", acceptedList[0].interestStatus)

        // Step 4: Verify conversation message was created in Room
        val messages = messageDao.getMessagesForProfile("candidate_303").first()
        assertEquals(1, messages.size)
        assertTrue(messages[0].text.contains("Namaste!"))
        assertEquals("Rohan Verma", messages[0].senderName)

        val recentConv = messageDao.getRecentConversations().first()
        assertEquals(1, recentConv.size)
        assertEquals("candidate_303", recentConv[0].profileId)
    }

    @Test
    fun test4_messagesScreen_rendersConversationWithAcceptedCandidate() {
        val candidate = createTestCandidate("candidate_404", "Kabir Mehra", "ACCEPTED")
        val conversationEntity = MessageEntity(
            id = 1L,
            profileId = "candidate_404",
            senderName = "Kabir Mehra",
            text = "Namaste! Thank you for accepting my interest. Excited to get to know you better!",
            isFromUser = false,
            timestamp = System.currentTimeMillis()
        )

        var selectedProfile: MatrimonyProfileEntity? = null

        composeTestRule.setContent {
            MessagesScreen(
                conversations = listOf(conversationEntity),
                pendingRequests = emptyList(),
                allProfiles = listOf(candidate),
                onSelectConversation = { selectedProfile = it }
            )
        }

        // Verify Conversations header and conversation row are displayed
        composeTestRule.onNodeWithText("Conversations").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kabir Mehra").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_row_candidate_404").assertIsDisplayed()

        // Tap conversation row to open chat
        composeTestRule.onNodeWithTag("conversation_row_candidate_404").performClick()
        assertEquals("candidate_404", selectedProfile?.id)
    }

    @Test
    fun test5_messagesScreen_incomingPendingRequestAlwaysShowsAcceptAndDeclineButtons() {
        val candidate = createTestCandidate("sender_505", "Rajat Singhania", "RECEIVED")

        composeTestRule.setContent {
            MessagesScreen(
                conversations = emptyList(),
                pendingRequests = listOf(candidate),
                allProfiles = listOf(candidate),
                onSelectConversation = {},
                onAcceptRequest = {},
                onDeclineRequest = {}
            )
        }

        // Must display Decline and Accept buttons
        composeTestRule.onNodeWithTag("accept_request_button_sender_505").assertIsDisplayed()
        composeTestRule.onNodeWithTag("decline_request_button_sender_505").assertIsDisplayed()
        composeTestRule.onNodeWithText("Accept").assertIsDisplayed()
        composeTestRule.onNodeWithText("Decline").assertIsDisplayed()

        // Must NOT show "Connect Now" for a PENDING received request
        composeTestRule.onNodeWithText("Connect Now").assertDoesNotExist()
    }

    @Test
    fun test6_messagesScreen_deduplicatesPendingRequestFromConversations() {
        val candidate = createTestCandidate("sender_606", "Manish Malhotra", "RECEIVED")
        val duplicateConvEntity = MessageEntity(
            id = 2L,
            profileId = "sender_606",
            senderName = "Manish Malhotra",
            text = "Namaste! Interested in connecting.",
            isFromUser = false,
            timestamp = System.currentTimeMillis()
        )

        composeTestRule.setContent {
            MessagesScreen(
                conversations = listOf(duplicateConvEntity),
                pendingRequests = listOf(candidate),
                allProfiles = listOf(candidate),
                onSelectConversation = {},
                onAcceptRequest = {},
                onDeclineRequest = {}
            )
        }

        // Pending Request card must be displayed
        composeTestRule.onNodeWithTag("pending_request_card_sender_606").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accept_request_button_sender_606").assertIsDisplayed()
        composeTestRule.onNodeWithTag("decline_request_button_sender_606").assertIsDisplayed()

        // Conversation row must NOT be duplicated for this pending profile
        composeTestRule.onNodeWithTag("conversation_row_sender_606").assertDoesNotExist()
    }

    @Test
    fun test7_messagesScreen_pendingRequestPassedInConversationsRendersAcceptDeclineButtons() {
        val candidate = createTestCandidate("sender_707", "Sameer Joshi", "RECEIVED")
        val convEntity = MessageEntity(
            id = 3L,
            profileId = "sender_707",
            senderName = "Sameer Joshi",
            text = "Proposal note: Looking forward to connecting.",
            isFromUser = false,
            timestamp = System.currentTimeMillis()
        )

        var accepted = false
        var declined = false

        composeTestRule.setContent {
            MessagesScreen(
                conversations = listOf(convEntity),
                pendingRequests = emptyList(), // Not passed in pendingRequests but has interestStatus == RECEIVED
                allProfiles = listOf(candidate),
                onSelectConversation = {},
                onAcceptRequest = { accepted = true },
                onDeclineRequest = { declined = true }
            )
        }

        // Must display Accept/Decline card, not plain conversation row
        composeTestRule.onNodeWithTag("pending_request_card_sender_707").assertIsDisplayed()
        composeTestRule.onNodeWithTag("accept_request_button_sender_707").assertIsDisplayed()
        composeTestRule.onNodeWithTag("decline_request_button_sender_707").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connect Now").assertDoesNotExist()

        composeTestRule.onNodeWithTag("accept_request_button_sender_707").performClick()
        assertTrue(accepted)
    }

    @Test
    fun test8_declineInterestPipeline_updatesStatusToDeclinedAndRemovesFromReceived() = runBlocking {
        val candidate = createTestCandidate("candidate_808", "Devendra Pratap", "RECEIVED")
        profileDao.insertProfiles(listOf(candidate))

        val initialReceived = profileDao.getReceivedInterestProfiles().first()
        assertEquals(1, initialReceived.size)

        repository.declineInterest("candidate_808")

        val updatedReceived = profileDao.getReceivedInterestProfiles().first()
        assertTrue(updatedReceived.isEmpty())

        val profileInDb = profileDao.getProfileByIdSync("candidate_808")
        assertNotNull(profileInDb)
        assertEquals("DECLINED", profileInDb?.interestStatus)
    }
}
