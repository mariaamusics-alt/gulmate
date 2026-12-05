package com.example.util

import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

private const val DEBUG_INSTALLER_TAG = "AppCheckInit"

/**
 * Debug-variant installer backed by `debugImplementation(libs.firebase.appcheck.debug)`.
 * Keeps DebugAppCheckProviderFactory strictly out of release builds.
 */
internal fun installDebugAppCheckProvider() {
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        DebugAppCheckProviderFactory.getInstance()
    )
    Log.d(DEBUG_INSTALLER_TAG, "DebugAppCheckProviderFactory installed.")
}
