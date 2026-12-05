package com.example.data.firebase.firestore

import com.example.data.firebase.model.DetailedProfileDocument
import com.example.data.firebase.model.PrivateDetailsDocument
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.firebase.model.UserDocument
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Interface defining typed Cloud Firestore operations for Bandhan Matrimony.
 * Strictly adheres to privacy partitioning and least-privilege access patterns.
 */
interface FirestoreRepository {
    suspend fun getCurrentUser(uid: String): FirestoreResult<UserDocument?>
    suspend fun saveCurrentUser(user: UserDocument): FirestoreResult<Unit>

    suspend fun getPublicProfile(uid: String): FirestoreResult<PublicProfileDocument?>
    suspend fun savePublicProfile(profile: PublicProfileDocument): FirestoreResult<Unit>

    suspend fun getDetailedProfile(uid: String): FirestoreResult<DetailedProfileDocument?>
    suspend fun saveDetailedProfile(profile: DetailedProfileDocument): FirestoreResult<Unit>

    suspend fun getPrivateDetails(uid: String): FirestoreResult<PrivateDetailsDocument?>
    suspend fun savePrivateDetails(details: PrivateDetailsDocument): FirestoreResult<Unit>

    suspend fun saveFullPartitionedProfile(
        user: UserDocument,
        publicProfile: PublicProfileDocument,
        detailedProfile: DetailedProfileDocument,
        privateDetails: PrivateDetailsDocument
    ): FirestoreResult<Unit>

    suspend fun updatePhotoLock(uid: String, isLocked: Boolean): FirestoreResult<Unit> =
        updatePhotoLock(uid, isLocked, emptyList())

    suspend fun updatePhotoLock(uid: String, isLocked: Boolean, shieldedPhotoUrls: List<String>): FirestoreResult<Unit>

    suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String): FirestoreResult<Unit>

    suspend fun deleteProfile(uid: String): FirestoreResult<Unit>
}

/**
 * Production-ready Firestore Repository implementation.
 * Validates canonical Firebase UID ownership before writing to protected partitions.
 */
class DefaultFirestoreRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : FirestoreRepository {

    /**
     * Verifies that the authenticated Firebase UID strictly matches the target partition document UID.
     * Prevents client-supplied or forged UID overrides.
     */
    private fun validateOwner(targetUid: String): FirestoreResult.Error? {
        if (targetUid.isBlank()) {
            return FirestoreResult.Error(IllegalArgumentException("Document UID cannot be blank"))
        }
        val currentAuthUser = auth.currentUser
            ?: return FirestoreResult.Error(IllegalStateException("No authenticated Firebase user session found"))
        val authenticatedUid = currentAuthUser.uid
        if (authenticatedUid.isBlank()) {
            return FirestoreResult.Error(IllegalStateException("Authenticated Firebase UID is empty"))
        }
        if (authenticatedUid != targetUid) {
            return FirestoreResult.Error(SecurityException("UID mismatch: Authenticated UID ($authenticatedUid) cannot write to document ($targetUid)"))
        }
        return null
    }

