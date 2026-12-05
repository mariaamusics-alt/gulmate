package com.example

import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.model.User
import com.example.ui.components.MatchCard
import com.example.ui.components.ProfileCard
import com.example.ui.components.ProfilePhotoCarousel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserModelAndMatchCardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun userModel_photoUrls_list_supported() {
        val user = User(
            id = "USR_1",
            name = "Priya Sharma",
            photoUrls = listOf(
                "https://example.com/photo1.jpg",
                "https://example.com/photo2.jpg",
                "https://example.com/photo3.jpg"
            )
        )

        assertEquals(3, user.photoUrls.size)
        assertEquals(3, user.effectivePhotos.size)
        assertEquals("https://example.com/photo1.jpg", user.effectivePhotos[0])
        assertEquals("https://example.com/photo2.jpg", user.effectivePhotos[1])
        assertEquals("https://example.com/photo3.jpg", user.effectivePhotos[2])
    }

    @Test
    fun userModel_backwardsCompatibility_fallbackToProfileImageUrl() {
        // When photoUrls is empty, but legacy profileImageUrl exists
        val user = User(
            id = "USR_LEGACY",
            name = "Rohan Verma",
            profileImageUrl = "https://example.com/legacy_avatar.jpg",
            photoUrls = emptyList()
        )

        assertTrue(user.photoUrls.isEmpty())
        assertEquals(1, user.effectivePhotos.size)
        assertEquals("https://example.com/legacy_avatar.jpg", user.effectivePhotos.first())
    }

    @Test
    fun userModel_emptyPhotos_returnsEmptyList() {
        val user = User(
            id = "USR_EMPTY",
            name = "Ananya Patel",
            profileImageUrl = null,
            photoUrls = emptyList()
        )

        assertTrue(user.effectivePhotos.isEmpty())
    }

    @Test
    fun userModel_photoUrlsPrecedenceOverLegacyProfileImageUrl() {
        val user = User(
            id = "USR_HYBRID",
            name = "Vikram Malhotra",
            profileImageUrl = "https://example.com/old.jpg",
            photoUrls = listOf("https://example.com/new1.jpg", "https://example.com/new2.jpg")
        )

        assertEquals(2, user.effectivePhotos.size)
        assertEquals("https://example.com/new1.jpg", user.effectivePhotos[0])
        assertEquals("https://example.com/new2.jpg", user.effectivePhotos[1])
    }

    @Test
    fun matrimonyProfileEntity_toUser_andEffectivePhotos() {
        val entity = MatrimonyProfileEntity(
            id = "BR_01",
            name = "Pooja Hegde",
            age = 26,
            height = "5' 6\"",
            gender = "BRIDE",
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Brahmin",
            city = "Mumbai",
            state = "Maharashtra",
            country = "India",
            education = "B.Tech Computer Science",
            profession = "Software Architect",
            company = "Google",
            annualIncome = "₹35 LPA",
            familyType = "Nuclear",
            familyValues = "Moderate",
            diet = "Vegetarian",
            manglik = "No",
            bio = "https://example.com/pooja_second.jpg",
            photoUrl = "https://example.com/pooja_main.jpg"
        )

        val user = entity.toUser()
        assertEquals("BR_01", user.id)
        assertEquals("Pooja Hegde", user.name)
        assertEquals(2, user.effectivePhotos.size)
        assertEquals("https://example.com/pooja_main.jpg", user.effectivePhotos[0])
        assertEquals("https://example.com/pooja_second.jpg", user.effectivePhotos[1])
    }

    @Test
    fun profilePhotoCarousel_zeroPhotos_rendersFallbackAvatar() {
        composeTestRule.setContent {
            ProfilePhotoCarousel(
                photos = emptyList(),
                userName = "Test User",
                initials = "TU",
                avatarColorHex = "#800020",
                isVerified = true
            )
        }

        composeTestRule.onNodeWithText("Photos Available Upon Request").assertIsDisplayed()
        composeTestRule.onNodeWithText("TU").assertIsDisplayed()
    }

    @Test
    fun matchCard_withMultiplePhotos_rendersCarouselAndIndicators() {
        val user = User(
            id = "USR_TEST_101",
            name = "Sneha Reddy",
            age = 25,
            height = "5' 5\"",
            religion = "Hindu",
            caste = "Reddy",
            city = "Hyderabad",
            state = "Telangana",
            profession = "Product Designer",
            company = "Adobe",
            education = "NID Ahmedabad",
            matchScore = 96,
            photoUrls = listOf(
                "https://example.com/sneha_1.jpg",
                "https://example.com/sneha_2.jpg",
                "https://example.com/sneha_3.jpg",
                "https://example.com/sneha_4.jpg"
            )
        )

        composeTestRule.setContent {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.size(width = 400.dp, height = 800.dp)
            ) {
                MatchCard(user = user)
            }
        }

        composeTestRule.onNodeWithTag("match_card_USR_TEST_101").assertExists()
        composeTestRule.onNodeWithTag("photo_carousel_pager", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("carousel_dot_indicators", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("carousel_counter_pill", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("1/4", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Sneha Reddy").assertExists()
        composeTestRule.onNodeWithText("96% Match").assertExists()
    }

    @Test
    fun matchCard_verifiedUser_displaysBlueVerifiedTick() {
        val verifiedUser = User(
            id = "USR_VERIFIED_1",
            name = "Aarav Gupta",
            isVerified = true,
            photoUrls = listOf("https://example.com/aarav.jpg")
        )

        composeTestRule.setContent {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.size(width = 400.dp, height = 800.dp)
            ) {
                MatchCard(user = verifiedUser)
            }
        }

        composeTestRule.onNodeWithTag("blue_verified_badge_USR_VERIFIED_1", useUnmergedTree = true).assertExists()
    }

    @Test
    fun matchCard_unverifiedUser_displaysNotVerifiedBadge() {
        val unverifiedUser = User(
            id = "USR_UNVERIFIED_2",
            name = "Rajat Jain",
            isVerified = false,
            photoUrls = listOf("https://example.com/rajat.jpg")
        )

        composeTestRule.setContent {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.size(width = 400.dp, height = 800.dp)
            ) {
                MatchCard(user = unverifiedUser)
            }
        }

        composeTestRule.onNodeWithTag("not_verified_badge_USR_UNVERIFIED_2", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Not Verified", useUnmergedTree = true).assertExists()
    }
}
