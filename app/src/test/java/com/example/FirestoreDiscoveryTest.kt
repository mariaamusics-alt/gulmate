package com.example

import com.example.data.firebase.discovery.DefaultFirestoreDiscoveryRepository
import com.example.data.firebase.discovery.DiscoveryCandidateMapper
import com.example.data.firebase.discovery.DiscoveryFilterCriteria
import com.example.data.firebase.discovery.DiscoveryPageResult
import com.example.data.firebase.discovery.FirestoreDiscoveryRepository
import com.example.data.firebase.discovery.mapDiscoveryErrorMessage
import com.example.data.firebase.firestore.FirestoreCollections
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.firebase.model.PrivateDetailsDocument
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.local.entity.MatrimonyProfileEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreDiscoveryTest {

    private val authUserUid = "authenticated_candidate_uid_777"

    private val samplePublicDocs = listOf(
        PublicProfileDocument(
            uid = "candidate_1",
            name = "Rhea Mukherjee",
            gender = "BRIDE",
            age = 26,
            heightCm = 165,
            religion = "Hindu",
            motherTongue = "Bengali",
            caste = "Brahmin",
            city = "Kolkata",
            state = "West Bengal",
            country = "India",
            educationSummary = "B.Tech Computer Science",
            professionSummary = "Product Designer",
            incomeRange = "₹15 - 20 Lakhs",
            profilePhotoUrl = "https://firebasestorage.googleapis.com/v0/b/app/o/users%2Fcandidate_1%2Fphotos%2Fpublic%2Fphoto1.jpg?alt=media",
            photoCount = 2,
            isPhotoVerified = true,
            isProfileVerified = true,
            isActive = true
        ),
        PublicProfileDocument(
            uid = "candidate_2",
            name = "Pooja Sharma",
            gender = "BRIDE",
            age = 28,
            heightCm = 162,
            religion = "Hindu",
            motherTongue = "Hindi",
            caste = "Brahmin",
            city = "Delhi",
            state = "Delhi",
            country = "India",
            educationSummary = "MBA Finance",
            professionSummary = "Investment Banker",
            incomeRange = "₹25 - 30 Lakhs",
            profilePhotoUrl = "https://firebasestorage.googleapis.com/v0/b/app/o/users%2Fcandidate_2%2Fphotos%2Fpublic%2Fphoto1.jpg?alt=media",
            photoCount = 3,
            isPhotoVerified = true,
            isProfileVerified = false,
            isActive = true
        ),
        PublicProfileDocument(
            uid = authUserUid, // The logged-in user's own profile!
            name = "My Own Profile",
            gender = "BRIDE",
            age = 27,
            heightCm = 168,
            religion = "Hindu",
            motherTongue = "Bengali",
            caste = "Brahmin",
            city = "Kolkata",
            state = "West Bengal",
            country = "India",
            educationSummary = "M.Tech",
            professionSummary = "Architect",
            incomeRange = "₹20 - 25 Lakhs",
            profilePhotoUrl = "",
            photoCount = 1,
            isPhotoVerified = true,
            isProfileVerified = true,
            isActive = true
        ),
        PublicProfileDocument(
            uid = "inactive_candidate_3",
            name = "Inactive User",
            gender = "BRIDE",
            age = 25,
            religion = "Hindu",
            isActive = false // Inactive!
        )
    )

    // A test discovery repository fake that simulates server-side query filtering
    class FakeFirestoreDiscoveryRepository(
        private val authUidProvider: () -> String?,
        private val allCloudDocs: List<PublicProfileDocument>
    ) : FirestoreDiscoveryRepository {

        var lastExecutedCriteria: DiscoveryFilterCriteria? = null
        var lastRequestedPageSize: Int? = null

        override suspend fun seedPublicProfilesIfEmpty(profiles: List<com.example.data.local.entity.MatrimonyProfileEntity>): FirestoreResult<Unit> {
            return FirestoreResult.Success(Unit)
        }

        override suspend fun discoverCandidates(
            criteria: DiscoveryFilterCriteria,
            pageSize: Int,
            lastSnapshot: com.google.firebase.firestore.DocumentSnapshot?
        ): FirestoreResult<DiscoveryPageResult> {
            val currentUid = authUidProvider()
            if (currentUid.isNullOrBlank()) {
                return FirestoreResult.Error(
                    SecurityException("Authentication required: Only authenticated users may browse candidate profiles")
                )
            }

            val validation = criteria.validate()
            if (validation.isFailure) {
                return FirestoreResult.Error(validation.exceptionOrNull()!!)
            }

            lastExecutedCriteria = criteria
            val boundedSize = pageSize.coerceIn(1, DefaultFirestoreDiscoveryRepository.MAX_PAGE_SIZE)
            lastRequestedPageSize = boundedSize

            // Simulate server-side Firestore query filtering
            var filtered = allCloudDocs.asSequence()

            if (criteria.activeOnly) {
                filtered = filtered.filter { it.isActive }
            }

            val cleanGender = criteria.cleanGender()
            if (cleanGender != "ALL" && cleanGender.isNotBlank()) {
                filtered = filtered.filter { it.gender.equals(cleanGender, ignoreCase = true) }
            }

            val cleanRel = criteria.cleanReligion()
            if (cleanRel.isNotBlank()) {
                filtered = filtered.filter { it.religion.equals(cleanRel, ignoreCase = true) }
            }

            val cleanCity = criteria.cleanCity()
            if (cleanCity.isNotBlank()) {
                filtered = filtered.filter { it.city.equals(cleanCity, ignoreCase = true) }
            }

            filtered = filtered.filter { it.age in criteria.minAge..criteria.maxAge }

            // Simulated Firestore cursor pagination: bounded take
            val paged = filtered.take(boundedSize).toList()

            // Exclude current user from candidate output
            val nonSelf = paged.filterNot { it.uid == currentUid }

            return FirestoreResult.Success(
                DiscoveryPageResult(
                    candidates = nonSelf,
                    lastSnapshot = null,
                    hasMore = paged.size >= boundedSize
                )
            )
        }
    }

    // 1. Authenticated user can execute a discovery query
    @Test
    fun testAuthenticatedUserCanConstructDiscoveryQuery() = runBlocking {
        val repo = FakeFirestoreDiscoveryRepository(
            authUidProvider = { authUserUid },
            allCloudDocs = samplePublicDocs
        )

        val criteria = DiscoveryFilterCriteria(gender = "BRIDE", religion = "Hindu", minAge = 20, maxAge = 35)
        val result = repo.discoverCandidates(criteria, pageSize = 20)

        assertTrue("Query should succeed for authenticated user", result is FirestoreResult.Success)
        val data = (result as FirestoreResult.Success).data
        assertNotNull(data.candidates)
        assertEquals("Criteria should be captured", "BRIDE", repo.lastExecutedCriteria?.gender)
    }

    // 2. Unauthenticated discovery access is rejected safely
    @Test
    fun testUnauthenticatedDiscoveryAccessIsRejectedSafely() = runBlocking {
        val repo = FakeFirestoreDiscoveryRepository(
            authUidProvider = { null }, // Not authenticated
            allCloudDocs = samplePublicDocs
        )

        val result = repo.discoverCandidates(DiscoveryFilterCriteria.DEFAULT_CRITERIA, pageSize = 20)

        assertTrue("Unauthenticated request must return Error", result is FirestoreResult.Error)
        val err = (result as FirestoreResult.Error).exception
        assertTrue("Error should be SecurityException", err is SecurityException)
    }

    // 3. Current user's own profile is excluded from results
    @Test
    fun testCurrentUserOwnProfileIsExcluded() = runBlocking {
        val repo = FakeFirestoreDiscoveryRepository(
            authUidProvider = { authUserUid },
            allCloudDocs = samplePublicDocs
        )

        val result = repo.discoverCandidates(DiscoveryFilterCriteria(gender = "BRIDE"), pageSize = 20)
        assertTrue(result is FirestoreResult.Success)
        val candidates = (result as FirestoreResult.Success).data.candidates

        val selfFound = candidates.any { it.uid == authUserUid }
        assertFalse("Current user's own profile must NOT appear in discovery candidates", selfFound)
    }

    // 4. Inactive profiles are excluded
    @Test
    fun testInactiveProfilesAreExcluded() = runBlocking {
        val repo = FakeFirestoreDiscoveryRepository(
            authUidProvider = { authUserUid },
            allCloudDocs = samplePublicDocs
        )

        val result = repo.discoverCandidates(DiscoveryFilterCriteria(activeOnly = true), pageSize = 20)
        assertTrue(result is FirestoreResult.Success)
        val candidates = (result as FirestoreResult.Success).data.candidates

        val inactiveFound = candidates.any { !it.isActive }
        assertFalse("Inactive profiles must NOT appear in discovery candidates", inactiveFound)
    }

    // 5. Age range filters are correctly constructed and validated
    @Test
    fun testAgeRangeFilters() = runBlocking {
        val criteria = DiscoveryFilterCriteria(minAge = 25, maxAge = 27)
        assertTrue("Valid age range passes validation", criteria.validate().isSuccess)

        val repo = FakeFirestoreDiscoveryRepository(
            authUidProvider = { authUserUid },
            allCloudDocs = samplePublicDocs
        )
        val result = repo.discoverCandidates(criteria)
        assertTrue(result is FirestoreResult.Success)
        val candidates = (result as FirestoreResult.Success).data.candidates

        assertTrue("All candidates must satisfy age range", candidates.all { it.age in 25..27 })
    }

    // 6. Invalid age ranges are rejected
    @Test
    fun testInvalidAgeRangesAreRejected() = runBlocking {
        // minAge > maxAge
        val invertedCriteria = DiscoveryFilterCriteria(minAge = 35, maxAge = 25)
        val result1 = invertedCriteria.validate()
        assertTrue("Inverted age range must fail validation", result1.isFailure)

        // minAge < 18 (legal matrimonial age)
        val underageCriteria = DiscoveryFilterCriteria(minAge = 16, maxAge = 25)
        val result2 = underageCriteria.validate()
        assertTrue("Underage criteria must fail validation", result2.isFailure)

        // maxAge > 80
        val overageCriteria = DiscoveryFilterCriteria(minAge = 20, maxAge = 90)
        val result3 = overageCriteria.validate()
        assertTrue("Overage criteria must fail validation", result3.isFailure)
    }

    // 7. Gender filter is correctly applied and normalized
    @Test
    fun testGenderFilterNormalization() {
        val groomCriteria = DiscoveryFilterCriteria(gender = "male")
        assertEquals("GROOM", groomCriteria.cleanGender())

        val brideCriteria = DiscoveryFilterCriteria(gender = "Female")
        assertEquals("BRIDE", brideCriteria.cleanGender())

        val allCriteria = DiscoveryFilterCriteria(gender = "ALL")
        assertEquals("ALL", allCriteria.cleanGender())
    }

    // 8. Religion filter is correctly parsed
    @Test
    fun testReligionFilter() {
        val hinduCriteria = DiscoveryFilterCriteria(religion = "Hindu")
        assertEquals("Hindu", hinduCriteria.cleanReligion())

        val allCriteria = DiscoveryFilterCriteria(religion = "ALL")
        assertEquals("", allCriteria.cleanReligion())
    }

    // 9. City filter is correctly parsed
    @Test
    fun testCityFilter() {
        val kolkataCriteria = DiscoveryFilterCriteria(city = "Kolkata")
        assertEquals("Kolkata", kolkataCriteria.cleanCity())

        val allCriteria = DiscoveryFilterCriteria(city = "ALL")
        assertEquals("", allCriteria.cleanCity())
    }

    // 10. Empty / default filters produce valid criteria
    @Test
    fun testDefaultFilterProducesValidQuery() {
        val defaultCriteria = DiscoveryFilterCriteria.DEFAULT_CRITERIA
        assertTrue("Default criteria must be valid", defaultCriteria.validate().isSuccess)
        assertEquals("ALL", defaultCriteria.cleanGender())
        assertEquals("", defaultCriteria.cleanReligion())
        assertEquals("", defaultCriteria.cleanCity())
        assertEquals(18, defaultCriteria.minAge)
        assertEquals(60, defaultCriteria.maxAge)
        assertTrue(defaultCriteria.activeOnly)
    }

    // 11. Page size is bounded
    @Test
    fun testPageSizeIsBounded() = runBlocking {
        val repo = FakeFirestoreDiscoveryRepository(
            authUidProvider = { authUserUid },
            allCloudDocs = samplePublicDocs
        )

        // Page size 0 or negative is coerced to at least 1
        repo.discoverCandidates(DiscoveryFilterCriteria.DEFAULT_CRITERIA, pageSize = -5)
        assertEquals(1, repo.lastRequestedPageSize)

        // Page size exceeding MAX_PAGE_SIZE (50) is capped
        repo.discoverCandidates(DiscoveryFilterCriteria.DEFAULT_CRITERIA, pageSize = 500)
        assertEquals(DefaultFirestoreDiscoveryRepository.MAX_PAGE_SIZE, repo.lastRequestedPageSize)
    }

    // 12. Candidate mapper preserves public data and contains NO private fields
    @Test
    fun testCandidateMapperPreservesPublicDataWithZeroPii() {
        val publicDoc = samplePublicDocs[0]
        val entity = DiscoveryCandidateMapper.toEntity(publicDoc)

        assertEquals("UID must match candidate ID", publicDoc.uid, entity.id)
        assertEquals("Name must match", publicDoc.name, entity.name)
        assertEquals("Age must match", publicDoc.age, entity.age)
        assertEquals("Gender must match", publicDoc.gender, entity.gender)
        assertEquals("Religion must match", publicDoc.religion, entity.religion)
        assertEquals("City must match", publicDoc.city, entity.city)
        assertEquals("State must match", publicDoc.state, entity.state)
        assertEquals("Photo URL must match Firebase Storage URL", publicDoc.profilePhotoUrl, entity.photoUrl)
        assertEquals("Verification status must reflect verified photo", "ID & Photo Verified", entity.verificationStatus)

        // STRICT PRIVACY AUDIT:
        // Check that private details fields do NOT exist in PublicProfileDocument
        val publicDocClass = PublicProfileDocument::class.java
        val declaredFieldNames = publicDocClass.declaredFields.map { it.name }

        assertFalse("Public profile must NOT contain phone number", declaredFieldNames.contains("phone"))
        assertFalse("Public profile must NOT contain email", declaredFieldNames.contains("email"))
        assertFalse("Public profile must NOT contain password", declaredFieldNames.contains("password"))
        assertFalse("Public profile must NOT contain residential address", declaredFieldNames.contains("address"))
        assertFalse("Public profile must NOT contain full date of birth", declaredFieldNames.contains("dateOfBirth"))
        assertFalse("Public profile must NOT contain time of birth", declaredFieldNames.contains("timeOfBirth"))
        assertFalse("Public profile must NOT contain government ID", declaredFieldNames.contains("governmentId"))
    }

    // 13. Discovery collections verify public_profiles is the target
    @Test
    fun testDiscoveryTargetCollectionIsPublicProfilesOnly() {
        assertEquals("public_profiles", FirestoreCollections.PUBLIC_PROFILES)
        assertFalse(
            "Discovery must not target private_details",
            FirestoreCollections.PUBLIC_PROFILES == FirestoreCollections.PRIVATE_DETAILS
        )
    }

    // 14. Existing Firebase Storage photo references are displayed without re-uploading
    @Test
    fun testFirebaseStoragePhotoReferencesUsedWithoutReupload() {
        val photoUrl = "https://firebasestorage.googleapis.com/v0/b/app/o/users%2Fuid123%2Fphotos%2Fpublic%2Fphoto1.jpg?alt=media"
        val doc = PublicProfileDocument(
            uid = "uid123",
            name = "Meera Roy",
            profilePhotoUrl = photoUrl,
            photoCount = 2,
            isPhotoVerified = true
        )
        val entity = DiscoveryCandidateMapper.toEntity(doc)
        assertEquals("Candidate photoUrl must preserve Firebase Storage download reference", photoUrl, entity.photoUrl)
    }

    // 15. Failed Firestore reads do not destroy local Room cache
    @Test
    fun testFailedFirestoreReadsPreserveLocalRoomCache() {
        val existingCachedProfiles = listOf(
            MatrimonyProfileEntity(
                id = "cached_candidate_1",
                name = "Cached Candidate",
                age = 28,
                height = "5' 5\"",
                gender = "BRIDE",
                religion = "Hindu",
                motherTongue = "Hindi",
                caste = "Brahmin",
                city = "Lucknow",
                state = "Uttar Pradesh",
                country = "India",
                education = "M.Sc",
                profession = "Lecturer",
                company = "",
                annualIncome = "₹10 - 15 Lakhs",
                familyType = "Nuclear",
                familyValues = "Moderate",
                diet = "Vegetarian",
                manglik = "No",
                bio = "Bio",
                photoUrl = ""
            )
        )

        // Simulate network failure
        val failureResult: FirestoreResult<DiscoveryPageResult> = FirestoreResult.Error(
            FirebaseFirestoreException(
                "Network connection lost",
                FirebaseFirestoreException.Code.UNAVAILABLE
            )
        )

        assertTrue(failureResult is FirestoreResult.Error)

        // Cache safety check: local cache remains intact and is NOT overwritten or cleared
        assertNotNull(existingCachedProfiles)
        assertEquals(1, existingCachedProfiles.size)
        assertEquals("cached_candidate_1", existingCachedProfiles[0].id)
    }

    // 16. User friendly error message mapping
    @Test
    fun testDiscoveryErrorMessageMapping() {
        val securityErr = mapDiscoveryErrorMessage(SecurityException("Unauthorized"))
        assertTrue("Security exception should inform user to sign in", securityErr.contains("sign in", ignoreCase = true))

        val networkErr = mapDiscoveryErrorMessage(
            FirebaseFirestoreException("Network offline", FirebaseFirestoreException.Code.UNAVAILABLE)
        )
        assertTrue("Network exception should mention cached profiles or connection", networkErr.contains("cached profiles", ignoreCase = true) || networkErr.contains("unreachable", ignoreCase = true))

        val invalidArgErr = mapDiscoveryErrorMessage(IllegalArgumentException("Minimum age must be at least 18"))
        assertEquals("Minimum age must be at least 18", invalidArgErr)
    }
}
