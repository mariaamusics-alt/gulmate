package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.discovery.DiscoveryCandidateMapper
import com.example.data.firebase.discovery.PublicProfileDiagnostics
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.local.AppDatabase
import com.example.data.local.dao.MatrimonyProfileDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.components.ProfileDiscoveryCardStack
import com.example.ui.components.ProfilePhotoCarousel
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
class PublicProfilePhotoVisibilityAndDiagnosticsTest {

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

    private fun createProfile(
        id: String,
        photoUrl: String = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/p1.jpg?alt=media",
        additionalPhotoUrls: String = "",
        shieldedPhotoUrls: String = "",
        allowedViewerUids: String = "",
        isPhotoLocked: Boolean = false,
        isLiked: Boolean = false,
        isShortlisted: Boolean = false,
        interestStatus: String = "NONE"
    ): MatrimonyProfileEntity {
        return MatrimonyProfileEntity(
            id = id,
            name = "Meera Kapoor",
            age = 26,
            height = "5' 5\"",
            gender = "BRIDE",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Kapoor",
            city = "Mumbai",
            state = "Maharashtra",
            country = "India",
            education = "MBA",
            profession = "Product Manager",
            company = "FinTech",
            annualIncome = "24 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Warm and family-oriented.",
            photoUrl = photoUrl,
            additionalPhotoUrls = additionalPhotoUrls,
            shieldedPhotoUrls = shieldedPhotoUrls,
            allowedViewerUids = allowedViewerUids,
            isPhotoLocked = isPhotoLocked,
            isLiked = isLiked,
            isShortlisted = isShortlisted,
            interestStatus = interestStatus
        )
    }

    @Test
    fun upsertDiscoveryProfiles_clearsStaleRoomPhotoLockWhenRemoteUserUnhidesPhotos() = runBlocking {
        // Previously cached Room row had all photos locked/shielded
        val staleLockedProfile = createProfile(
            id = "candidate_unhide_1",
            shieldedPhotoUrls = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/p1.jpg?alt=media",
            allowedViewerUids = "some_other_uid",
            isPhotoLocked = true,
            isLiked = true,
            isShortlisted = true,
            interestStatus = "ACCEPTED"
        )
        profileDao.insertProfiles(listOf(staleLockedProfile))

        // Remote Firestore candidate now has photos unlocked/unhidden
        val remoteUnhiddenCandidate = createProfile(
            id = "candidate_unhide_1",
            shieldedPhotoUrls = "",
            allowedViewerUids = "",
            isPhotoLocked = false,
            isLiked = false,
            isShortlisted = false,
            interestStatus = "NONE"
        )
        profileDao.upsertDiscoveryProfilesPreservingInteractionState(listOf(remoteUnhiddenCandidate))

        val reloaded = profileDao.getProfileByIdSync("candidate_unhide_1")
        assertNotNull(reloaded)
        assertFalse("isPhotoLocked must clear when remote profile unhides", reloaded!!.isPhotoLocked)
        assertEquals("", reloaded.shieldedPhotoUrls)
        assertEquals("", reloaded.allowedViewerUids)
        // Interaction state remains preserved
        assertTrue(reloaded.isLiked)
        assertTrue(reloaded.isShortlisted)
        assertEquals("ACCEPTED", reloaded.interestStatus)
    }

    @Test
    fun profilePartitionMapper_stripsLocalDeviceUrisFromCloudDocuments() {
        val localUser = UserProfileEntity(
            authUserId = "uid_photo_test",
            name = "Aarav Mehta",
            photo1 = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/public1.jpg?alt=media",
            photo2 = "content://media/external/images/media/999",
            photo3 = "file:///data/user/0/com.Rishtex.app/cache/temp.jpg",
            shieldedPhotoUrls = "content://media/external/images/media/999,https://firebasestorage.googleapis.com/v0/b/bandhan/o/public1.jpg?alt=media"
        )

        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument("uid_photo_test", localUser)
        assertEquals(1, publicDoc.photoUrls.size)
        assertEquals("https://firebasestorage.googleapis.com/v0/b/bandhan/o/public1.jpg?alt=media", publicDoc.profilePhotoUrl)
        assertFalse(publicDoc.photoUrls.any { it.startsWith("content://") || it.startsWith("file://") })
        assertEquals(listOf("https://firebasestorage.googleapis.com/v0/b/bandhan/o/public1.jpg?alt=media"), publicDoc.shieldedPhotoUrls)

        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument("uid_photo_test", localUser)
        assertEquals(1, detailedDoc.photoUrls.size)
        assertFalse(detailedDoc.photoUrls.any { it.startsWith("content://") || it.startsWith("file://") })
    }

