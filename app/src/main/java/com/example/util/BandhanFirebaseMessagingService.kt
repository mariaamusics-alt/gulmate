package com.example.util

import android.util.Log
import com.example.data.firebase.firestore.FirestoreCollections
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Firebase Cloud Messaging service handling device push token rotation and
 * incoming push payloads (interest requests, chat messages, photo access requests, acceptances).
 */
class BandhanFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (uid.isBlank() || token.isBlank()) return

        try {
            FirebaseFirestore.getInstance()
                .collection(FirestoreCollections.USERS)
                .document(uid)
                .set(
                    mapOf(
                        "uid" to uid,
                        "fcmToken" to token,
                        "fcmUpdatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed saving refreshed FCM token: ${e.message}")
                }
        } catch (e: Exception) {
            Log.w(TAG, "Failed dispatching refreshed FCM token: ${e.message}")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: "Gulmate"
        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: "You have a new notification."

        val notificationDocId = data["notificationId"].orEmpty()
        val type = data["type"].orEmpty()
        val actorUid = data["actorUid"].orEmpty()
        val profileUid = data["profileUid"].orEmpty().ifBlank { actorUid }
        val conversationId = data["conversationId"].orEmpty()
        val requestId = data["requestId"].orEmpty()

        val notifId = if (notificationDocId.isNotBlank()) {
            notificationDocId.hashCode()
        } else {
            (System.currentTimeMillis() % 100000).toInt()
        }

        NotificationHelper.showNotification(
            context = applicationContext,
            title = title,
            message = body,
            notificationId = notifId,
            notificationType = type,
            actorUid = actorUid,
            profileUid = profileUid,
            conversationId = conversationId,
            requestId = requestId,
            notificationDocId = notificationDocId
        )
    }

    companion object {
        private const val TAG = "BandhanFcmService"
    }
}
