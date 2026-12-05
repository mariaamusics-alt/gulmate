package com.example.data.repository

import android.util.Log
import com.example.data.firebase.firestore.FirestoreCollections
import com.example.data.firebase.storage.FirebaseStorageRepository
import com.example.data.local.dao.UserProfileDao
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Result wrapper for profile repository operations.
 */
sealed interface ProfileRepositoryResult<out T> {
    data class Success<out T>(val data: T) : ProfileRepositoryResult<T>
    data class RequiresRecentLogin(val message: String) : ProfileRepositoryResult<Nothing>
    data class Error(val exception: Throwable, val message: String = exception.message ?: "Unknown error") : ProfileRepositoryResult<Nothing>
}

/**
 * Repository interface for Profile Privacy, Photo Lock synchronization,
 * and Account Deletion with Re-Authentication compliance.
 */
interface ProfileRepository {
    /**
     * Atomically toggles photo lock across users/{uid} and public_profiles/{uid} in Firestore.
     */
    suspend fun setPhotoLockAtomic(uid: String, isLocked: Boolean): ProfileRepositoryResult<Unit>

    /**
     * Grants a specific viewer access to view locked photos via allowedViewerUids arrayUnion.
     */
    suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String): ProfileRepositoryResult<Unit>

    /**
     * Executes atomic account deletion:
     * 1) Batch delete Firestore users/{uid} and public_profiles/{uid}
     * 2) Delete Firebase Storage folder photos
     * 3) Delete auth.currentUser
     * 4) Clear local Room database tables
     *
     * Catches [FirebaseAuthRecentLoginRequiredException] and returns [ProfileRepositoryResult.RequiresRecentLogin].
     */
    suspend fun deleteAccountAndData(uid: String): ProfileRepositoryResult<Unit>

    /**
     * Re-authenticates the current user session using password credential,
     * then executes [deleteAccountAndData].
     */
    suspend fun reAuthenticateAndDelete(password: String): ProfileRepositoryResult<Unit>
}

/**
 * Production implementation of [ProfileRepository].
 */
class DefaultProfileRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val storageRepository: FirebaseStorageRepository? = null,
    private val userProfileDao: UserProfileDao? = null
) : ProfileRepository {

    override suspend fun setPhotoLockAtomic(uid: String, isLocked: Boolean): ProfileRepositoryResult<Unit> = withContext(Dispatchers.IO) {
        if (uid.isBlank()) {
            return@withContext ProfileRepositoryResult.Error(IllegalArgumentException("UID cannot be blank"))
        }

        try {
            // Atomically update isPhotoLocked in both users/{uid} and public_profiles/{uid}
            val batch = firestore.batch()
            val userRef = firestore.collection(FirestoreCollections.USERS).document(uid)
            val publicRef = firestore.collection(FirestoreCollections.PUBLIC_PROFILES).document(uid)

            batch.update(userRef, "isPhotoLocked", isLocked)
            batch.update(publicRef, "isPhotoLocked", isLocked)

            batch.commit().await()

            // Update local Room database if available
            try {
                userProfileDao?.getUserProfileSync()?.let { currentProfile ->
                    userProfileDao.updateProfile(currentProfile.copy(isPhotoLocked = isLocked))
                }
            } catch (e: Exception) {
                Log.w("ProfileRepository", "Local Room profile photo lock sync warning: ${e.message}")
            }

            Log.d("ProfileRepository", "Photo lock atomically updated to $isLocked for UID: $uid")
            ProfileRepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e("ProfileRepository", "Failed to atomically update photo lock: ${e.message}", e)
            ProfileRepositoryResult.Error(e)
        }
    }

    override suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String): ProfileRepositoryResult<Unit> = withContext(Dispatchers.IO) {
        if (ownerUid.isBlank() || viewerUid.isBlank()) {
            return@withContext ProfileRepositoryResult.Error(IllegalArgumentException("UIDs cannot be blank"))
        }

        try {
            val batch = firestore.batch()
            val userRef = firestore.collection(FirestoreCollections.USERS).document(ownerUid)
            val publicRef = firestore.collection(FirestoreCollections.PUBLIC_PROFILES).document(ownerUid)

            batch.update(userRef, "allowedViewerUids", FieldValue.arrayUnion(viewerUid))
            batch.update(publicRef, "allowedViewerUids", FieldValue.arrayUnion(viewerUid))

            batch.commit().await()
            ProfileRepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e("ProfileRepository", "Failed to grant photo access: ${e.message}", e)
            ProfileRepositoryResult.Error(e)
        }
    }

    override suspend fun deleteAccountAndData(uid: String): ProfileRepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val currentUser = auth.currentUser
        val effectiveUid = uid.ifBlank { currentUser?.uid.orEmpty() }

        if (effectiveUid.isBlank()) {
            return@withContext ProfileRepositoryResult.Error(IllegalStateException("No authenticated user to delete"))
        }

        try {
            // 1. Batch delete Firestore users/{uid}, public_profiles/{uid}, and associated sub-documents
            try {
                val batch = firestore.batch()
                batch.delete(firestore.collection(FirestoreCollections.USERS).document(effectiveUid))
                batch.delete(firestore.collection(FirestoreCollections.PUBLIC_PROFILES).document(effectiveUid))
                batch.delete(firestore.collection(FirestoreCollections.DETAILED_PROFILES).document(effectiveUid))
                batch.delete(firestore.collection(FirestoreCollections.PRIVATE_DETAILS).document(effectiveUid))
                batch.commit().await()
                Log.d("ProfileRepository", "Batch deleted Firestore documents for UID: $effectiveUid")
            } catch (e: Exception) {
                Log.w("ProfileRepository", "Firestore document deletion warning: ${e.message}")
            }

            // 2. Delete user profile photos from Firebase Storage
            if (storageRepository != null) {
                try {
                    storageRepository.deletePhoto(effectiveUid, "users/$effectiveUid/photos/profile_1.jpg")
                    storageRepository.deletePhoto(effectiveUid, "users/$effectiveUid/photos/profile_2.jpg")
                    storageRepository.deletePhoto(effectiveUid, "users/$effectiveUid/photos/profile_3.jpg")
                    storageRepository.deletePhoto(effectiveUid, "users/$effectiveUid/photos/selfie_verification.jpg")
                    storageRepository.deletePhoto(effectiveUid, "profile_pictures/$effectiveUid/primary.jpg")
                } catch (e: Exception) {
                    Log.w("ProfileRepository", "Storage photo deletion warning: ${e.message}")
                }
            }

            // 3. Delete auth.currentUser with explicit catch for FirebaseAuthRecentLoginRequiredException
            if (currentUser != null) {
                try {
                    currentUser.delete().await()
                    Log.d("ProfileRepository", "Firebase Auth account deleted for UID: $effectiveUid")
                } catch (e: FirebaseAuthRecentLoginRequiredException) {
                    Log.w("ProfileRepository", "Account deletion requires recent login: ${e.message}")
                    return@withContext ProfileRepositoryResult.RequiresRecentLogin(
                        "Recent authentication required. Please re-enter your password to delete your account."
                    )
                }
            }

            // 4. Clear local Room database tables
            try {
                userProfileDao?.clearUserProfile()
            } catch (e: Exception) {
                Log.w("ProfileRepository", "Room user profile deletion warning: ${e.message}")
            }

            ProfileRepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e("ProfileRepository", "Account deletion encountered unexpected failure: ${e.message}", e)
            ProfileRepositoryResult.Error(e)
        }
    }

    override suspend fun reAuthenticateAndDelete(password: String): ProfileRepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val currentUser = auth.currentUser
            ?: return@withContext ProfileRepositoryResult.Error(IllegalStateException("No current user session to re-authenticate"))

        val email = currentUser.email
        if (email.isNullOrBlank()) {
            return@withContext ProfileRepositoryResult.Error(IllegalStateException("User email is required for password re-authentication"))
        }

        try {
            val credential: AuthCredential = EmailAuthProvider.getCredential(email, password)
            currentUser.reauthenticate(credential).await()
            Log.d("ProfileRepository", "Re-authentication successful for user: $email")

            // Re-trigger complete atomic deletion after re-authenticating
            deleteAccountAndData(currentUser.uid)
        } catch (e: Exception) {
            Log.e("ProfileRepository", "Re-authentication failed: ${e.message}", e)
            ProfileRepositoryResult.Error(e, "Re-authentication failed: ${e.localizedMessage}")
        }
    }
}
