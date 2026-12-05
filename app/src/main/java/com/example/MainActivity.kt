package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.algorithm.ReligionFilterMode
import com.example.data.firebase.CrashlyticsManager
import com.example.data.firebase.notification.NotificationDocument
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.components.AiMatchInsightsDialog
import com.example.ui.components.BlockReportDialog
import com.example.ui.components.MatchesFilterBottomSheet
import com.example.ui.components.MatrimonyBottomBar
import com.example.ui.components.MatrimonyTab
import com.example.ui.components.MatrimonyTopBar
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InterestsScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.onboarding.AccountCreationOnboardingScreen
import com.example.ui.screens.MyProfileScreen
import com.example.ui.screens.ProfileDetailScreen
import com.example.ui.screens.SelfieVerificationScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BandhanTheme
import com.example.ui.viewmodel.MatrimonyViewModel
import com.example.util.NotificationHelper
import com.example.util.configureAppCheck
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val openNotificationsSignal = mutableStateOf(0)

    private fun hasNotificationDeepLink(intent: Intent?): Boolean {
        if (intent == null) return false
        return intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false) ||
            !intent.getStringExtra("notificationId").isNullOrBlank() ||
            !intent.getStringExtra("type").isNullOrBlank()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        CrashlyticsManager.log("MainActivity onCreate")
        NotificationHelper.createNotificationChannel(this)
        if (hasNotificationDeepLink(intent)) {
            openNotificationsSignal.value++
        }
        enableEdgeToEdge()
        setContent {
            val viewModel: MatrimonyViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()
            BandhanTheme(darkTheme = uiState.isDarkMode) {
                MatrimonyAppMainScreen(
                    viewModel = viewModel,
                    openNotificationsSignal = openNotificationsSignal.value
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (hasNotificationDeepLink(intent)) {
            openNotificationsSignal.value++
        }
    }
}

@Composable
fun MatrimonyAppMainScreen(
    viewModel: MatrimonyViewModel = viewModel(),
    openNotificationsSignal: Int = 0
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var currentTab by rememberSaveable { mutableStateOf(MatrimonyTab.HOME) }
    var activeChatProfile by remember { mutableStateOf<MatrimonyProfileEntity?>(null) }
    var viewingProfileDetail by remember { mutableStateOf<MatrimonyProfileEntity?>(null) }
    var isViewingNotifications by remember { mutableStateOf(false) }
    var isViewingSelfieVerification by rememberSaveable { mutableStateOf(false) }
    var isEditingProfile by rememberSaveable { mutableStateOf(false) }
    var isViewingHelpSupport by rememberSaveable { mutableStateOf(false) }
    var isViewingAuthPrivacyPolicy by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(openNotificationsSignal) {
        if (openNotificationsSignal > 0) {
            isViewingNotifications = true
        }
    }

    val context = LocalContext.current
    val activity = context as? Activity
    val prefs = remember { context.getSharedPreferences("app_permissions_prefs", Context.MODE_PRIVATE) }
    var isFirstInstall by remember { mutableStateOf(prefs.getBoolean("is_first_install", true)) }

    // Dynamic Permission Request Engine (For Fresh Installation & New Signup Only)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    fun requestFreshInstallPermissions() {
        val permissionsToRequest = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissionsToRequest.toTypedArray())
        prefs.edit().putBoolean("is_first_install", false).apply()
        isFirstInstall = false
    }

    LaunchedEffect(Unit) {
        if (isFirstInstall) {
            prefs.edit().putBoolean("is_first_install", false).apply()
            isFirstInstall = false
        }
    }

    var hasPromptedNotificationsAfterAuth by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.isLoggedIn) {
        if (uiState.isLoggedIn && !hasPromptedNotificationsAfterAuth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPromptedNotificationsAfterAuth = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        }
    }

    // Toast / Snackbar notifications
    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearToast()
        }
    }

    // 0. INITIAL PROFILE RESOLUTION / BOOTSTRAP SPLASH SCREEN
    if (uiState.isCheckingProfile) {
        SplashScreen()
        return
    }

    val currentProfile = uiState.userProfile
    val isProfileComplete = currentProfile?.isProfileCompleted == true &&
        currentProfile.name.isNotBlank() &&
        currentProfile.gender.isNotBlank()

    var isOnboardingDismissed by remember {
        mutableStateOf(prefs.getBoolean("is_onboarding_dismissed", false))
    }

    // 1. PROFILE ONBOARDING / ACCOUNT CREATION FLOW
    // Shown when user explicitly tapped "Create Account" OR logged-in user has incomplete profile (unless previously dismissed)
    if (uiState.showOnboardingFlow || (!isOnboardingDismissed && uiState.isLoggedIn && !isProfileComplete)) {
        AccountCreationOnboardingScreen(
            viewModel = viewModel,
            onExitOnboarding = {
                prefs.edit().putBoolean("is_onboarding_dismissed", true).apply()
                isOnboardingDismissed = true
                viewModel.closeOnboardingFlow()
            },
            onAccountCreatedSuccessfully = {
                prefs.edit().putBoolean("is_onboarding_dismissed", true).apply()
                isOnboardingDismissed = true
                viewModel.closeOnboardingFlow()
            }
        )
        return
    }

    // 2. UNAUTHENTICATED STATE: SHOW PHONE OTP LOGIN SCREEN (OR PRIVACY POLICY)
    if (!uiState.isLoggedIn) {
        if (isViewingAuthPrivacyPolicy) {
            com.example.ui.screens.PrivacyPolicyScreen(
                onBack = { isViewingAuthPrivacyPolicy = false }
            )
            return
        }
        AuthScreen(
            onRequestFreshInstallPermissions = { requestFreshInstallPermissions() },
            isAuthenticating = uiState.isAuthenticating,
            authError = uiState.authError,
            authSuccessMsg = uiState.authSuccessMsg,
            showOtpVerificationStep = uiState.showOtpVerificationStep,
            pendingOtpEmailOrPhone = uiState.pendingOtpEmailOrPhone,
            onOpenOnboardingFlow = { viewModel.openOnboardingFlow() },
            onSendLoginPhoneOtp = { phone, onSent, onError ->
                if (activity != null) {
                    viewModel.sendPhoneOtp(
                        activity = activity,
                        phoneNumber = phone,
                        onCodeSent = onSent,
                        onError = onError
                    )
                } else {
                    onError("Unable to initialize SMS verification. Please restart the app.")
                }
            },
            onVerifyLoginPhoneOtp = { verificationId, otpCode, phone, onSuccess, onError ->
                prefs.edit().putBoolean("is_first_install", false).apply()
                viewModel.loginWithPhoneOtp(
                    verificationId = verificationId,
                    otpCode = otpCode,
                    phoneNumber = phone,
                    onSuccess = { onSuccess() },
                    onError = onError
                )
            },
            onCancelOtpStep = { viewModel.cancelOtpStep() },
            onClearError = { viewModel.clearAuthError() },
            onPrivacyPolicyClick = { isViewingAuthPrivacyPolicy = true }
        )
        return
    }

    // 3. AUTHENTICATED APP CONTENT (PROFILE COMPLETE -> HOME)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCurrentUserProfileFromCloud()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isViewingDetail = viewingProfileDetail != null
    val isViewingChat = activeChatProfile != null
    val isViewingPrivacyPolicy = uiState.showPrivacyPolicyDialog
    val isFullScreenSubView = isViewingDetail ||
        isViewingChat ||
        isViewingNotifications ||
        isViewingSelfieVerification ||
        isEditingProfile ||
        isViewingHelpSupport ||
        isViewingPrivacyPolicy

    androidx.activity.compose.BackHandler(
        enabled = isViewingPrivacyPolicy || isViewingHelpSupport || isEditingProfile || isViewingSelfieVerification || isViewingNotifications || isViewingDetail || isViewingChat || currentTab != MatrimonyTab.HOME
    ) {
        when {
            isViewingPrivacyPolicy -> viewModel.togglePrivacyPolicyDialog(false)
            isViewingHelpSupport -> isViewingHelpSupport = false
            isEditingProfile -> isEditingProfile = false
            isViewingSelfieVerification -> isViewingSelfieVerification = false
            isViewingNotifications -> isViewingNotifications = false
            isViewingChat -> {
                viewModel.closeActiveChat()
                activeChatProfile = null
            }
            isViewingDetail -> viewingProfileDetail = null
            currentTab != MatrimonyTab.HOME -> currentTab = MatrimonyTab.HOME
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (!isFullScreenSubView) {
                MatrimonyTopBar(
                    onFilterClick = { viewModel.toggleFilterDialog(true) },
                    onNotificationsClick = { isViewingNotifications = true },
                    unreadNotificationsCount = uiState.unreadNotificationsCount,
                    isDarkMode = uiState.isDarkMode,
                    onToggleDarkMode = { viewModel.toggleDarkMode() },
                    hasActiveFilters = uiState.activeFilterCount > 0 || uiState.searchQuery.isNotBlank()
                )
            }
        },
        bottomBar = {
            if (!isFullScreenSubView) {
                MatrimonyBottomBar(
                    currentTab = currentTab,
                    onTabSelected = { tab ->
                        currentTab = tab
                        viewingProfileDetail = null
                        activeChatProfile = null
                        isViewingNotifications = false
                        isEditingProfile = false
                        isViewingHelpSupport = false
                        viewModel.togglePrivacyPolicyDialog(false)
                    },
                    receivedInterestsCount = uiState.receivedInterests.size,
                    unreadMessagesCount = uiState.unreadMessagesCount,
                    matchesBadgeCount = uiState.receivedInterests.size + uiState.pendingPhotoAccessRequests.size
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (!isFullScreenSubView) innerPadding else androidx.compose.foundation.layout.PaddingValues()),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                when {
                // Full-screen Privacy Policy Screen (accessible from Profile & Help & Support)
                isViewingPrivacyPolicy -> {
                    com.example.ui.screens.PrivacyPolicyScreen(
                        onBack = { viewModel.togglePrivacyPolicyDialog(false) }
                    )
                }

                // Full-screen Help & Support Screen
                isViewingHelpSupport -> {
                    com.example.ui.screens.HelpSupportScreen(
                        onBack = { isViewingHelpSupport = false },
                        onOpenPrivacyPolicy = { viewModel.togglePrivacyPolicyDialog(true) }
                    )
                }

                // -1. Controlled Profile Editing Screen
                isEditingProfile -> {
                    uiState.userProfile?.let { user ->
                        com.example.ui.screens.EditProfileScreen(
                            userProfile = user,
                            onSaveProfile = { updated ->
                                viewModel.saveUserProfile(updated)
                                isEditingProfile = false
                            },
                            onBack = { isEditingProfile = false },
                            uploadingSlots = uiState.uploadingPhotoSlots,
                            uploadError = uiState.photoUploadError,
                            onUploadPhotoSlot = { slot, uri ->
                                viewModel.uploadSinglePhotoToCloud(slot = slot, uri = uri, persistImmediately = true)
                            }
                        )
                    }
                }

                // 0. Live Selfie Biometric Verification Screen
                isViewingSelfieVerification -> {
                    val currentUserId = viewModel.currentAuthUid
                        .ifBlank { uiState.userProfile?.authUserId.orEmpty() }
                        .ifBlank { "user_self" }
                    val profilePhoto = uiState.userProfile?.effectivePrimaryPhoto.orEmpty()
                    val referencePhotos = uiState.userProfile?.allGalleryPhotos.orEmpty()
                    SelfieVerificationScreen(
                        userId = currentUserId,
                        profileImageUrl = profilePhoto,
                        referencePhotoUrls = referencePhotos,
                        onBack = { isViewingSelfieVerification = false },
                        onSkip = {
                            isViewingSelfieVerification = false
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
                        onVerificationComplete = { isVerified ->
                            isViewingSelfieVerification = false
                        },
                        isAlreadyVerified = uiState.userProfile?.isVerified == true
                    )
                }

                // 1. Notifications Screen
                isViewingNotifications -> {
                    NotificationsScreen(
                        notifications = uiState.notifications,
                        onBack = { isViewingNotifications = false },
                        onNotificationClick = { notification ->
                            viewModel.markNotificationAsRead(notification.notificationId)
                            coroutineScope.launch {
                                val targetProfile = viewModel.resolveProfileForNotification(notification)
                                if (targetProfile != null) {
                                    isViewingNotifications = false
                                    if (notification.type == NotificationDocument.TYPE_NEW_MESSAGE) {
                                        activeChatProfile = targetProfile
                                    } else {
                                        viewingProfileDetail = targetProfile
                                    }
                                } else {
                                    viewModel.showToast("Profile details are currently unavailable.")
                                }
                            }
                        },
                        onMarkAllAsRead = { viewModel.markAllNotificationsAsRead() },
                        onAcceptRequest = { notification ->
                            viewModel.acceptNotificationRequest(notification)
                        },
                        onDeclineRequest = { notification ->
                            viewModel.declineNotificationRequest(notification)
                        },
                        pendingInterestSenderUids = uiState.receivedInterests.map { it.id }.toSet(),
                        pendingPhotoRequestIds = uiState.pendingPhotoAccessRequests.map { it.requestId }.toSet(),
                        acceptedProfileUids = uiState.acceptedMatches.map { it.id }.toSet(),
                        allowedPhotoViewerUids = uiState.userProfile?.allowedViewerUidsList?.toSet().orEmpty()
                    )
                }

                // 1. Profile Detail Overlay Screen
                isViewingDetail -> {
                    val latestProfile = uiState.selectedProfile?.takeIf { it.id == viewingProfileDetail?.id }
                        ?: uiState.allProfiles.find { it.id == viewingProfileDetail?.id }
                        ?: viewingProfileDetail
                    latestProfile?.let { profile ->
                        val currentUid = uiState.userProfile?.authUserId?.ifBlank { viewModel.currentAuthUid }.orEmpty()
                        ProfileDetailScreen(
                            profile = profile,
                            onBack = { viewingProfileDetail = null },
                            onShortlistToggle = { viewModel.toggleShortlist(profile) },
                            onLikeToggle = { viewModel.toggleLike(profile) },
                            onSendInterest = { viewModel.sendInterest(profile) },
                            onAcceptInterest = {
                                viewModel.acceptInterest(profile)
                            },
                            onDeclineInterest = {
                                viewModel.declineInterest(profile)
                            },
                            onStartChat = {
                                viewingProfileDetail = null
                                activeChatProfile = profile
                            },
                            onAiInsightsClick = {
                                viewModel.selectProfile(profile)
                                viewModel.generateAiMatchInsights(profile)
                            },
                            onKundaliReportClick = {
                                viewModel.selectProfile(profile)
                                viewModel.generateKundaliReport(profile)
                            },
                            onBlockReportClick = { viewModel.openBlockReportDialog(profile) },
                            currentViewerUid = currentUid,
                            onRequestPhotoAccess = { viewModel.requestPhotoAccess(profile) }
                        )
                    }
                }

                // 2. Chat Detail Overlay Screen
                isViewingChat -> {
                    activeChatProfile?.let { profile ->
                        if (profile.id in uiState.blockedProfileIds) {
                            activeChatProfile = null
                            viewModel.closeActiveChat()
                        } else {
                            androidx.compose.runtime.LaunchedEffect(profile.id) {
                                viewModel.openActiveChat(profile)
                            }
                            val messages by viewModel.getMessagesForProfile(profile.id).collectAsState(initial = emptyList())
                            ChatDetailScreen(
                                profile = profile,
                                messages = messages,
                                icebreakers = uiState.icebreakers,
                                isGeneratingIcebreakers = uiState.isGeneratingIcebreakers,
                                onBack = {
                                    viewModel.closeActiveChat()
                                    activeChatProfile = null
                                },
                                onSendMessage = { text -> viewModel.sendMessage(profile.id, text) },
                                onSendVoiceNote = { audioFile, duration -> viewModel.sendVoiceNote(profile.id, audioFile, duration) },
                                onLogCall = { callType, duration -> viewModel.logCall(profile.id, callType, duration) },
                                onGenerateIcebreakers = { viewModel.generateIcebreakers(profile) },
                                onMarkMessagesRead = { viewModel.markActiveChatMessagesRead(profile.id) },
                                currentViewerUid = uiState.userProfile?.authUserId?.ifBlank { viewModel.currentAuthUid }.orEmpty()
                            )
                        }
                    }
                }

                // 3. Tab Screens Navigation
                else -> {
                    when (currentTab) {
                        MatrimonyTab.HOME -> {
                            HomeScreen(
                                profiles = uiState.paginatedProfiles,
                                totalProfilesCount = uiState.filteredProfiles.size,
                                currentPage = uiState.currentPage,
                                pageSize = uiState.pageSize,
                                hasMorePages = uiState.hasMorePages,
                                isLoadingProfiles = uiState.isLoadingProfiles,
                                profilesError = uiState.profilesError,
                                onProfileClick = { profile -> viewingProfileDetail = profile },
                                onShortlistToggle = { profile -> viewModel.toggleShortlist(profile) },
                                onSendInterest = { profile -> viewModel.sendInterest(profile) },
                                onAiReportClick = { profile ->
                                    viewModel.selectProfile(profile)
                                    viewModel.generateAiMatchInsights(profile)
                                },
                                onFilterClick = { viewModel.toggleFilterDialog(true) },
                                onLoadMoreClick = { viewModel.loadNextPage() },
                                onRetryClick = { viewModel.fetchFirestoreDiscovery(isRefresh = true) },
                                currentViewerUid = uiState.userProfile?.authUserId?.ifBlank { viewModel.currentAuthUid }.orEmpty(),
                                onRequestPhotoAccess = { profile -> viewModel.requestPhotoAccess(profile) },
                                receivedInterests = uiState.receivedInterests,
                                pendingPhotoAccessRequests = uiState.pendingPhotoAccessRequests,
                                allProfiles = uiState.allProfiles,
                                onAcceptInterest = { profile -> viewModel.acceptInterest(profile) },
                                onDeclineInterest = { profile -> viewModel.declineInterest(profile) },
                                onAcceptPhotoRequest = { req -> viewModel.acceptPhotoAccessRequest(req) },
                                onDeclinePhotoRequest = { req -> viewModel.declinePhotoAccessRequest(req) },
                                searchQuery = uiState.searchQuery,
                                onSearchQueryChange = { query -> viewModel.setSearchQuery(query) },
                                isAiMatchActive = uiState.isAiMatchActive,
                                onToggleAiMatch = { viewModel.toggleAiMatchMode() },
                                activeFilterCount = uiState.activeFilterCount,
                                onResetFilters = { viewModel.resetFilters() },
                                isDistanceFilterActive = uiState.distanceFilterKm != null,
                                candidateDistancesKm = uiState.candidateDistancesKm,
                                aiMatchSummaries = uiState.aiMatchSummaries,
                                religionFilterMode = uiState.religionFilterMode,
                                activeReligionLabel = when (uiState.religionFilterMode) {
                                    ReligionFilterMode.MY_RELIGION -> uiState.userProfile?.religion.orEmpty()
                                    ReligionFilterMode.ALL_RELIGIONS -> "All Religions"
                                    ReligionFilterMode.SPECIFIC -> uiState.religionFilter
                                },
                                selectedMaritalStatuses = uiState.selectedMaritalStatuses
                            )
                        }

                        MatrimonyTab.INTERESTS -> {
                            LaunchedEffect(Unit) {
                                viewModel.syncInterestsAndMatchesFromCloud()
                            }
                            InterestsScreen(
                                receivedInterests = uiState.receivedInterests,
                                sentInterests = uiState.sentInterests,
                                acceptedMatches = uiState.acceptedMatches,
                                shortlistedProfiles = uiState.shortlistedProfiles,
                                currentViewerUid = uiState.userProfile?.authUserId ?: viewModel.currentAuthUid,
                                onAcceptInterest = { profile -> viewModel.acceptInterest(profile) },
                                onDeclineInterest = { profile -> viewModel.declineInterest(profile) },
                                onCancelInterest = { profile -> viewModel.cancelInterest(profile) },
                                onStartChat = { profile -> activeChatProfile = profile },
                                onProfileClick = { profile -> viewingProfileDetail = profile },
                                onRemoveShortlist = { profile -> viewModel.toggleShortlist(profile) }
                            )
                        }

                        MatrimonyTab.MESSAGES -> {
                            LaunchedEffect(Unit) {
                                viewModel.observeConversations()
                                viewModel.syncInterestsAndMatchesFromCloud()
                            }
                            // Merge real DB recentConversations with accepted matches so user can message any connected candidate
                            val activeConversationsMap = LinkedHashMap<String, com.example.data.local.entity.MessageEntity>()
                            uiState.recentConversations
                                .filter { it.profileId !in uiState.blockedProfileIds }
                                .forEach { activeConversationsMap[it.profileId] = it }

                            uiState.acceptedMatches
                                .filter { it.id !in uiState.blockedProfileIds }
                                .forEach { match ->
                                    if (!activeConversationsMap.containsKey(match.id)) {
                                        val deterministicPlaceholderId = -(kotlin.math.abs(match.id.hashCode()).toLong().coerceAtLeast(1L))
                                        activeConversationsMap[match.id] = com.example.data.local.entity.MessageEntity(
                                            id = deterministicPlaceholderId,
                                            profileId = match.id,
                                            senderName = match.name,
                                            text = "Namaste! Connected profile. Tap to start chatting.",
                                            isFromUser = false,
                                            timestamp = System.currentTimeMillis()
                                        )
                                    }
                                }

                            val pendingRequests = uiState.receivedInterests.filter { it.id !in uiState.blockedProfileIds }
                            val pendingRequestIds = pendingRequests.map { it.id }.toSet()
                            val displayConversations = activeConversationsMap.values.filter {
                                it.profileId !in pendingRequestIds && it.profileId !in uiState.blockedProfileIds
                            }

                            MessagesScreen(
                                conversations = displayConversations,
                                pendingRequests = pendingRequests,
                                allProfiles = uiState.allProfiles,
                                onSelectConversation = { profile -> activeChatProfile = profile },
                                onAcceptRequest = { profile ->
                                    viewModel.acceptInterest(profile)
                                },
                                onDeclineRequest = { profile ->
                                    viewModel.declineInterest(profile)
                                },
                                onProfileClick = { profile -> viewingProfileDetail = profile },
                                currentViewerUid = uiState.userProfile?.authUserId?.ifBlank { viewModel.currentAuthUid }.orEmpty(),
                                unreadMessagesCount = uiState.unreadMessagesCount,
                                unreadCountByProfile = uiState.unreadMessageCountsByProfile
                            )
                        }

                        MatrimonyTab.PROFILE -> {
                            uiState.userProfile?.let { user ->
                                com.example.ui.screens.ProfileScreen(
                                    userProfile = user,
                                    onNavigateToVerification = { isViewingSelfieVerification = true },
                                    onEditProfileClick = { isEditingProfile = true },
                                    onAboutUsClick = { viewModel.toggleAboutUsDialog(true) },
                                    onPrivacyPolicyClick = { viewModel.togglePrivacyPolicyDialog(true) },
                                    onHelpSupportClick = { isViewingHelpSupport = true },
                                    onLogoutClick = { viewModel.logout() },
                                    onDeleteAccountClick = { viewModel.deleteUserAccountAndData() },
                                    onTogglePhotoPrivacyShield = { isLocked ->
                                        viewModel.togglePhotoPrivacyShield(isLocked)
                                    },
                                    onToggleIndividualPhotoShield = { photoUrl ->
                                        viewModel.toggleIndividualPhotoShield(photoUrl)
                                    },
                                    onDeletePhotoClick = { photoUrl ->
                                        viewModel.deleteGalleryPhotoByUrl(photoUrl)
                                    },
                                    pendingPhotoAccessRequests = uiState.pendingPhotoAccessRequests,
                                    onAcceptPhotoAccessRequest = { req ->
                                        viewModel.acceptPhotoAccessRequest(req)
                                    },
                                    onDeclinePhotoAccessRequest = { req ->
                                        viewModel.declinePhotoAccessRequest(req)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }

            if (uiState.showAboutUsDialog) {
                com.example.ui.components.AboutUsDialog(
                    onDismiss = { viewModel.toggleAboutUsDialog(false) }
                )
            }

            if (uiState.showDeleteAccountDialog) {
                com.example.ui.components.DeleteAccountDialog(
                    onConfirmDelete = { viewModel.deleteUserAccountAndData() },
                    onDismiss = { viewModel.toggleDeleteAccountDialog(false) }
                )
            }

            if (uiState.showReAuthenticationDialog) {
                com.example.ui.components.ReAuthenticationDialog(
                    onConfirmReAuth = { passwordOrOtp ->
                        viewModel.confirmReAuthenticationAndDelete(passwordOrOtp)
                    },
                    onDismiss = { viewModel.toggleReAuthenticationDialog(false) }
                )
            }

            // Filter Bottom Sheet Modal
            if (uiState.showFilterDialog) {
                MatchesFilterBottomSheet(
                    userReligion = uiState.userProfile?.religion.orEmpty(),
                    userCity = uiState.userProfile?.city.orEmpty(),
                    initialCriteria = viewModel.currentMatchFilterCriteria(),
                    onApplyFilters = { criteria -> viewModel.applyMatchFilters(criteria) },
                    onResetAll = { viewModel.resetFilters() },
                    onDismiss = { viewModel.toggleFilterDialog(false) }
                )
            }

            if (uiState.showBlockReportDialog) {
                uiState.profileToBlockReport?.let { profile ->
                    BlockReportDialog(
                        profileName = profile.name,
                        profileId = profile.id,
                        onBlockUser = { viewModel.blockUser(profile) },
                        onBlockAndReportUser = { reason -> viewModel.blockAndReportUser(profile, reason) },
                        onDismiss = { viewModel.closeBlockReportDialog() }
                    )
                }
            }

            uiState.selectedProfile?.let { profile ->
                if (uiState.showKundaliDialog) {
                    com.example.ui.components.KundaliReportDialog(
                        result = uiState.kundaliMatchResult,
                        isLoading = uiState.isLoadingKundaliReport,
                        onUpdateUserBirthDetails = { dob, time, place ->
                            viewModel.updateUserBirthDetails(dob, time, place)
                        },
                        onDismiss = { viewModel.closeKundaliDialog() }
                    )
                }

                if (uiState.isGeneratingInsights || uiState.aiMatchInsights != null) {
                    AiMatchInsightsDialog(
                        profile = profile,
                        insights = uiState.aiMatchInsights,
                        isLoading = uiState.isGeneratingInsights,
                        onDismiss = { viewModel.selectProfile(null) }
                    )
                }
            }
        }
    }
}
