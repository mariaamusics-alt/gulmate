package com.example.data.firebase

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Production-ready wrapper for Firebase Crashlytics.
 * Handles crash reporting, breadcrumb logging, user identification, and non-fatal exceptions.
 */
object CrashlyticsManager {
    private const val TAG = "CrashlyticsManager"

    private val crashlytics: FirebaseCrashlytics? by lazy {
        try {
            FirebaseCrashlytics.getInstance().apply {
                // Enable crash data collection
                setCrashlyticsCollectionEnabled(true)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Crashlytics not initialized or Firebase App missing", e)
            null
        }
    }

    /**
     * Records a non-fatal exception and sends it to Firebase Crashlytics dashboard.
     */
    fun recordException(throwable: Throwable, reason: String? = null) {
        if (reason != null) {
            log("Exception reason: $reason")
        }
        try {
            crashlytics?.recordException(throwable)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to record exception to Crashlytics", e)
        }
    }

    /**
     * Adds a breadcrumb log message that is attached to subsequent crash and non-fatal reports.
     */
    fun log(message: String) {
        try {
            Log.d(TAG, message)
            crashlytics?.log(message)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to log message to Crashlytics", e)
        }
    }

    /**
     * Sets the user identifier to correlate crashes and issues with an individual user session.
     */
    fun setUserId(userId: String) {
        try {
            crashlytics?.setUserId(userId)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to set user ID in Crashlytics", e)
        }
    }

    /**
     * Clears user identifier on logout.
     */
    fun clearUserId() {
        try {
            crashlytics?.setUserId("")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear user ID in Crashlytics", e)
        }
    }

    /**
     * Sets a custom string key-value pair for enhanced crash filtering.
     */
    fun setCustomKey(key: String, value: String) {
        try {
            crashlytics?.setCustomKey(key, value)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to set custom key in Crashlytics", e)
        }
    }

    /**
     * Sets a custom boolean key-value pair.
     */
    fun setCustomKey(key: String, value: Boolean) {
        try {
            crashlytics?.setCustomKey(key, value)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to set custom boolean key in Crashlytics", e)
        }
    }

    /**
     * Forces a test crash to verify Crashlytics reporting in the Firebase console.
     * Note: This intentionally throws a RuntimeException.
     */
    fun simulateTestCrash(): Nothing {
        log("Forcing intentional test crash for Firebase Crashlytics verification")
        throw RuntimeException("Test Crash: Firebase Crashlytics verification for Bandhan Matrimony")
    }
}
