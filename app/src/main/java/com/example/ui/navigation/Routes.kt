package com.example.ui.navigation

/**
 * Type-safe route identifiers for the Matrimonial app.
 */
object Routes {
    const val SPLASH = "splash"
    const val AUTH = "auth"
    const val ONBOARDING = "onboarding"
    const val MAIN = "main"
    const val SELFIE_VERIFICATION = "selfie_verification"
    const val PROFILE_DETAIL = "profile_detail/{userId}"

    fun profileDetail(userId: String) = "profile_detail/$userId"
}
