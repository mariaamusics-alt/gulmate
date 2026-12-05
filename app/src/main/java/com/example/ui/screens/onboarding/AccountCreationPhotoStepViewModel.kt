package com.example.ui.screens.onboarding

import com.example.data.repository.DefaultSelfieVerificationRepository
import com.example.data.repository.SelfieVerificationRepository

/**
 * Typealias and sub-implementation ensuring seamless backward compatibility
 * between AccountCreationPhotoStepViewModel and AccountCreationViewModel.
 */
class AccountCreationPhotoStepViewModel @JvmOverloads constructor(
    verificationRepository: SelfieVerificationRepository = DefaultSelfieVerificationRepository()
) : AccountCreationViewModel(verificationRepository)
