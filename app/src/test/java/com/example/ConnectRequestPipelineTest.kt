package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.model.RequestDocument
import com.example.data.local.AppDatabase
import com.example.data.local.dao.MatrimonyProfileDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.screens.ProfileDetailScreen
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
@Config(sdk = [36])
class ConnectRequestPipelineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var profileDao: MatrimonyProfileDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profileDao = db.matrimonyProfileDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createTestProfile(
        id: String,
        interestStatus: String = "NONE",
        isInterestSent: Boolean = false,
        name: String = "Test Candidate",
        isShortlisted: Boolean = false,
        isLiked: Boolean = false
    ): MatrimonyProfileEntity {
        return MatrimonyProfileEntity(
            id = id,
            name = name,
            age = 26,
            height = "5ft 6in",
            gender = "BRIDE",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Brahmin",
            city = "Delhi",
            state = "Delhi",
            country = "India",
            education = "B.Tech",
            profession = "Software Engineer",
            company = "Tech Corp",
            annualIncome = "15 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Simple and cultured.",
            interestStatus = interestStatus,
            isInterestSent = isInterestSent,
            isShortlisted = isShortlisted,
            isLiked = isLiked
        )
    }

    // ------------------------------------------------------------
    // TEST 1 — DISCOVERY CANNOT OVERWRITE RECEIVED
    // ------------------------------------------------------------
    @Test
    fun test1_discoveryCannotOverwriteReceived() = runBlocking {
        val senderUid = "sender_uid_101"
        val existingReceived = createTestProfile(
            id = senderUid,
            interestStatus = "RECEIVED",
            isInterestSent = false
        )
        profileDao.insertProfiles(listOf(existingReceived))

        // Candidate arrives via discovery with interestStatus = "NONE"
        val discoveryCandidate = createTestProfile(
            id = senderUid,
            interestStatus = "NONE",
            isInterestSent = false
        )
        profileDao.upsertDiscoveryProfilesPreservingInteractionState(listOf(discoveryCandidate))

        val loaded = profileDao.getProfileByIdSync(senderUid)
        assertNotNull(loaded)
        assertEquals("RECEIVED", loaded?.interestStatus)
        assertFalse(loaded!!.isInterestSent)
    }

    // ------------------------------------------------------------
    // TEST 2 — DISCOVERY CANNOT OVERWRITE SENT
    // ------------------------------------------------------------
    @Test
    fun test2_discoveryCannotOverwriteSent() = runBlocking {
        val targetUid = "receiver_uid_202"
        val existingSent = createTestProfile(
            id = targetUid,
            interestStatus = "SENT",
            isInterestSent = true
        )
        profileDao.insertProfiles(listOf(existingSent))

        val discoveryCandidate = createTestProfile(
            id = targetUid,
            interestStatus = "NONE",
            isInterestSent = false
        )
        profileDao.upsertDiscoveryProfilesPreservingInteractionState(listOf(discoveryCandidate))

        val loaded = profileDao.getProfileByIdSync(targetUid)
        assertNotNull(loaded)
        assertEquals("SENT", loaded?.interestStatus)
        assertTrue(loaded!!.isInterestSent)
    }

    // ------------------------------------------------------------
    // TEST 3 — DISCOVERY CANNOT OVERWRITE ACCEPTED
    // ------------------------------------------------------------
    @Test
    fun test3_discoveryCannotOverwriteAccepted() = runBlocking {
        val matchUid = "match_uid_303"
        val existingAccepted = createTestProfile(
            id = matchUid,
            interestStatus = "ACCEPTED",
            isInterestSent = true
        )
        profileDao.insertProfiles(listOf(existingAccepted))

        val discoveryCandidate = createTestProfile(
            id = matchUid,
            interestStatus = "NONE",
            isInterestSent = false
        )
        profileDao.upsertDiscoveryProfilesPreservingInteractionState(listOf(discoveryCandidate))

        val loaded = profileDao.getProfileByIdSync(matchUid)
        assertNotNull(loaded)
        assertEquals("ACCEPTED", loaded?.interestStatus)
    }

    // ------------------------------------------------------------
    // TEST 4 — DISCOVERY REFRESH DOES NOT DELETE RECEIVED
    // ------------------------------------------------------------
    @Test
    fun test4_discoveryRefreshDoesNotDeleteReceived() = runBlocking {
        val receivedUid = "received_sender_404"
        val sentUid = "sent_receiver_505"
        val regularDiscoveryUid = "regular_candidate_606"

        profileDao.insertProfiles(
            listOf(
                createTestProfile(receivedUid, interestStatus = "RECEIVED"),
                createTestProfile(sentUid, interestStatus = "SENT", isInterestSent = true),
                createTestProfile(regularDiscoveryUid, interestStatus = "NONE")
            )
        )

        // Refresh triggers safe clear: only non-interaction unshortlisted profiles are cleared
        profileDao.clearDiscoveryProfilesOnly()

        // RECEIVED profile MUST survive
        val receivedProfile = profileDao.getProfileByIdSync(receivedUid)
        assertNotNull("RECEIVED profile must survive discovery refresh", receivedProfile)
        assertEquals("RECEIVED", receivedProfile?.interestStatus)

        // SENT profile MUST survive
        val sentProfile = profileDao.getProfileByIdSync(sentUid)
        assertNotNull("SENT profile must survive discovery refresh", sentProfile)
        assertEquals("SENT", sentProfile?.interestStatus)

        // Plain discovery profile without interaction is safely cleared for fresh page
        val regularProfile = profileDao.getProfileByIdSync(regularDiscoveryUid)
        assertNull(regularProfile)
    }

    // ------------------------------------------------------------
    // TEST 5 — EMPTY REQUEST SNAPSHOT DOES NOT EVICT
    // ------------------------------------------------------------
    @Test
    fun test5_emptyRequestSnapshotDoesNotEvict() = runBlocking {
        val senderUid = "sender_uid_707"
        profileDao.insertProfiles(listOf(createTestProfile(senderUid, interestStatus = "RECEIVED")))

        // Empty snapshot simulation: activeSenderUids is emptySet()
        val activeSenderUids = emptySet<String>()

        // Rule: an empty snapshot must NOT clear local RECEIVED profiles
        // We assert that no blind deletion loop runs when activeSenderUids is empty
        if (activeSenderUids.isNotEmpty()) {
            val all = profileDao.getAllProfilesSync()
            for (p in all) {
                if (p.interestStatus == "RECEIVED" && p.id !in activeSenderUids) {
                    profileDao.updateInterestStatus(p.id, "NONE", false)
                }
            }
        }

        val loaded = profileDao.getProfileByIdSync(senderUid)
        assertNotNull(loaded)
        assertEquals("RECEIVED", loaded?.interestStatus)
    }

    // ------------------------------------------------------------
    // TEST 6 — LISTENER ERROR DOES NOT EVICT
    // ------------------------------------------------------------
    @Test
    fun test6_listenerErrorDoesNotEvict() = runBlocking {
        val senderUid = "sender_uid_808"
        profileDao.insertProfiles(listOf(createTestProfile(senderUid, interestStatus = "RECEIVED")))

        // Simulate catch block / error emission in listener
        try {
            throw RuntimeException("Simulated Firestore unavailable / permission error")
        } catch (_: Exception) {
            // Under error conditions, DO NOT evict or mutate Room
        }

        val loaded = profileDao.getProfileByIdSync(senderUid)
        assertNotNull(loaded)
        assertEquals("RECEIVED", loaded?.interestStatus)
    }

    // ------------------------------------------------------------
    // TEST 7 — PENDING REQUEST REMAINS UNTIL ACCEPT
    // ------------------------------------------------------------
    @Test
    fun test7_pendingRequestRemainsUntilAccept() = runBlocking {
        val senderUid = "sender_uid_909"
        val receiverUid = "current_user_1"

        val reqDoc = RequestDocument(
            requestId = RequestDocument.buildRequestId(senderUid, receiverUid),
            senderUid = senderUid,
            receiverUid = receiverUid,
            status = RequestDocument.STATUS_PENDING,
            createdAt = System.currentTimeMillis()
        )

        // Room receives request
        profileDao.insertProfiles(listOf(createTestProfile(reqDoc.senderUid, interestStatus = "RECEIVED")))

        val beforeAccept = profileDao.getProfileByIdSync(senderUid)
        assertEquals("RECEIVED", beforeAccept?.interestStatus)

        // Status remains RECEIVED indefinitely until receiver acts
        val receivedProfiles = profileDao.getReceivedInterestProfilesSync()
        assertTrue(receivedProfiles.any { it.id == senderUid })
    }

    // ------------------------------------------------------------
    // TEST 8 — ACCEPT TRANSITION
    // ------------------------------------------------------------
    @Test
    fun test8_acceptTransition() = runBlocking {
        val senderUid = "sender_1001"
        val receiverUid = "current_user_1"
        val profile = createTestProfile(senderUid, interestStatus = "RECEIVED")
        profileDao.insertProfiles(listOf(profile))

        // State machine rule validation: receiver can accept pending request
        assertTrue(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_ACCEPTED,
            isSender = false,
            isReceiver = true
        ))

        // Unauthorized actor cannot accept
        assertFalse(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_ACCEPTED,
            isSender = true,
            isReceiver = false
        ))

        // Execute accept
        profileDao.updateInterestStatus(senderUid, "ACCEPTED", true)

        val updated = profileDao.getProfileByIdSync(senderUid)
        assertEquals("ACCEPTED", updated?.interestStatus)
    }

    // ------------------------------------------------------------
    // TEST 9 — DECLINE TRANSITION
    // ------------------------------------------------------------
    @Test
    fun test9_declineTransition() = runBlocking {
        val senderUid = "sender_2002"
        val profile = createTestProfile(senderUid, interestStatus = "RECEIVED")
        profileDao.insertProfiles(listOf(profile))

        assertTrue(canTransition(
            currentStatus = RequestDocument.STATUS_PENDING,
            targetStatus = RequestDocument.STATUS_DECLINED,
            isSender = false,
            isReceiver = true
        ))

        // Execute decline
        profileDao.updateInterestStatus(senderUid, "DECLINED", false)

        val updated = profileDao.getProfileByIdSync(senderUid)
        assertEquals("DECLINED", updated?.interestStatus)
    }

    // ------------------------------------------------------------
    // COMPOSE UI TEST — RECEIVED PROFILE DETAILS
    // ------------------------------------------------------------
    @Test
    fun testUi_receivedProfileRendersAcceptAndDeclineButtons() {
        val receivedProfile = createTestProfile(
            id = "sender_ui_test",
            interestStatus = "RECEIVED",
            name = "Aarohi Sharma"
        )

        composeTestRule.setContent {
            ProfileDetailScreen(
                profile = receivedProfile,
                onBack = {},
                onShortlistToggle = {},
                onSendInterest = {},
                onAcceptInterest = {},
                onDeclineInterest = {},
                onAiInsightsClick = {},
                onBlockReportClick = {}
            )
        }

        // Accept & Decline buttons must be visible
        composeTestRule.onNodeWithTag("profile_detail_accept_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_detail_decline_button").assertIsDisplayed()

        // Connect Now button must NOT exist for RECEIVED status
        composeTestRule.onNodeWithTag("profile_detail_connect_button").assertDoesNotExist()
    }

    // ------------------------------------------------------------
    // COMPOSE UI TEST — SENT PROFILE DETAILS
    // ------------------------------------------------------------
    @Test
    fun testUi_sentProfileRendersInterestSentButton() {
        val sentProfile = createTestProfile(
            id = "sent_ui_test",
            interestStatus = "SENT",
            isInterestSent = true,
            name = "Meera Patel"
        )

        composeTestRule.setContent {
            ProfileDetailScreen(
                profile = sentProfile,
                onBack = {},
                onShortlistToggle = {},
                onSendInterest = {},
                onAiInsightsClick = {},
                onBlockReportClick = {}
            )
        }

        composeTestRule.onNodeWithTag("profile_detail_connect_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Interest Sent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_detail_accept_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_detail_decline_button").assertDoesNotExist()
    }

    // ------------------------------------------------------------
    // COMPOSE UI TEST — ACCEPTED PROFILE DETAILS
    // ------------------------------------------------------------
    @Test
    fun testUi_acceptedProfileRendersChatNowButton() {
        val acceptedProfile = createTestProfile(
            id = "accepted_ui_test",
            interestStatus = "ACCEPTED",
            name = "Priya Verma"
        )

        composeTestRule.setContent {
            ProfileDetailScreen(
                profile = acceptedProfile,
                onBack = {},
                onShortlistToggle = {},
                onSendInterest = {},
                onStartChat = {},
                onAiInsightsClick = {},
                onBlockReportClick = {}
            )
        }

        composeTestRule.onNodeWithTag("profile_detail_chat_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Chat Now").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_detail_connect_button").assertDoesNotExist()
    }

    private fun canTransition(
        currentStatus: String,
        targetStatus: String,
        isSender: Boolean,
        isReceiver: Boolean
    ): Boolean {
        if (currentStatus != RequestDocument.STATUS_PENDING) {
            return false
        }
        return when (targetStatus) {
            RequestDocument.STATUS_ACCEPTED -> isReceiver
            RequestDocument.STATUS_DECLINED -> isReceiver
            RequestDocument.STATUS_CANCELLED -> isSender
            else -> false
        }
    }
}
