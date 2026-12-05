package com.example.util

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.data.firebase.firestore.FirestoreCollections
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Defensive FCM Token & Topic Management utility.
 * Prevents crash loops and hard failure log spam like:
 * "E/FirebaseInstanceId: Topic sync or token retrieval failed on hard failure exceptions: TOO_MANY_REGISTRATIONS"
 */
object SafeFcmManager {
    private const val TAG = "SafeFcmManager"
    private const val PREFS_NAME = "bandhan_fcm_guard_prefs"
    private const val KEY_QUOTA_BLOCKED_UNTIL = "too_many_registrations_blocked_until"
    private const val QUOTA_COOLDOWN_MS = 24L * 60L * 60L * 1000L // 24 hours

    private val syncMutex = Mutex()
    @Volatile
    private var sessionBlockedByQuota = false
    @Volatile
    private var lastSyncedUidInSession: String? = null

    /**
     * Detects Android emulator / virtual test environments (AVD, Cuttlefish, GCE, Genymotion, Robolectric)
     * where Google Play Services frequently hits the device-wide TOO_MANY_REGISTRATIONS quota.
     */
    internal fun isEmulatorDevice(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase(Locale.US)
        val model = Build.MODEL.orEmpty().lowercase(Locale.US)
        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.US)
        val product = Build.PRODUCT.orEmpty().lowercase(Locale.US)
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.US)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.US)
        val device = Build.DEVICE.orEmpty().lowercase(Locale.US)

        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("sdk_gphone") ||
            fingerprint.contains("gce_x86") ||
            fingerprint.contains("cf_x86") ||
            fingerprint.contains("cuttlefish") ||
            fingerprint.contains("vsoc") ||
            fingerprint.contains("vbox") ||
            fingerprint.contains("robolectric") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            model.contains("cuttlefish") ||
            model.contains("gce") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("vsoc") ||
            hardware.contains("cuttlefish") ||
            hardware.contains("vbox86") ||
            product == "sdk" ||
            product.startsWith("sdk_") ||
            product.contains("google_sdk") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            product.contains("simulator") ||
            product.contains("cf_x86") ||
            product.contains("gce_x86") ||
            product.contains("vbox86p") ||
            product.contains("robolectric") ||
            manufacturer.contains("genymotion") ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    private fun resolveAppContext(context: Context?): Context? {
        if (context != null) return context.applicationContext ?: context
        return try {
            FirebaseApp.getInstance().applicationContext
        } catch (_: Exception) {
            null
        }
    }

    private fun isPlayServicesAvailable(context: Context?): Boolean {
        val ctx = context ?: return false
        return try {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx) == ConnectionResult.SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    private fun isBlockedByQuotaCooldown(context: Context?): Boolean {
        if (sessionBlockedByQuota) return true
        val ctx = context ?: return false
        return try {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val blockedUntil = prefs.getLong(KEY_QUOTA_BLOCKED_UNTIL, 0L)
            blockedUntil > System.currentTimeMillis()
        } catch (_: Exception) {
            false
        }
    }

    private fun recordQuotaCooldown(context: Context?) {
        sessionBlockedByQuota = true
        try {
            FirebaseMessaging.getInstance().isAutoInitEnabled = false
        } catch (_: Exception) {
        }
        val ctx = context ?: return
        try {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_QUOTA_BLOCKED_UNTIL, System.currentTimeMillis() + QUOTA_COOLDOWN_MS)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun canAttemptFcmRegistration(context: Context?): Boolean {
        if (isEmulatorDevice()) {
            Log.d(TAG, "Emulator environment detected; skipping FCM token registration to avoid TOO_MANY_REGISTRATIONS.")
            return false
        }
        val appContext = resolveAppContext(context)
        if (!isPlayServicesAvailable(appContext)) {
            Log.d(TAG, "Google Play Services unavailable; skipping FCM token registration.")
            return false
        }
        if (isBlockedByQuotaCooldown(appContext)) {
            Log.d(TAG, "FCM registration in TOO_MANY_REGISTRATIONS cooldown; skipping.")
            return false
        }
        return true
    }

    /**
     * Safely retrieves the current FCM token with defensive suppression
     * for emulator environments, missing Play Services, or rate-limited registrations.
     */
    suspend fun getSafeFcmToken(context: Context? = null): String? {
        val appContext = resolveAppContext(context)
        if (!canAttemptFcmRegistration(appContext)) {
            return null
        }

        return try {
            val messaging = FirebaseMessaging.getInstance()
            messaging.isAutoInitEnabled = true
            val token = messaging.token.await()
            Log.d(TAG, "Successfully retrieved FCM token: ${token.take(16)}...")
            token
        } catch (e: Exception) {
            val errorMsg = e.message.orEmpty()
            if (errorMsg.contains("TOO_MANY_REGISTRATIONS", ignoreCase = true)) {
                recordQuotaCooldown(appContext)
                Log.w(TAG, "FirebaseInstanceId limit reached on this device. Disabled auto-init and entering cooldown.")
            } else {
                Log.w(TAG, "Failed to retrieve FCM registration token: ${e.localizedMessage}")
            }
            null
        }
    }

    /**
     * Persists the current device FCM token into `users/{uid}` so Cloud Functions
     * can push mobile device notifications even when the app is backgrounded or killed.
     */
    suspend fun syncTokenToUserDocument(
        uid: String,
        firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
        context: Context? = null
    ): Boolean {
        val trimmedUid = uid.trim()
        if (trimmedUid.isBlank()) return false

        return syncMutex.withLock {
            if (lastSyncedUidInSession == trimmedUid) {
                return@withLock true
            }
            val token = getSafeFcmToken(context)?.trim().orEmpty()
            if (token.isBlank()) return@withLock false

            try {
                firestore.collection(FirestoreCollections.USERS)
                    .document(trimmedUid)
                    .set(
                        mapOf(
                            "uid" to trimmedUid,
                            "fcmToken" to token,
                            "fcmUpdatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                    .await()
                lastSyncedUidInSession = trimmedUid
                Log.d(TAG, "Synced FCM token to users/$trimmedUid")
                true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to persist FCM token for $trimmedUid: ${e.localizedMessage}")
                false
            }
        }
    }

    /**
     * Clears stored FCM token on logout so logged-out devices stop receiving user pushes.
     */
    suspend fun clearTokenFromUserDocument(
        uid: String,
        firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    ) {
        val trimmedUid = uid.trim()
        lastSyncedUidInSession = null
        if (trimmedUid.isBlank()) return
        try {
            firestore.collection(FirestoreCollections.USERS)
                .document(trimmedUid)
                .set(
                    mapOf(
                        "uid" to trimmedUid,
                        "fcmToken" to "",
                        "fcmUpdatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "Failed clearing FCM token for $trimmedUid: ${e.localizedMessage}")
        }
    }

    /**
     * Safely subscribes to an FCM topic without throwing unhandled exceptions.
     */
    suspend fun subscribeToTopicSafely(topic: String, context: Context? = null): Boolean {
        val appContext = resolveAppContext(context)
        if (!canAttemptFcmRegistration(appContext)) return false
        return try {
            FirebaseMessaging.getInstance().subscribeToTopic(topic).await()
            Log.d(TAG, "Subscribed safely to topic: $topic")
            true
        } catch (e: Exception) {
            if (e.message.orEmpty().contains("TOO_MANY_REGISTRATIONS", ignoreCase = true)) {
                recordQuotaCooldown(appContext)
            }
            Log.w(TAG, "Failed to subscribe to topic '$topic': ${e.localizedMessage}")
            false
        }
    }

    /**
     * Deletes token safely (e.g., on user logout or when resetting registration quota).
     */
    suspend fun deleteTokenSafely(): Boolean {
        lastSyncedUidInSession = null
        if (isEmulatorDevice()) return false
        return try {
            FirebaseMessaging.getInstance().deleteToken().await()
            Log.d(TAG, "FCM token deleted safely.")
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete FCM token: ${e.localizedMessage}")
            false
        }
    }
}
