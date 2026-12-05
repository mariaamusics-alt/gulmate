package com.example.ui.screens.onboarding

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.validation.DateOfBirthHelper
import com.example.data.validation.EmailValidator
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.PhoneNumberValidator
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.viewmodel.MatrimonyViewModel
import kotlinx.coroutines.launch

@Composable
fun AccountCreationOnboardingScreen(
    viewModel: MatrimonyViewModel,
    onExitOnboarding: () -> Unit,
    onAccountCreatedSuccessfully: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val initialPhone = remember {
        val raw = viewModel.currentAuthPhone
            .ifBlank { uiState.pendingOtpEmailOrPhone }
            .ifBlank { uiState.userProfile?.phone.orEmpty() }
        PhoneNumberValidator.extractClean10Digits(raw)
    }
    val isInitiallyVerified = remember {
        val hasFirebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null
        hasFirebaseUser && initialPhone.length == 10
    }

    var state by remember {
        mutableStateOf(
            AccountCreationState(
                phoneNumber = initialPhone,
                isPhoneVerified = isInitiallyVerified
            )
        )
    }

    LaunchedEffect(viewModel.currentAuthPhone, uiState.pendingOtpEmailOrPhone, uiState.userProfile?.phone) {
        val phoneCandidate = PhoneNumberValidator.extractClean10Digits(
            viewModel.currentAuthPhone
                .ifBlank { uiState.pendingOtpEmailOrPhone }
                .ifBlank { uiState.userProfile?.phone.orEmpty() }
        )
        val hasFirebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null
        if (phoneCandidate.length == 10 && (hasFirebaseUser || state.isPhoneVerified)) {
            if (state.phoneNumber != phoneCandidate || !state.isPhoneVerified) {
                state = state.copy(
                    phoneNumber = phoneCandidate,
                    isPhoneVerified = true,
                    isOtpSending = false,
                    isOtpVerifying = false
                )
            }
        }
    }

    LaunchedEffect(uiState.pendingOtpRequestId, uiState.authError) {
        val pendingId = uiState.pendingOtpRequestId.orEmpty()
        if (state.isOtpSending && pendingId.isNotBlank() && state.verificationId.isBlank()) {
            state = state.copy(
                verificationId = pendingId,
                isOtpSending = false,
                otpResendCountdown = 60,
                otpError = null
            )
        } else if (state.isOtpSending && uiState.authError != null) {
            state = state.copy(
                isOtpSending = false,
                otpError = uiState.authError
            )
        }
    }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? Activity

    // Handle Android system back button
    BackHandler {
        if (state.currentStep == OnboardingStep.LOOKING_FOR) {
            onExitOnboarding()
        } else {
            val prevIndex = state.currentStep.ordinal - 1
            if (prevIndex >= 0) {
                state = state.copy(currentStep = OnboardingStep.values()[prevIndex])
            }
        }
    }

    // Step Validation
    val isCurrentStepValid = when (state.currentStep) {
        OnboardingStep.LOOKING_FOR -> state.lookingFor.isNotBlank()
        OnboardingStep.AUTH_AND_CONTACT -> state.isPhoneVerified && EmailValidator.isValidEmail(state.email)
        OnboardingStep.BASIC_IDENTITY -> {
            val dobRes = DateOfBirthHelper.validateAndCalculateAge(state.dobRawDigits)
            state.fullName.trim().length >= 2 && dobRes.isValid
        }
        OnboardingStep.MARITAL_STATUS -> state.maritalStatus.isNotBlank()
        OnboardingStep.RELIGION_COMMUNITY -> {
            state.religion.isNotBlank() && (state.community.isNotBlank() || state.customCommunity.isNotBlank())
        }
        OnboardingStep.LOCATION -> state.state.isNotBlank() && state.district.isNotBlank() && state.city.isNotBlank()
        OnboardingStep.CAREER_EDUCATION -> state.education.isNotBlank() && state.profession.isNotBlank() && state.annualIncome.isNotBlank()
        OnboardingStep.FAMILY_DETAILS -> state.familyType.isNotBlank() && state.fatherOccupation.isNotBlank() && state.motherOccupation.isNotBlank()
        OnboardingStep.LIFESTYLE -> state.diet.isNotBlank()
        OnboardingStep.KUNDALI_HOROSCOPE -> true
        OnboardingStep.PARTNER_PREFERENCES -> state.partnerReligion.isNotBlank()
        OnboardingStep.BIODATA_PHOTOS -> state.hasMinimumPhotos
        OnboardingStep.FINAL_REVIEW -> true
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            if (state.currentStep == OnboardingStep.LOOKING_FOR) {
                                onExitOnboarding()
                            } else {
                                val prevIndex = state.currentStep.ordinal - 1
                                if (prevIndex >= 0) {
                                    state = state.copy(currentStep = OnboardingStep.values()[prevIndex])
                                }
                            }
                        },
                        modifier = Modifier.testTag("button_onboarding_back")
                    ) {
                        Icon(
                            imageVector = if (state.currentStep == OnboardingStep.LOOKING_FOR) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MatrimonyBurgundy
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "GULMATE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Find Your Soulmate • Step ${state.currentStep.stepNumber} of 12",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy
                        )
                    }

                    Surface(
                        color = MatrimonyBurgundy.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${(state.currentStep.stepNumber * 100 / 12).coerceAtMost(100)}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (state.currentStep.stepNumber / 12f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .padding(horizontal = 8.dp),
                    color = MatrimonyBurgundy,
                    trackColor = MatrimonyBurgundy.copy(alpha = 0.18f)
                )
            }
        },
        bottomBar = {
            if (state.currentStep != OnboardingStep.FINAL_REVIEW) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.currentStep != OnboardingStep.LOOKING_FOR) {
                                OutlinedButton(
                                    onClick = {
                                        val prevIndex = state.currentStep.ordinal - 1
                                        if (prevIndex >= 0) {
                                            state = state.copy(currentStep = OnboardingStep.values()[prevIndex])
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(0.35f)
                                        .height(50.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Back")
                                }
                            }

                            Button(
                                onClick = {
                                    if (state.currentStep == OnboardingStep.BIODATA_PHOTOS && state.bio.trim().length < 20) {
                                        state = state.copy(bio = "Looking for a compatible life partner with shared values.")
                                    }
                                    val nextIndex = state.currentStep.ordinal + 1
                                    if (nextIndex < OnboardingStep.values().size) {
                                        state = state.copy(currentStep = OnboardingStep.values()[nextIndex])
                                    }
                                },
                                enabled = isCurrentStepValid,
                                modifier = Modifier
                                    .weight(if (state.currentStep == OnboardingStep.LOOKING_FOR) 1f else 0.65f)
                                    .height(50.dp)
                                    .testTag("button_onboarding_next"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MatrimonyBurgundy,
                                    disabledContainerColor = MatrimonyBurgundy.copy(alpha = 0.4f)
                                )
                            ) {
                                Text(
                                    text = if (state.currentStep == OnboardingStep.BIODATA_PHOTOS) "Review Profile" else "Continue",
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = state.currentStep,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                transitionSpec = {
                    if (targetState.ordinal > initialState.ordinal) {
                        (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> -width } + fadeOut()
                        )
                    } else {
                        (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> width } + fadeOut()
                        )
                    }
                },
                label = "OnboardingStepAnimation"
            ) { targetStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    when (targetStep) {
                        OnboardingStep.LOOKING_FOR -> {
                            Step1LookingForScreen(
                                state = state,
                                onUpdateLookingFor = { lookingFor, gender ->
                                    state = state.copy(lookingFor = lookingFor, profileGender = gender)
                                }
                            )
                        }
                        OnboardingStep.AUTH_AND_CONTACT -> {
                            Step2AuthContactScreen(
                                state = state,
                                onPhoneNumberChange = { state = state.copy(phoneNumber = it, isPhoneVerified = false, verificationId = "", otpCode = "") },
                                onEmailChange = { state = state.copy(email = it, emailError = if (EmailValidator.isValidEmail(it)) null else "Please enter a valid email address") },
                                onOtpCodeChange = { state = state.copy(otpCode = it, otpError = null) },
                                onRequestOtp = { act ->
                                    state = state.copy(isOtpSending = true, otpError = null)
                                    viewModel.sendPhoneOtp(
                                        activity = act,
                                        phoneNumber = state.phoneNumber,
                                        onCodeSent = { vId ->
                                            state = state.copy(verificationId = vId, isOtpSending = false, otpResendCountdown = 60)
                                        },
                                        onAutoVerified = {
                                            state = state.copy(isPhoneVerified = true, isOtpSending = false, isOtpVerifying = false, otpError = null)
                                        },
                                        onError = { err ->
                                            state = state.copy(isOtpSending = false, otpError = err)
                                        }
                                    )
                                },
                                onVerifyOtp = {
                                    state = state.copy(isOtpVerifying = true, otpError = null)
                                    viewModel.verifyPhoneOtpAndAuthenticate(
                                        verificationId = state.verificationId,
                                        otpCode = state.otpCode,
                                        onSuccess = { uid ->
                                            state = state.copy(isPhoneVerified = true, isOtpVerifying = false)
                                        },
                                        onError = { err ->
                                            state = state.copy(isOtpVerifying = false, otpError = err)
                                        }
                                    )
                                },
                                onResendOtp = { act ->
                                    state = state.copy(isOtpSending = true, otpError = null)
                                    viewModel.sendPhoneOtp(
                                        activity = act,
                                        phoneNumber = state.phoneNumber,
                                        onCodeSent = { vId ->
                                            state = state.copy(verificationId = vId, isOtpSending = false, otpResendCountdown = 60)
                                        },
                                        onAutoVerified = {
                                            state = state.copy(isPhoneVerified = true, isOtpSending = false, isOtpVerifying = false, otpError = null)
                                        },
                                        onError = { err ->
                                            state = state.copy(isOtpSending = false, otpError = err)
                                        }
                                    )
                                }
                            )
                        }
                        OnboardingStep.BASIC_IDENTITY -> {
                            Step3BasicIdentityScreen(
                                state = state,
                                onFullNameChange = { state = state.copy(fullName = it) },
                                onDobRawDigitsChange = { digits ->
                                    val res = DateOfBirthHelper.validateAndCalculateAge(digits)
                                    state = state.copy(dobRawDigits = digits, age = if (res.isValid) res.age else state.age)
                                },
                                onHeightChange = { state = state.copy(height = it) },
                                onMotherTongueChange = { state = state.copy(motherTongue = it) }
                            )
                        }
                        OnboardingStep.MARITAL_STATUS -> {
                            Step4MaritalStatusScreen(
                                state = state,
                                onMaritalStatusChange = { state = state.copy(maritalStatus = it) },
                                onHasChildrenChange = { state = state.copy(hasChildren = it) },
                                onNumberOfChildrenChange = { state = state.copy(numberOfChildren = it) },
                                onChildrenLivingWithYouChange = { state = state.copy(childrenLivingWithYou = it) }
                            )
                        }
                        OnboardingStep.RELIGION_COMMUNITY -> {
                            Step5ReligionCommunityScreen(
                                state = state,
                                onReligionChange = { state = state.copy(religion = it) },
                                onCommunityChange = { state = state.copy(community = it) },
                                onCustomCommunityChange = { state = state.copy(customCommunity = it) },
                                onGotraChange = { state = state.copy(gotra = it) }
                            )
                        }
                        OnboardingStep.LOCATION -> {
                            Step6LocationScreen(
                                state = state,
                                onStateChange = { state = state.copy(state = it) },
                                onDistrictChange = { state = state.copy(district = it) },
                                onCityChange = { state = state.copy(city = it) }
                            )
                        }
                        OnboardingStep.CAREER_EDUCATION -> {
                            Step7CareerEducationScreen(
                                state = state,
                                onEducationChange = { state = state.copy(education = it) },
                                onCustomEducationChange = { state = state.copy(customEducation = it) },
                                onProfessionChange = { state = state.copy(profession = it) },
                                onCustomProfessionChange = { state = state.copy(customProfession = it) },
                                onCompanyChange = { state = state.copy(company = it) },
                                onCustomCompanyChange = { state = state.copy(customCompany = it) },
                                onAnnualIncomeChange = { state = state.copy(annualIncome = it) }
                            )
                        }
                        OnboardingStep.FAMILY_DETAILS -> {
                            Step8FamilyDetailsScreen(
                                state = state,
                                onFamilyTypeChange = { state = state.copy(familyType = it) },
                                onFamilyValuesChange = { state = state.copy(familyValues = it) },
                                onFatherOccupationChange = { state = state.copy(fatherOccupation = it) },
                                onMotherOccupationChange = { state = state.copy(motherOccupation = it) },
                                onSiblingsChange = { state = state.copy(siblings = it) },
                                onFamilyOriginChange = { state = state.copy(familyOrigin = it) }
                            )
                        }
                        OnboardingStep.LIFESTYLE -> {
                            Step9LifestyleScreen(
                                state = state,
                                onDietChange = { state = state.copy(diet = it) },
                                onSmokingChange = { state = state.copy(smoking = it) },
                                onDrinkingChange = { state = state.copy(drinking = it) },
                                onDressingStyleChange = { state = state.copy(dressingStyle = it) },
                                onToggleHobby = { hobby ->
                                    val current = state.selectedHobbies.toMutableSet()
                                    if (current.contains(hobby)) current.remove(hobby) else current.add(hobby)
                                    state = state.copy(selectedHobbies = current)
                                }
                            )
                        }
                        OnboardingStep.KUNDALI_HOROSCOPE -> {
                            Step10KundaliScreen(
                                state = state,
                                onTimeOfBirthChange = { state = state.copy(timeOfBirth = it) },
                                onPlaceOfBirthChange = { state = state.copy(placeOfBirth = it) },
                                onManglikChange = { state = state.copy(manglik = it) },
                                onRashiChange = { state = state.copy(rashi = it) },
                                onNakshatraChange = { state = state.copy(nakshatra = it) }
                            )
                        }
                        OnboardingStep.PARTNER_PREFERENCES -> {
                            Step11PartnerPreferencesScreen(
                                state = state,
                                onPartnerAgeRangeChange = { min, max -> state = state.copy(partnerAgeMin = min, partnerAgeMax = max) },
                                onPartnerReligionChange = { state = state.copy(partnerReligion = it) },
                                onPartnerCommunityChange = { state = state.copy(partnerCommunity = it) },
                                onTogglePartnerMaritalStatus = { status ->
                                    val set = state.partnerMaritalStatuses.toMutableSet()
                                    if (set.contains(status)) set.remove(status) else set.add(status)
                                    state = state.copy(partnerMaritalStatuses = set)
                                }
                            )
                        }
                        OnboardingStep.BIODATA_PHOTOS -> {
                            AccountCreationPhotoStepScreen(
                                state = state,
                                onBioChange = { state = state.copy(bio = it) },
                                onPhotoUpdated = { slot, uri ->
                                    state = when (slot) {
                                        1 -> state.copy(photo1 = uri)
                                        2 -> state.copy(photo2 = uri)
                                        3 -> state.copy(photo3 = uri)
                                        4 -> state.copy(photo4 = uri)
                                        else -> state
                                    }
                                },
                                onPhotoRemoved = { slot ->
                                    if (state.canDeletePhotos) {
                                        state = state.removePhotoFromSlot(slot)
                                    } else {
                                        viewModel.showToast("Minimum 2 profile photos must remain.")
                                    }
                                },
                                onTogglePhotoShield = { slot ->
                                    state = state.togglePhotoShieldForSlot(slot)
                                },
                                onVerificationStatusUpdated = { isVerified, status, selfieUrl ->
                                    state = state.copy(
                                        isVerified = isVerified,
                                        verificationStatus = status,
                                        selfiePhoto = selfieUrl
                                    )
                                },
                                onNavigateForward = {
                                    state = state.copy(currentStep = OnboardingStep.FINAL_REVIEW)
                                },
                                onSkipVerification = {
                                    state = state.copy(
                                        isVerified = false,
                                        verificationStatus = "NOT_VERIFIED",
                                        currentStep = OnboardingStep.FINAL_REVIEW
                                    )
                                },
                                onNavigateToMain = {
                                    state = state.copy(isCreatingAccount = true, creationError = null)
                                    val skippedState = state.copy(
                                        isVerified = false,
                                        verificationStatus = "NOT_VERIFIED",
                                        bio = if (state.bio.trim().length >= 20) state.bio.trim() else "Looking for a compatible life partner with shared values."
                                    )
                                    viewModel.skipOrFastTrackOnboarding(
                                        onboardingState = skippedState,
                                        onComplete = {
                                            state = state.copy(isCreatingAccount = false)
                                            onAccountCreatedSuccessfully()
                                        },
                                        onError = { errorMsg ->
                                            state = state.copy(isCreatingAccount = false, creationError = errorMsg)
                                        }
                                    )
                                }
                            )
                        }
                        OnboardingStep.FINAL_REVIEW -> {
                            OnboardingReviewAndSubmitScreen(
                                state = state,
                                onNavigateToStep = { step -> state = state.copy(currentStep = step) },
                                onCreateAccountClicked = {
                                    state = state.copy(isCreatingAccount = true, creationError = null)
                                    val uid = viewModel.currentAuthUid.ifBlank {
                                        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                                    }

                                    if (uid.isBlank()) {
                                        state = state.copy(
                                            isCreatingAccount = false,
                                            creationError = "Phone verification required. Please verify your mobile number first."
                                        )
                                        return@OnboardingReviewAndSubmitScreen
                                    }

                                    val profileEntity = state.toUserProfileEntity(uid)
                                    viewModel.createAccountFromOnboarding(
                                        profile = profileEntity,
                                        onboardingState = state,
                                        onComplete = {
                                            state = state.copy(isCreatingAccount = false)
                                            onAccountCreatedSuccessfully()
                                        },
                                        onError = { errorMsg ->
                                            state = state.copy(isCreatingAccount = false, creationError = errorMsg)
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