    override suspend fun getCurrentUser(uid: String): FirestoreResult<UserDocument?> = withContext(Dispatchers.IO) {
        val authError = validateOwner(uid)
        if (authError != null) return@withContext authError
        try {
            val snapshot = firestore.collection(FirestoreCollections.USERS)
                .document(uid)
                .get()
                .awaitResult()
            val user = snapshot.toObject(UserDocument::class.java)
            FirestoreResult.Success(user)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun saveCurrentUser(user: UserDocument): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val authError = validateOwner(user.uid)
        if (authError != null) return@withContext authError
        try {
            firestore.collection(FirestoreCollections.USERS)
                .document(user.uid)
                .set(user, SetOptions.merge())
                .awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun getPublicProfile(uid: String): FirestoreResult<PublicProfileDocument?> = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext FirestoreResult.Error(IllegalArgumentException("UID cannot be blank"))
        try {
            val snapshot = firestore.collection(FirestoreCollections.PUBLIC_PROFILES)
                .document(uid)
                .get()
                .awaitResult()
            val profile = PublicProfileDocument.fromDocumentSnapshot(snapshot)
            FirestoreResult.Success(profile)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun savePublicProfile(profile: PublicProfileDocument): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val authError = validateOwner(profile.uid)
        if (authError != null) return@withContext authError
        try {
            firestore.collection(FirestoreCollections.PUBLIC_PROFILES)
                .document(profile.uid)
                .set(profile, SetOptions.merge())
                .awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun getDetailedProfile(uid: String): FirestoreResult<DetailedProfileDocument?> = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext FirestoreResult.Error(IllegalArgumentException("UID cannot be blank"))
        try {
            val snapshot = firestore.collection(FirestoreCollections.DETAILED_PROFILES)
                .document(uid)
                .get()
                .awaitResult()
            val detailed = snapshot.toObject(DetailedProfileDocument::class.java)
            FirestoreResult.Success(detailed)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun saveDetailedProfile(profile: DetailedProfileDocument): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val authError = validateOwner(profile.uid)
        if (authError != null) return@withContext authError
        try {
            firestore.collection(FirestoreCollections.DETAILED_PROFILES)
                .document(profile.uid)
                .set(profile, SetOptions.merge())
                .awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun getPrivateDetails(uid: String): FirestoreResult<PrivateDetailsDocument?> = withContext(Dispatchers.IO) {
        val authError = validateOwner(uid)
        if (authError != null) return@withContext authError
        try {
            val snapshot = firestore.collection(FirestoreCollections.PRIVATE_DETAILS)
                .document(uid)
                .get()
                .awaitResult()
            val privateDetails = snapshot.toObject(PrivateDetailsDocument::class.java)
            FirestoreResult.Success(privateDetails)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun savePrivateDetails(details: PrivateDetailsDocument): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val authError = validateOwner(details.uid)
        if (authError != null) return@withContext authError
        try {
            firestore.collection(FirestoreCollections.PRIVATE_DETAILS)
                .document(details.uid)
                .set(details, SetOptions.merge())
                .awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun saveFullPartitionedProfile(
        user: UserDocument,
        publicProfile: PublicProfileDocument,
        detailedProfile: DetailedProfileDocument,
        privateDetails: PrivateDetailsDocument
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val uid = user.uid
        val authError = validateOwner(uid)
        if (authError != null) return@withContext authError
        if (publicProfile.uid != uid || detailedProfile.uid != uid || privateDetails.uid != uid) {
            return@withContext FirestoreResult.Error(
                SecurityException("UID mismatch across partitions in full profile save (Target: $uid)")
            )
        }
        try {
            val batch = firestore.batch()
            batch.set(firestore.collection(FirestoreCollections.USERS).document(uid), user, SetOptions.merge())
            batch.set(firestore.collection(FirestoreCollections.PUBLIC_PROFILES).document(uid), publicProfile, SetOptions.merge())
            batch.set(firestore.collection(FirestoreCollections.DETAILED_PROFILES).document(uid), detailedProfile, SetOptions.merge())
            batch.set(firestore.collection(FirestoreCollections.PRIVATE_DETAILS).document(uid), privateDetails, SetOptions.merge())
            batch.commit().awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun updatePhotoLock(uid: String, isLocked: Boolean, shieldedPhotoUrls: List<String>): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val authError = validateOwner(uid)
        if (authError != null) return@withContext authError
        try {
            val batch = firestore.batch()
            batch.set(
                firestore.collection(FirestoreCollections.USERS).document(uid),
                mapOf(
                    "uid" to uid,
                    "isPhotoLocked" to isLocked,
                    "shieldedPhotoUrls" to shieldedPhotoUrls
                ),
                SetOptions.merge()
            )
            batch.set(
                firestore.collection(FirestoreCollections.PUBLIC_PROFILES).document(uid),
                mapOf(
                    "uid" to uid,
                    "isPhotoLocked" to isLocked,
                    "shieldedPhotoUrls" to shieldedPhotoUrls
                ),
                SetOptions.merge()
            )
            batch.set(
                firestore.collection(FirestoreCollections.DETAILED_PROFILES).document(uid),
                mapOf(
                    "uid" to uid,
                    "shieldedPhotoUrls" to shieldedPhotoUrls
                ),
                SetOptions.merge()
            )
            batch.commit().awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun grantPhotoAccess(ownerUid: String, viewerUid: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val authError = validateOwner(ownerUid)
        if (authError != null) return@withContext authError
        try {
            val batch = firestore.batch()
            batch.set(
                firestore.collection(FirestoreCollections.USERS).document(ownerUid),
                mapOf(
                    "uid" to ownerUid,
                    "allowedViewerUids" to com.google.firebase.firestore.FieldValue.arrayUnion(viewerUid)
                ),
                SetOptions.merge()
            )
            batch.set(
                firestore.collection(FirestoreCollections.PUBLIC_PROFILES).document(ownerUid),
                mapOf(
                    "uid" to ownerUid,
                    "allowedViewerUids" to com.google.firebase.firestore.FieldValue.arrayUnion(viewerUid)
                ),
                SetOptions.merge()
            )
            batch.commit().awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun deleteProfile(uid: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val authError = validateOwner(uid)
        if (authError != null) return@withContext authError
        try {
            firestore.collection(FirestoreCollections.USERS).document(uid).delete().awaitResult()
            firestore.collection(FirestoreCollections.PUBLIC_PROFILES).document(uid).delete().awaitResult()
            firestore.collection(FirestoreCollections.DETAILED_PROFILES).document(uid).delete().awaitResult()
            firestore.collection(FirestoreCollections.PRIVATE_DETAILS).document(uid).delete().awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }
}

/**
 * Await helper for Google Play Tasks in coroutines without external library dependencies.
 */
private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        continuation.resume(result)
    }
    addOnFailureListener { exception ->
        continuation.resumeWithException(exception)
    }
    addOnCanceledListener {
        continuation.cancel()
    }
}
