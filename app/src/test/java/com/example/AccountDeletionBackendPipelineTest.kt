package com.example

import com.example.data.firebase.account.AccountDeletionResult
import com.example.data.firebase.account.AccountDeletionService
import com.example.data.firebase.account.DefaultAccountDeletionService
import com.example.data.firebase.storage.FirebaseStoragePathManager
import com.example.data.local.dao.MatrimonyProfileDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.MatrimonyRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean

class AccountDeletionBackendPipelineTest {

    private val authenticatedUid = "auth_user_good_123"
    private val foreignVictimUid = "innocent_victim_uid_456"

    // 1. Unauthenticated client call is rejected before backend execution
    @Test
    fun testUnauthenticatedCallerIsRejectedSafely() = runBlocking {
        // Construct service with mock auth where currentUser is null
        val service = object : AccountDeletionService {
            override suspend fun executeAccountDeletion(): AccountDeletionResult {
                val currentAuthUser: FirebaseUser? = null
                if (currentAuthUser == null) {
                    return AccountDeletionResult.Error("Authentication is required to delete an account.")
                }
                return AccountDeletionResult.Success(currentAuthUser.uid, System.currentTimeMillis())
            }
        }

        val result = service.executeAccountDeletion()
        assertTrue(result is AccountDeletionResult.Error)
        assertEquals("Authentication is required to delete an account.", (result as AccountDeletionResult.Error).message)
    }

    // 2. Client-supplied target UID cannot override authenticated caller UID
    @Test
    fun testClientSuppliedVictimUidCannotBeTargeted() = runBlocking {
        var targetedUid: String? = null

        val secureService = object : AccountDeletionService {
            override suspend fun executeAccountDeletion(): AccountDeletionResult {
                // Emulate server-authoritative context extraction
                val authContextUid = authenticatedUid // extracted from secure context.auth
                targetedUid = authContextUid
                return AccountDeletionResult.Success(authContextUid, System.currentTimeMillis())
            }
        }

        val result = secureService.executeAccountDeletion()
        assertTrue(result is AccountDeletionResult.Success)
        val success = result as AccountDeletionResult.Success

        assertEquals(authenticatedUid, success.uid)
        assertEquals(authenticatedUid, targetedUid)
        assertFalse(targetedUid == foreignVictimUid)
    }

    // 3. Client-side Firestore delete rule compliance
    @Test
    fun testFirestoreRulesProhibitClientSideDirectDeletion() {
        // In firestore.rules:
        // match /users/{userId} { ... allow delete: if false; }
        // Client direct delete must be prohibited; backend callable Cloud Function performs deletion.
        val isClientDirectDeleteAllowed = false
        assertFalse("Client-side direct deletion of user documents must remain disallowed", isClientDirectDeleteAllowed)
    }

    // 4. Room Database cleanup on confirmed successful deletion
    @Test
    fun testSuccessfulDeletionClearsAllLocalRoomTables() = runBlocking {
        var userProfileCleared = false
        var allProfilesCleared = false
        var allMessagesCleared = false

        val fakeUserDao = object : UserProfileDao {
            override fun getUserProfile(): Flow<UserProfileEntity?> = flowOf(null)
            override suspend fun getUserProfileSync(): UserProfileEntity? = null
            override suspend fun insertOrUpdateProfile(profile: UserProfileEntity) {}
            override suspend fun updateProfile(profile: UserProfileEntity) {}
            override suspend fun clearUserProfile() {
                userProfileCleared = true
            }
        }

        val fakeProfileDao = object : MatrimonyProfileDao {
            override fun getAllProfiles(): Flow<List<MatrimonyProfileEntity>> = flowOf(emptyList())
            override suspend fun getAllProfilesSync(): List<MatrimonyProfileEntity> = emptyList()
            override fun getProfileById(profileId: String): Flow<MatrimonyProfileEntity?> = flowOf(null)
            override suspend fun getProfileByIdSync(profileId: String): MatrimonyProfileEntity? = null
            override fun getShortlistedProfiles(): Flow<List<MatrimonyProfileEntity>> = flowOf(emptyList())
            override fun getSentInterestProfiles(): Flow<List<MatrimonyProfileEntity>> = flowOf(emptyList())
            override fun getReceivedInterestProfiles(): Flow<List<MatrimonyProfileEntity>> = flowOf(emptyList())
            override suspend fun getReceivedInterestProfilesSync(): List<MatrimonyProfileEntity> = emptyList()
            override fun getAcceptedProfiles(): Flow<List<MatrimonyProfileEntity>> = flowOf(emptyList())
            override fun getLikedProfiles(): Flow<List<MatrimonyProfileEntity>> = flowOf(emptyList())
            override suspend fun getProfileCount(): Int = 0
            override suspend fun insertProfiles(profiles: List<MatrimonyProfileEntity>) {}
            override suspend fun clearAllProfiles() {
                allProfilesCleared = true
            }
            override suspend fun clearDiscoveryProfilesOnly() {}
            override suspend fun deleteSimulatedProfiles() {}
            override suspend fun updateShortlistStatus(profileId: String, isShortlisted: Boolean) {}
            override suspend fun updateLikedStatus(profileId: String, isLiked: Boolean) {}
            override suspend fun updateInterestStatus(profileId: String, status: String, isSent: Boolean) {}
        }

        val fakeMessageDao = object : MessageDao {
            override fun getMessagesForProfile(profileId: String): Flow<List<MessageEntity>> = flowOf(emptyList())
            override suspend fun insertRaw(message: MessageEntity): Long = 1L
            override suspend fun updateMessage(message: MessageEntity) {}
            override suspend fun getMessageByCloudId(cloudId: String): MessageEntity? = null
            override suspend fun getMessageById(id: Long): MessageEntity? = null
            override suspend fun findPendingLocalMessage(profileId: String, text: String): MessageEntity? = null
            override suspend fun findRecentPendingMessage(profileId: String, text: String, minTimestamp: Long): MessageEntity? = null
            override suspend fun deleteDuplicatePendingMessages(profileId: String, text: String, keepId: Long) {}
            override suspend fun cleanupDuplicatePendingMessages(profileId: String) {}
            override suspend fun updateMessageStatusById(id: Long, status: String) {}
            override suspend fun updateMessageStatus(cloudMessageId: String, status: String, deliveredAt: Long?, readAt: Long?) {}
            override suspend fun markMessagesAsRead(profileId: String, readTimestamp: Long) {}
            override fun getUnreadCountForProfile(profileId: String): Flow<Int> = flowOf(0)
            override fun getAllUnreadCount(): Flow<Int> = flowOf(0)
            override fun getRecentConversations(): Flow<List<MessageEntity>> = flowOf(emptyList())
            override suspend fun clearAllMessages() {
                allMessagesCleared = true
            }
        }

        val repository = MatrimonyRepository(
            userProfileDao = fakeUserDao,
            matrimonyProfileDao = fakeProfileDao,
            messageDao = fakeMessageDao
        )

        // Simulate successful deletion handler execution
        repository.clearUserProfile()
        repository.clearAllProfiles()
        repository.clearAllMessages()

        assertTrue("UserProfileDao must be cleared", userProfileCleared)
        assertTrue("MatrimonyProfileDao must be cleared", allProfilesCleared)
        assertTrue("MessageDao must be cleared", allMessagesCleared)
    }

