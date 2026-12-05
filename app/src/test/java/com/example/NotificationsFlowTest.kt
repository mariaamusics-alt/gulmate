package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.firebase.model.RequestDocument
import com.example.data.firebase.model.UserDocument
import com.example.data.firebase.notification.NotificationDocument
import com.example.ui.screens.NotificationsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationsFlowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun test1_notificationsScreen_rendersAndHandlesAcceptDeclineForInterestChatAndPhotoRequests() {
        val interestNotif = NotificationDocument(
            notificationId = "n_interest",
            recipientUid = "me_uid",
            actorUid = "sender_interest",
            actorName = "Aarav Verma",
            type = NotificationDocument.TYPE_CONNECTION_REQUEST,
            title = "New Connection Request",
            body = "Aarav Verma sent you an interest & chat request.",
            read = false,
            profileUid = "sender_interest",
            requestId = "sender_interest_me_uid",
            actionStatus = RequestDocument.STATUS_PENDING
        )
        val photoNotif = NotificationDocument(
            notificationId = "n_photo",
            recipientUid = "me_uid",
            actorUid = "sender_photo",
            actorName = "Priya Nair",
            type = NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST,
            title = "Photo Access Request",
            body = "Priya Nair requested access to view your shielded photos.",
            read = false,
            profileUid = "sender_photo",
            requestId = "photo_sender_photo_me_uid",
            actionStatus = RequestDocument.STATUS_PENDING
        )
        val acceptReceiptNotif = NotificationDocument(
            notificationId = "n_receipt",
            recipientUid = "me_uid",
            actorUid = "sender_accepted",
            actorName = "Kavya Sharma",
            type = NotificationDocument.TYPE_CONNECTION_ACCEPTED,
            title = "Interest Accepted!",
            body = "Kavya Sharma accepted your interest proposal. Say Namaste!",
            read = false,
            profileUid = "sender_accepted"
        )
        val newMessageNotif = NotificationDocument(
            notificationId = "n_msg",
            recipientUid = "me_uid",
            actorUid = "sender_msg",
            actorName = "Rohan Gupta",
            type = NotificationDocument.TYPE_NEW_MESSAGE,
            title = "Message from Rohan Gupta",
            body = "Namaste! How are you doing?",
            read = false,
            profileUid = "sender_msg",
            conversationId = "me_uid_sender_msg"
        )

        var acceptedId: String? = null
        var declinedId: String? = null

        composeTestRule.setContent {
            NotificationsScreen(
                notifications = listOf(interestNotif, photoNotif, acceptReceiptNotif, newMessageNotif),
                onNotificationClick = {},
                onMarkAllAsRead = {},
                onBack = {},
                onAcceptRequest = { acceptedId = it.notificationId },
                onDeclineRequest = { declinedId = it.notificationId },
                pendingInterestSenderUids = setOf("sender_interest"),
                pendingPhotoRequestIds = setOf("photo_sender_photo_me_uid")
            )
        }

        // Verify notification categories render (scrolling LazyColumn for items below initial fold)
        composeTestRule.onNodeWithText("New Connection Request").assertIsDisplayed()
        composeTestRule.onNodeWithText("Photo Access Request").assertIsDisplayed()

        // Tap Accept on the interest/chat request directly in NotificationsScreen
        composeTestRule.onNodeWithTag("notification_accept_n_interest").assertIsDisplayed().performClick()
        assertEquals("n_interest", acceptedId)

        // Tap Decline on the photo access request directly in NotificationsScreen
        composeTestRule.onNodeWithTag("notification_decline_n_photo").assertIsDisplayed().performClick()
        assertEquals("n_photo", declinedId)

        composeTestRule.onNodeWithTag("notifications_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Interest Accepted!"))
        composeTestRule.onNodeWithText("Interest Accepted!").assertIsDisplayed()

        composeTestRule.onNodeWithTag("notifications_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Message from Rohan Gupta"))
        composeTestRule.onNodeWithText("Message from Rohan Gupta").assertIsDisplayed()
    }

    @Test
    fun test2_notificationsScreen_showsResolvedStatusBadgeWhenRequestAlreadyAcceptedOrDeclined() {
        val acceptedInterestNotif = NotificationDocument(
            notificationId = "n_done_interest",
            recipientUid = "me_uid",
            actorUid = "uid_1",
            actorName = "Meera Patel",
            type = NotificationDocument.TYPE_CONNECTION_REQUEST,
            title = "New Connection Request",
            body = "Meera Patel sent you an interest & chat request.",
            read = true,
            profileUid = "uid_1",
            actionStatus = RequestDocument.STATUS_ACCEPTED
        )
        val grantedPhotoNotif = NotificationDocument(
            notificationId = "n_done_photo",
            recipientUid = "me_uid",
            actorUid = "uid_2",
            actorName = "Neha Kapoor",
            type = NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST,
            title = "Photo Access Request",
            body = "Neha Kapoor requested access to view your shielded photos.",
            read = true,
            profileUid = "uid_2",
            requestId = "photo_uid_2_me_uid"
        )

        composeTestRule.setContent {
            NotificationsScreen(
                notifications = listOf(acceptedInterestNotif, grantedPhotoNotif),
                onNotificationClick = {},
                onMarkAllAsRead = {},
                onBack = {},
                allowedPhotoViewerUids = setOf("uid_2")
            )
        }

        composeTestRule.onNodeWithText("Accepted • Connected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Photo Access Granted").assertIsDisplayed()
    }

    @Test
    fun test3_notificationAndUserDocumentHelpers_workForAllRequestTypes() {
        assertTrue(NotificationDocument(type = NotificationDocument.TYPE_CONNECTION_REQUEST).isActionableRequestType())
        assertTrue(NotificationDocument(type = NotificationDocument.TYPE_CHAT_REQUEST).isActionableRequestType())
        assertTrue(NotificationDocument(type = NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST).isActionableRequestType())
        assertFalse(NotificationDocument(type = NotificationDocument.TYPE_CONNECTION_ACCEPTED).isActionableRequestType())
        assertFalse(NotificationDocument(type = NotificationDocument.TYPE_NEW_MESSAGE).isActionableRequestType())

        val userDoc = UserDocument(uid = "u1", fcmToken = "sample_token_123", fcmUpdatedAt = 1700000000000L)
        assertEquals("sample_token_123", userDoc.fcmToken)
        assertEquals(1700000000000L, userDoc.fcmUpdatedAt)
    }

    @Test
    fun test4_safeFcmManager_skipsRegistrationInEmulatorOrRobolectricWithoutCrashing() {
        assertTrue(com.example.util.SafeFcmManager.isEmulatorDevice())
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val token = kotlinx.coroutines.runBlocking {
            com.example.util.SafeFcmManager.getSafeFcmToken(context)
        }
        assertEquals(null, token)
    }

    @Test
    fun test5_notificationsScreen_rendersShortlistAndLikeNotifications() {
        val shortlistNotif = NotificationDocument(
            notificationId = "n_shortlist",
            recipientUid = "me_uid",
            actorUid = "sender_shortlist",
            actorName = "Ananya Iyer",
            type = NotificationDocument.TYPE_SHORTLIST,
            title = "Profile Shortlisted!",
            body = "Ananya Iyer shortlisted your profile.",
            read = false,
            profileUid = "sender_shortlist"
        )
        val likeNotif = NotificationDocument(
            notificationId = "n_like",
            recipientUid = "me_uid",
            actorUid = "sender_like",
            actorName = "Vikram Joshi",
            type = NotificationDocument.TYPE_LIKE,
            title = "New Profile Like!",
            body = "Vikram Joshi liked your profile.",
            read = false,
            profileUid = "sender_like"
        )

        assertFalse(shortlistNotif.isActionableRequestType())
        assertFalse(likeNotif.isActionableRequestType())

        var clickedNotificationId: String? = null
        composeTestRule.setContent {
            NotificationsScreen(
                notifications = listOf(shortlistNotif, likeNotif),
                onNotificationClick = { clickedNotificationId = it.notificationId },
                onMarkAllAsRead = {},
                onBack = {}
            )
        }

        composeTestRule.onNodeWithText("Profile Shortlisted!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ananya Iyer shortlisted your profile.").assertIsDisplayed()
        composeTestRule.onNodeWithText("New Profile Like!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Vikram Joshi liked your profile.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_view_profile_n_shortlist").assertIsDisplayed().performClick()
        assertEquals("n_shortlist", clickedNotificationId)
    }

    @Test
    fun test6_bottomBar_showsNumericBadgesOnMatchesInterestsAndMessages() {
        composeTestRule.setContent {
            com.example.ui.components.MatrimonyBottomBar(
                currentTab = com.example.ui.components.MatrimonyTab.HOME,
                onTabSelected = {},
                receivedInterestsCount = 2,
                unreadMessagesCount = 3,
                matchesBadgeCount = 4
            )
        }

        composeTestRule.onNodeWithTag("badge_tab_home", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_tab_interests", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_tab_messages", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("4", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("3", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun test7_homeScreen_rendersIncomingRequestsWithNumericBadgeAndHandlesActions() {
        val incomingSender = com.example.data.local.entity.MatrimonyProfileEntity(
            id = "sender_1",
            name = "Diya Sharma",
            age = 26,
            height = "5'5\"",
            gender = "Bride",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Brahmin",
            city = "Jaipur",
            state = "Rajasthan",
            country = "India",
            education = "MBA",
            profession = "Product Manager",
            company = "FinTech",
            annualIncome = "20 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Kind & ambitious",
            interestStatus = "RECEIVED"
        )
        val photoReq = RequestDocument(
            requestId = "photo_sender_2_me",
            senderUid = "sender_2",
            receiverUid = "me",
            status = RequestDocument.STATUS_PENDING,
            type = RequestDocument.TYPE_PHOTO_ACCESS
        )

        var acceptedInterestUid: String? = null
        var acceptedPhotoReqId: String? = null

        composeTestRule.setContent {
            com.example.ui.screens.HomeScreen(
                profiles = emptyList(),
                totalProfilesCount = 0,
                currentPage = 1,
                pageSize = 10,
                hasMorePages = false,
                onProfileClick = {},
                onShortlistToggle = {},
                onSendInterest = {},
                onAiReportClick = {},
                onFilterClick = {},
                receivedInterests = listOf(incomingSender),
                pendingPhotoAccessRequests = listOf(photoReq),
                allProfiles = listOf(incomingSender),
                onAcceptInterest = { acceptedInterestUid = it.id },
                onAcceptPhotoRequest = { acceptedPhotoReqId = it.requestId }
            )
        }

        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("matches_incoming_requests_section"))
        composeTestRule.onNodeWithTag("matches_incoming_requests_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_incoming_requests_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("home_incoming_interest_sender_1"))
        composeTestRule.onNodeWithText("Diya Sharma").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_accept_interest_sender_1").performClick()
        assertEquals("sender_1", acceptedInterestUid)

        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("home_incoming_photo_req_photo_sender_2_me"))
        composeTestRule.onNodeWithTag("home_accept_photo_req_photo_sender_2_me").performClick()
        assertEquals("photo_sender_2_me", acceptedPhotoReqId)
    }

    @Test
    fun test8_messagesScreen_displaysHeaderAndPerConversationUnreadBadges() {
        val partner = com.example.data.local.entity.MatrimonyProfileEntity(
            id = "chat_partner_1",
            name = "Kabir Malhotra",
            age = 29,
            height = "5'11\"",
            gender = "Groom",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Khatri",
            city = "Delhi",
            state = "Delhi",
            country = "India",
            education = "B.Tech",
            profession = "Architect",
            company = "Studio",
            annualIncome = "25 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Hello",
            interestStatus = "ACCEPTED"
        )
        val msg = com.example.data.local.entity.MessageEntity(
            id = 101L,
            profileId = "chat_partner_1",
            senderName = "Kabir Malhotra",
            text = "Namaste! Nice connecting.",
            isFromUser = false,
            timestamp = 1700000000000L,
            status = "DELIVERED"
        )

        composeTestRule.setContent {
            com.example.ui.screens.MessagesScreen(
                conversations = listOf(msg),
                allProfiles = listOf(partner),
                onSelectConversation = {},
                unreadMessagesCount = 3,
                unreadCountByProfile = mapOf("chat_partner_1" to 3)
            )
        }

        composeTestRule.onNodeWithTag("messages_header_unread_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_unread_badge_chat_partner_1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun test9_profilePartitionMapper_persistsAndPreservesFcmTokenAndTimestamp() {
        val entity = com.example.data.local.entity.UserProfileEntity(
            authUserId = "uid_fcm_1",
            name = "Aarav",
            gender = "GROOM",
            email = "aarav@example.com",
            phone = "9876543210",
            isProfileCompleted = true
        )

        val directDoc = com.example.data.firebase.firestore.ProfilePartitionMapper.toUserDocument(
            firebaseUid = "uid_fcm_1",
            entity = entity,
            fcmToken = "fcm_token_abc",
            fcmUpdatedAt = 1710000000000L
        )
        assertEquals("fcm_token_abc", directDoc.fcmToken)
        assertEquals(1710000000000L, directDoc.fcmUpdatedAt)

        val mergedDoc = com.example.data.firebase.firestore.ProfilePartitionMapper.mergeIntoUserDocument(
            existing = directDoc,
            firebaseUid = "uid_fcm_1",
            entity = entity.copy(name = "Aarav Updated")
        )
        assertEquals("Aarav Updated", mergedDoc.fullName)
        assertEquals("fcm_token_abc", mergedDoc.fcmToken)
        assertEquals(1710000000000L, mergedDoc.fcmUpdatedAt)
    }

    @Test
    fun test10_notificationsScreen_rendersChatRequestActionsAndPhotoAccessOutcomes() {
        val chatReq = NotificationDocument(
            notificationId = "n_chat_req",
            recipientUid = "me_uid",
            actorUid = "sender_chat",
            actorName = "Riya Sen",
            type = NotificationDocument.TYPE_CHAT_REQUEST,
            title = "Chat Request",
            body = "Riya Sen sent you a chat request.",
            read = false,
            profileUid = "sender_chat",
            requestId = "sender_chat_me_uid",
            actionStatus = RequestDocument.STATUS_PENDING
        )
        val photoAccepted = NotificationDocument(
            notificationId = "n_photo_acc",
            recipientUid = "me_uid",
            actorUid = "owner_1",
            actorName = "Nisha Verma",
            type = NotificationDocument.TYPE_PHOTO_ACCESS_ACCEPTED,
            title = "Photo Access Granted!",
            body = "Nisha Verma allowed you to view their shielded photos.",
            read = false,
            profileUid = "owner_1"
        )
        val photoDeclined = NotificationDocument(
            notificationId = "n_photo_dec",
            recipientUid = "me_uid",
            actorUid = "owner_2",
            actorName = "Tara Mehta",
            type = NotificationDocument.TYPE_PHOTO_ACCESS_DECLINED,
            title = "Photo Access Declined",
            body = "Tara Mehta declined your photo access request.",
            read = true,
            profileUid = "owner_2"
        )

        var acceptedChatNotifId: String? = null
        composeTestRule.setContent {
            NotificationsScreen(
                notifications = listOf(chatReq, photoAccepted, photoDeclined),
                onNotificationClick = {},
                onMarkAllAsRead = {},
                onBack = {},
                onAcceptRequest = { acceptedChatNotifId = it.notificationId },
                pendingInterestSenderUids = setOf("sender_chat")
            )
        }

        composeTestRule.onNodeWithText("Chat Request").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_accept_n_chat_req").assertIsDisplayed().performClick()
        assertEquals("n_chat_req", acceptedChatNotifId)

        composeTestRule.onNodeWithTag("notifications_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Photo Access Granted!"))
        composeTestRule.onNodeWithText("Photo Access Granted!").assertIsDisplayed()

        composeTestRule.onNodeWithTag("notifications_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Photo Access Declined"))
        composeTestRule.onNodeWithText("Photo Access Declined").assertIsDisplayed()
    }

    @Test
    fun test11_manifest_enablesFcmAutoInitAndRegistersMessagingService() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_META_DATA
        )
        assertTrue(appInfo.metaData.getBoolean("firebase_messaging_auto_init_enabled", false))
        assertEquals(
            com.example.util.NotificationHelper.CHANNEL_ID,
            appInfo.metaData.getString("com.google.firebase.messaging.default_notification_channel_id")
        )
        val serviceInfo = context.packageManager.getServiceInfo(
            android.content.ComponentName(context, com.example.util.BandhanFirebaseMessagingService::class.java),
            0
        )
        assertEquals(com.example.util.BandhanFirebaseMessagingService::class.java.name, serviceInfo.name)
    }
}
