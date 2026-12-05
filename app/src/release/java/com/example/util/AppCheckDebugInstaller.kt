package com.example.util

/**
 * Release-variant stub so `firebase-appcheck-debug` is never referenced or packaged in release builds.
 * Release builds install PlayIntegrityAppCheckProviderFactory directly in AppCheckInitializer.
 */
internal fun installDebugAppCheckProvider() {
    // No-op in release builds (BuildConfig.DEBUG == false).
}