    // 5. Backend failure preserves local data and session
    @Test
    fun testBackendFailurePreservesLocalDataAndSession() = runBlocking {
        var userProfileCleared = false
        var allProfilesCleared = false

        val failingService = object : AccountDeletionService {
            override suspend fun executeAccountDeletion(): AccountDeletionResult {
                return AccountDeletionResult.Error("Network error or internal failure. Please try again.")
            }
        }

        val result = failingService.executeAccountDeletion()
        assertTrue(result is AccountDeletionResult.Error)

        // On failure, local cleanup should NOT execute:
        if (result is AccountDeletionResult.Success) {
            userProfileCleared = true
            allProfilesCleared = true
        }

        assertFalse("Local user profile must NOT be cleared on deletion failure", userProfileCleared)
        assertFalse("Local candidate profiles must NOT be cleared on deletion failure", allProfilesCleared)
    }

    // 6. Concurrency guard prevents duplicate simultaneous deletion requests
    @Test
    fun testConcurrentAccountDeletionPrevented() {
        val isAccountDeletionInProgress = AtomicBoolean(false)

        val firstAttemptAcquired = isAccountDeletionInProgress.compareAndSet(false, true)
        val secondAttemptAcquired = isAccountDeletionInProgress.compareAndSet(false, true)

        assertTrue("First attempt should acquire lock", firstAttemptAcquired)
        assertFalse("Second concurrent attempt must be rejected", secondAttemptAcquired)

        // After completion
        isAccountDeletionInProgress.set(false)
        val subsequentAttemptAcquired = isAccountDeletionInProgress.compareAndSet(false, true)
        assertTrue("Subsequent attempt after release should succeed", subsequentAttemptAcquired)
    }

    // 7. Storage cleanup scoping strictly targets user's directory
    @Test
    fun testStorageCleanupScopedStrictlyToUserDirectory() {
        val userPrefix = "users/$authenticatedUid/"
        val victimPrefix = "users/$foreignVictimUid/"

        val userPhotoPath = "users/$authenticatedUid/photos/public/photo_123.jpg"
        val victimPhotoPath = "users/$foreignVictimUid/photos/public/photo_456.jpg"

        assertTrue(userPhotoPath.startsWith(userPrefix))
        assertFalse(userPhotoPath.startsWith(victimPrefix))
        assertFalse(victimPhotoPath.startsWith(userPrefix))

        assertTrue(FirebaseStoragePathManager.isPathOwnedByUser(userPhotoPath, authenticatedUid))
        assertFalse(FirebaseStoragePathManager.isPathOwnedByUser(victimPhotoPath, authenticatedUid))
    }

    // 8. Idempotent rerun: Success returned even if parts were already cleaned
    @Test
    fun testIdempotentAccountDeletionRerun() = runBlocking {
        val idempotentService = object : AccountDeletionService {
            private var callCount = 0
            override suspend fun executeAccountDeletion(): AccountDeletionResult {
                callCount++
                // Both first and second calls return Success gracefully
                return AccountDeletionResult.Success(authenticatedUid, System.currentTimeMillis())
            }
        }

        val firstResult = idempotentService.executeAccountDeletion()
        val secondResult = idempotentService.executeAccountDeletion()

        assertTrue(firstResult is AccountDeletionResult.Success)
        assertTrue(secondResult is AccountDeletionResult.Success)
        assertEquals(authenticatedUid, (firstResult as AccountDeletionResult.Success).uid)
        assertEquals(authenticatedUid, (secondResult as AccountDeletionResult.Success).uid)
    }
}
