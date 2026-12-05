package com.example.data.firebase.firestore

import android.util.Log
import com.example.data.firebase.model.BlockDocument
import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.RequestDocument
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Interface defining typed Cloud Firestore operations for Express Interest requests and Mutual Matches.
 * Strictly adheres to server-authoritative match creation and least-privilege security boundaries.
 */
interface FirestoreInteractionRepository {
    suspend fun sendExpressInterest(receiverUid: String, customNote: String = ""): FirestoreResult<RequestDocument>
    suspend fun acceptRequest(requestId: String): FirestoreResult<Unit>
    suspend fun declineRequest(requestId: String): FirestoreResult<Unit>
    suspend fun cancelRequest(requestId: String): FirestoreResult<Unit>
    suspend fun getReceivedRequests(status: String? = null, limit: Long = 50, receiverUid: String? = null): FirestoreResult<List<RequestDocument>>
    suspend fun getSentRequests(status: String? = null, limit: Long = 50): FirestoreResult<List<RequestDocument>>
    fun observeReceivedRequests(status: String? = RequestDocument.STATUS_PENDING, limit: Long = 50, receiverUid: String? = null): Flow<List<RequestDocument>>
    fun observeSentRequests(status: String? = RequestDocument.STATUS_PENDING, limit: Long = 50): Flow<List<RequestDocument>>
    fun observeMatches(limit: Long = 50): Flow<List<MatchDocument>>
    suspend fun getMatches(limit: Long = 50): FirestoreResult<List<MatchDocument>>
    suspend fun getRequestByParticipants(senderUid: String, receiverUid: String): FirestoreResult<RequestDocument?>
    suspend fun blockUser(blockedUid: String, reason: String = ""): FirestoreResult<BlockDocument>
    suspend fun unblockUser(blockedUid: String): FirestoreResult<Unit>
    suspend fun getBlockedUids(): FirestoreResult<List<String>>
}

/**
 * Production implementation of [FirestoreInteractionRepository].
 * Enforces canonical Firebase UID authentication and state machine constraints.
 */
class DefaultFirestoreInteractionRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val authUidProvider: (() -> String?)? = null
) : FirestoreInteractionRepository {

    private fun getCurrentAuthenticatedUid(): String? {
        val providerUid = authUidProvider?.invoke()?.trim()
        if (!providerUid.isNullOrBlank()) return providerUid
        val user = auth.currentUser ?: return null
        return user.uid.trim().ifBlank { null }
    }

    override suspend fun sendExpressInterest(
        receiverUid: String,
        customNote: String
    ): FirestoreResult<RequestDocument> = withContext(Dispatchers.IO) {
        val senderUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        val trimmedReceiverUid = receiverUid.trim()
        if (trimmedReceiverUid.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Receiver UID cannot be blank"))
        }

        // STEP 5: Self-interest must be rejected
        if (senderUid == trimmedReceiverUid) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Sender cannot express interest in their own profile"))
        }

        val requestId = RequestDocument.buildRequestId(senderUid, trimmedReceiverUid)
        val requestRef = firestore.collection(FirestoreCollections.REQUESTS).document(requestId)

        try {
            // STEP 6: Check whether an active request already exists
            val existingSnapshot = try {
                requestRef.get().awaitResult()
            } catch (e: Exception) {
                null
            }

            val now = System.currentTimeMillis()

            if (existingSnapshot != null && existingSnapshot.exists()) {
                val existingStatus = existingSnapshot.getString("status") ?: ""
                if (existingStatus == RequestDocument.STATUS_PENDING) {
                    return@withContext FirestoreResult.Error(
                        IllegalStateException("An active interest request is already pending for this member")
                    )
                }
                if (existingStatus == RequestDocument.STATUS_ACCEPTED) {
                    return@withContext FirestoreResult.Error(
                        IllegalStateException("This proposal has already been accepted")
                    )
                }

                // If previously CANCELLED or DECLINED, reopen as PENDING
                val updates = mapOf<String, Any?>(
                    "status" to RequestDocument.STATUS_PENDING,
                    "customNote" to customNote.take(300),
                    "createdAt" to now,
                    "updatedAt" to now,
                    "resolvedAt" to null
                )
                requestRef.update(updates).awaitResult()

                val reopenedDoc = RequestDocument(
                    requestId = requestId,
                    senderUid = senderUid,
                    receiverUid = trimmedReceiverUid,
                    status = RequestDocument.STATUS_PENDING,
                    customNote = customNote.take(300),
                    createdAt = now,
                    updatedAt = now,
                    resolvedAt = null
                )
                return@withContext FirestoreResult.Success(reopenedDoc)
            }

            val requestDoc = RequestDocument(
                requestId = requestId,
                senderUid = senderUid,
                receiverUid = trimmedReceiverUid,
                status = RequestDocument.STATUS_PENDING,
                customNote = customNote.take(300),
                createdAt = now,
                updatedAt = now,
                resolvedAt = null
            )

            requestRef.set(requestDoc, SetOptions.merge()).awaitResult()
            FirestoreResult.Success(requestDoc)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun acceptRequest(requestId: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        val trimmedRequestId = requestId.trim()
        if (trimmedRequestId.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Request ID cannot be blank"))
        }

        val requestRef = firestore.collection(FirestoreCollections.REQUESTS).document(trimmedRequestId)

        try {
            val snapshot = requestRef.get().awaitResult()
            if (!snapshot.exists()) {
                return@withContext FirestoreResult.Error(NoSuchElementException("Request document $trimmedRequestId not found"))
            }

            val receiverUid = snapshot.getString("receiverUid") ?: ""
            val status = snapshot.getString("status") ?: ""

            // STEP 8: Only the receiver can accept a PENDING request
            if (receiverUid != currentUid) {
                return@withContext FirestoreResult.Error(
                    SecurityException("Authorization failed: Only the recipient ($receiverUid) can accept this request, not $currentUid")
                )
            }

            if (status != RequestDocument.STATUS_PENDING) {
                return@withContext FirestoreResult.Error(
                    IllegalStateException("Invalid state transition: Cannot accept request in terminal status '$status'")
                )
            }

            val now = System.currentTimeMillis()
            val updates = mapOf<String, Any>(
                "status" to RequestDocument.STATUS_ACCEPTED,
                "updatedAt" to now,
                "resolvedAt" to now
            )
            requestRef.update(updates).awaitResult()

            // Note: Server-authoritative match creation is handled exclusively by
            // Cloud Functions upon detecting PENDING -> ACCEPTED request status transition.
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun declineRequest(requestId: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (requestId.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Request ID cannot be blank"))
        }

        val requestRef = firestore.collection(FirestoreCollections.REQUESTS).document(requestId)

        try {
            val snapshot = requestRef.get().awaitResult()
            if (!snapshot.exists()) {
                return@withContext FirestoreResult.Error(NoSuchElementException("Request document $requestId not found"))
            }

            val receiverUid = snapshot.getString("receiverUid") ?: ""
            val status = snapshot.getString("status") ?: ""

            // STEP 9: Only the receiver can decline a PENDING request
            if (receiverUid != currentUid) {
                return@withContext FirestoreResult.Error(
                    SecurityException("Authorization failed: Only the recipient ($receiverUid) can decline this request, not $currentUid")
                )
            }

            if (status != RequestDocument.STATUS_PENDING) {
                return@withContext FirestoreResult.Error(
                    IllegalStateException("Invalid state transition: Cannot decline request in terminal status '$status'")
                )
            }

            val now = System.currentTimeMillis()
            val updates = mapOf<String, Any>(
                "status" to RequestDocument.STATUS_DECLINED,
                "updatedAt" to now,
                "resolvedAt" to now
            )

            requestRef.update(updates).awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun cancelRequest(requestId: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (requestId.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Request ID cannot be blank"))
        }

        val requestRef = firestore.collection(FirestoreCollections.REQUESTS).document(requestId)

        try {
            val snapshot = requestRef.get().awaitResult()
            if (!snapshot.exists()) {
                return@withContext FirestoreResult.Error(NoSuchElementException("Request document $requestId not found"))
            }

            val senderUid = snapshot.getString("senderUid") ?: ""
            val status = snapshot.getString("status") ?: ""

            // STEP 10: Only the sender can cancel a PENDING request
            if (senderUid != currentUid) {
                return@withContext FirestoreResult.Error(
                    SecurityException("Authorization failed: Only the sender ($senderUid) can cancel this request, not $currentUid")
                )
            }

            if (status != RequestDocument.STATUS_PENDING) {
                return@withContext FirestoreResult.Error(
                    IllegalStateException("Invalid state transition: Cannot cancel request in terminal status '$status'")
                )
            }

            val now = System.currentTimeMillis()
            val updates = mapOf<String, Any>(
                "status" to RequestDocument.STATUS_CANCELLED,
                "updatedAt" to now,
                "resolvedAt" to now
            )

            requestRef.update(updates).awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    private fun parseRequestDocument(doc: DocumentSnapshot): RequestDocument? {
        return RequestDocument.fromDocumentSnapshot(doc)
    }

    private fun parseManually(doc: DocumentSnapshot): RequestDocument? {
        return try {
            val senderUid = doc.getString("senderUid").orEmpty()
            val receiverUid = doc.getString("receiverUid").orEmpty()
            val status = doc.getString("status") ?: RequestDocument.STATUS_PENDING
            val customNote = doc.getString("customNote").orEmpty()
            val createdAt = when (val raw = doc.get("createdAt")) {
                is Number -> raw.toLong()
                is com.google.firebase.Timestamp -> raw.toDate().time
                is String -> raw.toLongOrNull() ?: 0L
                else -> 0L
            }
            val updatedAt = when (val raw = doc.get("updatedAt")) {
                is Number -> raw.toLong()
                is com.google.firebase.Timestamp -> raw.toDate().time
                is String -> raw.toLongOrNull() ?: 0L
                else -> 0L
            }
            val resolvedAt = when (val raw = doc.get("resolvedAt")) {
                is Number -> raw.toLong()
                is com.google.firebase.Timestamp -> raw.toDate().time
                is String -> raw.toLongOrNull()
                else -> null
            }
            RequestDocument(
                requestId = doc.id,
                senderUid = senderUid,
                receiverUid = receiverUid,
                status = status,
                customNote = customNote,
                createdAt = createdAt,
                updatedAt = updatedAt,
                resolvedAt = resolvedAt,
                type = doc.getString("type")
                    ?: if (doc.id.startsWith("photo_")) RequestDocument.TYPE_PHOTO_ACCESS else RequestDocument.TYPE_INTEREST
            )
        } catch (e: Exception) {
            Log.e("CONNECT_DEBUG", "[CONNECT_DEBUG] Failed to manually parse request doc ${doc.id}: ${e.message}")
            null
        }
    }

    override suspend fun getReceivedRequests(
        status: String?,
        limit: Long,
        receiverUid: String?
    ): FirestoreResult<List<RequestDocument>> = withContext(Dispatchers.IO) {
        val currentUid = receiverUid?.trim()?.ifBlank { null } ?: getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        try {
            var query: Query = firestore.collection(FirestoreCollections.REQUESTS)
                .whereEqualTo("receiverUid", currentUid)

            if (!status.isNullOrBlank()) {
                query = query.whereEqualTo("status", status)
            }

            query = query.limit(limit)

            val snapshot = query.get().awaitResult()
            val list = snapshot.documents
                .mapNotNull { parseRequestDocument(it) }
                .sortedByDescending { it.createdAt }
            FirestoreResult.Success(list)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override fun observeReceivedRequests(
        status: String?,
        limit: Long,
        receiverUid: String?
    ): Flow<List<RequestDocument>> = callbackFlow {
        Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] callbackFlow created")

        var receiverListener: ListenerRegistration? = null
        var senderListener: ListenerRegistration? = null

        val receivedMap: MutableMap<String, RequestDocument> = Collections.synchronizedMap(mutableMapOf())
        val sentMap: MutableMap<String, RequestDocument> = Collections.synchronizedMap(mutableMapOf())

        fun emitCombined() {
            val list = mutableListOf<RequestDocument>()
            synchronized(receivedMap) { list.addAll(receivedMap.values) }
            synchronized(sentMap) { list.addAll(sentMap.values) }
            val combined = list
                .distinctBy { it.requestId }
                .sortedByDescending { it.createdAt }
            trySend(combined)
        }

        fun startQuery(validUid: String) {
            val trimmedUid = validUid.trim()
            if (trimmedUid.isBlank()) return
            receiverListener?.remove()
            senderListener?.remove()

            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Starting bidirectional request listener for UID = $trimmedUid")

            // 1. Observe requests where current user is receiver
            var queryReceiver: Query = firestore.collection(FirestoreCollections.REQUESTS)
                .whereEqualTo("receiverUid", trimmedUid)

            if (!status.isNullOrBlank()) {
                queryReceiver = queryReceiver.whereEqualTo("status", status)
            }

            queryReceiver = queryReceiver.limit(limit)

            receiverListener = queryReceiver.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val errorCodeName = when (error.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "PERMISSION_DENIED"
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION -> "FAILED_PRECONDITION"
                        FirebaseFirestoreException.Code.UNAVAILABLE -> "UNAVAILABLE"
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> "DEADLINE_EXCEEDED"
                        FirebaseFirestoreException.Code.ABORTED -> "ABORTED"
                        FirebaseFirestoreException.Code.NOT_FOUND -> "NOT_FOUND"
                        else -> "UNKNOWN (${error.code})"
                    }
                    Log.e("CONNECT_DEBUG", "[CONNECT_DEBUG] Receiver requests listener ERROR code = $errorCodeName, msg = ${error.message}")
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    receivedMap.clear()
                    for (doc in snapshot.documents) {
                        val parsed = parseRequestDocument(doc)
                        if (parsed != null) {
                            receivedMap[parsed.requestId] = parsed
                        }
                    }
                    emitCombined()
                }
            }

            // 2. Observe requests where current user is sender (for real-time PENDING -> ACCEPTED/DECLINED updates)
            var querySender: Query = firestore.collection(FirestoreCollections.REQUESTS)
                .whereEqualTo("senderUid", trimmedUid)

            if (!status.isNullOrBlank()) {
                querySender = querySender.whereEqualTo("status", status)
            }

            querySender = querySender.limit(limit)

            senderListener = querySender.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val errorCodeName = when (error.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "PERMISSION_DENIED"
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION -> "FAILED_PRECONDITION"
                        FirebaseFirestoreException.Code.UNAVAILABLE -> "UNAVAILABLE"
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> "DEADLINE_EXCEEDED"
                        FirebaseFirestoreException.Code.ABORTED -> "ABORTED"
                        FirebaseFirestoreException.Code.NOT_FOUND -> "NOT_FOUND"
                        else -> "UNKNOWN (${error.code})"
                    }
                    Log.e("CONNECT_DEBUG", "[CONNECT_DEBUG] Sender requests listener ERROR code = $errorCodeName, msg = ${error.message}")
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    sentMap.clear()
                    for (doc in snapshot.documents) {
                        val parsed = parseRequestDocument(doc)
                        if (parsed != null) {
                            sentMap[parsed.requestId] = parsed
                        }
                    }
                    emitCombined()
                }
            }
        }

        val authUser = auth.currentUser
        val initialUid = authUser?.uid?.trim()?.ifBlank { null }
            ?: receiverUid?.trim()?.ifBlank { null }
            ?: getCurrentAuthenticatedUid()

        if (!initialUid.isNullOrBlank()) {
            startQuery(initialUid)
        }

        val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null && user.uid.isNotBlank()) {
                startQuery(user.uid)
            }
        }
        auth.addAuthStateListener(authStateListener)

        awaitClose {
            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] callbackFlow closed")
            auth.removeAuthStateListener(authStateListener)
            receiverListener?.remove()
            senderListener?.remove()
            receivedMap.clear()
            sentMap.clear()
        }
    }

    override suspend fun getSentRequests(
        status: String?,
        limit: Long
    ): FirestoreResult<List<RequestDocument>> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        try {
            var query: Query = firestore.collection(FirestoreCollections.REQUESTS)
                .whereEqualTo("senderUid", currentUid)

            if (!status.isNullOrBlank()) {
                query = query.whereEqualTo("status", status)
            }

            query = query.limit(limit)

            val snapshot = query.get().awaitResult()
            val list = snapshot.documents
                .mapNotNull { RequestDocument.fromDocumentSnapshot(it) }
                .sortedByDescending { it.createdAt }
            FirestoreResult.Success(list)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override fun observeSentRequests(
        status: String?,
        limit: Long
    ): Flow<List<RequestDocument>> = callbackFlow {
        val currentUid = getCurrentAuthenticatedUid()
        if (currentUid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        var query: Query = firestore.collection(FirestoreCollections.REQUESTS)
            .whereEqualTo("senderUid", currentUid)

        if (!status.isNullOrBlank()) {
            query = query.whereEqualTo("status", status)
        }

        query = query.limit(limit)

        val registration: ListenerRegistration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestoreInteractionRepo", "Sent requests snapshot listener error: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val requests = snapshot.documents.mapNotNull { doc ->
                    RequestDocument.fromDocumentSnapshot(doc)
                }.sortedByDescending { it.createdAt }
                trySend(requests)
            }
        }

        awaitClose {
            registration.remove()
        }
    }

    override suspend fun getMatches(limit: Long): FirestoreResult<List<MatchDocument>> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        try {
            val snapshot = firestore.collection(FirestoreCollections.MATCHES)
                .whereArrayContains("participantUids", currentUid)
                .limit(limit)
                .get()
                .awaitResult()

            val list = snapshot.documents
                .mapNotNull { MatchDocument.fromDocumentSnapshot(it) }
                .sortedByDescending { it.createdAt }
            FirestoreResult.Success(list)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override fun observeMatches(limit: Long): Flow<List<MatchDocument>> = callbackFlow {
        val currentUid = getCurrentAuthenticatedUid()
        if (currentUid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val query = firestore.collection(FirestoreCollections.MATCHES)
            .whereArrayContains("participantUids", currentUid)
            .limit(limit)

        val registration: ListenerRegistration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestoreInteractionRepo", "Matches snapshot listener error: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val matches = snapshot.documents.mapNotNull { doc ->
                    MatchDocument.fromDocumentSnapshot(doc)
                }.sortedByDescending { it.createdAt }
                trySend(matches)
            }
        }

        awaitClose {
            registration.remove()
        }
    }

    override suspend fun getRequestByParticipants(
        senderUid: String,
        receiverUid: String
    ): FirestoreResult<RequestDocument?> = withContext(Dispatchers.IO) {
        if (senderUid.isBlank() || receiverUid.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Participant UIDs cannot be blank"))
        }

        val requestId = RequestDocument.buildRequestId(senderUid, receiverUid)
        try {
            val snapshot = firestore.collection(FirestoreCollections.REQUESTS)
                .document(requestId)
                .get()
                .awaitResult()

            val doc = if (snapshot.exists()) RequestDocument.fromDocumentSnapshot(snapshot) else null
            FirestoreResult.Success(doc)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun blockUser(
        blockedUid: String,
        reason: String
    ): FirestoreResult<BlockDocument> = withContext(Dispatchers.IO) {
        val blockerUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        val trimmedBlockedUid = blockedUid.trim()
        if (trimmedBlockedUid.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Blocked UID cannot be blank"))
        }

        if (blockerUid == trimmedBlockedUid) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("User cannot block their own account"))
        }

        val blockId = BlockDocument.buildBlockId(blockerUid, trimmedBlockedUid)
        val blockRef = firestore.collection(FirestoreCollections.BLOCKS).document(blockId)
        val now = System.currentTimeMillis()

        val blockDoc = BlockDocument(
            blockId = blockId,
            blockerUid = blockerUid,
            blockedUid = trimmedBlockedUid,
            reason = reason.take(200),
            createdAt = now
        )

        try {
            blockRef.set(blockDoc, SetOptions.merge()).awaitResult()
            FirestoreResult.Success(blockDoc)
        } catch (e: Exception) {
            Log.w("FirestoreInteractionRepo", "Failed to persist block $blockId: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    override suspend fun unblockUser(blockedUid: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val blockerUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        val trimmedBlockedUid = blockedUid.trim()
        if (trimmedBlockedUid.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Blocked UID cannot be blank"))
        }

        val blockId = BlockDocument.buildBlockId(blockerUid, trimmedBlockedUid)
        val blockRef = firestore.collection(FirestoreCollections.BLOCKS).document(blockId)

        try {
            blockRef.delete().awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            Log.w("FirestoreInteractionRepo", "Failed to remove block $blockId: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    override suspend fun getBlockedUids(): FirestoreResult<List<String>> = withContext(Dispatchers.IO) {
        val blockerUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        try {
            val snapshot = firestore.collection(FirestoreCollections.BLOCKS)
                .whereEqualTo("blockerUid", blockerUid)
                .get()
                .awaitResult()

            val uids = snapshot.documents.mapNotNull { it.getString("blockedUid") }
            FirestoreResult.Success(uids)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }
}

/**
 * Await helper for Google Play Tasks in coroutines.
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
