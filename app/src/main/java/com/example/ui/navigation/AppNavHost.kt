package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.onboarding.AccountCreationOnboardingScreen
import com.example.ui.screens.SelfieVerificationScreen
import com.example.ui.viewmodel.MatrimonyViewModel

/**
 * AppNavHost demonstrates the clean navigation exit from the onboarding graph
 * into the main dashboard (Routes.MAIN) with proper backstack clearing.
 *
 * PopUpTo(Routes.ONBOARDING) { inclusive = true } prevents the user from navigating
 * back into the completed onboarding questionnaire after account creation or skipping.
 */
@Composable
fun AppNavHost(
    viewModel: MatrimonyViewModel,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: String = Routes.ONBOARDING,
    mainScreenContent: @Composable () -> Unit = {}
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        // Onboarding flow destination
        composable(Routes.ONBOARDING) {
            AccountCreationOnboardingScreen(
                viewModel = viewModel,
                onExitOnboarding = {
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.ONBOARDING) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                },
                onAccountCreatedSuccessfully = {
                    // Exact navigation call clearing the onboarding graph
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.ONBOARDING) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        // Main App Feed / Dashboard destination
        composable(Routes.MAIN) {
            mainScreenContent()
        }

        // Live Selfie Biometric Verification destination
        composable(Routes.SELFIE_VERIFICATION) {
            val currentUserId = viewModel.currentAuthUid
                .ifBlank { viewModel.uiState.value.userProfile?.authUserId.orEmpty() }
                .ifBlank { "current_user" }
            val profilePhoto = viewModel.uiState.value.userProfile?.effectivePrimaryPhoto.orEmpty()
            val referencePhotos = viewModel.uiState.value.userProfile?.allGalleryPhotos.orEmpty()

            SelfieVerificationScreen(
                userId = currentUserId,
                profileImageUrl = profilePhoto,
                referencePhotoUrls = referencePhotos,
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.MAIN) {
                            popUpTo(Routes.MAIN) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onSkip = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.MAIN) {
                            popUpTo(Routes.MAIN) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onVerificationResult = { result ->
                    viewModel.markUserVerified(
                        isVerified = result.isVerified,
                        confidence = result.confidence,
                        reason = result.reason,
                        repairedPrimaryPhotoUrl = result.repairedPrimaryPhotoUrl,
                        resolvedPhotoUrls = result.resolvedPhotoUrls,
                        selfieStorageUrl = result.selfieStorageUrl
                    )
                },
                onVerificationComplete = { _ ->
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.MAIN) {
                            popUpTo(Routes.MAIN) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
    }
}
