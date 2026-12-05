package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.algorithm.MatchFilterAndAiEngine
import com.example.data.algorithm.MatchFilterCriteria
import com.example.data.algorithm.ReligionFilterMode
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.components.MatchesFilterSheetContent
import com.example.ui.components.MatrimonyBottomBar
import com.example.ui.components.MatrimonyTab
import com.example.ui.screens.HomeScreen
import com.example.util.LocationDistanceHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MatchesNavigationAndFilterTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleUser(
        uid: String = "user_me",
        gender: String = "Groom",
        religion: String = "Muslim",
        city: String = "Mumbai",
        profession: String = "Software Engineer",
        education: String = "B.Tech",
        age: Int = 28
    ) = UserProfileEntity(
        id = 1,
        authUserId = uid,
        name = "Zaid Khan",
        age = age,
        gender = gender,
        religion = religion,
        city = city,
        state = "Maharashtra",
        profession = profession,
        education = education,
        partnerAgeMin = 22,
        partnerAgeMax = 30,
        isLoggedIn = true,
        isProfileCompleted = true
    )

    private fun sampleCandidate(
        id: String,
        name: String,
        gender: String = "Bride",
        religion: String = "Muslim",
        maritalStatus: String = "Never Married",
        city: String = "Mumbai",
        state: String = "Maharashtra",
        profession: String = "Software Developer",
        education: String = "B.Tech",
        age: Int = 25,
        isVerified: Boolean = true,
        photoUrl: String = "",
        isPhotoLocked: Boolean = false
    ) = MatrimonyProfileEntity(
        id = id,
        name = name,
        age = age,
        height = "5'5\"",
        gender = gender,
        religion = religion,
        motherTongue = "Urdu",
        caste = "Sunni",
        city = city,
        state = state,
        country = "India",
        education = education,
        profession = profession,
        company = "TechCorp",
        annualIncome = "18 LPA",
        familyType = "Nuclear",
        familyValues = "Moderate",
        diet = "Halal",
        manglik = "No",
        maritalStatus = maritalStatus,
        bio = "Family-oriented and career-driven.",
        matchScore = 82,
        verificationStatus = if (isVerified) "ID & Photo Verified" else "Not Verified",
        isProfileCompleted = true,
        photoUrl = photoUrl,
        isPhotoLocked = isPhotoLocked,
        shieldedPhotoUrls = if (isPhotoLocked && photoUrl.isNotBlank()) photoUrl else ""
    )

    @Test
    fun test1_bottomBar_hasOnlyFourCoreTabs_andRemovesDiscoverAndAlgorithm() {
        assertEquals(
            listOf(MatrimonyTab.HOME, MatrimonyTab.INTERESTS, MatrimonyTab.MESSAGES, MatrimonyTab.PROFILE),
            MatrimonyTab.entries
        )

        composeTestRule.setContent {
            MatrimonyBottomBar(
                currentTab = MatrimonyTab.HOME,
                onTabSelected = {}
            )
        }

        composeTestRule.onNodeWithTag("tab_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_interests").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_messages").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_profile").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_algorithm").assertDoesNotExist()
        composeTestRule.onNodeWithTag("tab_discover").assertDoesNotExist()
    }

    @Test
    fun test2_strictDefaultRule_showsOnlyOppositeGenderSameReligionNeverMarried() {
        val currentUser = sampleUser(gender = "Groom", religion = "Muslim", city = "Mumbai")
        val candidates = listOf(
            sampleCandidate(id = "c_muslim_unmarried", name = "Amina Shaikh", gender = "Bride", religion = "Muslim", maritalStatus = "Never Married"),
            sampleCandidate(id = "c_hindu_unmarried", name = "Ananya Verma", gender = "Bride", religion = "Hindu", maritalStatus = "Never Married"),
            sampleCandidate(id = "c_muslim_groom", name = "Imran Ali", gender = "Groom", religion = "Muslim", maritalStatus = "Never Married"),
            sampleCandidate(id = "c_muslim_divorced", name = "Sana Mirza", gender = "Bride", religion = "Muslim", maritalStatus = "Divorced"),
            sampleCandidate(id = "c_muslim_widowed", name = "Farah Begum", gender = "Bride", religion = "Muslim", maritalStatus = "Widowed"),
            sampleCandidate(id = "c_muslim_awaiting", name = "Nadia Qureshi", gender = "Bride", religion = "Muslim", maritalStatus = "Awaiting Divorce")
        )

        val defaultCriteria = MatchFilterCriteria()
        assertEquals(0, defaultCriteria.activeFilterCount())

        val result = MatchFilterAndAiEngine.filterMatches(
            all = candidates,
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "",
            criteria = defaultCriteria
        )

        assertEquals(listOf("c_muslim_unmarried"), result.filteredProfiles.map { it.id })
    }

    @Test
    fun test3_explicitReligionAndMaritalFilters_revealCrossReligionAndDivorcedProfiles_andResetRestoresStrictDefault() {
        val currentUser = sampleUser(gender = "Groom", religion = "Muslim")
        val candidates = listOf(
            sampleCandidate(id = "c_muslim_unmarried", name = "Amina Shaikh", religion = "Muslim", maritalStatus = "Never Married"),
            sampleCandidate(id = "c_hindu_unmarried", name = "Ananya Verma", religion = "Hindu", maritalStatus = "Never Married"),
            sampleCandidate(id = "c_muslim_divorced", name = "Sana Mirza", religion = "Muslim", maritalStatus = "Divorced")
        )

        // 1. Open to All Religions
        val allReligions = MatchFilterAndAiEngine.filterMatches(
            all = candidates,
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "",
            criteria = MatchFilterCriteria(religionMode = ReligionFilterMode.ALL_RELIGIONS)
        )
        assertEquals(
            listOf("c_muslim_unmarried", "c_hindu_unmarried"),
            allReligions.filteredProfiles.map { it.id }
        )

        // 2. Specific Religion = Hindu
        val specificHindu = MatchFilterAndAiEngine.filterMatches(
            all = candidates,
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "",
            criteria = MatchFilterCriteria(religionMode = ReligionFilterMode.SPECIFIC, specificReligion = "Hindu")
        )
        assertEquals(listOf("c_hindu_unmarried"), specificHindu.filteredProfiles.map { it.id })

        // 3. Explicit Marital Status = Divorced
        val divorcedOnly = MatchFilterAndAiEngine.filterMatches(
            all = candidates,
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "",
            criteria = MatchFilterCriteria(maritalStatuses = setOf("Divorced"))
        )
        assertEquals(listOf("c_muslim_divorced"), divorcedOnly.filteredProfiles.map { it.id })

        // 4. Reset restores strict same-religion unmarried
        val resetResult = MatchFilterAndAiEngine.filterMatches(
            all = candidates,
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "",
            criteria = MatchFilterCriteria()
        )
        assertEquals(listOf("c_muslim_unmarried"), resetResult.filteredProfiles.map { it.id })
    }

    @Test
    fun test4_distanceSliderAndLocationDistanceHelper_filterByRadius() {
        val currentUser = sampleUser(city = "Mumbai")
        // Register exact coordinates for a Thane-adjacent candidate (~18 km from Mumbai center)
        LocationDistanceHelper.registerCoordinates("c_nearby", 19.2183, 72.9781)

        val nearbyCandidate = sampleCandidate(id = "c_nearby", name = "Hina Patel", city = "Thane")
        val puneCandidate = sampleCandidate(id = "c_pune", name = "Ruksar Sayyed", city = "Pune")
        val delhiCandidate = sampleCandidate(id = "c_delhi", name = "Zoya Khan", city = "Delhi")

        val within50Km = MatchFilterAndAiEngine.filterMatches(
            all = listOf(nearbyCandidate, puneCandidate, delhiCandidate),
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "",
            criteria = MatchFilterCriteria(distanceKm = 50)
        )
        assertEquals(listOf("c_nearby"), within50Km.filteredProfiles.map { it.id })
        assertNotNull(within50Km.distancesByProfileId["c_nearby"])

        val within160Km = MatchFilterAndAiEngine.filterMatches(
            all = listOf(nearbyCandidate, puneCandidate, delhiCandidate),
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "",
            criteria = MatchFilterCriteria(distanceKm = 160)
        )
        assertEquals(listOf("c_nearby", "c_pune"), within160Km.filteredProfiles.map { it.id })

        assertEquals("Same City", LocationDistanceHelper.formatDistanceBadge(2.0))
        assertEquals("118 km away", LocationDistanceHelper.formatDistanceBadge(118.4))
    }

    @Test
    fun test5_searchQueryAndAiMatchSummary_ranksCompatibleProfilesWithReasons() {
        val currentUser = sampleUser(
            religion = "Muslim",
            city = "Mumbai",
            profession = "Software Engineer",
            education = "B.Tech",
            age = 28
        )
        val highMatch = sampleCandidate(
            id = "c_high",
            name = "Amina Siddiqui",
            religion = "Muslim",
            city = "Mumbai",
            profession = "Software Developer",
            education = "B.Tech CS",
            age = 26
        )
        val lowerMatch = sampleCandidate(
            id = "c_low",
            name = "Shabnam Begum",
            religion = "Muslim",
            city = "Lucknow",
            profession = "Fashion Designer",
            education = "BA",
            age = 34
        )

        // Search filters by profession / city / education / name
        val searchResult = MatchFilterAndAiEngine.filterMatches(
            all = listOf(highMatch, lowerMatch),
            currentUser = currentUser,
            genderFilter = "BRIDE",
            query = "Lucknow",
            criteria = MatchFilterCriteria()
        )
        assertEquals(listOf("c_low"), searchResult.filteredProfiles.map { it.id })

        val highSummary = MatchFilterAndAiEngine.computeAiMatchSummary(currentUser, highMatch, distanceKm = 4.0)
        val lowSummary = MatchFilterAndAiEngine.computeAiMatchSummary(currentUser, lowerMatch, distanceKm = 1200.0)

        assertTrue(highSummary.matchPercentage >= lowSummary.matchPercentage)
        assertTrue(highSummary.matchReasons.contains("Same Religion"))
        assertTrue(highSummary.matchReasons.contains("Matching Profession"))
        assertTrue(highSummary.matchReasons.contains("Same City"))
    }

    @Test
    fun test6_homeScreen_rendersUnifiedTopControls_aiMatchBadges_distanceBadge_andPreservesPrivacyShield() {
        val shieldedProfile = sampleCandidate(
            id = "c_shielded",
            name = "Mehak Ansari",
            city = "Pune",
            photoUrl = "https://example.com/mehak.jpg",
            isPhotoLocked = true
        )
        val aiSummary = MatchFilterAndAiEngine.computeAiMatchSummary(sampleUser(), shieldedProfile, distanceKm = 118.0)

        // 1. Default state: NO active filter bar, NO AI banner, NO distance badge
        var latestQuery = ""
        composeTestRule.setContent {
            HomeScreen(
                profiles = listOf(shieldedProfile),
                totalProfilesCount = 1,
                currentPage = 1,
                pageSize = 10,
                hasMorePages = false,
                onProfileClick = {},
                onShortlistToggle = {},
                onSendInterest = {},
                onAiReportClick = {},
                onFilterClick = {},
                searchQuery = "",
                onSearchQueryChange = { latestQuery = it },
                isAiMatchActive = false,
                onToggleAiMatch = {},
                activeFilterCount = 0,
                isDistanceFilterActive = false,
                candidateDistancesKm = mapOf("c_shielded" to 118.0),
                aiMatchSummaries = emptyMap(),
                activeReligionLabel = "Muslim"
            )
        }

        composeTestRule.onNodeWithTag("matches_top_controls").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_ai_match_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_filter_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_active_filters_bar").assertDoesNotExist()
        composeTestRule.onNodeWithTag("ai_match_active_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_distance_badge_c_shielded", useUnmergedTree = true).assertDoesNotExist()

        composeTestRule.onNodeWithTag("matches_search_input").performTextInput("Mehak")
        assertEquals("Mehak", latestQuery)

        // Scroll to the Privacy Shielded card in LazyColumn and verify "Request Access" remains intact
        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(hasTestTag("profile_card_c_shielded"))
        composeTestRule.onNodeWithText("Request Access", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun test7_homeScreen_showsAiMatchBadgeAndDistanceBadgeWhenActive() {
        val profile = sampleCandidate(
            id = "c_ai_1",
            name = "Mariam Khan",
            city = "Mumbai",
            photoUrl = "https://example.com/mariam.jpg",
            isPhotoLocked = false
        )
        val aiSummary = MatchFilterAndAiEngine.computeAiMatchSummary(sampleUser(), profile, distanceKm = 12.0)

        var resetClicked = false
        composeTestRule.setContent {
            HomeScreen(
                profiles = listOf(profile),
                totalProfilesCount = 1,
                currentPage = 1,
                pageSize = 10,
                hasMorePages = false,
                onProfileClick = {},
                onShortlistToggle = {},
                onSendInterest = {},
                onAiReportClick = {},
                onFilterClick = {},
                isAiMatchActive = true,
                onToggleAiMatch = {},
                activeFilterCount = 2,
                onResetFilters = { resetClicked = true },
                isDistanceFilterActive = true,
                candidateDistancesKm = mapOf("c_ai_1" to 12.0),
                aiMatchSummaries = mapOf("c_ai_1" to aiSummary),
                religionFilterMode = ReligionFilterMode.ALL_RELIGIONS,
                activeReligionLabel = "All Religions"
            )
        }

        composeTestRule.onNodeWithTag("ai_match_active_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_active_filters_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_filter_count_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("matches_reset_all_button").performClick()
        assertTrue(resetClicked)

        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(hasTestTag("profile_card_c_ai_1"))
        composeTestRule.onNodeWithTag("profile_distance_badge_c_ai_1", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_ai_match_card_c_ai_1", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun test8_filterBottomSheetContent_updatesDistanceReligionMaritalAndAppliesCriteria() {
        var applied: MatchFilterCriteria? = null
        var resetCalled = false

        composeTestRule.setContent {
            MatchesFilterSheetContent(
                userReligion = "Muslim",
                userCity = "Mumbai",
                initialCriteria = MatchFilterCriteria(),
                onApplyFilters = { applied = it },
                onResetAll = { resetCalled = true },
                onDismiss = {}
            )
        }

        composeTestRule.onNodeWithText("Any Distance", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("filter_distance_preset_100").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Within 100 km", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("filter_religion_open_all").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("filter_marital_divorced").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("filter_apply_button").performClick()

        val result = applied
        assertNotNull(result)
        assertEquals(100, result?.distanceKm)
        assertEquals(ReligionFilterMode.ALL_RELIGIONS, result?.religionMode)
        assertEquals(setOf("Divorced"), result?.maritalStatuses)
        assertEquals(3, result?.activeFilterCount())

        composeTestRule.onNodeWithTag("filter_reset_all_button").performClick()
        assertTrue(resetCalled)
    }
}
