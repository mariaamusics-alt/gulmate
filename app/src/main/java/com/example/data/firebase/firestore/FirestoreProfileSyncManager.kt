package com.example.data.firebase.firestore

import android.util.Log
import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.local.entity.UserProfileEntity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Coordinates partitioned profile synchronization between local Room cache and Cloud Firestore.
 * Ensures:
 * 1. Firebase UID is the canonical cloud identity.
 * 2. Profile data is partitioned strictly according to privacy boundaries.
 * 3. Idempotent synchronization (safe on repeated OTP logins).
 * 4. Offline / failure safety: failures in Firestore never delete or corrupt local Room data.
 */
class FirestoreProfileSyncManager(
    private val firestoreRepository: FirestoreRepository = DefaultFirestoreRepository(),
    private val auth: FirebaseAuth? = null,
    private val authUidProvider: (() -> String?)? = null
) {
    companion object {
        private const val TAG = "FirestoreProfileSync"

        private fun safeLogW(tag: String, msg: String) {
            try {
                Log.w(tag, msg)
            } catch (_: Throwable) {}
        }

        private fun safeLogE(tag: String, msg: String) {
            try {
                Log.e(tag, msg)
            } catch (_: Throwable) {}
        }

        private fun safeLogD(tag: String, msg: String) {
            try {
                Log.d(tag, msg)
            } catch (_: Throwable) {}
        }
    }

    private fun getAuthenticatedUid(): String? {
        if (authUidProvider != null) return authUidProvider.invoke()
        return try {
            (auth ?: FirebaseAuth.getInstance()).currentUser?.uid
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Synchronizes the full partitioned profile to Firestore.
     * Called upon initial Sign-Up completion or full profile save.
     */
    suspend fun syncFullProfile(
        firebaseUid: String,
        roomProfile: UserProfileEntity,
        detailedProfileOverride: DetailedProfileDocument? = null
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentAuthUid = getAuthenticatedUid()
        if (currentAuthUid.isNullOrBlank()) {
            val err = "Cannot sync to Firestore: No active Firebase Auth session"
            safeLogW(TAG, err)
            return@withContext FirestoreResult.Error(IllegalStateException(err))
        }
        if (currentAuthUid != firebaseUid) {
            val err = "Security violation: Authenticated UID ($currentAuthUid) does not match target UID ($firebaseUid)"
            safeLogE(TAG, err)
            return@withContext FirestoreResult.Error(SecurityException(err))
        }

        try {
            // Fetch existing documents to preserve previously set fields not present in entity (including fcmToken)
            val existingUser = firestoreRepository.getCurrentUser(firebaseUid).getOrNull()
            val existingDetailed = firestoreRepository.getDetailedProfile(firebaseUid).getOrNull()
            val existingPublic = firestoreRepository.getPublicProfile(firebaseUid).getOrNull()
            val existingPrivate = firestoreRepository.getPrivateDetails(firebaseUid).getOrNull()

            // 1. Map to partitioned models with field preservation
            val userDoc = ProfilePartitionMapper.mergeIntoUserDocument(existingUser, firebaseUid, roomProfile)
            val publicDoc = ProfilePartitionMapper.mergeIntoPublicProfile(existingPublic, roomProfile, firebaseUid)
            val detailedDoc = detailedProfileOverride ?: ProfilePartitionMapper.mergeIntoDetailedProfile(existingDetailed, roomProfile, firebaseUid)
            val privateDoc = ProfilePartitionMapper.mergeIntoPrivateDetails(existingPrivate, roomProfile, firebaseUid)

            // 2. Perform atomic batch write across all 4 partitions
            val batchRes = firestoreRepository.saveFullPartitionedProfile(userDoc, publicDoc, detailedDoc, privateDoc)
            if (batchRes is FirestoreResult.Error) {
                safeLogE(TAG, "Batch partitioned write failed: ${batchRes.message}")
                return@withContext batchRes
            }

            safeLogD(TAG, "Atomic partitioned Firestore sync completed successfully for UID: $firebaseUid")
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            safeLogE(TAG, "Firestore sync encountered unexpected error: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Synchronizes account-level metadata only (e.g. upon repeated OTP login).
     */
    suspend fun syncAccountMetadata(
        firebaseUid: String,
        roomProfile: UserProfileEntity
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentAuthUid = getAuthenticatedUid()
        if (currentAuthUid.isNullOrBlank() || currentAuthUid != firebaseUid) {
            return@withContext FirestoreResult.Error(SecurityException("Unauthorized: Invalid or mismatched Firebase UID"))
        }

        try {
            val existingUser = firestoreRepository.getCurrentUser(firebaseUid).getOrNull()
            val userDoc = ProfilePartitionMapper.mergeIntoUserDocument(existingUser, firebaseUid, roomProfile)
            val res = firestoreRepository.saveCurrentUser(userDoc)
            if (res is FirestoreResult.Success) {
                safeLogD(TAG, "Account metadata synced for UID: $firebaseUid")
            }
            res
        } catch (e: Exception) {
            safeLogW(TAG, "Account metadata sync failed: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Synchronizes discovery-related public profile edits only.
     */
    suspend fun syncPublicProfileEdit(
        firebaseUid: String,
        roomProfile: UserProfileEntity,
        replacePhotos: Boolean = false
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentAuthUid = getAuthenticatedUid()
        if (currentAuthUid.isNullOrBlank() || currentAuthUid != firebaseUid) {
            return@withContext FirestoreResult.Error(SecurityException("Unauthorized: Invalid or mismatched Firebase UID"))
        }

        try {
            val existing = firestoreRepository.getPublicProfile(firebaseUid).getOrNull()
            val publicDoc = ProfilePartitionMapper.mergeIntoPublicProfile(existing, roomProfile, firebaseUid, replacePhotos = replacePhotos)
            firestoreRepository.savePublicProfile(publicDoc)
        } catch (e: Exception) {
            safeLogW(TAG, "Public profile sync failed: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Synchronizes detailed matrimonial background edits only.
     */
    suspend fun syncDetailedProfileEdit(
        firebaseUid: String,
        roomProfile: UserProfileEntity,
        replacePhotos: Boolean = false
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentAuthUid = getAuthenticatedUid()
        if (currentAuthUid.isNullOrBlank() || currentAuthUid != firebaseUid) {
            return@withContext FirestoreResult.Error(SecurityException("Unauthorized: Invalid or mismatched Firebase UID"))
        }

        try {
            val existing = firestoreRepository.getDetailedProfile(firebaseUid).getOrNull()
            val detailedDoc = ProfilePartitionMapper.mergeIntoDetailedProfile(existing, roomProfile, firebaseUid, replacePhotos = replacePhotos)
            firestoreRepository.saveDetailedProfile(detailedDoc)
        } catch (e: Exception) {
            safeLogW(TAG, "Detailed profile sync failed: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Synchronizes confidential personal details edits only.
     */
    suspend fun syncPrivateDetailsEdit(
        firebaseUid: String,
        roomProfile: UserProfileEntity
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentAuthUid = getAuthenticatedUid()
        if (currentAuthUid.isNullOrBlank() || currentAuthUid != firebaseUid) {
            return@withContext FirestoreResult.Error(SecurityException("Unauthorized: Invalid or mismatched Firebase UID"))
        }

        try {
            val existing = firestoreRepository.getPrivateDetails(firebaseUid).getOrNull()
            val privateDoc = ProfilePartitionMapper.mergeIntoPrivateDetails(existing, roomProfile, firebaseUid)
            firestoreRepository.savePrivateDetails(privateDoc)
        } catch (e: Exception) {
            safeLogW(TAG, "Private details sync failed: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Restores full unified [UserProfileEntity] from all 4 Firestore partitions.
     * Owner-isolated: strictly refuses to restore data for a mismatched UID.
     */
    suspend fun restoreFullProfileFromFirestore(firebaseUid: String): FirestoreResult<UserProfileEntity?> = withContext(Dispatchers.IO) {
        val currentAuthUid = getAuthenticatedUid()
        if (currentAuthUid.isNullOrBlank() || currentAuthUid != firebaseUid) {
            return@withContext FirestoreResult.Error(SecurityException("Unauthorized: Cannot restore profile for another user"))
        }

        try {
            val userRes = firestoreRepository.getCurrentUser(firebaseUid)
            val publicRes = firestoreRepository.getPublicProfile(firebaseUid)
            val detailedRes = firestoreRepository.getDetailedProfile(firebaseUid)
            val privateRes = firestoreRepository.getPrivateDetails(firebaseUid)

            val userDoc = userRes.getOrNull()
            val publicDoc = publicRes.getOrNull()
            val detailedDoc = detailedRes.getOrNull()
            val privateDoc = privateRes.getOrNull()

            if (userDoc == null && publicDoc == null && detailedDoc == null && privateDoc == null) {
                return@withContext FirestoreResult.Success(null)
            }

            val entity = ProfilePartitionMapper.toUserProfileEntity(
                userDoc = userDoc,
                detailedDoc = detailedDoc,
                privateDoc = privateDoc,
                publicDoc = publicDoc
            )
            FirestoreResult.Success(entity)
        } catch (e: Exception) {
            safeLogE(TAG, "Failed to restore full profile from Firestore: ${e.message}")
            FirestoreResult.Error(e)
        }
    }
}
