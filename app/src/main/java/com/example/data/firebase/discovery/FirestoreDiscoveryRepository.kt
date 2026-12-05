package com.example.data.firebase.discovery

import com.example.data.firebase.firestore.FirestoreCollections
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.model.PublicProfileDocument
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Result data holder for a paginated Cloud Firestore discovery query.
 */
data class DiscoveryPageResult(
    val candidates: List<PublicProfileDocument>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

/**
 * Interface defining candidate discovery and server-side filtering on Cloud Firestore.
 * Strictly queries public_profiles/{uid} only.
 */
interface FirestoreDiscoveryRepository {
    suspend fun discoverCandidates(
        criteria: DiscoveryFilterCriteria,
        pageSize: Int = 20,
        lastSnapshot: DocumentSnapshot? = null
    ): FirestoreResult<DiscoveryPageResult>

    suspend fun seedPublicProfilesIfEmpty(profiles: List<com.example.data.local.entity.MatrimonyProfileEntity>): FirestoreResult<Unit>
}

/**
 * Production implementation of FirestoreDiscoveryRepository.
 * Enforces authentication, server-side filtering, cursor pagination, and self-profile exclusion.
 */
class DefaultFirestoreDiscoveryRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val authUidProvider: () -> String? = { FirebaseAuth.getInstance().currentUser?.uid }
) : FirestoreDiscoveryRepository {

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
        const val MAX_PAGE_SIZE = 50
    }

    override suspend fun seedPublicProfilesIfEmpty(profiles: List<com.example.data.local.entity.MatrimonyProfileEntity>): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        // No-op: Cloud Firestore only serves real registered users in public_profiles.
        FirestoreResult.Success(Unit)
    }

    override suspend fun discoverCandidates(
        criteria: DiscoveryFilterCriteria,
        pageSize: Int,
        lastSnapshot: DocumentSnapshot?
    ): FirestoreResult<DiscoveryPageResult> = withContext(Dispatchers.IO) {
        val currentUid = authUidProvider()
        if (currentUid.isNullOrBlank()) {
            return@withContext FirestoreResult.Error(
                SecurityException("Authentication required: Only authenticated users may browse candidate profiles")
            )
        }

        val validation = criteria.validate()
        if (validation.isFailure) {
            return@withContext FirestoreResult.Error(
                validation.exceptionOrNull() ?: IllegalArgumentException("Invalid discovery filter criteria")
            )
        }

        val boundedPageSize = pageSize.coerceIn(1, MAX_PAGE_SIZE)

        try {
            var query: Query = firestore.collection(FirestoreCollections.PUBLIC_PROFILES)

            // 1. Active profiles only
            if (criteria.activeOnly) {
                query = query.whereEqualTo("isActive", true)
            }

            // 2. Strict opposite gender filter (BRIDE or GROOM mandatory)
            val cleanGender = criteria.cleanGender()
            if (cleanGender == "BRIDE" || cleanGender == "GROOM") {
                query = query.whereEqualTo("gender", cleanGender)
            } else {
                return@withContext FirestoreResult.Error(
                    IllegalArgumentException("Strict opposite gender discovery filter required: BRIDE or GROOM")
                )
            }

            // 3. Religion filter
            val cleanRel = criteria.cleanReligion()
            if (cleanRel.isNotBlank()) {
                query = query.whereEqualTo("religion", cleanRel)
            }

            // 4. City filter
            val cleanCity = criteria.cleanCity()
            if (cleanCity.isNotBlank()) {
                query = query.whereEqualTo("city", cleanCity)
            }

            // 5. Cursor-based pagination
            if (lastSnapshot != null) {
                query = query.startAfter(lastSnapshot)
            }

            // Fetch candidate profiles
            query = query.limit((boundedPageSize * 2).toLong())

            val querySnapshot = query.get().awaitTask()
            val documents = querySnapshot.documents
            val rawCandidates = documents.mapNotNull { PublicProfileDocument.fromDocumentSnapshot(it) }

            // Apply age filter & self-exclusion in memory to avoid missing composite index errors on Firestore
            val filteredCandidates = rawCandidates.filter { candidate ->
                candidate.uid != currentUid && candidate.age in criteria.minAge..criteria.maxAge
            }.take(boundedPageSize)

            val newLastSnapshot = documents.lastOrNull()
            val hasMore = documents.size >= (boundedPageSize * 2)

            FirestoreResult.Success(
                DiscoveryPageResult(
                    candidates = filteredCandidates,
                    lastSnapshot = newLastSnapshot,
                    hasMore = hasMore
                )
            )
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }
}

/**
 * Converts internal Firebase/Firestore exceptions into user-friendly localized messages.
 * Never leaks raw database or security codes to the UI.
 */
fun mapDiscoveryErrorMessage(throwable: Throwable): String {
    return when (throwable) {
        is SecurityException -> "Please sign in to browse verified matrimonial profiles."
        is FirebaseFirestoreException -> {
            when (throwable.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Access restricted. Please verify your mobile number to view candidates."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Gulmate Cloud is currently unreachable. Displaying cached profiles."
                FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                    "Discovery query configuration is updating. Showing cached profiles."
                else -> "Unable to load more profiles at this time. Please check your internet connection."
            }
        }
        is IllegalArgumentException -> throwable.message ?: "Invalid search or filter parameters."
        else -> "Network issue encountered while loading profiles. Cached profiles are preserved."
    }
}

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> continuation.resume(result) }
    addOnFailureListener { exception -> continuation.resumeWithException(exception) }
    addOnCanceledListener { continuation.cancel() }
}