    @Test
    fun partialShield_doesNotLockPublicFirstPhotoInCarousel() {
        val publicPhoto = "https://example.com/public_photo.jpg"
        val privatePhoto = "https://example.com/private_photo.jpg"

        // DiscoveryCandidateMapper sets isPhotoLocked = true when shieldedPhotoUrls is non-empty.
        // Page 0 (publicPhoto) MUST remain visible without lock overlay!
        val doc = PublicProfileDocument(
            uid = "partial_shield_uid",
            name = "Riya Sen",
            profilePhotoUrl = publicPhoto,
            photoUrls = listOf(publicPhoto, privatePhoto),
            shieldedPhotoUrls = listOf(privatePhoto),
            isPhotoLocked = false
        )
        val entity = DiscoveryCandidateMapper.toEntity(doc)
        assertTrue(entity.isPhotoLocked)
        assertFalse(entity.isPhotoShielded(publicPhoto, 0))
        assertTrue(entity.isPhotoShielded(privatePhoto, 1))

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 400.dp, height = 700.dp)) {
                ProfilePhotoCarousel(
                    photos = entity.effectivePhotos,
                    isPhotoLocked = entity.isPhotoLocked,
                    shieldedPhotoUrls = entity.shieldedPhotoList,
                    isAccessGranted = false,
                    userName = entity.name,
                    initials = entity.initials
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("photo_carousel_pager", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("carousel_lock_overlay_0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun profileDiscoveryCardStack_rendersPhotoCarouselForUnLockedMatches() {
        val match = createProfile(
            id = "match_carousel_1",
            photoUrl = "https://example.com/meera_1.jpg",
            additionalPhotoUrls = "https://example.com/meera_2.jpg",
            isPhotoLocked = false
        )

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 400.dp, height = 800.dp)) {
                ProfileDiscoveryCardStack(
                    profiles = listOf(match),
                    onProfileClick = {},
                    onShortlistToggle = {},
                    onSendInterest = {},
                    onAiReportClick = {},
                    onKundaliReportClick = {},
                    currentViewerUid = "viewer_uid_1"
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("photo_carousel_pager", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("1/2", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("carousel_lock_overlay_0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun publicProfileDiagnostics_validatesPhotosSchemaAndParityWithAppRetrieval() {
        val validUrl1 = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/user1_p1.jpg?alt=media"
        val validUrl2 = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/user1_p2.jpg?alt=media"

        // Case 1: Ideal document with 'photos' array of valid HTTPS URLs
        val rawDataWithPhotos = mapOf<String, Any?>(
            "uid" to "user_diag_1",
            "name" to "Neha Verma",
            "isActive" to true,
            "isPhotoLocked" to false,
            "profilePhotoUrl" to validUrl1,
            "photos" to listOf(validUrl1, validUrl2)
        )
        val parsed1 = PublicProfileDocument(
            uid = "user_diag_1",
            name = "Neha Verma",
            profilePhotoUrl = validUrl1,
            photoUrls = listOf(validUrl1, validUrl2),
            isActive = true,
            isPhotoLocked = false
        )
        val entity1 = DiscoveryCandidateMapper.toEntity(parsed1)

        val report1 = PublicProfileDiagnostics.inspectRawDocumentData(
            uid = "user_diag_1",
            exists = true,
            rawData = rawDataWithPhotos,
            parsedDoc = parsed1,
            mappedEntity = entity1
        )
        assertTrue(report1.photosFieldPresent)
        assertTrue(report1.matchesExpectedSchema)
        assertTrue(report1.matchesAppRetrieval)
        assertEquals(listOf(validUrl1, validUrl2), report1.validHttpsUrlsInPhotosField)
        assertTrue(report1.schemaWarnings.isEmpty())

        // Case 2: Document missing 'photos' field, using 'photoUrls' instead, plus leaked content:// URI
        val leakedUri = "content://media/external/images/media/55"
        val rawDataMismatch = mapOf<String, Any?>(
            "uid" to "user_diag_2",
            "name" to "Rohan Verma",
            "isActive" to true,
            "photoUrls" to listOf(validUrl1, leakedUri)
        )
        val parsed2 = PublicProfileDocument(
            uid = "user_diag_2",
            name = "Rohan Verma",
            profilePhotoUrl = validUrl1,
            photoUrls = listOf(validUrl1),
            isActive = true
        )
        val entity2 = DiscoveryCandidateMapper.toEntity(parsed2)

        val report2 = PublicProfileDiagnostics.inspectRawDocumentData(
            uid = "user_diag_2",
            exists = true,
            rawData = rawDataMismatch,
            parsedDoc = parsed2,
            mappedEntity = entity2
        )
        assertFalse(report2.photosFieldPresent)
        assertTrue(report2.photoUrlsFieldPresent)
        assertFalse(report2.matchesExpectedSchema)
        assertTrue(report2.matchesAppRetrieval)
        assertTrue(report2.schemaWarnings.any { it.contains("MISSING_'photos'_FIELD") })
        assertTrue(report2.schemaWarnings.any { it.contains("LOCAL_DEVICE_URI_LEAKED_TO_FIRESTORE") })
        assertTrue(report2.formattedReport.contains("PublicProfile Schema Diagnostic [uid=user_diag_2]"))

        // Case 3: Missing document
        val missingReport = PublicProfileDiagnostics.inspectRawDocumentData(
            uid = "missing_uid",
            exists = false,
            rawData = null,
            parsedDoc = null,
            mappedEntity = null
        )
        assertFalse(missingReport.documentExists)
        assertFalse(missingReport.matchesExpectedSchema)
        assertTrue(missingReport.schemaWarnings.contains("DOCUMENT_NOT_FOUND"))
    }

    @Test
    fun photoUrlNormalizerAndMapper_stripsPresetsAndPopulatesPublicPhotosField() {
        val validUrl = "https://firebasestorage.googleapis.com/v0/b/bandhan/o/ok.jpg?alt=media"
        val sanitized = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
            photos = listOf(
                "portrait_ethnic_1",
                "/data/user/0/com.Rishtex.app/files/photo.jpg",
                "content://media/external/images/media/42",
                "file:///storage/emulated/0/DCIM/1.jpg",
                validUrl
            ),
            isRemoteCandidate = true
        )
        assertEquals(listOf(validUrl), sanitized)

        val user = UserProfileEntity(
            authUserId = "uid_public_sync",
            name = "Kavya Nair",
            photo1 = validUrl,
            photo2 = "portrait_ethnic_2",
            isPhotoLocked = true,
            allowedViewerUids = "viewer_1,viewer_2"
        )
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument("uid_public_sync", user)
        assertEquals(listOf(validUrl), publicDoc.photos)
        assertEquals(listOf(validUrl), publicDoc.photoUrls)
        assertEquals(listOf("viewer_1", "viewer_2"), publicDoc.allowedViewerUids)
        assertTrue(publicDoc.isPhotoLocked)
    }

    @Test
    fun requestDocument_identifiesPhotoAccessRequestsSeparatelyFromInterestRequests() {
        val photoReqId = com.example.data.firebase.model.RequestDocument.buildPhotoAccessRequestId("viewer_1", "owner_1")
        assertEquals("photo_viewer_1_owner_1", photoReqId)

        val photoReq = com.example.data.firebase.model.RequestDocument(
            requestId = photoReqId,
            senderUid = "viewer_1",
            receiverUid = "owner_1",
            status = com.example.data.firebase.model.RequestDocument.STATUS_PENDING,
            type = com.example.data.firebase.model.RequestDocument.TYPE_PHOTO_ACCESS
        )
        assertTrue(photoReq.isPhotoAccessRequest())

        val interestReq = com.example.data.firebase.model.RequestDocument(
            requestId = "viewer_1_owner_1",
            senderUid = "viewer_1",
            receiverUid = "owner_1",
            status = com.example.data.firebase.model.RequestDocument.STATUS_PENDING
        )
        assertFalse(interestReq.isPhotoAccessRequest())
    }

    @Test
    fun discoveryMatchCard_showsLockForUnauthorizedViewerAndUnlocksForAllowedViewer() {
        val lockedProfile = com.example.ui.components.PublicProfile(
            uid = "owner_99",
            fullName = "Ananya Verma",
            age = 26,
            city = "Jaipur",
            profession = "Architect",
            photoUrls = listOf("https://example.com/ananya_1.jpg"),
            photos = listOf("https://example.com/ananya_1.jpg"),
            profilePhotoUrl = "https://example.com/ananya_1.jpg",
            isPhotoLocked = true,
            allowedViewerUids = listOf("viewer_allowed")
        )

        var currentViewer by androidx.compose.runtime.mutableStateOf("viewer_stranger")

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 400.dp, height = 500.dp)) {
                com.example.ui.components.DiscoveryMatchCard(
                    profile = lockedProfile,
                    onCardClick = {},
                    currentViewerUid = currentViewer,
                    onRequestPhotoAccess = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Photo Protected", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("discovery_request_photo_access_button", useUnmergedTree = true).assertExists()

        // Switch to allowed viewer -> lock and Request Access button disappear
        composeTestRule.runOnUiThread {
            currentViewer = "viewer_allowed"
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Photo Protected", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("discovery_request_photo_access_button", useUnmergedTree = true).assertDoesNotExist()
    }
}
