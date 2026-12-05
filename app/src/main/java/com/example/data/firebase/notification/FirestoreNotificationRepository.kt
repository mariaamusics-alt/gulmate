package com.example.data.firebase.notification

import android.util.Log
import com.example.data.firebase.firestore.FirestoreCollections
import com.example.data.firebase.firestore.FirestoreResult
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Interface defining typed Firestore operations for notifications.
 */
interface FirestoreNotificationRepository {
    suspend fun createNotification(notification: NotificationDocument): FirestoreResult<Unit>
    suspend fun markAsRead(notificationId: String): FirestoreResult<Unit>
    suspend fun updateNotificationActionStatus(
        notificationId: String,
        actionStatus: String,
        markRead: Boolean = true
    ): FirestoreResult<Unit>
    suspend fun updateNotificationStatusByRequestId(
        requestId: String,
        actionStatus: String
    ): FirestoreResult<Unit>
    suspend fun markAllAsRead(): FirestoreResult<Unit>
    suspend fun deleteNotification(notificationId: String): FirestoreResult<Unit>
    fun observeNotifications(limit: Long = 50): Flow<List<NotificationDocument>>
}

class DefaultFirestoreNotificationRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : FirestoreNotificationRepository {

    private fun getCurrentAuthenticatedUid(): String? {
        val user = auth.currentUser ?: return null
        return user.uid.ifBlank { null }
    }

    override suspend fun createNotification(notification: NotificationDocument): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val actorUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (notification.recipientUid.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Recipient UID cannot be blank"))
        }

        if (notification.recipientUid == actorUid) {
            // Cannot notify self
            return@withContext FirestoreResult.Success(Unit)
        }

        val docId = if (notification.notificationId.isNotBlank()) {
            notification.notificationId
        } else {
            NotificationDocument.buildDeterministicId(
                recipientUid = notification.recipientUid,
                actorUid = actorUid,
                type = notification.type,
                sourceEventKey = System.currentTimeMillis().toString()
            )
        }

        val notificationToSave = notification.copy(
            notificationId = docId,
            actorUid = actorUid
        )

        try {
            val docRef = firestore.collection(FirestoreCollections.NOTIFICATIONS).document(docId)
            docRef.set(notificationToSave, SetOptions.merge()).awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: FirebaseFirestoreException) {
            // If deterministic docId already existed (e.g., re-opened request), Firestore treats .set()
            // as an update which firestore.rules restricts to recipientUid. Retry with a fresh create docId.
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                val freshDocId = "${docId}_${System.currentTimeMillis()}"
                return@withContext try {
                    val freshRef = firestore.collection(FirestoreCollections.NOTIFICATIONS).document(freshDocId)
                    freshRef.set(notificationToSave.copy(notificationId = freshDocId)).awaitResult()
                    FirestoreResult.Success(Unit)
                } catch (retryEx: Exception) {
                    Log.w("NotificationRepo", "Failed to dispatch notification on retry: ${retryEx.message}")
                    FirestoreResult.Error(retryEx)
                }
            }
            Log.w("NotificationRepo", "Failed to dispatch notification: ${e.message}")
            FirestoreResult.Error(e)
        } catch (e: Exception) {
            Log.w("NotificationRepo", "Failed to dispatch notification: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    override suspend fun markAsRead(notificationId: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (notificationId.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Notification ID cannot be blank"))
        }
        if (notificationId.startsWith("synth_")) {
            return@withContext FirestoreResult.Success(Unit)
        }

        try {
            val docRef = firestore.collection(FirestoreCollections.NOTIFICATIONS).document(notificationId)
            docRef.update("read", true).awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun updateNotificationActionStatus(
        notificationId: String,
        actionStatus: String,
        markRead: Boolean
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (notificationId.isBlank() || notificationId.startsWith("synth_")) {
            return@withContext FirestoreResult.Success(Unit)
        }

        try {
            val docRef = firestore.collection(FirestoreCollections.NOTIFICATIONS).document(notificationId)
            val updates = mutableMapOf<String, Any>("actionStatus" to actionStatus)
            if (markRead) {
                updates["read"] = true
            }
            docRef.update(updates).awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return@withContext FirestoreResult.Success(Unit)
            }
            Log.w("NotificationRepo", "Failed to update notification action status: ${e.message}")
            FirestoreResult.Error(e)
        } catch (e: Exception) {
            Log.w("NotificationRepo", "Failed to update notification action status: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    override suspend fun updateNotificationStatusByRequestId(
        requestId: String,
        actionStatus: String
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (requestId.isBlank()) {
            return@withContext FirestoreResult.Success(Unit)
        }

        try {
            val snapshot = firestore.collection(FirestoreCollections.NOTIFICATIONS)
                .whereEqualTo("recipientUid", currentUid)
                .limit(50)
                .get()
                .awaitResult()

            val matchingDocs = snapshot.documents.filter {
                it.getString("requestId") == requestId
            }
            if (matchingDocs.isNotEmpty()) {
                val batch = firestore.batch()
                for (doc in matchingDocs) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "actionStatus" to actionStatus,
                            "read" to true
                        )
                    )
                }
                batch.commit().awaitResult()
            }
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            Log.w("NotificationRepo", "Failed to sync notification status for requestId=$requestId: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    override suspend fun markAllAsRead(): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        try {
            val snapshot = firestore.collection(FirestoreCollections.NOTIFICATIONS)
                .whereEqualTo("recipientUid", currentUid)
                .whereEqualTo("read", false)
                .get()
                .awaitResult()

            val batch = firestore.batch()
            for (doc in snapshot.documents) {
                batch.update(doc.reference, "read", true)
            }
            batch.commit().awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override suspend fun deleteNotification(notificationId: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (notificationId.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Notification ID cannot be blank"))
        }

        try {
            val docRef = firestore.collection(FirestoreCollections.NOTIFICATIONS).document(notificationId)
            docRef.delete().awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            FirestoreResult.Error(e)
        }
    }

    override fun observeNotifications(limit: Long): Flow<List<NotificationDocument>> = callbackFlow {
        val currentUid = getCurrentAuthenticatedUid()
        if (currentUid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        // Query strictly on recipientUid (single-field automatic index) and sort in memory
        // so real-time notifications work immediately even without deployed composite indexes.
        val registration: ListenerRegistration = firestore.collection(FirestoreCollections.NOTIFICATIONS)
            .whereEqualTo("recipientUid", currentUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("NotificationRepo", "Notification snapshot listener error: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val notifications = snapshot.documents
                        .mapNotNull { doc -> NotificationDocument.fromDocumentSnapshot(doc) }
                        .sortedByDescending { it.createdAtEpochMs }
                        .take(limit.toInt().coerceAtLeast(1))
                    trySend(notifications)
                }
            }

        awaitClose {
            registration.remove()
        }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        continuation.resume(result)
    }
    addOnFailureListener { exception ->
        continuation.resumeWithException(exception)
    }
}
