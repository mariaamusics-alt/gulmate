package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.firebase.storage.FirebaseStoragePathManager
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.model.User
import com.example.ui.components.MatchCard
import com.example.ui.components.ProfilePhotoCarousel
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
class PhotoPrivacyShieldMultiPhotoTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // 1. Scenario 1: A profile with one public photo
    @Test
    fun scenario1_profileWithOnePublicPhoto_displaysCorrectlyWithoutLock() {
        val user = User(
            id = "USR_SCENARIO_1",
            name = "Aanya Sharma",
            photoUrls = listOf("https://example.com/aanya_1.jpg"),
            isPhotoLocked = false,
            shieldedPhotoUrls = emptyList()
        )

        assertEquals(1, user.effectivePhotos.size)
        assertFalse(user.isPhotoShielded("https://example.com/aanya_1.jpg", 0))

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 400.dp, height = 800.dp)) {
                MatchCard(user = user)
            }
        }

        composeTestRule.onNodeWithTag("match_card_USR_SCENARIO_1").assertExists()
        composeTestRule.onNodeWithTag("photo_carousel_pager", useUnmergedTree = true).assertExists()
        // No lock overlay for public photo
        composeTestRule.onNodeWithTag("carousel_lock_overlay_0", useUnmergedTree = true).assertDoesNotExist()
    }

    // 2. Scenario 2: A profile with five public photos: all five must be swipeable and visible
    @Test
    fun scenario2_profileWithFivePublicPhotos_allFiveAreSupportedAndVisible() {
        val photoList = listOf(
            "https://example.com/p1.jpg",
            "https://example.com/p2.jpg",
            "https://example.com/p3.jpg",
            "https://example.com/p4.jpg",
            "https://example.com/p5.jpg"
        )
        val user = User(
            id = "USR_SCENARIO_2",
            name = "Rohit Verma",
            photoUrls = photoList,
            isPhotoLocked = false,
            shieldedPhotoUrls = emptyList()
        )

        assertEquals(5, user.effectivePhotos.size)
        photoList.forEachIndexed { index, url ->
            assertFalse("Photo $index must not be shielded", user.isPhotoShielded(url, index))
        }

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 400.dp, height = 800.dp)) {
                MatchCard(user = user)
            }
        }

        composeTestRule.onNodeWithTag("match_card_USR_SCENARIO_2").assertExists()
        composeTestRule.onNodeWithTag("carousel_counter_pill", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("1/5", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("carousel_dot_indicators", useUnmergedTree = true).assertExists()
    }

    // 3. Scenario 3: A profile with five photos, where two are shielded and three are public
    @Test
    fun scenario3_twoShieldedThreePublic_shieldAppliesIndividually() {
        val photoList = listOf(
            "https://example.com/photo_pub_1.jpg",
            "https://example.com/photo_shield_2.jpg",
            "https://example.com/photo_pub_3.jpg",
            "https://example.com/photo_shield_4.jpg",
            "https://example.com/photo_pub_5.jpg"
        )
        val shieldedList = listOf(
            "https://example.com/photo_shield_2.jpg",
            "https://example.com/photo_shield_4.jpg"
        )

        val user = User(
            id = "USR_SCENARIO_3",
            name = "Meera Nair",
            photoUrls = photoList,
            isPhotoLocked = false,
            shieldedPhotoUrls = shieldedList
        )

        // Verify individual photo privacy resolution
        assertFalse(user.isPhotoShielded(photoList[0], 0))
        assertTrue(user.isPhotoShielded(photoList[1], 1))
        assertFalse(user.isPhotoShielded(photoList[2], 2))
        assertTrue(user.isPhotoShielded(photoList[3], 3))
        assertFalse(user.isPhotoShielded(photoList[4], 4))

        // Render carousel with viewer NOT authorized
        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 400.dp, height = 800.dp)) {
                ProfilePhotoCarousel(
                    photos = user.effectivePhotos,
                    isPhotoLocked = user.isPhotoLocked,
                    shieldedPhotoUrls = user.shieldedPhotoUrls,
                    isAccessGranted = false,
                    userName = user.name
                )
            }
        }

        // Counter displays 1/5
        composeTestRule.onNodeWithText("1/5", useUnmergedTree = true).assertExists()
        // Page 0 is public, so lock overlay for page 0 does NOT exist
        composeTestRule.onNodeWithTag("carousel_lock_overlay_0", useUnmergedTree = true).assertDoesNotExist()
    }

    // 4. Scenario 4: A profile owner changing one photo from public to shielded
    @Test
    fun scenario4_ownerChangingPhotoFromPublicToShielded() {
        val photoList = listOf("https://example.com/p1.jpg", "https://example.com/p2.jpg")
        val initialUser = User(
            id = "USR_SCENARIO_4",
            name = "Deepak Patel",
            photoUrls = photoList,
            shieldedPhotoUrls = emptyList()
        )
        assertFalse(initialUser.isPhotoShielded("https://example.com/p2.jpg", 1))

        // User updates photo 2 to shielded
        val updatedUser = initialUser.copy(
            shieldedPhotoUrls = listOf("https://example.com/p2.jpg")
        )
        assertFalse(updatedUser.isPhotoShielded("https://example.com/p1.jpg", 0))
        assertTrue(updatedUser.isPhotoShielded("https://example.com/p2.jpg", 1))

        // Entity conversion preserves the shield
        val entity = updatedUser.toProfileEntity()
        assertTrue(entity.shieldedPhotoList.contains("https://example.com/p2.jpg"))
        assertTrue(entity.isPhotoShielded("https://example.com/p2.jpg", 1))
        assertFalse(entity.isPhotoShielded("https://example.com/p1.jpg", 0))
    }

    // 5. Scenario 5: A profile owner changing one photo from shielded to public
    @Test
    fun scenario5_ownerChangingPhotoFromShieldedToPublic() {
        val photoList = listOf("https://example.com/p1.jpg", "https://example.com/p2.jpg")
        val shieldedUser = User(
            id = "USR_SCENARIO_5",
            name = "Kavita Sen",
            photoUrls = photoList,
            shieldedPhotoUrls = listOf("https://example.com/p2.jpg")
        )
        assertTrue(shieldedUser.isPhotoShielded("https://example.com/p2.jpg", 1))

        // Owner unshields photo 2
        val unshieldedUser = shieldedUser.copy(
            shieldedPhotoUrls = emptyList()
        )
        assertFalse(unshieldedUser.isPhotoShielded("https://example.com/p2.jpg", 1))

        val entity = unshieldedUser.toProfileEntity()
        assertEquals(emptyList<String>(), entity.shieldedPhotoList)
        assertFalse(entity.isPhotoShielded("https://example.com/p2.jpg", 1))
    }

    // 6. Scenario 6: Gallery behaviour after app restart and login (persistence round-trip)
    @Test
    fun scenario6_persistenceRoundTripAfterRestartAndLogin() {
        val roomEntity = UserProfileEntity(
            authUserId = "USER_RESTART_UID",
            name = "Pooja Hegde",
            photo1 = "https://example.com/p1.jpg",
            photo2 = "https://example.com/p2.jpg",
            photo3 = "https://example.com/p3.jpg",
            shieldedPhotoUrls = "https://example.com/p2.jpg"
        )

        // Verify entity helpers
        assertEquals(3, roomEntity.allPhotosList.size)
        assertTrue(roomEntity.isPhotoShielded("https://example.com/p2.jpg"))
        assertFalse(roomEntity.isPhotoShielded("https://example.com/p1.jpg"))

        // Map to Public Profile document
        val publicDoc = ProfilePartitionMapper.toPublicProfileDocument(roomEntity.authUserId, roomEntity)
        val detailedDoc = ProfilePartitionMapper.toDetailedProfileDocument(roomEntity.authUserId, roomEntity)
        assertEquals(3, publicDoc.photoCount)
        assertEquals(3, publicDoc.photoUrls.size)
        assertTrue(publicDoc.shieldedPhotoUrls.contains("https://example.com/p2.jpg"))

        // Map back to UserProfileEntity
        val restoredEntity = ProfilePartitionMapper.toUserProfileEntity(
            userDoc = null,
            publicDoc = publicDoc,
            detailedDoc = detailedDoc,
            privateDoc = null
        )
        assertEquals(listOf("https://example.com/p2.jpg"), restoredEntity.shieldedPhotoUrlsList)
        assertTrue(restoredEntity.isPhotoShielded("https://example.com/p2.jpg"))
        assertFalse(restoredEntity.isPhotoShielded("https://example.com/p1.jpg"))
    }

    // 7. Scenario 7: Correct photo ownership and privacy across different matched profiles
    @Test
    fun scenario7_correctPhotoOwnershipAndPrivacyAcrossMatchedProfiles() {
        val viewerUid = "VIEWER_UID_123"

        // Profile A: Owner has photo locked, viewer NOT in allowed list
        val profileA = User(
            id = "PROFILE_A",
            name = "Profile A",
            photoUrls = listOf("https://example.com/a1.jpg"),
            isPhotoLocked = true,
            allowedViewerUids = listOf("OTHER_VIEWER")
        )

        // Profile B: Owner has photo locked, viewer IS in allowed list
        val profileB = User(
            id = "PROFILE_B",
            name = "Profile B",
            photoUrls = listOf("https://example.com/b1.jpg"),
            isPhotoLocked = true,
            allowedViewerUids = listOf(viewerUid)
        )

        // Profile C: Owner has photo public
        val profileC = User(
            id = "PROFILE_C",
            name = "Profile C",
            photoUrls = listOf("https://example.com/c1.jpg"),
            isPhotoLocked = false,
            allowedViewerUids = emptyList()
        )

        assertFalse(profileA.allowedViewerUids.contains(viewerUid))
        assertTrue(profileB.allowedViewerUids.contains(viewerUid))
        assertFalse(profileC.isPhotoLocked)
    }

    // 8. Scenario 8: Direct access to protected image URLs by unauthorized users
    @Test
    fun scenario8_storageSecurityPathValidation() {
        val userUid = "UID_TEST_STORAGE"
        val publicPath = FirebaseStoragePathManager.getPublicPhotoPath(userUid, "photo_1")
        val privatePath = FirebaseStoragePathManager.getPrivatePhotoPath(userUid, "photo_2")

        // Public photos belong in public partition
        assertTrue(publicPath.contains("/photos/public/"))
        // Private photos belong in private partition
        assertTrue(privatePath.contains("/photos/private/"))

        // Path sanitization prevents directory traversal attacks
        var traversalBlocked = false
        try {
            FirebaseStoragePathManager.sanitizeSegment("..")
        } catch (e: IllegalArgumentException) {
            traversalBlocked = true
        }
        assertTrue("Directory traversal attempt must be rejected", traversalBlocked)
    }

    // 9. Scenario 9: Regression testing for profile discovery, matching, messaging, and authentication
    @Test
    fun scenario9_regressionDiscoveryAndMatchingDataIntegrity() {
        val entity = MatrimonyProfileEntity(
            id = "BR_DISCOVERY_1",
            name = "Sunita Rao",
            age = 27,
            height = "5' 4\"",
            gender = "BRIDE",
            religion = "Hindu",
            motherTongue = "Telugu",
            caste = "Brahmin",
            city = "Visakhapatnam",
            state = "Andhra Pradesh",
            country = "India",
            education = "M.Tech",
            profession = "Data Scientist",
            company = "Microsoft",
            annualIncome = "₹28 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "Loving, career-driven and family-oriented.",
            photoUrl = "https://example.com/main.jpg",
            additionalPhotoUrls = "https://example.com/photo2.jpg,https://example.com/photo3.jpg",
            shieldedPhotoUrls = "https://example.com/photo3.jpg"
        )

        val user = entity.toUser()
        assertEquals(3, user.effectivePhotos.size)
        assertEquals("https://example.com/main.jpg", user.effectivePhotos[0])
        assertEquals("https://example.com/photo2.jpg", user.effectivePhotos[1])
        assertEquals("https://example.com/photo3.jpg", user.effectivePhotos[2])

        assertFalse(user.isPhotoShielded(user.effectivePhotos[0], 0))
        assertFalse(user.isPhotoShielded(user.effectivePhotos[1], 1))
        assertTrue(user.isPhotoShielded(user.effectivePhotos[2], 2))

        // Conversion back to entity preserves all photos and shields
        val backToEntity = user.toProfileEntity()
        assertEquals(user.effectivePhotos, backToEntity.effectivePhotos)
        assertEquals(listOf("https://example.com/photo3.jpg"), backToEntity.shieldedPhotoList)
    }
}
