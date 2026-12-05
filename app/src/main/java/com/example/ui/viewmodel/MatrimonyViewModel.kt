package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.util.Log
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.account.AccountDeletionResult
import com.example.data.firebase.account.AccountDeletionService
import com.example.data.firebase.account.DefaultAccountDeletionService
import com.example.data.ai.GeminiAiService
import com.example.data.algorithm.AiMatchSummary
import com.example.data.algorithm.AiPhotoVerificationEngine
import com.example.data.algorithm.KundaliAttireMatchEngine
import com.example.data.algorithm.MatchFilterAndAiEngine
import com.example.data.algorithm.MatchFilterCriteria
import com.example.data.algorithm.ReligionFilterMode
import com.example.data.firebase.FirebasePhoneAuthService
import com.example.data.firebase.PhoneNumberValidator
import com.example.data.firebase.CrashlyticsManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import com.example.data.validation.EmailValidator
import com.example.data.firebase.chat.ChatSendDiagnosticException
import com.example.data.firebase.chat.DefaultFirestoreChatRepository
import com.example.data.firebase.chat.FirestoreChatRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import com.example.data.firebase.notification.DefaultFirestoreNotificationRepository
import com.example.data.firebase.notification.FirestoreNotificationRepository
import com.example.data.firebase.notification.NotificationDocument
import com.example.data.firebase.discovery.DefaultFirestoreDiscoveryRepository
import com.example.data.firebase.discovery.DiscoveryCandidateMapper
import com.example.data.firebase.discovery.DiscoveryFilterCriteria
import com.example.data.firebase.discovery.FirestoreDiscoveryRepository
import com.example.data.firebase.discovery.mapDiscoveryErrorMessage
import com.example.data.firebase.firestore.DefaultFirestoreInteractionRepository
import com.example.data.firebase.firestore.DefaultFirestoreRepository
import com.example.data.firebase.firestore.FirestoreInteractionRepository
import com.example.data.firebase.firestore.FirestoreProfileSyncManager
import com.example.data.firebase.firestore.FirestoreRepository
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.firebase.model.ConversationDocument
import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.MessageDocument
import com.example.data.firebase.model.RequestDocument
import com.example.data.firebase.storage.DefaultFirebaseStorageRepository
import com.example.data.firebase.storage.FirebaseStoragePhotoUploader
import com.example.data.firebase.storage.FirebaseStorageRepository
import com.example.data.firebase.storage.FirebaseStorageResult
import com.example.data.firebase.storage.ProfilePhotoSyncManager
import com.example.data.local.AppDatabase
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.MatrimonyRepository
import com.example.util.NotificationHelper
import com.example.util.SafeFcmManager
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import java.util.Collections
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MatrimonyUiState(
    val userProfile: UserProfileEntity? = null,
    val isLoggedIn: Boolean = false,
    val isCheckingProfile: Boolean = false,
    val profileCheckError: String? = null,
    val allProfiles: List<MatrimonyProfileEntity> = emptyList(),
    val filteredProfiles: List<MatrimonyProfileEntity> = emptyList(),
    val paginatedProfiles: List<MatrimonyProfileEntity> = emptyList(),
    val currentPage: Int = 1,
    val pageSize: Int = 5,
    val hasMorePages: Boolean = false,
    val isLoadingProfiles: Boolean = false,
    val profilesError: String? = null,
    val isDiscoveryLoading: Boolean = false,
    val isDiscoveryLoadingNextPage: Boolean = false,
    val discoveryError: String? = null,
    val hasMoreDiscoveryPages: Boolean = true,
    val shortlistedProfiles: List<MatrimonyProfileEntity> = emptyList(),
    val sentInterests: List<MatrimonyProfileEntity> = emptyList(),
    val receivedInterests: List<MatrimonyProfileEntity> = emptyList(),
    val acceptedMatches: List<MatrimonyProfileEntity> = emptyList(),
    val recentConversations: List<MessageEntity> = emptyList(),
    val selectedProfile: MatrimonyProfileEntity? = null,
    val genderFilter: String = "", // Calculated dynamically from user profile opposite gender
    val searchQuery: String = "",
    val religionFilter: String = "", // Calculated dynamically from user profile same religion
    val religionFilterMode: ReligionFilterMode = ReligionFilterMode.MY_RELIGION,
    val distanceFilterKm: Int? = null,
    val selectedMaritalStatuses: Set<String> = emptySet(),
    val casteFilter: String = "ALL",
    val cityFilter: String = "ALL",
    val educationFilter: String = "ALL",
    val professionFilter: String = "ALL",
    val maritalStatusFilter: String = "ALL",
    val isVerifiedOnlyFilter: Boolean = false,
    val ageMinFilter: Int = MatchFilterCriteria.DEFAULT_MIN_AGE,
    val ageMaxFilter: Int = MatchFilterCriteria.DEFAULT_MAX_AGE,
    val activeFilterCount: Int = 0,
    val isAiMatchActive: Boolean = false,
    val aiMatchSummaries: Map<String, AiMatchSummary> = emptyMap(),
    val candidateDistancesKm: Map<String, Double> = emptyMap(),
    val blockedProfileIds: Set<String> = emptySet(),
    val reportedProfiles: Map<String, String> = emptyMap(),
    val isDarkMode: Boolean = false,
    val discoveryViewMode: String = "CARD_STACK", // "CARD_STACK" or "LIST"
    val aiMatchInsights: String? = null,
    val isGeneratingInsights: Boolean = false,
    val generatedBio: String? = null,
    val isGeneratingBio: Boolean = false,
    val icebreakers: List<String> = emptyList(),
    val isGeneratingIcebreakers: Boolean = false,
    val showFilterDialog: Boolean = false,
    val showBlockReportDialog: Boolean = false,
    val profileToBlockReport: MatrimonyProfileEntity? = null,
    val showUpgradeDialog: Boolean = false,
    val showKundaliDialog: Boolean = false,
    val isLoadingKundaliReport: Boolean = false,
    val kundaliMatchResult: com.example.data.service.KundaliMatchResult? = null,
    val showPrivacyPolicyDialog: Boolean = false,
    val showAboutUsDialog: Boolean = false,
    val showDeleteAccountDialog: Boolean = false,
    val showReAuthenticationDialog: Boolean = false,
    val isPhotoPrivacyShieldActive: Boolean = false,
    val isSigningUp: Boolean = false,
    val isAuthenticating: Boolean = false,
    val signUpError: String? = null,
    val signUpSuccessMsg: String? = null,
    val authError: String? = null,
    val authSuccessMsg: String? = null,
    val pendingOtpEmail: String = "",
    val pendingOtpRequestId: String = "",
    val pendingPasswordToCreate: String = "",
    val pendingVerificationToken: String? = null,
    val showOtpVerificationStep: Boolean = false,
    val pendingOtpEmailOrPhone: String = "",
    val pendingProfileToCreate: UserProfileEntity? = null,
    val showProfileSetupFlow: Boolean = false,
    val showOnboardingFlow: Boolean = false,
    val isSavingProfile: Boolean = false,
    val profileSaveError: String? = null,
    val toastMessage: String? = null,
    val notifications: List<NotificationDocument> = emptyList(),
    val unreadNotificationsCount: Int = 0,
    val unreadMessagesCount: Int = 0,
    val unreadMessageCountsByProfile: Map<String, Int> = emptyMap(),
    val pendingPhotoAccessRequests: List<RequestDocument> = emptyList(),
    val uploadingPhotoSlots: Set<Int> = emptySet(),
    val photoUploadError: String? = null
)

private data class ProfilesTuple(
    val all: List<MatrimonyProfileEntity>,
    val shortlisted: List<MatrimonyProfileEntity>,
    val sent: List<MatrimonyProfileEntity>,
    val received: List<MatrimonyProfileEntity>,
    val accepted: List<MatrimonyProfileEntity>,
    val conversations: List<MessageEntity>
)

class MatrimonyViewModel @JvmOverloads constructor(
    application: Application,
    val firebasePhoneAuthService: FirebasePhoneAuthService = FirebasePhoneAuthService(),
    val firestoreRepository: FirestoreRepository = DefaultFirestoreRepository(),
    val profileSyncManager: FirestoreProfileSyncManager = FirestoreProfileSyncManager(firestoreRepository),
    val storageRepository: FirebaseStorageRepository = DefaultFirebaseStorageRepository(),
    val photoSyncManager: ProfilePhotoSyncManager = ProfilePhotoSyncManager(
        storageRepository = storageRepository,
        firestoreRepository = firestoreRepository,
        profileSyncManager = profileSyncManager,
        userProfileDao = AppDatabase.getDatabase(application).userProfileDao(),
        authUidProvider = {
            firebasePhoneAuthService.currentUid
                ?: FirebaseAuth.getInstance().currentUser?.uid
        }
    ),
    val discoveryRepository: FirestoreDiscoveryRepository = DefaultFirestoreDiscoveryRepository(
        authUidProvider = {
            firebasePhoneAuthService.currentUid
                ?: FirebaseAuth.getInstance().currentUser?.uid
        }
    ),
    val interactionRepository: FirestoreInteractionRepository = DefaultFirestoreInteractionRepository(
        authUidProvider = {
            firebasePhoneAuthService.currentUid
                ?: FirebaseAuth.getInstance().currentUser?.uid
        }
    ),
    val chatRepository: FirestoreChatRepository = DefaultFirestoreChatRepository(
        currentAuthUidProvider = {
            firebasePhoneAuthService.currentUid
                ?: FirebaseAuth.getInstance().currentUser?.uid
        }
    ),
    val notificationRepository: FirestoreNotificationRepository = DefaultFirestoreNotificationRepository(),
    val accountDeletionService: AccountDeletionService = DefaultAccountDeletionService(),
    val photoUploader: FirebaseStoragePhotoUploader = FirebaseStoragePhotoUploader(
        authUidProvider = {
            firebasePhoneAuthService.currentUid
                ?: try {
                    FirebaseAuth.getInstance().currentUser?.uid
                } catch (_: Throwable) {
                    null
                }
        }
    )
) : AndroidViewModel(application) {
    val currentAuthUid: String
        get() = firebasePhoneAuthService.currentUid
            ?: FirebaseAuth.getInstance().currentUser?.uid
            ?: ""

    val currentAuthPhone: String
        get() = firebasePhoneAuthService.currentPhoneNumber
            ?: FirebaseAuth.getInstance().currentUser?.phoneNumber.orEmpty()
            ?: _uiState.value.pendingOtpEmailOrPhone
            ?: _uiState.value.userProfile?.phone.orEmpty()

    val isFirebaseAuthenticated: Boolean
        get() = FirebaseAuth.getInstance().currentUser != null ||
                firebasePhoneAuthService.isAuthenticated

    private var lastObservedUid: String? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        val validUid = user?.uid?.trim()?.ifBlank { null }
        if (validUid == null) {
            lastObservedUid = null
            stopObservingRequests()
            stopObservingNotifications()
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    isAuthenticating = false,
                    showOtpVerificationStep = false,
                    userProfile = null
                )
            }
        } else {
            if (lastObservedUid != validUid) {
                if (lastObservedUid != null) {
                    stopObservingRequests()
                    stopObservingNotifications()
                }
                lastObservedUid = validUid
                observeIncomingRequests(validUid)
                observeNotifications(validUid)
                observeConversations()
                syncFcmToken(validUid)
            }
            val currentProf = _uiState.value.userProfile
            // Only perform initial background routing if user profile is not already loaded and completed for this exact UID
            if (!_uiState.value.isLoggedIn || currentProf == null || currentProf.authUserId != validUid || !currentProf.isProfileCompleted) {
                viewModelScope.launch {
                    checkExistingProfileAndRoute(validUid, user.phoneNumber.orEmpty())
                }
            } else {
                refreshCurrentUserProfileFromCloud()
                syncInterestsAndMatchesFromCloud()
            }
        }
    }

    private var activeChatRegistration: ListenerRegistration? = null
    private var activeChatProfileId: String? = null
    private var notificationsJob: Job? = null
    private var requestsJob: Job? = null
    private var matchesJob: Job? = null
    private val knownNotificationIds = Collections.synchronizedSet(mutableSetOf<String>())
    @Volatile
    private var isInitialNotificationEmission = true
    @Volatile
    private var latestFirestoreNotifications: List<NotificationDocument> = emptyList()
    @Volatile
    private var latestPendingRequestNotifications: List<NotificationDocument> = emptyList()
    @Volatile
    private var latestUnreadConvCountsByProfile: Map<String, Int> = emptyMap()
    @Volatile
    private var latestRoomUnreadCount: Int = 0
    private val readSyntheticNotificationIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val shortlistNotificationCooldowns = Collections.synchronizedMap(mutableMapOf<String, Long>())
    private val likeNotificationCooldowns = Collections.synchronizedMap(mutableMapOf<String, Long>())
    private val photoAccessNotificationCooldowns = Collections.synchronizedMap(mutableMapOf<String, Long>())
    private val sendingInterestIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val acceptingInterestIds = Collections.synchronizedSet(mutableSetOf<String>())
    private var lastDiscoverySnapshot: DocumentSnapshot? = null
    private val db = AppDatabase.getDatabase(application)
    private val repository = MatrimonyRepository(
        userProfileDao = db.userProfileDao(),
        matrimonyProfileDao = db.matrimonyProfileDao(),
        messageDao = db.messageDao()
    )
    private val geminiService = GeminiAiService()

    private val _uiState = MutableStateFlow(MatrimonyUiState())
    val uiState: StateFlow<MatrimonyUiState> = _uiState.asStateFlow()

    init {
        // Pre-warm silent background phone verification (Play Integrity / invisible reCAPTCHA Enterprise)
        firebasePhoneAuthService.prewarmSilentVerification()

        // Observe Firebase Phone Auth State changes
        viewModelScope.launch {
            firebasePhoneAuthService.phoneAuthState.collect { phoneState ->
                when (phoneState) {
                    is com.example.data.firebase.PhoneAuthState.CodeSent -> {
                        _uiState.update {
                            it.copy(
                                isAuthenticating = false,
                                showOtpVerificationStep = true,
                                pendingOtpRequestId = phoneState.verificationId,
                                authError = null,
                                authSuccessMsg = "Verification SMS sent to your phone"
                            )
                        }
                    }
                    is com.example.data.firebase.PhoneAuthState.Error -> {
                        _uiState.update {
                            it.copy(
                                isAuthenticating = false,
                                isSigningUp = false,
                                authError = phoneState.message
                            )
                        }
                    }
                    is com.example.data.firebase.PhoneAuthState.VerificationCompleted -> {
                        viewModelScope.launch {
                            val res = firebasePhoneAuthService.signInWithCredential(phoneState.credential)
                            if (res.isSuccess) {
                                val user = res.getOrThrow()
                                checkExistingProfileAndRoute(user.uid, user.phoneNumber)
                            }
                        }
                    }
                    is com.example.data.firebase.PhoneAuthState.Authenticated -> {
                        CrashlyticsManager.setUserId(phoneState.uid)
                        CrashlyticsManager.log("Firebase Phone Auth Authenticated: ${phoneState.uid}")
                        checkExistingProfileAndRoute(phoneState.uid, phoneState.phoneNumber)
                    }
                    else -> {}
                }
            }
        }

        FirebaseAuth.getInstance().addAuthStateListener(authStateListener)
        val initialUser = FirebaseAuth.getInstance().currentUser
        val initialUid = initialUser?.uid?.trim()?.ifBlank { null }
        if (initialUid != null) {
            lastObservedUid = initialUid
            observeIncomingRequests(initialUid)
            observeNotifications(initialUid)
            observeConversations()
            syncFcmToken(initialUid)
            viewModelScope.launch {
                checkExistingProfileAndRoute(initialUid, initialUser.phoneNumber.orEmpty())
            }
        }

        viewModelScope.launch {
            repository.seedInitialDataIfNeeded()
            // Real-time Cloud Firestore Discovery and Cloud Sync
            fetchFirestoreDiscovery(isRefresh = true)
            syncInterestsAndMatchesFromCloud()
        }

        viewModelScope.launch {
            db.messageDao().getAllUnreadCount().collect { count ->
                latestRoomUnreadCount = count.coerceAtLeast(0)
                publishMergedNotifications()
            }
        }

        val profilesTupleFlow = combine(
            combine(
                repository.allProfiles,
                repository.shortlistedProfiles,
                repository.sentInterests,
                repository.receivedInterests,
                repository.acceptedMatches
            ) { all, shortlisted, sent, received, accepted ->
                ProfilesTuple(all, shortlisted, sent, received, accepted, emptyList())
            },
            repository.recentConversations
        ) { tuple, conversations ->
            tuple.copy(conversations = conversations)
        }

        viewModelScope.launch {
            combine(repository.userProfile, profilesTupleFlow) { user, tuple ->
                Pair(user, tuple)
            }.collect { (dbUser, tuple) ->
                _uiState.update { current ->
                    val firebaseUser = FirebaseAuth.getInstance().currentUser
                    val authUid = currentAuthUid.ifBlank { current.userProfile?.authUserId.orEmpty() }
                    val isAuth = isFirebaseAuthenticated || authUid.isNotBlank()

                    // Room profile is valid if it matches current authUid or is already logged in
                    val rawDbUser = when {
                        dbUser != null && authUid.isNotBlank() && (dbUser.authUserId == authUid || dbUser.authUserId.isBlank()) -> {
                            dbUser.copy(authUserId = authUid, isLoggedIn = true)
                        }
                        dbUser != null && dbUser.isLoggedIn && (authUid.isBlank() || dbUser.authUserId == authUid) -> dbUser
                        current.userProfile != null && current.isLoggedIn -> current.userProfile
                        else -> null
                    }

                    // Do not overwrite valid photos in memory with empty local cache data
                    val validDbUser = if (
                        rawDbUser != null &&
                        rawDbUser.allGalleryPhotos.isEmpty() &&
                        current.userProfile != null &&
                        (current.userProfile.authUserId == rawDbUser.authUserId || current.userProfile.authUserId.isBlank()) &&
                        current.userProfile.allGalleryPhotos.isNotEmpty()
                    ) {
                        rawDbUser.copy(
                            photo1 = current.userProfile.photo1,
                            photo2 = current.userProfile.photo2,
                            photo3 = current.userProfile.photo3,
                            additionalPhotoUrls = current.userProfile.additionalPhotoUrls,
                            selfiePhoto = rawDbUser.selfiePhoto.ifBlank { current.userProfile.selfiePhoto },
                            isPhotoLocked = current.userProfile.isPhotoLocked,
                            shieldedPhotoUrls = current.userProfile.shieldedPhotoUrls
                        )
                    } else {
                        rawDbUser
                    }

                    val isProfileDone = (validDbUser?.isProfileCompleted == true) &&
                        validDbUser.name.isNotBlank() &&
                        validDbUser.gender.isNotBlank()

                    val isUserAuthenticated = isAuth || current.isLoggedIn
                    val resolvedIsLoggedIn = isUserAuthenticated
                    val resolvedUser = validDbUser ?: current.userProfile ?: if (authUid.isNotBlank()) UserProfileEntity(authUserId = authUid, phone = currentAuthPhone, isLoggedIn = true) else null

                    val effectiveShowOnboarding = if (isProfileDone) {
                        false
                    } else {
                        current.showOnboardingFlow || isUserAuthenticated
                    }
                    val effectiveShowProfileSetup = false

                    // Default to opposite gender of current user profile if gender filter is not explicitly set
                    val userGender = resolvedUser?.gender ?: ""
                    val oppositeGender = if (getNormalizedGenderCategory(userGender) == "GROOM") "BRIDE" else "GROOM"
                    val currentGenderFilter = if (current.genderFilter.isBlank()) oppositeGender else current.genderFilter

                    val effectiveUser = resolvedUser ?: UserProfileEntity()
                    val filterCriteria = current.toMatchFilterCriteria()
                    val matchOutcome = computeMatchFeed(
                        all = tuple.all,
                        currentUser = effectiveUser,
                        gender = currentGenderFilter,
                        query = current.searchQuery,
                        criteria = filterCriteria,
                        blockedIds = current.blockedProfileIds,
                        isAiMatchActive = current.isAiMatchActive
                    )
                    val effectiveReligionDisplay = when (filterCriteria.religionMode) {
                        ReligionFilterMode.MY_RELIGION -> effectiveUser.religion.trim().ifBlank { "ALL" }
                        ReligionFilterMode.ALL_RELIGIONS -> "ALL"
                        ReligionFilterMode.SPECIFIC -> filterCriteria.specificReligion.ifBlank { "ALL" }
                    }

                    val currPage = current.currentPage
                    val pageSize = current.pageSize
                    val paginated = matchOutcome.profiles.take(currPage * pageSize)
                    val hasMore = (currPage * pageSize) < matchOutcome.profiles.size

                    current.copy(
                        userProfile = resolvedUser,
                        isLoggedIn = resolvedIsLoggedIn,
                        showOnboardingFlow = effectiveShowOnboarding,
                        showProfileSetupFlow = effectiveShowProfileSetup,
                        allProfiles = tuple.all,
                        filteredProfiles = matchOutcome.profiles,
                        paginatedProfiles = paginated,
                        genderFilter = currentGenderFilter,
                        religionFilter = effectiveReligionDisplay,
                        activeFilterCount = filterCriteria.activeFilterCount(),
                        aiMatchSummaries = matchOutcome.aiSummaries,
                        candidateDistancesKm = matchOutcome.distances,
                        hasMorePages = hasMore,
                        shortlistedProfiles = tuple.shortlisted,
                        sentInterests = tuple.sent,
                        receivedInterests = tuple.received,
                        acceptedMatches = tuple.accepted,
                        recentConversations = tuple.conversations
                    )
                }
            }
        }
    }

    fun fetchFirestoreDiscovery(isRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isRefresh) {
                lastDiscoverySnapshot = null
                _uiState.update {
                    it.copy(
                        isDiscoveryLoading = true,
                        discoveryError = null,
                        currentPage = 1
                    )
                }
            } else {
                if (_uiState.value.isDiscoveryLoadingNextPage || !_uiState.value.hasMoreDiscoveryPages) {
                    return@launch
                }
                _uiState.update { it.copy(isDiscoveryLoadingNextPage = true, discoveryError = null) }
            }

            val state = _uiState.value
            val queryReligion = if (state.religionFilterMode == ReligionFilterMode.SPECIFIC) {
                state.religionFilter.ifBlank { "ALL" }
            } else {
                "ALL"
            }
            val queryCity = if (state.distanceFilterKm != null) "ALL" else state.cityFilter
            val criteria = DiscoveryFilterCriteria(
                gender = state.genderFilter,
                religion = queryReligion,
                caste = state.casteFilter,
                city = queryCity,
                minAge = state.ageMinFilter,
                maxAge = state.ageMaxFilter,
                isVerifiedOnly = state.isVerifiedOnlyFilter,
                maritalStatus = state.maritalStatusFilter,
                activeOnly = true
            )

            when (val result = discoveryRepository.discoverCandidates(
                criteria = criteria,
                pageSize = 50,
                lastSnapshot = lastDiscoverySnapshot
            )) {
                is FirestoreResult.Success -> {
                    val pageResult = result.data
                    lastDiscoverySnapshot = pageResult.lastSnapshot

                    val mappedEntities = DiscoveryCandidateMapper.toEntities(pageResult.candidates)
                    mappedEntities.forEach { entity ->
                        val hasValidHttps = entity.effectivePhotos.any {
                            com.example.data.firebase.discovery.PublicProfileDiagnostics.isValidHttpsUrl(it)
                        }
                        if (!hasValidHttps) {
                            Log.w(
                                "PUBLIC_PROFILE_DIAG",
                                "[DISCOVERY] Candidate uid=${entity.id} (${entity.name}) has no valid HTTPS photos in public_profiles: effectivePhotos=${entity.effectivePhotos}, isPhotoLocked=${entity.isPhotoLocked}"
                            )
                        }
                    }
                    if (mappedEntities.isNotEmpty()) {
                        db.matrimonyProfileDao().upsertDiscoveryProfilesPreservingInteractionState(mappedEntities)
                    }

                    _uiState.update {
                        it.copy(
                            isDiscoveryLoading = false,
                            isDiscoveryLoadingNextPage = false,
                            discoveryError = null,
                            hasMoreDiscoveryPages = pageResult.hasMore
                        )
                    }
                }
                is FirestoreResult.Error -> {
                    val userMsg = mapDiscoveryErrorMessage(result.exception)
                    _uiState.update {
                        it.copy(
                            isDiscoveryLoading = false,
                            isDiscoveryLoadingNextPage = false,
                            discoveryError = userMsg
                        )
                    }
                }
            }
        }
    }

    fun setPendingProfile(profile: UserProfileEntity) {
        _uiState.update { it.copy(pendingProfileToCreate = profile) }
    }

    fun clearSignUpError() {
        clearAuthError()
    }

    fun clearAuthError() {
        _uiState.update { 
            it.copy(
                signUpError = null, 
                signUpSuccessMsg = null, 
                authError = null, 
                authSuccessMsg = null 
            ) 
        }
    }

    fun cancelOtpStep() {
        _uiState.update { 
            it.copy(
                showOtpVerificationStep = false, 
                authError = null, 
                authSuccessMsg = null 
            ) 
        }
    }

    private var otpSendTimeoutJob: Job? = null

    /**
     * Checks if a user profile exists in Room or Cloud Firestore.
     * If profile exists and is complete: lands in Main feed.
     * If profile is new or incomplete: routes to 12-step Onboarding with phone pre-verified.
     */
    suspend fun checkExistingProfileAndRoute(uid: String, phoneNumber: String) {
        if (uid.isBlank()) return
        val isAlreadyInOnboarding = _uiState.value.showOnboardingFlow
        if (!isAlreadyInOnboarding) {
            _uiState.update { it.copy(isCheckingProfile = true, profileCheckError = null) }
        }

        try {
            // 1. Check local Room database - strictly validating matching UID
            val localProfileRaw: UserProfileEntity? = repository.userProfile.firstOrNull()
            val localProfile: UserProfileEntity? = if (localProfileRaw != null && localProfileRaw.authUserId == uid) {
                localProfileRaw
            } else {
                null
            }

            // 2. Check Cloud Firestore
            var firestoreProfile: UserProfileEntity? = null
            try {
                val publicDoc = firestoreRepository.getPublicProfile(uid).getOrNull()
                val detailedDoc = firestoreRepository.getDetailedProfile(uid).getOrNull()
                val privateDoc = firestoreRepository.getPrivateDetails(uid).getOrNull()
                val userDoc = firestoreRepository.getCurrentUser(uid).getOrNull()

                if (detailedDoc != null || privateDoc != null || userDoc != null || publicDoc != null) {
                    firestoreProfile = ProfilePartitionMapper.toUserProfileEntity(
                        userDoc = userDoc ?: com.example.data.firebase.model.UserDocument(uid = uid, phoneNumber = phoneNumber),
                        detailedDoc = detailedDoc ?: com.example.data.firebase.model.DetailedProfileDocument(uid = uid),
                        privateDoc = privateDoc ?: com.example.data.firebase.model.PrivateDetailsDocument(uid = uid, phoneNumber = phoneNumber),
                        publicDoc = publicDoc
                    )
                }
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Firestore check warning: ${e.message}")
            }

            val resolvedProfile: UserProfileEntity? = when {
                firestoreProfile != null && firestoreProfile.isProfileCompleted -> firestoreProfile
                localProfile != null && localProfile.isProfileCompleted -> localProfile
                firestoreProfile != null -> firestoreProfile
                localProfile != null -> localProfile
                else -> null
            }

            // Firebase is the source of truth: use Firestore gallery photos when present; fall back to local cache only if Firestore has no photos
            val firestoreGallery = firestoreProfile?.allGalleryPhotos.orEmpty()
            val localGallery = localProfile?.allGalleryPhotos.orEmpty()
            val currentMemoryGallery = _uiState.value.userProfile?.takeIf { it.authUserId == uid }?.allGalleryPhotos.orEmpty()
            val authoritativeGallery = when {
                firestoreGallery.isNotEmpty() -> firestoreGallery
                localGallery.isNotEmpty() -> localGallery
                else -> currentMemoryGallery
            }

            val authoritativeShielded = when {
                firestoreProfile != null && firestoreGallery.isNotEmpty() -> {
                    firestoreProfile.shieldedPhotoUrlsList.filter { it in authoritativeGallery }
                }
                localProfile != null && localGallery.isNotEmpty() -> {
                    localProfile.shieldedPhotoUrlsList.filter { it in authoritativeGallery }
                }
                else -> {
                    _uiState.value.userProfile?.shieldedPhotoUrlsList?.filter { it in authoritativeGallery }.orEmpty()
                }
            }

            val authoritativeIsPhotoLocked = when {
                authoritativeShielded.isNotEmpty() -> true
                firestoreProfile != null && firestoreGallery.isNotEmpty() -> firestoreProfile.isPhotoLocked
                localProfile != null && localGallery.isNotEmpty() -> localProfile.isPhotoLocked
                else -> resolvedProfile?.isPhotoLocked ?: false
            }

            val isProfileAlreadyCompleted = resolvedProfile?.isProfileCompleted == true &&
                resolvedProfile.name.isNotBlank() &&
                resolvedProfile.gender.isNotBlank()

            val cleanPhone10 = PhoneNumberValidator.extractClean10Digits(phoneNumber)

            if (resolvedProfile != null && isProfileAlreadyCompleted) {
                // Existing completed user: route to Main Screen
                val finalProfile = resolvedProfile.copy(
                    id = 1,
                    authUserId = uid,
                    phone = if (resolvedProfile.phone.isNotBlank()) resolvedProfile.phone else phoneNumber,
                    photo1 = authoritativeGallery.getOrNull(0).orEmpty(),
                    photo2 = authoritativeGallery.getOrNull(1).orEmpty(),
                    photo3 = authoritativeGallery.getOrNull(2).orEmpty(),
                    additionalPhotoUrls = if (authoritativeGallery.size > 3) authoritativeGallery.drop(3).joinToString(",") else "",
                    isPhotoLocked = authoritativeIsPhotoLocked,
                    shieldedPhotoUrls = authoritativeShielded.joinToString(","),
                    isLoggedIn = true,
                    isProfileCompleted = true,
                    isVerified = resolvedProfile.isVerified
                )
                repository.updateUserProfile(finalProfile)

                val defaultTargetGender = if (finalProfile.gender.uppercase() in listOf("GROOM", "MALE")) "BRIDE" else "GROOM"
                setGenderFilter(defaultTargetGender)
                observeNotifications(uid)
                observeIncomingRequests(uid)
                syncFcmToken(uid)
                syncInterestsAndMatchesFromCloud()

                _uiState.update {
                    it.copy(
                        userProfile = finalProfile,
                        isPhotoPrivacyShieldActive = finalProfile.isPhotoLocked,
                        isLoggedIn = true,
                        isCheckingProfile = false,
                        showOnboardingFlow = false,
                        showProfileSetupFlow = false,
                        showOtpVerificationStep = false,
                        authError = null,
                        authSuccessMsg = "Welcome back, ${finalProfile.name}!"
                    )
                }

                // If any cached gallery photo is still a local file/content URI, promote it to Firebase Storage in background
                if (finalProfile.allGalleryPhotos.any { it.startsWith("content://") || it.startsWith("file://") }) {
                    refreshCurrentUserProfileFromCloud()
                }
            } else {
                // Incomplete or non-existent profile: route to Onboarding with phone pre-verified
                val draftProfile = resolvedProfile ?: UserProfileEntity(
                    id = 1,
                    authUserId = uid,
                    phone = cleanPhone10,
                    isLoggedIn = true,
                    isProfileCompleted = false,
                    isVerified = false
                )
                repository.updateUserProfile(draftProfile)
                _uiState.update {
                    it.copy(
                        userProfile = draftProfile,
                        isCheckingProfile = false,
                        isLoggedIn = true,
                        showOnboardingFlow = true,
                        pendingOtpEmailOrPhone = cleanPhone10
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("MatrimonyViewModel", "Error checking existing profile: ${e.message}")
            _uiState.update {
                it.copy(
                    isCheckingProfile = false,
                    profileCheckError = e.message
                )
            }
        }
    }

    private val isRefreshingCloudProfile = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Reads bytes from either a local `file://` or `content://` URI safely.
     */
    private fun readLocalUriBytes(uriString: String): ByteArray? {
        return try {
            val trimmed = uriString.trim()
            if (trimmed.isBlank()) return null
            val uri = android.net.Uri.parse(trimmed)
            when (uri.scheme) {
                "file" -> {
                    val path = uri.path
                    if (path != null && java.io.File(path).exists()) java.io.File(path).readBytes() else null
                }
                "content" -> {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.w("MatrimonyViewModel", "Unable to read local URI bytes ($uriString): ${e.message}")
            null
        }
    }

    /**
     * Reloads the authenticated user's profile, gallery photos, and Public/Private lock states from
     * Firebase (source of truth) on foreground/resume transitions, promoting any pending local URIs
     * to Firebase Storage and synchronizing with Room without overwriting valid photos with empty data.
     */
    fun refreshCurrentUserProfileFromCloud() {
        val uid = currentAuthUid.ifBlank { _uiState.value.userProfile?.authUserId.orEmpty() }.trim()
        if (uid.isBlank() || _uiState.value.showOnboardingFlow) return
        if (!isRefreshingCloudProfile.compareAndSet(false, true)) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val localProfile = repository.userProfile.firstOrNull()?.takeIf {
                    it.authUserId == uid || it.authUserId.isBlank()
                }
                val currentMemProfile = _uiState.value.userProfile?.takeIf {
                    it.authUserId == uid || it.authUserId.isBlank()
                }
                var baselineProfile = currentMemProfile ?: localProfile

                // 1. If baselineProfile has any pending local file:// or content:// gallery photos, upload them via FirebaseStoragePhotoUploader first
                if (baselineProfile != null && baselineProfile.allGalleryPhotos.any { FirebaseStoragePhotoUploader.isLocalUriOrPath(it) }) {
                    val slotPairs = baselineProfile.allGalleryPhotos.mapIndexed { idx, uri -> (idx + 1) to uri }
                    val outcomeRes = photoUploader.uploadGallerySlots(
                        context = getApplication(),
                        uid = uid,
                        slotUris = slotPairs
                    )
                    outcomeRes.onSuccess { outcome ->
                        val promotedPhotos = outcome.uploadedUrls
                        val updatedShielded = baselineProfile.shieldedPhotoUrlsList
                            .map { outcome.localToRemoteUrlMap[it] ?: it }
                            .filter { it in promotedPhotos }
                            .distinct()
                        val isLocked = if (updatedShielded.isNotEmpty()) true else baselineProfile.isPhotoLocked
                        baselineProfile = baselineProfile.copy(
                            authUserId = uid,
                            photo1 = promotedPhotos.getOrNull(0).orEmpty(),
                            photo2 = promotedPhotos.getOrNull(1).orEmpty(),
                            photo3 = promotedPhotos.getOrNull(2).orEmpty(),
                            additionalPhotoUrls = if (promotedPhotos.size > 3) promotedPhotos.drop(3).joinToString(",") else "",
                            isPhotoLocked = isLocked,
                            shieldedPhotoUrls = updatedShielded.joinToString(",")
                        )
                        repository.updateUserProfile(baselineProfile)
                        _uiState.update { it.copy(userProfile = baselineProfile, isPhotoPrivacyShieldActive = baselineProfile.isPhotoLocked) }
                        profileSyncManager.syncPublicProfileEdit(uid, baselineProfile, replacePhotos = true)
                        profileSyncManager.syncDetailedProfileEdit(uid, baselineProfile, replacePhotos = true)
                        profileSyncManager.syncAccountMetadata(uid, baselineProfile)
                    }.onFailure { err ->
                        Log.e("MatrimonyViewModel", "Failed promoting local URIs during cloud refresh: ${err.message}", err)
                    }
                }

                // 2. Fetch latest documents from Cloud Firestore (Source of Truth)
                val publicDoc = firestoreRepository.getPublicProfile(uid).getOrNull()
                val detailedDoc = firestoreRepository.getDetailedProfile(uid).getOrNull()
                val privateDoc = firestoreRepository.getPrivateDetails(uid).getOrNull()
                val userDoc = firestoreRepository.getCurrentUser(uid).getOrNull()

                if (publicDoc == null && detailedDoc == null && privateDoc == null && userDoc == null) {
                    return@launch
                }

                val cloudProfile = ProfilePartitionMapper.toUserProfileEntity(
                    userDoc = userDoc ?: com.example.data.firebase.model.UserDocument(
                        uid = uid,
                        phoneNumber = baselineProfile?.phone.orEmpty()
                    ),
                    detailedDoc = detailedDoc ?: com.example.data.firebase.model.DetailedProfileDocument(uid = uid),
                    privateDoc = privateDoc ?: com.example.data.firebase.model.PrivateDetailsDocument(
                        uid = uid,
                        phoneNumber = baselineProfile?.phone.orEmpty()
                    ),
                    publicDoc = publicDoc
                )

                val cloudPhotos = cloudProfile.allGalleryPhotos
                val fallbackPhotos = baselineProfile?.allGalleryPhotos.orEmpty()

                // Firebase is source of truth; only fall back to local if Firebase has 0 photos while local has valid photos
                val resolvedPhotos = if (cloudPhotos.isNotEmpty()) cloudPhotos else fallbackPhotos
                val resolvedShielded = if (cloudPhotos.isNotEmpty()) {
                    cloudProfile.shieldedPhotoUrlsList.filter { it in resolvedPhotos }
                } else {
                    baselineProfile?.shieldedPhotoUrlsList?.filter { it in resolvedPhotos }.orEmpty()
                }
                val resolvedIsPhotoLocked = if (resolvedShielded.isNotEmpty()) {
                    true
                } else if (cloudPhotos.isNotEmpty()) {
                    cloudProfile.isPhotoLocked
                } else {
                    baselineProfile?.isPhotoLocked ?: false
                }

                val mergedProfile = (baselineProfile ?: cloudProfile).copy(
                    id = 1,
                    authUserId = uid,
                    name = cloudProfile.name.ifBlank { baselineProfile?.name.orEmpty() },
                    age = if (cloudProfile.age > 0) cloudProfile.age else (baselineProfile?.age ?: 0),
                    gender = cloudProfile.gender.ifBlank { baselineProfile?.gender.orEmpty() },
                    religion = cloudProfile.religion.ifBlank { baselineProfile?.religion.orEmpty() },
                    caste = cloudProfile.caste.ifBlank { baselineProfile?.caste.orEmpty() },
                    city = cloudProfile.city.ifBlank { baselineProfile?.city.orEmpty() },
                    state = cloudProfile.state.ifBlank { baselineProfile?.state.orEmpty() },
                    education = cloudProfile.education.ifBlank { baselineProfile?.education.orEmpty() },
                    profession = cloudProfile.profession.ifBlank { baselineProfile?.profession.orEmpty() },
                    company = cloudProfile.company.ifBlank { baselineProfile?.company.orEmpty() },
                    bio = cloudProfile.bio.ifBlank { baselineProfile?.bio.orEmpty() },
                    photo1 = resolvedPhotos.getOrNull(0).orEmpty(),
                    photo2 = resolvedPhotos.getOrNull(1).orEmpty(),
                    photo3 = resolvedPhotos.getOrNull(2).orEmpty(),
                    additionalPhotoUrls = if (resolvedPhotos.size > 3) resolvedPhotos.drop(3).joinToString(",") else "",
                    selfiePhoto = cloudProfile.selfiePhoto.ifBlank { baselineProfile?.selfiePhoto.orEmpty() },
                    photoMatchScore = if (cloudProfile.photoMatchScore > 0) cloudProfile.photoMatchScore else (baselineProfile?.photoMatchScore ?: 0),
                    verificationReason = cloudProfile.verificationReason.ifBlank { baselineProfile?.verificationReason.orEmpty() },
                    isPhotoLocked = resolvedIsPhotoLocked,
                    shieldedPhotoUrls = resolvedShielded.joinToString(","),
                    isLoggedIn = true,
                    isProfileCompleted = if (baselineProfile?.isProfileCompleted == true) true else cloudProfile.isProfileCompleted,
                    isVerified = cloudProfile.isVerified || (baselineProfile?.isVerified == true),
                    isPhotoVerified = cloudProfile.isPhotoVerified || (baselineProfile?.isPhotoVerified == true)
                )

                repository.updateUserProfile(mergedProfile)
                _uiState.update {
                    it.copy(
                        userProfile = mergedProfile,
                        isPhotoPrivacyShieldActive = mergedProfile.isPhotoLocked
                    )
                }

                // If cloud was missing photos that existed locally, repair cloud
                if (cloudPhotos.isEmpty() && fallbackPhotos.isNotEmpty()) {
                    profileSyncManager.syncPublicProfileEdit(uid, mergedProfile, replacePhotos = true)
                    profileSyncManager.syncDetailedProfileEdit(uid, mergedProfile, replacePhotos = true)
                }
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Cloud profile refresh warning: ${e.message}")
            } finally {
                isRefreshingCloudProfile.set(false)
            }
        }
    }

    fun openOnboardingFlow() {
        _uiState.update { it.copy(showOnboardingFlow = true, authError = null) }
    }

    fun closeOnboardingFlow() {
        val isComplete = _uiState.value.userProfile?.isProfileCompleted == true &&
            _uiState.value.userProfile?.name?.isNotBlank() == true &&
            _uiState.value.userProfile?.gender?.isNotBlank() == true

        if (isComplete) {
            _uiState.update { current ->
                current.copy(
                    showOnboardingFlow = false,
                    isLoggedIn = true
                )
            }
        } else {
            // User exited onboarding before completing profile; return cleanly to AuthScreen
            logout()
        }
    }

    /**
     * Firebase Phone Authentication: Send SMS OTP
     */
    fun sendPhoneOtp(
        activity: Activity,
        phoneNumber: String,
        onCodeSent: (String) -> Unit = {},
        onAutoVerified: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        otpSendTimeoutJob?.cancel()
        var isCompleted = false

        otpSendTimeoutJob = viewModelScope.launch {
            kotlinx.coroutines.delay(35_000L)
            if (!isCompleted) {
                isCompleted = true
                val timeoutMsg = "Verification request timed out or was cancelled. Please check your network and try again."
                _uiState.update { it.copy(isAuthenticating = false, authError = timeoutMsg) }
                onError(timeoutMsg)
            }
        }

        firebasePhoneAuthService.sendVerificationCode(
            activity = activity,
            phoneNumber = phoneNumber,
            onCodeSent = { verificationId ->
                if (!isCompleted) {
                    isCompleted = true
                    otpSendTimeoutJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            showOtpVerificationStep = true,
                            pendingOtpRequestId = verificationId,
                            pendingOtpEmailOrPhone = phoneNumber,
                            authError = null,
                            authSuccessMsg = "Verification SMS sent to your phone"
                        )
                    }
                    onCodeSent(verificationId)
                }
            },
            onAutoVerified = { credential ->
                if (!isCompleted) {
                    isCompleted = true
                    otpSendTimeoutJob?.cancel()
                    viewModelScope.launch {
                        val res = firebasePhoneAuthService.signInWithCredential(credential)
                        if (res.isSuccess) {
                            val user = res.getOrThrow()
                            CrashlyticsManager.setUserId(user.uid)
                            onAutoVerified()
                            if (!_uiState.value.showOnboardingFlow) {
                                checkExistingProfileAndRoute(user.uid, user.phoneNumber.ifBlank { phoneNumber })
                            }
                        } else {
                            val err = res.exceptionOrNull()?.message ?: "Auto-verification failed. Please try again."
                            _uiState.update { it.copy(isAuthenticating = false, authError = err) }
                            onError(err)
                        }
                    }
                }
            },
            onError = { err ->
                if (!isCompleted) {
                    isCompleted = true
                    otpSendTimeoutJob?.cancel()
                    _uiState.update { it.copy(isAuthenticating = false, authError = err) }
                    onError(err)
                }
            }
        )
    }

    /**
     * Firebase Phone Authentication: Verify 6-digit SMS OTP
     */
    fun verifyPhoneOtpAndAuthenticate(
        verificationId: String,
        otpCode: String,
        onSuccess: (uid: String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = firebasePhoneAuthService.verifyOtpAndSignIn(verificationId, otpCode)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                CrashlyticsManager.setUserId(user.uid)
                CrashlyticsManager.log("Phone OTP verified for UID: ${user.uid}")
                onSuccess(user.uid)
            } else {
                val err = res.exceptionOrNull()?.message ?: "OTP verification failed"
                onError(err)
            }
        }
    }

    /**
     * Firebase Phone Authentication: Verify 6-digit SMS OTP and Log In user
     */
    fun loginWithPhoneOtp(
        verificationId: String,
        otpCode: String,
        phoneNumber: String,
        onSuccess: (uid: String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val effectiveVerificationId = verificationId.ifBlank { _uiState.value.pendingOtpRequestId.orEmpty() }
        if (effectiveVerificationId.isBlank()) {
            val err = "Verification session expired. Please request a new SMS OTP."
            _uiState.update { it.copy(authError = err, isAuthenticating = false) }
            onError(err)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAuthenticating = true, authError = null) }
            val res = firebasePhoneAuthService.verifyOtpAndSignIn(effectiveVerificationId, otpCode)
            if (res.isSuccess) {
                val user = res.getOrThrow()
                CrashlyticsManager.setUserId(user.uid)
                CrashlyticsManager.log("Phone OTP Login successful for UID: ${user.uid}")
                handleLoginSuccess(user.uid, phoneNumber)
                _uiState.update { it.copy(isAuthenticating = false) }
                onSuccess(user.uid)
            } else {
                val rawErr = res.exceptionOrNull()?.message ?: "OTP verification failed. Please check the code and try again."
                val sanitized = com.example.ui.screens.sanitizeAuthError(rawErr)
                _uiState.update { it.copy(isAuthenticating = false, authError = sanitized) }
                onError(sanitized)
            }
        }
    }

    /**
     * Finalizes account creation from the 12-step onboarding flow.
     * Persists to Room database and synchronizes partitioned documents to Cloud Firestore.
     */
    fun createAccountFromOnboarding(
        profile: UserProfileEntity,
        onboardingState: com.example.ui.screens.onboarding.AccountCreationState? = null,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val currentUid = currentAuthUid.ifBlank {
                    FirebaseAuth.getInstance().currentUser?.uid.orEmpty().ifBlank {
                        profile.authUserId
                    }
                }

                if (currentUid.isBlank()) {
                    val err = "Phone verification required. Please verify your mobile number first."
                    onError(err)
                    showToast("❌ $err")
                    return@launch
                }

                // Upload all selected local photos to Firebase Storage via FirebaseStoragePhotoUploader BEFORE writing Firestore or Room
                val slotPairs: List<Pair<Int, String>> = if (onboardingState != null) {
                    listOf(
                        1 to onboardingState.photo1,
                        2 to onboardingState.photo2,
                        3 to onboardingState.photo3,
                        4 to onboardingState.photo4
                    )
                } else {
                    profile.allGalleryPhotos.mapIndexed { idx, uri -> (idx + 1) to uri }
                }

                val uploadingSlots = slotPairs
                    .filter { FirebaseStoragePhotoUploader.isLocalUriOrPath(it.second) }
                    .map { it.first }
                    .toSet()
                _uiState.update { it.copy(uploadingPhotoSlots = uploadingSlots, photoUploadError = null) }

                val uploadOutcome = photoUploader.uploadGallerySlots(
                    context = getApplication(),
                    uid = currentUid,
                    slotUris = slotPairs
                ).getOrElse { err ->
                    val errMsg = err.message ?: "Failed to upload selected profile photos to cloud storage. Please try again."
                    Log.e("MatrimonyViewModel", "Onboarding gallery upload aborted: $errMsg", err)
                    _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = errMsg) }
                    onError(errMsg)
                    showToast("❌ $errMsg")
                    return@launch
                }

                val uploadedGalleryUrls = uploadOutcome.uploadedUrls
                val localToRemoteUrlMap = uploadOutcome.localToRemoteUrlMap

                // Upload onboarding verification selfie if a local URI was captured
                val rawSelfie = (onboardingState?.selfiePhoto ?: profile.selfiePhoto).trim()
                val resolvedSelfieUrl = if (FirebaseStoragePhotoUploader.isLocalUriOrPath(rawSelfie)) {
                    photoUploader.uploadPhoto(
                        context = getApplication(),
                        uid = currentUid,
                        uriOrUrl = rawSelfie,
                        slotIndex = 4,
                        folder = FirebaseStoragePhotoUploader.FOLDER_VERIFICATION
                    ).getOrElse { err ->
                        val errMsg = err.message ?: "Failed to upload verification selfie to cloud storage."
                        Log.e("MatrimonyViewModel", "Onboarding selfie upload aborted: $errMsg", err)
                        _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = errMsg) }
                        onError(errMsg)
                        showToast("❌ $errMsg")
                        return@launch
                    }
                } else {
                    rawSelfie
                }

                _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = null) }

                // Map per-photo Public/Private shield lock states from local URIs to uploaded Storage HTTPS URLs
                val rawShieldedList = onboardingState?.shieldedPhotoUrlsList ?: profile.shieldedPhotoUrlsList
                val mappedShieldedUrls = rawShieldedList
                    .map { rawUrl -> localToRemoteUrlMap[rawUrl] ?: rawUrl }
                    .filter { it in uploadedGalleryUrls }
                    .distinct()
                val effectiveIsPhotoLocked = if (mappedShieldedUrls.isNotEmpty()) {
                    true
                } else {
                    onboardingState?.isPhotoLocked ?: profile.isPhotoLocked
                }

                val completedProfile = profile.copy(
                    id = 1,
                    authUserId = currentUid,
                    photo1 = uploadedGalleryUrls.getOrNull(0).orEmpty(),
                    photo2 = uploadedGalleryUrls.getOrNull(1).orEmpty(),
                    photo3 = uploadedGalleryUrls.getOrNull(2).orEmpty(),
                    additionalPhotoUrls = if (uploadedGalleryUrls.size > 3) uploadedGalleryUrls.drop(3).joinToString(",") else "",
                    selfiePhoto = resolvedSelfieUrl,
                    isPhotoLocked = effectiveIsPhotoLocked,
                    shieldedPhotoUrls = mappedShieldedUrls.joinToString(","),
                    isLoggedIn = true,
                    isProfileCompleted = true,
                    isVerified = profile.isVerified,
                    isPhotoVerified = profile.isPhotoVerified
                )

                // 1. Build detailed profile override from onboarding state (remote HTTPS photos only)
                val detailedOverride = if (onboardingState != null) {
                    val allPhotos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
                        completedProfile.allGalleryPhotos,
                        isRemoteCandidate = true
                    )
                    com.example.data.firebase.model.DetailedProfileDocument(
                        uid = currentUid,
                        aboutMe = completedProfile.bio,
                        familyValues = completedProfile.familyValues,
                        familyType = completedProfile.familyType,
                        familyStatus = "Moderate",
                        fatherOccupation = onboardingState.fatherOccupation,
                        motherOccupation = onboardingState.motherOccupation,
                        siblingsInfo = onboardingState.siblings,
                        ancestralOrigin = onboardingState.familyOrigin.ifBlank { completedProfile.district.ifBlank { completedProfile.city } },
                        college = "",
                        highestQualification = completedProfile.education,
                        company = completedProfile.company,
                        designation = completedProfile.profession,
                        annualIncomeLakhs = com.example.data.firebase.firestore.ProfilePartitionMapper.parseAnnualIncomeToLakhs(completedProfile.annualIncome),
                        diet = onboardingState.diet,
                        drinking = onboardingState.drinking,
                        smoking = onboardingState.smoking,
                        gotra = completedProfile.gotra,
                        rashi = completedProfile.rashi,
                        nakshatra = completedProfile.nakshatra,
                        manglik = completedProfile.manglik,
                        partnerAgeMin = completedProfile.partnerAgeMin,
                        partnerAgeMax = completedProfile.partnerAgeMax,
                        partnerHeightMinCm = 0,
                        partnerHeightMaxCm = 0,
                        partnerReligion = completedProfile.partnerReligion,
                        partnerCommunity = completedProfile.partnerCaste,
                        partnerEducation = "",
                        partnerCity = onboardingState.partnerLocation,
                        partnerDiet = onboardingState.diet,
                        hobbies = onboardingState.selectedHobbies.toList(),
                        interests = listOfNotNull(
                            completedProfile.attireStyle.takeIf { it.isNotBlank() },
                            completedProfile.dressingPreference.takeIf { it.isNotBlank() }
                        ),
                        photoUrls = allPhotos,
                        shieldedPhotoUrls = mappedShieldedUrls
                    )
                } else null

                // 2. Synchronize partitioned documents (users, public_profiles, detailed_profiles, private_details) to Cloud Firestore
                val syncRes = withContext(Dispatchers.IO) {
                    try {
                        profileSyncManager.syncFullProfile(currentUid, completedProfile, detailedOverride)
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Firestore sync exception: ${e.message}", e)
                        com.example.data.firebase.firestore.FirestoreResult.Error(e)
                    }
                }
                if (syncRes is com.example.data.firebase.firestore.FirestoreResult.Error) {
                    val errMsg = syncRes.exception.message?.takeIf { it.isNotBlank() }
                        ?: "Could not save profile to cloud. Please check your internet connection and try again."
                    Log.e("MatrimonyViewModel", "createAccountFromOnboarding Firestore sync failed: $errMsg", syncRes.exception)
                    _uiState.update {
                        it.copy(
                            uploadingPhotoSlots = emptySet(),
                            photoUploadError = errMsg,
                            profileSaveError = errMsg,
                            authError = errMsg,
                            showOnboardingFlow = true
                        )
                    }
                    onError(errMsg)
                    showToast("❌ $errMsg")
                    return@launch
                }

                // 3. Commit HTTPS-resolved profile to local Room database cache (never local device URIs)
                repository.updateUserProfile(completedProfile)

                val defaultTargetGender = if (completedProfile.gender.uppercase() in listOf("GROOM", "MALE")) "BRIDE" else "GROOM"
                setGenderFilter(defaultTargetGender)
                observeNotifications(currentUid)
                observeIncomingRequests(currentUid)
                syncFcmToken(currentUid)
                syncInterestsAndMatchesFromCloud()

                _uiState.update {
                    it.copy(
                        userProfile = completedProfile,
                        isLoggedIn = true,
                        isCheckingProfile = false,
                        showProfileSetupFlow = false,
                        showOnboardingFlow = false,
                        showOtpVerificationStep = false,
                        isPhotoPrivacyShieldActive = completedProfile.isPhotoLocked,
                        authError = null,
                        authSuccessMsg = "Welcome to Gulmate, ${completedProfile.name}!"
                    )
                }

                // Immediately trigger fresh discovery for opposite gender
                fetchFirestoreDiscovery(isRefresh = true)

                showToast("🎉 Welcome to Gulmate! Your profile is live.")
                onComplete()
            } catch (e: Exception) {
                Log.e("MatrimonyViewModel", "Error in createAccountFromOnboarding", e)
                val msg = "Failed to create profile: ${e.localizedMessage ?: "Unknown error"}"
                _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = msg) }
                onError(msg)
                showToast("❌ $msg")
            }
        }
    }

    /**
     * Completes onboarding fast-track ("Skip Verification & Enter App") by first uploading all
     * selected local photos to Firebase Storage to obtain HTTPS download URLs, then committing
     * the HTTPS URLs to Firestore (`public_profiles/{uid}`, `users/{uid}`, `detailed_profiles/{uid}`)
     * and local Room cache. Never writes `content://` or `file://` URIs to Room or Firestore.
     */
    fun skipOrFastTrackOnboarding(
        onboardingState: com.example.ui.screens.onboarding.AccountCreationState,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val currentUid = currentAuthUid.ifBlank {
            try {
                FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
            } catch (_: Throwable) {
                ""
            }
        }

        if (currentUid.isBlank()) {
            val err = "Phone verification required. Please verify your mobile number first."
            onError(err)
            showToast("❌ $err")
            return
        }

        val safeBio = if (onboardingState.bio.trim().length >= 20) {
            onboardingState.bio.trim()
        } else if (onboardingState.bio.trim().isNotEmpty()) {
            onboardingState.bio.trim() + " • Looking for a compatible life partner with shared values."
        } else {
            "Looking for a compatible life partner with shared values."
        }

        val baseEntity = onboardingState.copy(
            bio = safeBio,
            isVerified = false,
            verificationStatus = "NOT_VERIFIED"
        ).toUserProfileEntity(currentUid)

        viewModelScope.launch {
            try {
                val slotPairs = listOf(
                    1 to onboardingState.photo1,
                    2 to onboardingState.photo2,
                    3 to onboardingState.photo3,
                    4 to onboardingState.photo4
                )
                val uploadingSlots = slotPairs
                    .filter { FirebaseStoragePhotoUploader.isLocalUriOrPath(it.second) }
                    .map { it.first }
                    .toSet()
                _uiState.update { it.copy(uploadingPhotoSlots = uploadingSlots, photoUploadError = null) }

                val uploadOutcome = photoUploader.uploadGallerySlots(
                    context = getApplication(),
                    uid = currentUid,
                    slotUris = slotPairs
                ).getOrElse { err ->
                    val errMsg = err.message ?: "Failed to upload photos to cloud storage. Please try again."
                    Log.e("MatrimonyViewModel", "Fast-track onboarding photo upload failed: $errMsg", err)
                    _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = errMsg) }
                    onError(errMsg)
                    showToast("❌ $errMsg")
                    return@launch
                }

                _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = null) }

                val uploadedGalleryUrls = uploadOutcome.uploadedUrls
                val mappedShielded = onboardingState.shieldedPhotoUrlsList
                    .map { rawUrl -> uploadOutcome.localToRemoteUrlMap[rawUrl] ?: rawUrl }
                    .filter { it in uploadedGalleryUrls }
                    .distinct()
                val effectiveIsLocked = if (mappedShielded.isNotEmpty()) true else onboardingState.isPhotoLocked

                val syncedProfile = baseEntity.copy(
                    id = 1,
                    authUserId = currentUid,
                    bio = safeBio,
                    photo1 = uploadedGalleryUrls.getOrNull(0).orEmpty(),
                    photo2 = uploadedGalleryUrls.getOrNull(1).orEmpty(),
                    photo3 = uploadedGalleryUrls.getOrNull(2).orEmpty(),
                    additionalPhotoUrls = if (uploadedGalleryUrls.size > 3) uploadedGalleryUrls.drop(3).joinToString(",") else "",
                    isPhotoLocked = effectiveIsLocked,
                    shieldedPhotoUrls = mappedShielded.joinToString(","),
                    isLoggedIn = true,
                    isProfileCompleted = true,
                    isVerified = false,
                    isPhotoVerified = false,
                    verificationReason = "NOT_VERIFIED"
                )

                val allPhotos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
                    syncedProfile.allGalleryPhotos,
                    isRemoteCandidate = true
                )

                val detailedOverride = com.example.data.firebase.model.DetailedProfileDocument(
                    uid = currentUid,
                    aboutMe = syncedProfile.bio,
                    familyValues = syncedProfile.familyValues,
                    familyType = syncedProfile.familyType,
                    familyStatus = "Moderate",
                    fatherOccupation = onboardingState.fatherOccupation,
                    motherOccupation = onboardingState.motherOccupation,
                    siblingsInfo = onboardingState.siblings,
                    ancestralOrigin = onboardingState.familyOrigin.ifBlank { syncedProfile.district.ifBlank { syncedProfile.city } },
                    college = "",
                    highestQualification = syncedProfile.education,
                    company = syncedProfile.company,
                    designation = syncedProfile.profession,
                    annualIncomeLakhs = com.example.data.firebase.firestore.ProfilePartitionMapper.parseAnnualIncomeToLakhs(syncedProfile.annualIncome),
                    diet = onboardingState.diet,
                    drinking = onboardingState.drinking,
                    smoking = onboardingState.smoking,
                    gotra = syncedProfile.gotra,
                    rashi = syncedProfile.rashi,
                    nakshatra = syncedProfile.nakshatra,
                    manglik = syncedProfile.manglik,
                    partnerAgeMin = syncedProfile.partnerAgeMin,
                    partnerAgeMax = syncedProfile.partnerAgeMax,
                    partnerHeightMinCm = 0,
                    partnerHeightMaxCm = 0,
                    partnerReligion = syncedProfile.partnerReligion,
                    partnerCommunity = syncedProfile.partnerCaste,
                    partnerEducation = "",
                    partnerCity = onboardingState.partnerLocation,
                    partnerDiet = onboardingState.diet,
                    hobbies = onboardingState.selectedHobbies.toList(),
                    interests = listOfNotNull(
                        syncedProfile.attireStyle.takeIf { it.isNotBlank() },
                        syncedProfile.dressingPreference.takeIf { it.isNotBlank() }
                    ),
                    photoUrls = allPhotos,
                    shieldedPhotoUrls = mappedShielded
                )

                val syncRes = withContext(Dispatchers.IO) {
                    try {
                        profileSyncManager.syncFullProfile(currentUid, syncedProfile, detailedOverride)
                    } catch (e: Exception) {
                        Log.e("MatrimonyViewModel", "Fast-track Firestore sync exception: ${e.message}", e)
                        com.example.data.firebase.firestore.FirestoreResult.Error(e)
                    }
                }
                if (syncRes is com.example.data.firebase.firestore.FirestoreResult.Error) {
                    val errMsg = syncRes.exception.message?.takeIf { it.isNotBlank() }
                        ?: "Could not save profile to cloud. Please check your internet connection and try again."
                    Log.e("MatrimonyViewModel", "skipOrFastTrackOnboarding Firestore sync failed: $errMsg", syncRes.exception)
                    _uiState.update {
                        it.copy(
                            uploadingPhotoSlots = emptySet(),
                            photoUploadError = errMsg,
                            profileSaveError = errMsg,
                            authError = errMsg,
                            showOnboardingFlow = true
                        )
                    }
                    onError(errMsg)
                    showToast("❌ $errMsg")
                    return@launch
                }

                try {
                    repository.updateUserProfile(syncedProfile)
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Local profile cache write warning: ${e.message}")
                }

                _uiState.update {
                    it.copy(
                        userProfile = syncedProfile,
                        isLoggedIn = true,
                        isCheckingProfile = false,
                        showProfileSetupFlow = false,
                        showOnboardingFlow = false,
                        showOtpVerificationStep = false,
                        isPhotoPrivacyShieldActive = syncedProfile.isPhotoLocked,
                        authError = null,
                        authSuccessMsg = "Welcome to Gulmate, ${syncedProfile.name}!"
                    )
                }

                val defaultTargetGender = if (syncedProfile.gender.uppercase() in listOf("GROOM", "MALE")) "BRIDE" else "GROOM"
                setGenderFilter(defaultTargetGender)
                observeNotifications(currentUid)
                observeIncomingRequests(currentUid)
                fetchFirestoreDiscovery(isRefresh = true)

                onComplete()
            } catch (e: Exception) {
                val msg = "Failed to complete profile setup: ${e.localizedMessage ?: "Unknown error"}"
                Log.e("MatrimonyViewModel", msg, e)
                _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = msg) }
                onError(msg)
                showToast("❌ $msg")
            }
        }
    }

    private suspend fun handleLoginSuccess(
        userId: String,
        emailOrPhone: String,
        pendingProfile: UserProfileEntity? = null
    ) {
        val canonicalUid = currentAuthUid.ifBlank { userId }
        if (canonicalUid.isBlank()) {
            _uiState.update {
                it.copy(
                    isAuthenticating = false,
                    authError = "Authentication failed. Could not verify Firebase User ID."
                )
            }
            return
        }

        if (pendingProfile != null) {
            val userToSave = pendingProfile.copy(
                id = 1,
                authUserId = canonicalUid,
                isLoggedIn = true,
                isProfileCompleted = true,
                isVerified = pendingProfile.isVerified
            )
            repository.updateUserProfile(userToSave)

            // Asynchronously sync partitioned profile to Cloud Firestore
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val syncRes = profileSyncManager.syncFullProfile(canonicalUid, userToSave)
                    if (syncRes is FirestoreResult.Error) {
                        Log.w("MatrimonyViewModel", "Firestore sign-up sync deferred: ${syncRes.exception.message}")
                    } else {
                        Log.d("MatrimonyViewModel", "Firestore sign-up sync succeeded for $canonicalUid")
                    }
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Firestore sign-up sync exception handled safely: ${e.message}")
                }
            }

            val defaultTargetGender = if (userToSave.gender.uppercase() in listOf("GROOM", "MALE")) "BRIDE" else "GROOM"
            setGenderFilter(defaultTargetGender)
            observeNotifications(canonicalUid)
            observeIncomingRequests(canonicalUid)
            syncFcmToken(canonicalUid)
            syncInterestsAndMatchesFromCloud()

            _uiState.update { 
                it.copy(
                    userProfile = userToSave,
                    isLoggedIn = true,
                    isAuthenticating = false,
                    showOtpVerificationStep = false,
                    authError = null,
                    showProfileSetupFlow = false,
                    showOnboardingFlow = false,
                    authSuccessMsg = "🎉 Welcome to Gulmate, ${userToSave.name}!"
                ) 
            }
            fetchFirestoreDiscovery(isRefresh = true)
            showToast("🎉 Welcome to Gulmate, ${userToSave.name}!")
        } else {
            // Restore existing profile from Cloud Firestore or Room cache
            var loadedProfile: UserProfileEntity? = null
            var hasCloudProfile = false
            try {
                val publicDoc = firestoreRepository.getPublicProfile(canonicalUid).getOrNull()
                val detailedDoc = firestoreRepository.getDetailedProfile(canonicalUid).getOrNull()
                val privateDoc = firestoreRepository.getPrivateDetails(canonicalUid).getOrNull()
                val userDoc = firestoreRepository.getCurrentUser(canonicalUid).getOrNull()

                if (detailedDoc != null || privateDoc != null || userDoc != null || publicDoc != null) {
                    hasCloudProfile = (userDoc?.profileCompleted == true) ||
                        (publicDoc != null && publicDoc.name.isNotBlank()) ||
                        (detailedDoc != null && detailedDoc.aboutMe.isNotBlank())

                    loadedProfile = ProfilePartitionMapper.toUserProfileEntity(
                        userDoc = userDoc ?: com.example.data.firebase.model.UserDocument(uid = canonicalUid),
                        detailedDoc = detailedDoc ?: com.example.data.firebase.model.DetailedProfileDocument(uid = canonicalUid),
                        privateDoc = privateDoc ?: com.example.data.firebase.model.PrivateDetailsDocument(uid = canonicalUid),
                        publicDoc = publicDoc
                    )
                }
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Firestore profile restore warning: ${e.message}")
            }

            // Check local Room database cached profile
            val localRoomProfile = repository.userProfile.firstOrNull()
            val hasLocalProfile = localRoomProfile != null &&
                localRoomProfile.authUserId == canonicalUid &&
                localRoomProfile.isProfileCompleted &&
                localRoomProfile.name.isNotBlank()

            if (!hasCloudProfile && !hasLocalProfile) {
                // New user or incomplete profile: Route directly to Onboarding with verified phone
                val effectivePhone = emailOrPhone.ifBlank { FirebaseAuth.getInstance().currentUser?.phoneNumber.orEmpty() }
                val cleanPhone = PhoneNumberValidator.extractClean10Digits(effectivePhone)
                val initialDraftProfile = UserProfileEntity(
                    id = 1,
                    authUserId = canonicalUid,
                    phone = cleanPhone,
                    email = if (effectivePhone.contains("@")) effectivePhone else "",
                    isLoggedIn = true,
                    isProfileCompleted = false,
                    isVerified = false
                )
                repository.updateUserProfile(initialDraftProfile)

                _uiState.update {
                    it.copy(
                        userProfile = initialDraftProfile,
                        pendingOtpEmailOrPhone = cleanPhone,
                        isLoggedIn = true,
                        isAuthenticating = false,
                        showOtpVerificationStep = false,
                        authError = null,
                        showProfileSetupFlow = false,
                        showOnboardingFlow = true,
                        authSuccessMsg = "Mobile number verified! Let's build your profile."
                    )
                }
                showToast("Mobile verified! Complete your profile to get started.")
                return
            }

            val baseProfile = when {
                loadedProfile != null && loadedProfile.isProfileCompleted -> loadedProfile
                hasLocalProfile -> localRoomProfile!!
                loadedProfile != null -> loadedProfile
                hasLocalProfile -> localRoomProfile!!
                else -> UserProfileEntity(authUserId = canonicalUid)
            }

            val mergedGallery = buildList {
                loadedProfile?.allGalleryPhotos?.forEach { if (it.isNotBlank() && !contains(it.trim())) add(it.trim()) }
                localRoomProfile?.takeIf { it.authUserId == canonicalUid }?.allGalleryPhotos?.forEach {
                    if (it.isNotBlank() && !contains(it.trim())) add(it.trim())
                }
            }

            val resolvedName = baseProfile.name.ifBlank { "Member" }

            val isComplete = baseProfile.isProfileCompleted &&
                baseProfile.name.isNotBlank() &&
                baseProfile.gender.isNotBlank()

            val loggedInProfile = baseProfile.copy(
                id = 1,
                name = resolvedName,
                email = if (emailOrPhone.contains("@")) emailOrPhone else baseProfile.email,
                phone = if (!emailOrPhone.contains("@")) emailOrPhone else baseProfile.phone,
                photo1 = mergedGallery.getOrNull(0) ?: baseProfile.photo1,
                photo2 = mergedGallery.getOrNull(1) ?: baseProfile.photo2,
                photo3 = mergedGallery.getOrNull(2) ?: baseProfile.photo3,
                additionalPhotoUrls = if (mergedGallery.size > 3) mergedGallery.drop(3).joinToString(",") else baseProfile.additionalPhotoUrls,
                authUserId = canonicalUid,
                isLoggedIn = true,
                isProfileCompleted = isComplete,
                isVerified = baseProfile.isVerified
            )

            repository.updateUserProfile(loggedInProfile)

            // Asynchronously sync account document to Cloud Firestore
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val syncRes = profileSyncManager.syncAccountMetadata(canonicalUid, loggedInProfile)
                    if (syncRes is FirestoreResult.Error) {
                        Log.w("MatrimonyViewModel", "Firestore login account sync deferred: ${syncRes.exception.message}")
                    } else {
                        Log.d("MatrimonyViewModel", "Firestore login account sync succeeded for $canonicalUid")
                    }
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Firestore login sync exception handled safely: ${e.message}")
                }
            }

            val defaultTargetGender = if (loggedInProfile.gender.uppercase() in listOf("GROOM", "MALE")) "BRIDE" else "GROOM"
            setGenderFilter(defaultTargetGender)
            observeNotifications(canonicalUid)
            observeIncomingRequests(canonicalUid)
            syncFcmToken(canonicalUid)
            syncInterestsAndMatchesFromCloud()

            _uiState.update { 
                it.copy(
                    userProfile = loggedInProfile,
                    pendingOtpEmailOrPhone = emailOrPhone,
                    isLoggedIn = true,
                    isAuthenticating = false,
                    showOtpVerificationStep = false,
                    authError = null,
                    showProfileSetupFlow = false,
                    showOnboardingFlow = !isComplete,
                    authSuccessMsg = "✅ Welcome Back, $resolvedName!"
                ) 
            }
            fetchFirestoreDiscovery(isRefresh = true)
            showToast("✅ Welcome back to Gulmate, $resolvedName!")
        }
    }

    /**
     * Complete First-Time Profile Setup Flow
     */
    fun completeProfileSetup(
        fullName: String,
        gender: String,
        dob: String,
        age: Int,
        city: String,
        religion: String,
        education: String,
        profession: String,
        maritalStatus: String,
        shortBio: String,
        photoInput: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, profileSaveError = null, authError = null, photoUploadError = null) }
            try {
                val current = _uiState.value.userProfile ?: UserProfileEntity()
                val safeUserId = currentAuthUid.ifBlank { current.authUserId }
                if (safeUserId.isBlank()) {
                    _uiState.update { it.copy(isSavingProfile = false, profileSaveError = "Authentication required. Please verify your mobile number.") }
                    return@launch
                }

                val trimmedPhoto = photoInput.trim()
                val resolvedPhotoUrl = if (trimmedPhoto.isNotBlank()) {
                    if (FirebaseStoragePhotoUploader.isLocalUriOrPath(trimmedPhoto)) {
                        _uiState.update { it.copy(uploadingPhotoSlots = setOf(1)) }
                    }
                    photoUploader.uploadPhoto(
                        context = getApplication(),
                        uid = safeUserId,
                        uriOrUrl = trimmedPhoto,
                        slotIndex = 1,
                        folder = FirebaseStoragePhotoUploader.FOLDER_PHOTOS
                    ).getOrElse { err ->
                        val errMsg = err.message ?: "Failed to upload photo to cloud storage."
                        Log.e("MatrimonyViewModel", "completeProfileSetup photo upload failed: $errMsg", err)
                        _uiState.update {
                            it.copy(
                                isSavingProfile = false,
                                uploadingPhotoSlots = emptySet(),
                                profileSaveError = errMsg,
                                photoUploadError = errMsg
                            )
                        }
                        showToast("❌ $errMsg")
                        return@launch
                    }
                } else {
                    ""
                }
                _uiState.update { it.copy(uploadingPhotoSlots = emptySet()) }

                val updated = current.copy(
                    name = fullName,
                    gender = gender,
                    dateOfBirth = dob,
                    age = age,
                    city = city,
                    religion = religion,
                    education = education,
                    profession = profession,
                    maritalStatus = maritalStatus,
                    bio = shortBio,
                    photo1 = resolvedPhotoUrl,
                    authUserId = safeUserId,
                    isProfileCompleted = true,
                    isLoggedIn = true,
                    isVerified = current.isVerified
                )

                repository.updateUserProfile(updated)
                withContext(Dispatchers.IO) {
                    try {
                        profileSyncManager.syncFullProfile(safeUserId, updated)
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Firestore setup sync deferred: ${e.message}")
                    }
                }
                val defaultTargetGender = if (updated.gender == "GROOM") "BRIDE" else "GROOM"
                setGenderFilter(defaultTargetGender)

                _uiState.update {
                    it.copy(
                        userProfile = updated,
                        isLoggedIn = true,
                        showProfileSetupFlow = false,
                        isSavingProfile = false,
                        profileSaveError = null,
                        photoUploadError = null,
                        authError = null,
                        authSuccessMsg = "✅ Profile Saved Successfully!"
                    )
                }
                showToast("🎉 Welcome to Gulmate, ${updated.name}!")
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSavingProfile = false,
                        uploadingPhotoSlots = emptySet(),
                        profileSaveError = "Error: ${e.localizedMessage ?: "Failed to save profile"}"
                    )
                }
                showToast("❌ Error: ${e.localizedMessage ?: "Failed to save profile"}")
            }
        }
    }

    fun verifyAndSaveUserPhotos(
        photo1: String,
        photo2: String,
        photo3: String,
        selfiePhoto: String
    ) {
        viewModelScope.launch {
            val current = _uiState.value.userProfile ?: UserProfileEntity()
            val authUid = currentAuthUid.ifBlank { current.authUserId }.trim()
            val app = getApplication<Application>()

            val slotInputs = listOf(1 to photo1.trim(), 2 to photo2.trim(), 3 to photo3.trim())
            val localGallerySlots = slotInputs
                .filter { FirebaseStoragePhotoUploader.isLocalUriOrPath(it.second) }
                .map { it.first }
                .toMutableSet()
            if (FirebaseStoragePhotoUploader.isLocalUriOrPath(selfiePhoto.trim())) {
                localGallerySlots.add(4)
            }
            _uiState.update { it.copy(uploadingPhotoSlots = localGallerySlots, photoUploadError = null) }

            val hasAnyLocalUpload = localGallerySlots.isNotEmpty()
            if (hasAnyLocalUpload && authUid.isBlank()) {
                val errMsg = "Please sign in with your verified mobile number before uploading photos."
                _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = errMsg) }
                showToast("❌ $errMsg")
                return@launch
            }

            // 1. Upload all local URIs to Firebase Storage BEFORE touching Room or Firestore
            val resolvedSlotsMap = mutableMapOf<Int, String>()
            val localToRemoteUrlMap = mutableMapOf<String, String>()
            for ((slot, raw) in slotInputs) {
                if (raw.isBlank()) {
                    resolvedSlotsMap[slot] = ""
                    continue
                }
                val resolved = if (FirebaseStoragePhotoUploader.isLocalUriOrPath(raw)) {
                    photoUploader.uploadPhoto(
                        context = app,
                        uid = authUid,
                        uriOrUrl = raw,
                        slotIndex = slot,
                        folder = FirebaseStoragePhotoUploader.FOLDER_PHOTOS
                    ).getOrElse { err ->
                        val errMsg = err.message ?: "Failed to upload photo $slot to cloud storage."
                        Log.e("MatrimonyViewModel", "verifyAndSaveUserPhotos slot $slot upload failed: $errMsg", err)
                        _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = errMsg) }
                        showToast("❌ $errMsg")
                        return@launch
                    }
                } else {
                    raw
                }
                resolvedSlotsMap[slot] = resolved
                if (resolved != raw) localToRemoteUrlMap[raw] = resolved
            }

            val trimmedSelfie = selfiePhoto.trim()
            val resolvedSelfie = if (FirebaseStoragePhotoUploader.isLocalUriOrPath(trimmedSelfie)) {
                photoUploader.uploadPhoto(
                    context = app,
                    uid = authUid,
                    uriOrUrl = trimmedSelfie,
                    slotIndex = 4,
                    folder = FirebaseStoragePhotoUploader.FOLDER_VERIFICATION
                ).getOrElse { err ->
                    val errMsg = err.message ?: "Failed to upload verification selfie to cloud storage."
                    Log.e("MatrimonyViewModel", "verifyAndSaveUserPhotos selfie upload failed: $errMsg", err)
                    _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = errMsg) }
                    showToast("❌ $errMsg")
                    return@launch
                }
            } else {
                trimmedSelfie
            }
            _uiState.update { it.copy(uploadingPhotoSlots = emptySet(), photoUploadError = null) }

            // 2. Clean up removed cloud photos in Firebase Storage
            val oldSlots = listOf(1 to current.photo1.trim(), 2 to current.photo2.trim(), 3 to current.photo3.trim())
            val resolvedP1 = resolvedSlotsMap[1].orEmpty()
            val resolvedP2 = resolvedSlotsMap[2].orEmpty()
            val resolvedP3 = resolvedSlotsMap[3].orEmpty()
            val newGalleryCore = listOf(resolvedP1, resolvedP2, resolvedP3).filter { it.isNotBlank() }

            if (authUid.isNotBlank()) {
                for ((_, oldUrl) in oldSlots) {
                    if (oldUrl.isNotBlank() && FirebaseStoragePhotoUploader.isRemoteHttpUrl(oldUrl) && oldUrl !in newGalleryCore) {
                        storageRepository.deletePhoto(authUid, oldUrl)
                    }
                }
                if (current.selfiePhoto.isNotBlank() && resolvedSelfie.isBlank() &&
                    FirebaseStoragePhotoUploader.isRemoteHttpUrl(current.selfiePhoto)
                ) {
                    storageRepository.deletePhoto(authUid, current.selfiePhoto)
                }
            }

            val galleryList = buildList {
                listOf(resolvedP1, resolvedP2, resolvedP3).forEach { if (it.isNotBlank() && !contains(it)) add(it) }
                current.additionalPhotoUrls.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach {
                    if (!contains(it)) add(it)
                }
            }

            // Remap any previously shielded URLs if a slot photo was replaced
            val remappedShielded = current.shieldedPhotoUrlsList.mapNotNull { shielded ->
                val trimmed = shielded.trim()
                when {
                    trimmed in galleryList -> trimmed
                    localToRemoteUrlMap.containsKey(trimmed) -> localToRemoteUrlMap[trimmed]
                    trimmed == current.photo1.trim() && resolvedP1.isNotBlank() -> resolvedP1
                    trimmed == current.photo2.trim() && resolvedP2.isNotBlank() -> resolvedP2
                    trimmed == current.photo3.trim() && resolvedP3.isNotBlank() -> resolvedP3
                    else -> null
                }
            }.filter { it in galleryList }.distinct()

            val verificationOutcome = if (resolvedSelfie.isNotBlank()) {
                val repoResult = com.example.data.repository.DefaultSelfieVerificationRepository(app).verifySelfieWithGemini(
                    selfieBytes = resolvedSelfie.let { src ->
                        runCatching {
                            when {
                                src.startsWith("http://") || src.startsWith("https://") -> null
                                src.startsWith("content://") -> app.contentResolver.openInputStream(android.net.Uri.parse(src))?.use { it.readBytes() }
                                src.startsWith("file://") -> android.net.Uri.parse(src).path?.let { File(it) }?.takeIf { it.exists() }?.readBytes()
                                src.startsWith("/") -> File(src).takeIf { it.exists() }?.readBytes()
                                else -> null
                            }
                        }.getOrNull()
                    } ?: run {
                        // Download uploaded selfie bytes for Gemini Vision comparison
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val conn = (java.net.URL(resolvedSelfie).openConnection() as java.net.HttpURLConnection).apply {
                                    connectTimeout = 10_000
                                    readTimeout = 10_000
                                }
                                if (conn.responseCode == java.net.HttpURLConnection.HTTP_OK) {
                                    conn.inputStream.use { it.readBytes() }
                                } else ByteArray(0)
                            }.getOrDefault(ByteArray(0))
                        }
                    },
                    profileImageUrl = galleryList.firstOrNull().orEmpty(),
                    referencePhotoUrls = galleryList,
                    userId = authUid
                )
                com.example.data.algorithm.AiPhotoVerificationResult(
                    isVerified = repoResult.isVerified,
                    matchScore = repoResult.confidence,
                    statusTitle = when {
                        repoResult.isVerified -> "Genuine Verified Profile"
                        repoResult.isServiceUnavailable -> "Verification Service Unavailable"
                        else -> "Not Verified"
                    },
                    detailedReport = repoResult.reason
                )
            } else {
                com.example.data.algorithm.AiPhotoVerificationResult(
                    isVerified = false,
                    matchScore = 0,
                    statusTitle = "Unverified Profile",
                    detailedReport = "Live selfie verification is required."
                )
            }

            val updated = current.copy(
                authUserId = authUid.ifBlank { current.authUserId },
                photo1 = galleryList.getOrNull(0).orEmpty(),
                photo2 = galleryList.getOrNull(1).orEmpty(),
                photo3 = galleryList.getOrNull(2).orEmpty(),
                additionalPhotoUrls = if (galleryList.size > 3) galleryList.drop(3).joinToString(",") else "",
                selfiePhoto = resolvedSelfie,
                shieldedPhotoUrls = remappedShielded.joinToString(","),
                isPhotoLocked = if (remappedShielded.isNotEmpty()) true else current.isPhotoLocked,
                isVerified = verificationOutcome.isVerified,
                isPhotoVerified = verificationOutcome.isVerified,
                photoMatchScore = verificationOutcome.matchScore,
                verificationReason = verificationOutcome.detailedReport
            )

            repository.updateUserProfile(updated)
            _uiState.update {
                it.copy(
                    userProfile = updated,
                    isPhotoPrivacyShieldActive = updated.isPhotoLocked
                )
            }

            if (authUid.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        profileSyncManager.syncPublicProfileEdit(authUid, updated, replacePhotos = true)
                        profileSyncManager.syncDetailedProfileEdit(authUid, updated, replacePhotos = true)
                        profileSyncManager.syncAccountMetadata(authUid, updated)
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Firestore verification sync warning: ${e.message}")
                    }
                }
            }

            if (verificationOutcome.isVerified) {
                showToast("✅ AI Photo Verification Success! Selfie matched reference profile photo(s) (${verificationOutcome.matchScore}% match score).")
            } else if (resolvedSelfie.isNotBlank() && verificationOutcome.statusTitle == "Verification Service Unavailable") {
                showToast("⚠️ ${verificationOutcome.detailedReport}")
            } else if (resolvedSelfie.isNotBlank()) {
                showToast("❌ Verification Failed: ${verificationOutcome.statusTitle}")
            } else {
                showToast("✅ Profile photos uploaded and saved.")
            }
        }
    }

    /**
     * Updates user verification status locally and in Firestore, repairing any missing local photo references.
     */
    fun markUserVerified(
        isVerified: Boolean,
        confidence: Int = 95,
        reason: String = "",
        repairedPrimaryPhotoUrl: String = "",
        resolvedPhotoUrls: List<String> = emptyList(),
        selfieStorageUrl: String = ""
    ) {
        viewModelScope.launch {
            val current = _uiState.value.userProfile ?: return@launch
            val updated = resolveMarkUserVerifiedProfile(
                current = current,
                isVerified = isVerified,
                confidence = confidence,
                reason = reason,
                repairedPrimaryPhotoUrl = repairedPrimaryPhotoUrl,
                resolvedPhotoUrls = resolvedPhotoUrls,
                selfieStorageUrl = selfieStorageUrl
            )
            repository.updateUserProfile(updated)
            _uiState.update { it.copy(userProfile = updated) }
            val authUid = currentAuthUid.ifBlank { updated.authUserId }
            if (authUid.isNotBlank() && !authUid.startsWith("USER_MY_PROFILE")) {
                launch(Dispatchers.IO) {
                    try {
                        profileSyncManager.syncPublicProfileEdit(authUid, updated)
                        profileSyncManager.syncAccountMetadata(authUid, updated)
                    } catch (_: Exception) {}
                }
            }
            if (isVerified) {
                showToast("🎉 Profile Verified! Blue Tick badge unlocked.")
            }
        }
    }

    private val photoUploadJobs = java.util.concurrent.ConcurrentHashMap<Int, kotlinx.coroutines.Job>()

    /**
     * Immediately uploads a single picked photo URI (`content://` or `file://`) to Firebase Storage,
     * showing uploading indicator on [slot] and updating Firestore (`public_profiles`, `users`,
     * `detailed_profiles`) and Room strictly with the returned `https://` download URL.
     */
    suspend fun uploadSinglePhotoToCloud(
        slot: Int,
        uri: android.net.Uri,
        persistImmediately: Boolean = true
    ): Result<String> {
        val current = _uiState.value.userProfile ?: UserProfileEntity()
        val authUid = currentAuthUid.ifBlank { current.authUserId }.trim()
        _uiState.update { it.copy(uploadingPhotoSlots = it.uploadingPhotoSlots + slot, photoUploadError = null) }

        return try {
            val uploadRes = photoUploader.uploadPhoto(
                context = getApplication(),
                uid = authUid,
                uriOrUrl = uri.toString(),
                slotIndex = slot,
                folder = FirebaseStoragePhotoUploader.FOLDER_PHOTOS
            )

            val downloadUrl = uploadRes.getOrElse { err ->
                val errMsg = err.message ?: "Failed to upload photo to cloud storage."
                Log.e("MatrimonyViewModel", "uploadSinglePhotoToCloud failed for slot $slot: $errMsg", err)
                _uiState.update {
                    it.copy(
                        uploadingPhotoSlots = it.uploadingPhotoSlots - slot,
                        photoUploadError = errMsg
                    )
                }
                showToast("❌ $errMsg")
                return Result.failure(err)
            }

            if (persistImmediately && authUid.isNotBlank()) {
                val existingGallery = current.allGalleryPhotos
                val oldGallery = existingGallery.toMutableList()
                val oldSlotUrl = when (slot) {
                    1 -> current.photo1.trim()
                    2 -> current.photo2.trim()
                    3 -> current.photo3.trim()
                    else -> existingGallery.getOrNull(slot - 1).orEmpty().trim()
                }
                while (oldGallery.size < slot) oldGallery.add("")
                oldGallery[slot - 1] = downloadUrl
                val cleanedGallery = oldGallery.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                val updatedShielded = resolveUpdatedShieldedUrlsOnUpload(
                    current = current,
                    isGlobalPrivacyShieldActive = _uiState.value.isPhotoPrivacyShieldActive,
                    oldSlotUrl = oldSlotUrl,
                    downloadUrl = downloadUrl,
                    cleanedGallery = cleanedGallery
                )

                val updatedProfile = current.copy(
                    authUserId = authUid,
                    photo1 = cleanedGallery.getOrNull(0).orEmpty(),
                    photo2 = cleanedGallery.getOrNull(1).orEmpty(),
                    photo3 = cleanedGallery.getOrNull(2).orEmpty(),
                    additionalPhotoUrls = if (cleanedGallery.size > 3) cleanedGallery.drop(3).joinToString(",") else "",
                    shieldedPhotoUrls = updatedShielded.joinToString(","),
                    isPhotoLocked = if (updatedShielded.isNotEmpty()) true else current.isPhotoLocked
                )
                repository.updateUserProfile(updatedProfile)
                _uiState.update {
                    it.copy(
                        userProfile = updatedProfile,
                        isPhotoPrivacyShieldActive = updatedProfile.isPhotoLocked
                    )
                }
                withContext(Dispatchers.IO) {
                    profileSyncManager.syncPublicProfileEdit(authUid, updatedProfile, replacePhotos = true)
                    profileSyncManager.syncDetailedProfileEdit(authUid, updatedProfile, replacePhotos = true)
                    profileSyncManager.syncAccountMetadata(authUid, updatedProfile)
                }
                if (oldSlotUrl.isNotBlank() && oldSlotUrl != downloadUrl && FirebaseStoragePhotoUploader.isRemoteHttpUrl(oldSlotUrl)) {
                    try {
                        storageRepository.deletePhoto(authUid, oldSlotUrl)
                    } catch (_: Throwable) {}
                }
            }

            _uiState.update { it.copy(uploadingPhotoSlots = it.uploadingPhotoSlots - slot, photoUploadError = null) }
            Result.success(downloadUrl)
        } catch (e: Exception) {
            val errMsg = e.message ?: "Photo upload failed. Please try again."
            _uiState.update { it.copy(uploadingPhotoSlots = it.uploadingPhotoSlots - slot, photoUploadError = errMsg) }
            showToast("❌ $errMsg")
            Result.failure(e)
        }
    }

    fun uploadProfilePhoto(slot: Int, uri: android.net.Uri) {
        val existing = photoUploadJobs[slot]
        if (existing != null && existing.isActive) {
            showToast("Upload in progress for this photo slot.")
            return
        }

        val job = viewModelScope.launch {
            try {
                val res = uploadSinglePhotoToCloud(slot = slot, uri = uri, persistImmediately = true)
                if (res.isSuccess) {
                    showToast("✅ Photo uploaded successfully.")
                }
            } finally {
                photoUploadJobs.remove(slot)
            }
        }
        photoUploadJobs[slot] = job
    }

    fun deleteProfilePhoto(slot: Int, targetPhotoUrl: String = "") {
        val current = _uiState.value.userProfile ?: UserProfileEntity()
        val isDeletingSelfieOnly = slot == 4 && targetPhotoUrl.isBlank() &&
            current.selfiePhoto.isNotBlank() &&
            current.additionalPhotoUrls.isBlank()
        if (!isDeletingSelfieOnly && current.allGalleryPhotos.size <= 2) {
            showToast("Minimum 2 profile photos are required.")
            return
        }

        val existing = photoUploadJobs[slot]
        if (existing != null && existing.isActive) {
            existing.cancel()
            photoUploadJobs.remove(slot)
        }

        viewModelScope.launch {
            val latest = _uiState.value.userProfile ?: UserProfileEntity()
            if (!isDeletingSelfieOnly && latest.allGalleryPhotos.size <= 2) {
                showToast("Minimum 2 profile photos are required.")
                return@launch
            }
            val result = photoSyncManager.deleteAndSyncPhoto(slot, latest, targetPhotoUrl = targetPhotoUrl)
            when (result) {
                is FirebaseStorageResult.Success -> {
                    repository.updateUserProfile(result.data)
                    _uiState.update { it.copy(userProfile = result.data, isPhotoPrivacyShieldActive = result.data.isPhotoLocked) }
                    showToast("Photo removed.")
                }
                is FirebaseStorageResult.Error -> {
                    if (currentAuthUid.isBlank()) {
                        val remaining = latest.allGalleryPhotos.filterNot { url ->
                            if (targetPhotoUrl.isNotBlank()) url.trim() == targetPhotoUrl.trim() else url == latest.allGalleryPhotos.getOrNull(slot - 1)
                        }
                        val remainingShielded = latest.shieldedPhotoUrlsList.filter { it in remaining }
                        val localUpdated = if (isDeletingSelfieOnly) {
                            latest.copy(selfiePhoto = "")
                        } else {
                            latest.copy(
                                photo1 = remaining.getOrNull(0).orEmpty(),
                                photo2 = remaining.getOrNull(1).orEmpty(),
                                photo3 = remaining.getOrNull(2).orEmpty(),
                                additionalPhotoUrls = if (remaining.size > 3) remaining.drop(3).joinToString(",") else "",
                                shieldedPhotoUrls = remainingShielded.joinToString(","),
                                isPhotoLocked = if (remainingShielded.isEmpty()) false else latest.isPhotoLocked
                            )
                        }
                        repository.updateUserProfile(localUpdated)
                        _uiState.update { it.copy(userProfile = localUpdated, isPhotoPrivacyShieldActive = localUpdated.isPhotoLocked) }
                        showToast("Photo removed.")
                    } else {
                        showToast("❌ ${result.userFriendlyMessage}")
                    }
                }
            }
        }
    }

    fun deleteGalleryPhotoByUrl(photoUrl: String) {
        val current = _uiState.value.userProfile ?: return
        val trimmed = photoUrl.trim()
        if (trimmed.isBlank()) return
        if (current.allGalleryPhotos.size <= 2) {
            showToast("Minimum 2 profile photos are required.")
            return
        }
        val slot = when (trimmed) {
            current.photo1.trim() -> 1
            current.photo2.trim() -> 2
            current.photo3.trim() -> 3
            else -> 4
        }
        deleteProfilePhoto(slot = slot, targetPhotoUrl = trimmed)
    }

    fun logout() {
        viewModelScope.launch {
            photoUploadJobs.values.forEach { it.cancel() }
            photoUploadJobs.clear()
            val uidBeforeLogout = currentAuthUid.trim()
            if (uidBeforeLogout.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    SafeFcmManager.clearTokenFromUserDocument(uidBeforeLogout)
                }
            }
            CrashlyticsManager.clearUserId()
            CrashlyticsManager.log("User logged out")
            try {
                firebasePhoneAuthService.signOut()
            } catch (_: Exception) {}
            try {
                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
            } catch (_: Exception) {}
            lastObservedUid = null
            closeActiveChat()
            stopObservingNotifications()
            stopObservingRequests()
            try {
                repository.clearUserProfile()
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Clear user profile error: ${e.message}")
            }
            try {
                repository.clearAllProfiles()
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Clear all profiles error: ${e.message}")
            }
            _uiState.update {
                it.copy(
                    userProfile = null,
                    isLoggedIn = false,
                    allProfiles = emptyList(),
                    filteredProfiles = emptyList(),
                    paginatedProfiles = emptyList(),
                    shortlistedProfiles = emptyList(),
                    sentInterests = emptyList(),
                    receivedInterests = emptyList(),
                    acceptedMatches = emptyList(),
                    recentConversations = emptyList(),
                    notifications = emptyList(),
                    unreadNotificationsCount = 0,
                    selectedProfile = null,
                    showOnboardingFlow = false,
                    showProfileSetupFlow = false,
                    showOtpVerificationStep = false,
                    pendingOtpEmailOrPhone = "",
                    pendingOtpRequestId = "",
                    authError = null,
                    authSuccessMsg = null,
                    searchQuery = "",
                    religionFilter = "ALL",
                    religionFilterMode = ReligionFilterMode.MY_RELIGION,
                    distanceFilterKm = null,
                    selectedMaritalStatuses = emptySet(),
                    casteFilter = "ALL",
                    cityFilter = "ALL",
                    educationFilter = "ALL",
                    professionFilter = "ALL",
                    ageMinFilter = 18,
                    ageMaxFilter = 60,
                    isVerifiedOnlyFilter = false,
                    maritalStatusFilter = "ALL",
                    activeFilterCount = 0,
                    isAiMatchActive = false,
                    aiMatchSummaries = emptyMap(),
                    candidateDistancesKm = emptyMap()
                )
            }
            showToast("Logged out successfully.")
        }
    }

    fun toggleAiMatchMode() {
        _uiState.update { state ->
            val nextAiActive = !state.isAiMatchActive
            val criteria = state.toMatchFilterCriteria()
            val outcome = computeMatchFeed(
                all = state.allProfiles,
                currentUser = state.userProfile,
                gender = state.genderFilter,
                query = state.searchQuery,
                criteria = criteria,
                blockedIds = state.blockedProfileIds,
                isAiMatchActive = nextAiActive
            )
            val paginated = outcome.profiles.take(1 * state.pageSize)
            val hasMore = state.pageSize < outcome.profiles.size
            state.copy(
                isAiMatchActive = nextAiActive,
                aiMatchSummaries = outcome.aiSummaries,
                candidateDistancesKm = outcome.distances,
                currentPage = 1,
                filteredProfiles = outcome.profiles,
                paginatedProfiles = paginated,
                hasMorePages = hasMore
            )
        }
        val active = _uiState.value.isAiMatchActive
        if (active) {
            showToast("AI Match active: sorted by compatibility with your profile.")
        }
    }

    fun recalculateAlgorithm() {
        viewModelScope.launch {
            if (!_uiState.value.isAiMatchActive) {
                toggleAiMatchMode()
            } else {
                showToast("Recalculated AI Compatibility & Match Scores!")
            }
        }
    }

    fun toggleDarkMode() {
        _uiState.update { it.copy(isDarkMode = !it.isDarkMode) }
    }

    fun setDiscoveryViewMode(mode: String) {
        _uiState.update { it.copy(discoveryViewMode = mode) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { state ->
            val criteria = state.toMatchFilterCriteria()
            val outcome = computeMatchFeed(
                all = state.allProfiles,
                currentUser = state.userProfile,
                gender = state.genderFilter,
                query = query,
                criteria = criteria,
                blockedIds = state.blockedProfileIds,
                isAiMatchActive = state.isAiMatchActive
            )
            val paginated = outcome.profiles.take(1 * state.pageSize)
            val hasMore = state.pageSize < outcome.profiles.size
            state.copy(
                searchQuery = query,
                currentPage = 1,
                filteredProfiles = outcome.profiles,
                paginatedProfiles = paginated,
                aiMatchSummaries = outcome.aiSummaries,
                candidateDistancesKm = outcome.distances,
                hasMorePages = hasMore
            )
        }
    }

    fun setGenderFilter(gender: String) {
        val currentUser = _uiState.value.userProfile
        val userGender = currentUser?.gender.orEmpty()
        val enforcedOpposite = if (getNormalizedGenderCategory(userGender) == "GROOM") "BRIDE" else "GROOM"
        val effectiveGender = if (userGender.isNotBlank()) enforcedOpposite else gender

        _uiState.update { state ->
            val criteria = state.toMatchFilterCriteria()
            val outcome = computeMatchFeed(
                all = state.allProfiles,
                currentUser = state.userProfile,
                gender = effectiveGender,
                query = state.searchQuery,
                criteria = criteria,
                blockedIds = state.blockedProfileIds,
                isAiMatchActive = state.isAiMatchActive
            )
            val paginated = outcome.profiles.take(1 * state.pageSize)
            val hasMore = state.pageSize < outcome.profiles.size
            state.copy(
                genderFilter = effectiveGender,
                currentPage = 1,
                filteredProfiles = outcome.profiles,
                paginatedProfiles = paginated,
                aiMatchSummaries = outcome.aiSummaries,
                candidateDistancesKm = outcome.distances,
                hasMorePages = hasMore
            )
        }
        fetchFirestoreDiscovery(isRefresh = true)
    }

    fun applyMatchFilters(criteria: MatchFilterCriteria) {
        val currentUser = _uiState.value.userProfile
        val userGender = currentUser?.gender.orEmpty()
        val enforcedOpposite = if (getNormalizedGenderCategory(userGender) == "GROOM") "BRIDE" else "GROOM"

        _uiState.update { state ->
            val effectiveGender = if (userGender.isNotBlank()) enforcedOpposite else state.genderFilter
            val outcome = computeMatchFeed(
                all = state.allProfiles,
                currentUser = state.userProfile,
                gender = effectiveGender,
                query = state.searchQuery,
                criteria = criteria,
                blockedIds = state.blockedProfileIds,
                isAiMatchActive = state.isAiMatchActive
            )
            val displayReligion = when (criteria.religionMode) {
                ReligionFilterMode.MY_RELIGION -> currentUser?.religion?.trim().orEmpty().ifBlank { "ALL" }
                ReligionFilterMode.ALL_RELIGIONS -> "ALL"
                ReligionFilterMode.SPECIFIC -> criteria.specificReligion.ifBlank { "ALL" }
            }
            val displayMarital = if (criteria.maritalStatuses.isEmpty()) {
                "ALL"
            } else {
                criteria.maritalStatuses.joinToString(",")
            }
            val paginated = outcome.profiles.take(1 * state.pageSize)
            val hasMore = state.pageSize < outcome.profiles.size
            state.copy(
                genderFilter = effectiveGender,
                religionFilter = displayReligion,
                religionFilterMode = criteria.religionMode,
                distanceFilterKm = criteria.distanceKm,
                selectedMaritalStatuses = criteria.maritalStatuses,
                casteFilter = criteria.caste,
                cityFilter = criteria.city,
                educationFilter = criteria.education,
                professionFilter = criteria.profession,
                ageMinFilter = criteria.minAge,
                ageMaxFilter = criteria.maxAge,
                isVerifiedOnlyFilter = criteria.isVerifiedOnly,
                maritalStatusFilter = displayMarital,
                activeFilterCount = criteria.activeFilterCount(),
                aiMatchSummaries = outcome.aiSummaries,
                candidateDistancesKm = outcome.distances,
                currentPage = 1,
                filteredProfiles = outcome.profiles,
                paginatedProfiles = paginated,
                hasMorePages = hasMore,
                showFilterDialog = false
            )
        }
        fetchFirestoreDiscovery(isRefresh = true)
    }

    fun applyDetailedFilters(
        gender: String = _uiState.value.genderFilter,
        religion: String = _uiState.value.religionFilter,
        caste: String = _uiState.value.casteFilter,
        city: String = _uiState.value.cityFilter,
        education: String = _uiState.value.educationFilter,
        profession: String = _uiState.value.professionFilter,
        minAge: Int = _uiState.value.ageMinFilter,
        maxAge: Int = _uiState.value.ageMaxFilter,
        isVerifiedOnly: Boolean = _uiState.value.isVerifiedOnlyFilter,
        maritalStatus: String = _uiState.value.maritalStatusFilter
    ) {
        val currentState = _uiState.value
        val userRelNorm = normalizeReligion(currentState.userProfile?.religion.orEmpty())
        val resolvedMode = when {
            religion.equals("ALL", ignoreCase = true) -> ReligionFilterMode.ALL_RELIGIONS
            religion.isBlank() || (userRelNorm.isNotBlank() && normalizeReligion(religion) == userRelNorm) -> ReligionFilterMode.MY_RELIGION
            else -> ReligionFilterMode.SPECIFIC
        }
        val resolvedMarital = if (maritalStatus.equals("ALL", ignoreCase = true) || maritalStatus.isBlank()) {
            emptySet()
        } else {
            maritalStatus.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        }
        applyMatchFilters(
            MatchFilterCriteria(
                religionMode = resolvedMode,
                specificReligion = if (resolvedMode == ReligionFilterMode.SPECIFIC) religion else "",
                distanceKm = currentState.distanceFilterKm,
                maritalStatuses = resolvedMarital,
                minAge = minAge,
                maxAge = maxAge,
                profession = profession,
                city = city,
                caste = caste,
                education = education,
                isVerifiedOnly = isVerifiedOnly
            )
        )
    }

    fun loadNextPage() {
        _uiState.update { state ->
            val nextPg = state.currentPage + 1
            val paginated = state.filteredProfiles.take(nextPg * state.pageSize)
            val hasMore = (nextPg * state.pageSize) < state.filteredProfiles.size
            state.copy(
                currentPage = nextPg,
                paginatedProfiles = paginated,
                hasMorePages = hasMore
            )
        }
        fetchFirestoreDiscovery(isRefresh = false)
    }

    fun resetFilters() {
        _uiState.update { state ->
            val userGender = state.userProfile?.gender.orEmpty()
            val targetDefaultGender = if (getNormalizedGenderCategory(userGender) == "GROOM") "BRIDE" else "GROOM"
            val defaultCriteria = MatchFilterCriteria()
            val outcome = computeMatchFeed(
                all = state.allProfiles,
                currentUser = state.userProfile,
                gender = targetDefaultGender,
                query = "",
                criteria = defaultCriteria,
                blockedIds = state.blockedProfileIds,
                isAiMatchActive = state.isAiMatchActive
            )
            val defaultReligionDisplay = state.userProfile?.religion?.trim().orEmpty().ifBlank { "ALL" }
            val paginated = outcome.profiles.take(1 * state.pageSize)
            val hasMore = state.pageSize < outcome.profiles.size
            state.copy(
                searchQuery = "",
                genderFilter = targetDefaultGender,
                religionFilter = defaultReligionDisplay,
                religionFilterMode = ReligionFilterMode.MY_RELIGION,
                distanceFilterKm = null,
                selectedMaritalStatuses = emptySet(),
                casteFilter = "ALL",
                cityFilter = "ALL",
                educationFilter = "ALL",
                professionFilter = "ALL",
                ageMinFilter = MatchFilterCriteria.DEFAULT_MIN_AGE,
                ageMaxFilter = MatchFilterCriteria.DEFAULT_MAX_AGE,
                isVerifiedOnlyFilter = false,
                maritalStatusFilter = "ALL",
                activeFilterCount = 0,
                aiMatchSummaries = outcome.aiSummaries,
                candidateDistancesKm = outcome.distances,
                currentPage = 1,
                filteredProfiles = outcome.profiles,
                paginatedProfiles = paginated,
                hasMorePages = hasMore,
                showFilterDialog = false
            )
        }
        fetchFirestoreDiscovery(isRefresh = true)
    }

    fun openBlockReportDialog(profile: MatrimonyProfileEntity) {
        _uiState.update { it.copy(showBlockReportDialog = true, profileToBlockReport = profile) }
    }

    fun closeBlockReportDialog() {
        _uiState.update { it.copy(showBlockReportDialog = false, profileToBlockReport = null) }
    }

    fun blockUser(profile: MatrimonyProfileEntity) {
        viewModelScope.launch {
            if (activeChatProfileId == profile.id) {
                closeActiveChat()
            }
            val updatedBlocked = _uiState.value.blockedProfileIds + profile.id
            _uiState.update { state ->
                val newFiltered = state.filteredProfiles.filterNot { it.id == profile.id }
                state.copy(
                    blockedProfileIds = updatedBlocked,
                    filteredProfiles = newFiltered,
                    showBlockReportDialog = false,
                    profileToBlockReport = null,
                    selectedProfile = if (state.selectedProfile?.id == profile.id) null else state.selectedProfile
                )
            }
            showToast("🚫 ${profile.name} has been blocked.")
            NotificationHelper.showNotification(
                getApplication(),
                "Profile Blocked",
                "${profile.name} (ID: ${profile.id}) was added to your blocked list."
            )

            // Persist authoritative block document: blocks/{blockerUid}_{blockedUid}
            when (val persistRes = interactionRepository.blockUser(profile.id)) {
                is FirestoreResult.Success -> {
                    Log.d("MatrimonyViewModel", "Successfully persisted block for ${profile.id} to Firestore")
                }
                is FirestoreResult.Error -> {
                    Log.w("MatrimonyViewModel", "Failed to persist block for ${profile.id} to Firestore: ${persistRes.exception.message}")
                }
            }
        }
    }

    fun blockAndReportUser(profile: MatrimonyProfileEntity, reason: String) {
        viewModelScope.launch {
            if (activeChatProfileId == profile.id) {
                closeActiveChat()
            }
            val updatedBlocked = _uiState.value.blockedProfileIds + profile.id
            val updatedReports = _uiState.value.reportedProfiles + (profile.id to reason)
            _uiState.update { state ->
                val newFiltered = state.filteredProfiles.filterNot { it.id == profile.id }
                state.copy(
                    blockedProfileIds = updatedBlocked,
                    reportedProfiles = updatedReports,
                    filteredProfiles = newFiltered,
                    showBlockReportDialog = false,
                    profileToBlockReport = null,
                    selectedProfile = if (state.selectedProfile?.id == profile.id) null else state.selectedProfile
                )
            }
            showToast("🛡️ Report submitted for ${profile.name}. Profile blocked.")
            NotificationHelper.showNotification(
                getApplication(),
                "Report Submitted & Profile Blocked",
                "Your safety report for ${profile.name} ($reason) was received by Gulmate Trust."
            )

            // Persist authoritative block document with reason: blocks/{blockerUid}_{blockedUid}
            when (val persistRes = interactionRepository.blockUser(profile.id, reason)) {
                is FirestoreResult.Success -> {
                    Log.d("MatrimonyViewModel", "Successfully persisted block and report for ${profile.id} to Firestore")
                }
                is FirestoreResult.Error -> {
                    Log.w("MatrimonyViewModel", "Failed to persist block and report for ${profile.id} to Firestore: ${persistRes.exception.message}")
                }
            }
        }
    }

    fun selectProfile(profile: MatrimonyProfileEntity?) {
        _uiState.update { it.copy(selectedProfile = profile, aiMatchInsights = null, icebreakers = emptyList()) }
        if (profile != null && profile.id.isNotBlank() && !profile.id.startsWith("USER_MY_PROFILE")) {
            viewModelScope.launch(Dispatchers.IO) {
                val detailedRes = firestoreRepository.getDetailedProfile(profile.id)
                if (detailedRes is FirestoreResult.Success && detailedRes.data != null) {
                    val detailed = detailedRes.data!!
                    val allDetailedPhotos = detailed.photoUrls.filter { it.isNotBlank() }
                    if (allDetailedPhotos.isNotEmpty() || detailed.shieldedPhotoUrls.isNotEmpty()) {
                        val mergedPhotos = (profile.effectivePhotos + allDetailedPhotos).distinct()
                        val primaryPhoto = mergedPhotos.firstOrNull() ?: profile.photoUrl
                        val additionalPhotos = mergedPhotos.filter { it != primaryPhoto }.joinToString(",")
                        val shielded = detailed.shieldedPhotoUrls.joinToString(",")
                        val updated = profile.copy(
                            photoUrl = primaryPhoto,
                            additionalPhotoUrls = additionalPhotos,
                            shieldedPhotoUrls = if (shielded.isNotBlank()) shielded else profile.shieldedPhotoUrls
                        )
                        db.matrimonyProfileDao().insertProfiles(listOf(updated))
                        _uiState.update { state ->
                            if (state.selectedProfile?.id == profile.id) {
                                state.copy(selectedProfile = updated)
                            } else state
                        }
                    }
                }
            }
        }
    }

    fun toggleShortlist(profile: MatrimonyProfileEntity) {
        val isAdding = !profile.isShortlisted
        val targetUid = profile.id.trim()
        val currentUid = currentAuthUid.ifBlank { _uiState.value.userProfile?.authUserId.orEmpty() }.trim()
        viewModelScope.launch {
            repository.toggleShortlist(profile.id, profile.isShortlisted)
            val msg = if (isAdding) "Saved to shortlisted" else "Removed from shortlisted"
            showToast(msg)

            if (isAdding && currentUid.isNotBlank() && targetUid.isNotBlank() && targetUid != currentUid) {
                val now = System.currentTimeMillis()
                val lastSent = shortlistNotificationCooldowns[targetUid] ?: 0L
                if (now - lastSent >= 2_000L) {
                    shortlistNotificationCooldowns[targetUid] = now
                    launch(Dispatchers.IO) {
                        try {
                            val actorName = _uiState.value.userProfile?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                            dispatchCloudNotification(
                                notificationId = NotificationDocument.buildDeterministicId(
                                    recipientUid = targetUid,
                                    actorUid = currentUid,
                                    type = NotificationDocument.TYPE_SHORTLIST,
                                    sourceEventKey = now.toString()
                                ),
                                recipientUid = targetUid,
                                actorName = actorName,
                                type = NotificationDocument.TYPE_SHORTLIST,
                                title = "Profile Shortlisted!",
                                body = "$actorName shortlisted your profile. Tap to view.",
                                targetType = NotificationDocument.TARGET_PROFILE,
                                targetId = currentUid,
                                profileUid = currentUid
                            )
                        } catch (e: Exception) {
                            Log.w("MatrimonyViewModel", "Shortlist notification deferred: ${e.message}")
                        }
                    }
                }
            }
        }
    }

    fun toggleLike(profile: MatrimonyProfileEntity) {
        val isAdding = !profile.isLiked
        val targetUid = profile.id.trim()
        val currentUid = currentAuthUid.ifBlank { _uiState.value.userProfile?.authUserId.orEmpty() }.trim()
        viewModelScope.launch {
            repository.toggleLike(profile.id, profile.isLiked)
            val msg = if (isAdding) "Liked ${profile.name}" else "Removed like"
            showToast(msg)
            if (isAdding && currentUid.isNotBlank() && targetUid.isNotBlank() && targetUid != currentUid) {
                val now = System.currentTimeMillis()
                val lastSent = likeNotificationCooldowns[targetUid] ?: 0L
                if (now - lastSent >= 2_000L) {
                    likeNotificationCooldowns[targetUid] = now
                    launch(Dispatchers.IO) {
                        try {
                            val actorName = _uiState.value.userProfile?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                            dispatchCloudNotification(
                                notificationId = NotificationDocument.buildDeterministicId(
                                    recipientUid = targetUid,
                                    actorUid = currentUid,
                                    type = NotificationDocument.TYPE_LIKE,
                                    sourceEventKey = now.toString()
                                ),
                                recipientUid = targetUid,
                                actorName = actorName,
                                type = NotificationDocument.TYPE_LIKE,
                                title = "New Profile Like!",
                                body = "$actorName liked your profile. Tap to view.",
                                targetType = NotificationDocument.TARGET_PROFILE,
                                targetId = currentUid,
                                profileUid = currentUid
                            )
                        } catch (e: Exception) {
                            Log.w("MatrimonyViewModel", "Like notification deferred: ${e.message}")
                        }
                    }
                }
            }
        }
    }

    fun sendInterest(profile: MatrimonyProfileEntity, customNote: String = "") {
        val receiverUid = profile.id.trim()
        val currentUid = currentAuthUid
        if (receiverUid.isBlank()) {
            showToast("Invalid candidate profile.")
            return
        }
        if (currentUid.isNotBlank() && receiverUid == currentUid) {
            showToast("Cannot express interest to your own profile.")
            return
        }

        if (!sendingInterestIds.add(profile.id)) {
            // Prevent duplicate rapid-fire submissions
            return
        }
        viewModelScope.launch {
            try {
                // Immediate local-first Room update for instant UI feedback
                repository.sendInterest(profile.id, customNote)
                showToast("💖 Express Interest sent! ${profile.name} has been notified.")

                // Dispatch to Cloud Firestore in real time
                launch(Dispatchers.IO) {
                    try {
                        val result = interactionRepository.sendExpressInterest(profile.id, customNote)
                        if (result is FirestoreResult.Error) {
                            Log.w("MatrimonyViewModel", "Cloud interest deferred: ${result.exception.message}")
                            // Revert local Room state if cloud rejected
                            repository.cancelInterest(profile.id)
                            showToast("Could not send interest: ${result.exception.message}")
                        } else if (result is FirestoreResult.Success && currentUid.isNotBlank()) {
                            val reqDoc = result.data
                            val actorName = _uiState.value.userProfile?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                            dispatchCloudNotification(
                                notificationId = "${receiverUid}_${NotificationDocument.TYPE_CONNECTION_REQUEST}_${currentUid}_${reqDoc.requestId}",
                                recipientUid = receiverUid,
                                actorName = actorName,
                                type = NotificationDocument.TYPE_CONNECTION_REQUEST,
                                title = "New Connection Request",
                                body = "$actorName sent you an interest & chat request.",
                                targetType = NotificationDocument.TARGET_REQUEST,
                                targetId = reqDoc.requestId,
                                profileUid = currentUid,
                                requestId = reqDoc.requestId,
                                actionStatus = RequestDocument.STATUS_PENDING
                            )
                        }
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Cloud interest deferred: ${e.message}")
                    }
                }
            } finally {
                sendingInterestIds.remove(profile.id)
            }
        }
    }

    fun acceptInterest(profile: MatrimonyProfileEntity) {
        val currentUid = currentAuthUid
        if (currentUid.isBlank() || profile.id.isBlank()) {
            showToast("Cannot accept request: user authentication missing")
            return
        }

        if (!acceptingInterestIds.add(profile.id)) {
            return
        }
        viewModelScope.launch {
            try {
                val requestId = RequestDocument.buildRequestId(profile.id, currentUid)

                // Immediate local-first Room update: mark Connected
                repository.acceptInterest(profile.id)
                showToast("🎉 Accepted interest from ${profile.name}! You can now chat directly.")
                NotificationHelper.showNotification(
                    getApplication(),
                    "New Connection Matched!",
                    "You and ${profile.name} are now connected. Say Namaste!",
                    notificationId = ("match_$requestId").hashCode(),
                    notificationType = NotificationDocument.TYPE_MATCH_CREATED,
                    actorUid = profile.id,
                    profileUid = profile.id,
                    requestId = requestId
                )

                // Dispatch to Cloud Firestore asynchronously
                launch(Dispatchers.IO) {
                    try {
                        val result = interactionRepository.acceptRequest(requestId)
                        if (result is FirestoreResult.Error) {
                            Log.w("MatrimonyViewModel", "Cloud accept sync deferred: ${result.exception.message}")
                            // Revert Room state if rejected by server
                            repository.declineInterest(profile.id)
                            showToast("Could not accept request: ${result.exception.message}")
                        } else {
                            notificationRepository.updateNotificationStatusByRequestId(
                                requestId = requestId,
                                actionStatus = RequestDocument.STATUS_ACCEPTED
                            )
                            val actorName = _uiState.value.userProfile?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                            dispatchCloudNotification(
                                notificationId = "${profile.id}_${NotificationDocument.TYPE_CONNECTION_ACCEPTED}_${currentUid}_${requestId}",
                                recipientUid = profile.id,
                                actorName = actorName,
                                type = NotificationDocument.TYPE_CONNECTION_ACCEPTED,
                                title = "Interest Accepted!",
                                body = "$actorName accepted your interest proposal. Say Namaste!",
                                targetType = NotificationDocument.TARGET_MATCH,
                                targetId = requestId,
                                profileUid = currentUid,
                                requestId = requestId,
                                actionStatus = RequestDocument.STATUS_ACCEPTED
                            )
                            syncInterestsAndMatchesFromCloud()
                        }
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Cloud accept sync deferred: ${e.message}")
                    }
                }
            } finally {
                acceptingInterestIds.remove(profile.id)
            }
        }
    }

    fun declineInterest(profile: MatrimonyProfileEntity) {
        val currentUid = currentAuthUid
        if (currentUid.isBlank() || profile.id.isBlank()) {
            showToast("Cannot decline request: user authentication missing")
            return
        }

        viewModelScope.launch {
            val requestId = RequestDocument.buildRequestId(profile.id, currentUid)

            when (val result = interactionRepository.declineRequest(requestId)) {
                is FirestoreResult.Success -> {
                    repository.declineInterest(profile.id)
                    launch(Dispatchers.IO) {
                        notificationRepository.updateNotificationStatusByRequestId(
                            requestId = requestId,
                            actionStatus = RequestDocument.STATUS_DECLINED
                        )
                    }
                    showToast("Declined interest request.")
                }
                is FirestoreResult.Error -> {
                    val errMsg = result.exception.message ?: "Could not decline interest"
                    showToast(errMsg)
                }
            }
        }
    }

    fun cancelInterest(profile: MatrimonyProfileEntity) {
        val currentUid = currentAuthUid
        if (currentUid.isBlank() || profile.id.isBlank()) {
            showToast("Cannot cancel request: user authentication missing")
            return
        }

        viewModelScope.launch {
            val requestId = RequestDocument.buildRequestId(currentUid, profile.id)

            when (val result = interactionRepository.cancelRequest(requestId)) {
                is FirestoreResult.Success -> {
                    repository.cancelInterest(profile.id)
                    showToast("Cancelled interest request to ${profile.name}.")
                }
                is FirestoreResult.Error -> {
                    val errMsg = result.exception.message ?: "Could not cancel request"
                    showToast(errMsg)
                }
            }
        }
    }

    fun syncInterestsAndMatchesFromCloud() {
        val currentUid = currentAuthUid.trim()
        if (currentUid.isBlank()) return

        viewModelScope.launch {
            try {
                // Fetch pending received requests from Cloud Firestore
                when (val receivedRes = interactionRepository.getReceivedRequests(status = RequestDocument.STATUS_PENDING, receiverUid = currentUid)) {
                    is FirestoreResult.Success -> {
                        val photoRequests = mutableListOf<RequestDocument>()
                        for (req in receivedRes.data) {
                            if (req.isPhotoAccessRequest()) {
                                photoRequests.add(req)
                                continue
                            }
                            ensureProfileCachedInRoom(req.senderUid.trim(), interestStatus = "RECEIVED", isInterestSent = false)
                        }
                        _uiState.update { it.copy(pendingPhotoAccessRequests = photoRequests.sortedByDescending { r -> r.createdAt }) }
                    }
                    is FirestoreResult.Error -> {}
                }

                // Fetch pending sent requests from Cloud Firestore
                when (val sentRes = interactionRepository.getSentRequests(status = RequestDocument.STATUS_PENDING)) {
                    is FirestoreResult.Success -> {
                        for (req in sentRes.data) {
                            if (req.isPhotoAccessRequest()) continue
                            ensureProfileCachedInRoom(req.receiverUid, interestStatus = "SENT", isInterestSent = true)
                        }
                    }
                    is FirestoreResult.Error -> {}
                }

                // Fetch authoritative matches
                when (val matchRes = interactionRepository.getMatches()) {
                    is FirestoreResult.Success -> {
                        for (match in matchRes.data) {
                            val otherUid = match.getOtherParticipantUid(currentUid)
                            if (otherUid.isNotBlank()) {
                                ensureProfileCachedInRoom(otherUid, interestStatus = "ACCEPTED", isInterestSent = true)
                            }
                        }
                    }
                    is FirestoreResult.Error -> {}
                }

                // Fetch persistent blocks from Cloud Firestore
                when (val blockRes = interactionRepository.getBlockedUids()) {
                    is FirestoreResult.Success -> {
                        if (blockRes.data.isNotEmpty()) {
                            _uiState.update { state ->
                                val combinedBlocked = state.blockedProfileIds + blockRes.data
                                state.copy(
                                    blockedProfileIds = combinedBlocked,
                                    filteredProfiles = state.filteredProfiles.filterNot { it.id in combinedBlocked }
                                )
                            }
                        }
                    }
                    is FirestoreResult.Error -> {}
                }
            } catch (_: Exception) {}
        }
    }

    private suspend fun ensureProfileCachedInRoom(uid: String, interestStatus: String, isInterestSent: Boolean) {
        val trimmedUid = uid.trim()
        if (trimmedUid.isBlank()) return
        Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Sender profile lookup UID = $trimmedUid")

        val existing = db.matrimonyProfileDao().getProfileByIdSync(trimmedUid)
        if (existing != null) {
            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Sender profile found in Room = true; refreshing photo & lock state from Firestore")
            db.matrimonyProfileDao().updateInterestStatus(trimmedUid, interestStatus, isInterestSent)
        } else {
            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Sender profile found in Room = false, fetching from Firestore")
        }

        // Always fetch authoritative public profile from Firestore so newly uploaded or unhidden photos
        // and privacy lock/allowedViewer updates sync immediately into existing or new Room entries.
        var mapped: MatrimonyProfileEntity? = null
        var profileFoundInFirestore = false
        when (val pubRes = firestoreRepository.getPublicProfile(trimmedUid)) {
            is FirestoreResult.Success -> {
                val pub = pubRes.data
                if (pub != null) {
                    profileFoundInFirestore = true
                    var entity = DiscoveryCandidateMapper.toEntity(pub).copy(
                        interestStatus = interestStatus,
                        isInterestSent = isInterestSent,
                        isLiked = existing?.isLiked ?: false,
                        isShortlisted = existing?.isShortlisted ?: false
                    )
                    // If public profile has no photos, query detailed profile partition for photo URLs
                    if (entity.effectivePhotos.isEmpty()) {
                        try {
                            val detRes = firestoreRepository.getDetailedProfile(trimmedUid)
                            if (detRes is FirestoreResult.Success && detRes.data != null) {
                                val det = detRes.data
                                val detPhotos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
                                    det.photoUrls,
                                    isRemoteCandidate = true
                                )
                                if (detPhotos.isNotEmpty()) {
                                    val primary = detPhotos.first()
                                    val additionals = detPhotos.drop(1).joinToString(",")
                                    val detShielded = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
                                        det.shieldedPhotoUrls,
                                        isRemoteCandidate = true
                                    )
                                    entity = entity.copy(
                                        photoUrl = primary,
                                        additionalPhotoUrls = additionals,
                                        shieldedPhotoUrls = detShielded.joinToString(","),
                                        isPhotoLocked = entity.isPhotoLocked || detShielded.isNotEmpty()
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            Log.w("MatrimonyViewModel", "Detailed profile photo enrichment deferred: ${e.message}")
                        }
                    }
                    if (entity.effectivePhotos.isEmpty() && existing != null && existing.photoUrl.isNotBlank()) {
                        entity = entity.copy(
                            photoUrl = existing.photoUrl,
                            additionalPhotoUrls = existing.additionalPhotoUrls
                        )
                    }
                    if (entity.effectivePhotos.isEmpty()) {
                        Log.w("PUBLIC_PROFILE_DIAG", "[CACHE_SYNC] No remote HTTPS photos found for uid=$trimmedUid")
                    }
                    mapped = entity
                }
            }
            is FirestoreResult.Error -> {
                Log.w("MatrimonyViewModel", "Public profile fetch deferred for $trimmedUid: ${pubRes.exception.message}")
            }
        }

        Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Sender profile found in Firestore = $profileFoundInFirestore")

        if (mapped != null) {
            db.matrimonyProfileDao().insertProfiles(listOf(mapped))
            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Room profile refreshed = true")
            return
        }

        if (existing == null) {
            // Secondary fallback only if not already cached in Room
            val currentUserGender = _uiState.value.userProfile?.gender ?: ""
            val targetGender = if (currentUserGender.equals("BRIDE", ignoreCase = true) || currentUserGender.equals("FEMALE", ignoreCase = true)) "GROOM" else "BRIDE"
            val fallbackName = "Gulmate Member"

            mapped = MatrimonyProfileEntity(
                id = trimmedUid,
                name = fallbackName,
                age = 28,
                height = "5' 6\" (168 cm)",
                gender = targetGender,
                religion = "Hindu",
                motherTongue = "Hindi",
                caste = "All Communities",
                city = "India",
                state = "India",
                country = "India",
                education = "Educated Professional",
                profession = "Professional",
                company = "Private Enterprise",
                annualIncome = "₹10-15 Lakhs",
                familyType = "Respectable Family",
                familyValues = "Traditional & Modern",
                diet = "Vegetarian",
                manglik = "Not specified",
                bio = "Verified matrimonial candidate on Gulmate.",
                matchScore = 85,
                verificationStatus = "Member Profile",
                photoUrl = "",
                maritalStatus = "Never Married",
                avatarColorHex = "#1E88E5",
                initials = "BM",
                isLiked = false,
                isShortlisted = false,
                isInterestSent = isInterestSent,
                interestStatus = interestStatus,
                lastActive = "Active Member",
                isProfileCompleted = true
            )
            db.matrimonyProfileDao().insertProfiles(listOf(mapped))
            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Room profile inserted = true")
            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Request retained after profile resolution = true")
        }
    }

    fun generateAiMatchInsights(profile: MatrimonyProfileEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingInsights = true, aiMatchInsights = null) }
            val user = _uiState.value.userProfile ?: UserProfileEntity()
            val insights = geminiService.generateMatchInsights(user, profile)
            _uiState.update { it.copy(isGeneratingInsights = false, aiMatchInsights = insights) }
        }
    }

    fun generateMatrimonyBio(name: String, profession: String, values: String, hobbies: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingBio = true, generatedBio = null) }
            val bio = geminiService.generateMatrimonyBio(name, profession, values, hobbies)
            _uiState.update { it.copy(isGeneratingBio = false, generatedBio = bio) }
        }
    }

    fun generateIcebreakers(profile: MatrimonyProfileEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingIcebreakers = true) }
            val list = geminiService.generateIcebreakers(profile)
            _uiState.update { it.copy(isGeneratingIcebreakers = false, icebreakers = list) }
        }
    }

    fun generateKundaliReport(candidate: MatrimonyProfileEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(showKundaliDialog = true, isLoadingKundaliReport = true, kundaliMatchResult = null) }
            val user = _uiState.value.userProfile ?: UserProfileEntity()
            val result = com.example.data.service.KundaliGeminiService.generateKundaliMatchReport(user, candidate)
            _uiState.update { it.copy(isLoadingKundaliReport = false, kundaliMatchResult = result) }
        }
    }

    fun updateUserBirthDetails(dob: String, time: String, place: String) {
        viewModelScope.launch {
            val current = _uiState.value.userProfile ?: UserProfileEntity()
            val updated = current.copy(dateOfBirth = dob, timeOfBirth = time, placeOfBirth = place)
            repository.updateUserProfile(updated)

            // Asynchronously sync birth details to Cloud Firestore (detailed + private partitions)
            val authUid = currentAuthUid.ifBlank { updated.authUserId }
            if (authUid.isNotBlank()) {
                launch(Dispatchers.IO) {
                    try {
                        profileSyncManager.syncDetailedProfileEdit(authUid, updated)
                        profileSyncManager.syncPrivateDetailsEdit(authUid, updated)
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Firestore birth details sync deferred: ${e.message}")
                    }
                }
            }
            _uiState.value.selectedProfile?.let { candidate ->
                generateKundaliReport(candidate)
            }
        }
    }

    fun closeKundaliDialog() {
        _uiState.update { it.copy(showKundaliDialog = false, kundaliMatchResult = null) }
    }

    private var conversationsRegistration: ListenerRegistration? = null

    fun observeConversations() {
        val authUser = FirebaseAuth.getInstance().currentUser
        val currentUid = authUser?.uid?.trim()?.ifBlank { null } ?: currentAuthUid.trim()
        if (currentUid.isBlank()) {
            Log.d("MatrimonyViewModel", "Waiting for authenticated UID before observing conversations")
            return
        }
        conversationsRegistration?.remove()
        conversationsRegistration = chatRepository.listenToUserConversations(
            onConversations = { convList ->
                val convUnreadMap = mutableMapOf<String, Int>()
                for (conv in convList) {
                    val otherUid = conv.getOtherParticipantUid(currentUid)
                    if (otherUid.isNotBlank()) {
                        val unread = (conv.unreadCounts[currentUid] ?: 0).coerceAtLeast(0)
                        if (unread > 0 && activeChatProfileId != otherUid) {
                            convUnreadMap[otherUid] = unread
                        }
                    }
                }
                latestUnreadConvCountsByProfile = convUnreadMap
                publishMergedNotifications()

                viewModelScope.launch(Dispatchers.IO) {
                    for (conv in convList) {
                        val otherUid = conv.getOtherParticipantUid(currentUid)
                        if (otherUid.isNotBlank() && conv.lastMessageText.isNotBlank()) {
                            ensureProfileCachedInRoom(otherUid, interestStatus = "ACCEPTED", isInterestSent = true)
                            // Acknowledge incoming SENT messages as DELIVERED when recipient syncs conversations
                            val hasIncomingOrUnread = (conv.lastMessageSenderUid.isNotBlank() && conv.lastMessageSenderUid != currentUid) ||
                                ((conv.unreadCounts[currentUid] ?: 0) > 0)
                            if (hasIncomingOrUnread && activeChatProfileId != otherUid) {
                                chatRepository.markConversationMessagesDelivered(otherUid)
                            }
                            // Never insert dummy preview messages if this chat is actively open
                            if (activeChatProfileId == otherUid) {
                                continue
                            }
                            val existingRecent = db.messageDao().getMessagesForProfile(otherUid).firstOrNull()
                            val hasMessage = existingRecent?.any {
                                !it.cloudMessageId.orEmpty().startsWith("preview_") ||
                                    it.timestamp == conv.lastMessageTimestamp ||
                                    (it.text == conv.lastMessageText && it.text.isNotBlank())
                            } ?: false
                            if (!hasMessage && conv.lastMessageTimestamp > 0) {
                                val targetProfile = db.matrimonyProfileDao().getProfileByIdSync(otherUid)
                                val senderName = if (conv.lastMessageSenderUid == currentUid) {
                                    _uiState.value.userProfile?.name ?: "You"
                                } else {
                                    targetProfile?.name ?: "Member"
                                }
                                val previewEntity = MessageEntity(
                                    profileId = otherUid,
                                    senderName = senderName,
                                    text = conv.lastMessageText,
                                    isFromUser = (conv.lastMessageSenderUid == currentUid),
                                    cloudMessageId = "preview_${conv.conversationId}_${conv.lastMessageTimestamp}",
                                    conversationId = conv.conversationId,
                                    senderUid = conv.lastMessageSenderUid,
                                    receiverUid = if (conv.lastMessageSenderUid == currentUid) otherUid else currentUid,
                                    status = "DELIVERED",
                                    timestamp = conv.lastMessageTimestamp
                                )
                                db.messageDao().insertMessage(previewEntity)
                            }
                        }
                    }
                }
            },
            onError = { e ->
                Log.w("MatrimonyViewModel", "User conversations listener error: ${e.message}")
            }
        )
    }

    fun stopObservingConversations() {
        conversationsRegistration?.remove()
        conversationsRegistration = null
        latestUnreadConvCountsByProfile = emptyMap()
        publishMergedNotifications()
    }

    fun sendVoiceNote(profileId: String, audioFile: File, durationSeconds: Int) {
        if (_uiState.value.blockedProfileIds.contains(profileId)) {
            showToast("Cannot send message to blocked profile.")
            return
        }
        val currentUid = currentAuthUid
        if (currentUid.isBlank()) {
            showToast("Please sign in to send voice notes.")
            return
        }

        viewModelScope.launch {
            val sender = _uiState.value.userProfile?.name ?: "You"
            val text = "🎵 Voice Note"
            val conversationId = ConversationDocument.buildDeterministicId(currentUid, profileId)
            val now = System.currentTimeMillis()
            val clientMsgId = java.util.UUID.randomUUID().toString().replace("-", "").take(20)

            val localEntity = MessageEntity(
                profileId = profileId,
                senderName = sender,
                text = text,
                isFromUser = true,
                messageType = "VOICE_NOTE",
                audioDurationSeconds = durationSeconds,
                mediaUrl = audioFile.absolutePath,
                cloudMessageId = clientMsgId,
                conversationId = conversationId,
                senderUid = currentUid,
                receiverUid = profileId,
                status = "SENT",
                timestamp = now
            )
            val localId = db.messageDao().insertMessage(localEntity)
            showToast("🎵 Voice Note sent!")

            launch(Dispatchers.IO) {
                try {
                    val result = chatRepository.sendVoiceNote(
                        otherUid = profileId,
                        audioFile = audioFile,
                        durationSeconds = durationSeconds,
                        clientMessageId = clientMsgId
                    )
                    if (result is FirestoreResult.Success) {
                        val msgDoc = result.data
                        val syncedEntity = localEntity.copy(
                            id = localId,
                            mediaUrl = msgDoc.mediaUrl ?: audioFile.absolutePath,
                            cloudMessageId = msgDoc.messageId,
                            status = msgDoc.status,
                            deliveredAt = msgDoc.deliveredAt
                        )
                        db.messageDao().insertMessage(syncedEntity)
                        db.messageDao().cleanupDuplicatePendingMessages(profileId)
                        val actorName = _uiState.value.userProfile?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                        dispatchCloudNotification(
                            notificationId = "${profileId}_${NotificationDocument.TYPE_NEW_MESSAGE}_${currentUid}_${msgDoc.messageId}",
                            recipientUid = profileId,
                            actorName = actorName,
                            type = NotificationDocument.TYPE_NEW_MESSAGE,
                            title = "Message from $actorName",
                            body = "Sent you a voice note",
                            targetType = NotificationDocument.TARGET_CHAT,
                            targetId = conversationId,
                            profileUid = currentUid,
                            conversationId = conversationId
                        )
                    } else if (result is FirestoreResult.Error) {
                        Log.w("MatrimonyViewModel", "Voice note send failed: ${result.exception.message}")
                        db.messageDao().updateMessageStatusById(localId, "FAILED")
                    }
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Cloud voice note dispatch deferred: ${e.message}")
                    db.messageDao().updateMessageStatusById(localId, "FAILED")
                }
            }
        }
    }


    fun logCall(profileId: String, callType: String, durationSeconds: Int) {
        if (_uiState.value.blockedProfileIds.contains(profileId)) return
        val currentUid = currentAuthUid
        if (currentUid.isBlank()) return

        viewModelScope.launch {
            val sender = _uiState.value.userProfile?.name ?: "You"
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            val durationStr = String.format("%02d:%02d", mins, secs)
            val callText = if (callType.contains("Video", ignoreCase = true)) "📹 Video Call • $durationStr" else "📞 Voice Call • $durationStr"
            val conversationId = ConversationDocument.buildDeterministicId(currentUid, profileId)
            val now = System.currentTimeMillis()
            val clientMsgId = java.util.UUID.randomUUID().toString().replace("-", "").take(20)

            val msg = MessageEntity(
                profileId = profileId,
                senderName = sender,
                text = callText,
                isFromUser = true,
                messageType = "CALL_LOG",
                audioDurationSeconds = durationSeconds,
                cloudMessageId = clientMsgId,
                conversationId = conversationId,
                senderUid = currentUid,
                receiverUid = profileId,
                status = "SENT",
                timestamp = now
            )
            val localId = db.messageDao().insertMessage(msg)
            showToast("$callType ended ($durationStr). Call logged in chat.")

            launch(Dispatchers.IO) {
                try {
                    val result = chatRepository.sendMessage(profileId, callText, clientMessageId = clientMsgId)
                    if (result is FirestoreResult.Success) {
                        val msgDoc = result.data
                        val syncedEntity = msg.copy(
                            id = localId,
                            cloudMessageId = msgDoc.messageId,
                            status = msgDoc.status,
                            deliveredAt = msgDoc.deliveredAt
                        )
                        db.messageDao().insertMessage(syncedEntity)
                    } else if (result is FirestoreResult.Error) {
                        Log.w("MatrimonyViewModel", "Call log sync failed: ${result.exception.message}")
                        db.messageDao().updateMessageStatusById(localId, "FAILED")
                    }
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Call log cloud dispatch deferred: ${e.message}")
                    db.messageDao().updateMessageStatusById(localId, "FAILED")
                }
            }
        }
    }

    fun openActiveChat(profile: MatrimonyProfileEntity) {
        if (_uiState.value.blockedProfileIds.contains(profile.id)) {
            showToast("Cannot chat with blocked user.")
            return
        }
        if (activeChatProfileId == profile.id && activeChatRegistration != null) return

        closeActiveChat()
        activeChatProfileId = profile.id

        viewModelScope.launch {
            val currentUid = currentAuthUid

            if (currentUid.isBlank()) {
                showToast("Please sign in to view chat.")
                return@launch
            }

            // Best-effort match verification & conversation provisioning; real-time listener itself
            // observes matches/{conversationId} and attaches once active.
            when (val check = chatRepository.verifyMutualMatchActive(profile.id)) {
                is FirestoreResult.Success -> {
                    if (check.data) {
                        chatRepository.getOrCreateConversation(profile.id)
                    } else {
                        Log.i("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Match provisioning for profile ${profile.id}; listener waiting on matches doc.")
                    }
                }
                is FirestoreResult.Error -> {
                    Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Match lookup notice for profile ${profile.id}: ${check.exception.message}")
                    chatRepository.getOrCreateConversation(profile.id)
                }
            }

            // Clean up any stale unconfirmed duplicate pending messages for this profile
            db.messageDao().cleanupDuplicatePendingMessages(profile.id)

            // Mark any existing unread incoming messages as read immediately on open
            markActiveChatMessagesRead(profile.id)

            // Start real-time Firestore listener
            activeChatRegistration = chatRepository.listenToConversationMessages(
                otherUid = profile.id,
                limit = 50,
                onMessages = { cloudMessages ->
                    val senderName = _uiState.value.userProfile?.name ?: "You"
                    val entities = cloudMessages.map { doc ->
                        val msgType = when {
                            doc.type == MessageDocument.TYPE_AUDIO || doc.body.startsWith("🎵 Voice Note") || doc.body.startsWith("🎤 Voice Note") -> "VOICE_NOTE"
                            doc.body.contains("Call •") -> "CALL_LOG"
                            else -> "TEXT"
                        }
                        val duration = doc.durationSeconds ?: if (msgType == "VOICE_NOTE") {
                            Regex("""\((\d+)\s*sec\)""").find(doc.body)?.groupValues?.get(1)?.toIntOrNull() ?: 5
                        } else 0

                        MessageEntity(
                            profileId = profile.id,
                            senderName = if (doc.senderUid == currentUid) senderName else profile.name,
                            text = doc.body,
                            isFromUser = (doc.senderUid == currentUid),
                            messageType = msgType,
                            audioDurationSeconds = duration,
                            mediaUrl = doc.audioUrl?.takeIf { it.isNotBlank() } ?: doc.mediaUrl,
                            cloudMessageId = doc.messageId,
                            conversationId = doc.conversationId,
                            senderUid = doc.senderUid,
                            receiverUid = doc.receiverUid,
                            status = doc.status,
                            timestamp = if (doc.createdAt > 0) doc.createdAt else System.currentTimeMillis(),
                            deliveredAt = doc.deliveredAt,
                            readAt = doc.readAt
                        )
                    }

                    viewModelScope.launch(Dispatchers.IO) {
                        db.messageDao().insertMessages(entities)
                        db.messageDao().cleanupDuplicatePendingMessages(profile.id)

                        // If user is actively looking at this screen, atomically mark incoming unread messages as READ
                        val unreadForUser = cloudMessages.filter { doc ->
                            val isRecipient = doc.receiverUid == currentUid ||
                                (doc.receiverUid.isBlank() && doc.senderUid != currentUid)
                            isRecipient && !doc.status.trim().equals(MessageDocument.STATUS_READ, ignoreCase = true)
                        }
                        if (unreadForUser.isNotEmpty()) {
                            val batchRead = chatRepository.markConversationMessagesRead(profile.id)
                            if (batchRead is FirestoreResult.Error) {
                                chatRepository.markConversationRead(profile.id)
                                val fallbackConvId = ConversationDocument.buildDeterministicId(currentUid, profile.id)
                                unreadForUser.forEach { unreadDoc ->
                                    val resolvedConvId = unreadDoc.conversationId.ifBlank { fallbackConvId }
                                    chatRepository.markMessageRead(resolvedConvId, unreadDoc.messageId)
                                }
                            }
                            db.messageDao().markMessagesAsRead(profile.id, System.currentTimeMillis())
                        }
                    }
                },
                onError = { e ->
                    Log.w("MatrimonyViewModel", "Chat listener error: ${e.message}")
                }
            )
        }
    }

    fun markActiveChatMessagesRead(profileId: String) {
        val trimmedId = profileId.trim()
        if (trimmedId.isBlank() || currentAuthUid.isBlank()) return
        latestUnreadConvCountsByProfile = latestUnreadConvCountsByProfile - trimmedId
        val unreadMessageNotifsForChat = latestFirestoreNotifications.filter { notif ->
            !notif.read &&
                notif.type == NotificationDocument.TYPE_NEW_MESSAGE &&
                notif.profileUid.ifBlank { notif.actorUid } == trimmedId
        }
        if (unreadMessageNotifsForChat.isNotEmpty()) {
            val readIds = unreadMessageNotifsForChat.map { it.notificationId }.toSet()
            latestFirestoreNotifications = latestFirestoreNotifications.map { notif ->
                if (notif.notificationId in readIds) notif.copy(read = true) else notif
            }
        }
        publishMergedNotifications()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                chatRepository.markConversationMessagesRead(trimmedId)
                db.messageDao().markMessagesAsRead(trimmedId, System.currentTimeMillis())
                unreadMessageNotifsForChat.forEach { notif ->
                    if (notif.notificationId.isNotBlank()) {
                        notificationRepository.markAsRead(notif.notificationId)
                    }
                }
            } catch (e: Exception) {
                Log.w("CHAT_TICK_DEBUG", "markActiveChatMessagesRead warning for $trimmedId: ${e.message}")
            }
        }
    }

    fun closeActiveChat() {
        activeChatRegistration?.remove()
        activeChatRegistration = null
        activeChatProfileId = null
    }

    fun sendMessage(profileId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return

        if (_uiState.value.blockedProfileIds.contains(profileId)) {
            showToast("Cannot send message to blocked profile.")
            return
        }

        viewModelScope.launch {
            val currentUid = currentAuthUid
            if (currentUid.isBlank()) {
                Log.w("MatrimonyViewModel", "Cannot send message: User not authenticated")
                return@launch
            }

            val targetName = _uiState.value.allProfiles.find { it.id == profileId }?.name ?: "Member"
            val senderName = _uiState.value.userProfile?.name ?: "You"
            val conversationId = ConversationDocument.buildDeterministicId(currentUid, profileId)
            val now = System.currentTimeMillis()
            val clientMsgId = java.util.UUID.randomUUID().toString().replace("-", "").take(20)

            // 1. Immediately insert into Room database so message shows up instantly in chat UI
            val localEntity = MessageEntity(
                profileId = profileId,
                senderName = senderName,
                text = trimmed,
                isFromUser = true,
                cloudMessageId = clientMsgId,
                conversationId = conversationId,
                senderUid = currentUid,
                receiverUid = profileId,
                status = "SENT",
                timestamp = now
            )
            val localId = db.messageDao().insertMessage(localEntity)

            // 2. Dispatch to Cloud Firestore in real time
            launch(Dispatchers.IO) {
                try {
                    val result = chatRepository.sendMessage(profileId, trimmed, clientMessageId = clientMsgId)
                    if (result is FirestoreResult.Success) {
                        val msgDoc = result.data
                        val syncedEntity = localEntity.copy(
                            id = localId,
                            cloudMessageId = msgDoc.messageId,
                            status = msgDoc.status,
                            deliveredAt = msgDoc.deliveredAt
                        )
                        db.messageDao().insertMessage(syncedEntity)
                        db.messageDao().cleanupDuplicatePendingMessages(profileId)
                        val actorName = _uiState.value.userProfile?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                        val snippet = if (trimmed.length > 80) trimmed.take(77) + "..." else trimmed
                        dispatchCloudNotification(
                            notificationId = "${profileId}_${NotificationDocument.TYPE_NEW_MESSAGE}_${currentUid}_${msgDoc.messageId}",
                            recipientUid = profileId,
                            actorName = actorName,
                            type = NotificationDocument.TYPE_NEW_MESSAGE,
                            title = "Message from $actorName",
                            body = snippet,
                            targetType = NotificationDocument.TARGET_CHAT,
                            targetId = conversationId,
                            profileUid = currentUid,
                            conversationId = conversationId
                        )
                    } else if (result is FirestoreResult.Error) {
                        val diagEx = result.exception as? ChatSendDiagnosticException
                        val userFacingError = if (diagEx != null) {
                            diagEx.toUserFacingError()
                        } else {
                            val firestoreEx = result.exception as? FirebaseFirestoreException
                            val code = firestoreEx?.code?.name ?: "SEND_FAILED"
                            "MESSAGE SEND ERROR: [$code] ${result.exception.message ?: "Unknown error"}"
                        }
                        Log.e(
                            "MATCH_CHAT_GATE",
                            "[MATCH_CHAT_GATE] Message send FAILED in Cloud Firestore: localId=$localId, profileId=$profileId, convId=$conversationId, userFacingError='$userFacingError', exceptionType=${result.exception.javaClass.name}, message=${result.exception.message}",
                            result.exception
                        )
                        showToast(userFacingError)
                        db.messageDao().updateMessageStatusById(localId, "FAILED")
                    }
                } catch (e: Exception) {
                    val errString = "MESSAGE SEND ERROR: [CLIENT_EXCEPTION] ${e.message ?: "Unexpected error"}"
                    Log.e(
                        "MATCH_CHAT_GATE",
                        "[MATCH_CHAT_GATE] Cloud message dispatch threw unexpected exception: localId=$localId, profileId=$profileId, convId=$conversationId, error=${e.message}",
                        e
                    )
                    showToast(errString)
                    db.messageDao().updateMessageStatusById(localId, "FAILED")
                }
            }
        }
    }

    fun getMessagesForProfile(profileId: String): Flow<List<MessageEntity>> {
        return repository.getMessagesForProfile(profileId)
    }

    fun getUnreadCountForProfile(profileId: String): Flow<Int> {
        return db.messageDao().getUnreadCountForProfile(profileId)
    }

    fun getAllUnreadCount(): Flow<Int> {
        return db.messageDao().getAllUnreadCount()
    }

    private fun publishMergedNotifications() {
        val firestoreList = latestFirestoreNotifications
        val existingRequestIds = firestoreList.mapNotNull { it.requestId.takeIf { id -> id.isNotBlank() } }.toSet()
        val existingActorTypes = firestoreList
            .filter { it.actionStatus != RequestDocument.STATUS_DECLINED }
            .map { "${it.actorUid}_${it.type}" }
            .toSet()

        val fallbackPending = latestPendingRequestNotifications
            .filter { reqNotif ->
                val reqKey = reqNotif.requestId
                val actorTypeKey = "${reqNotif.actorUid}_${reqNotif.type}"
                (reqKey.isBlank() || reqKey !in existingRequestIds) && actorTypeKey !in existingActorTypes
            }
            .map { reqNotif ->
                if (reqNotif.notificationId in readSyntheticNotificationIds) reqNotif.copy(read = true) else reqNotif
            }

        val merged = (firestoreList + fallbackPending)
            .sortedByDescending { it.createdAtEpochMs }
        val unreadCount = merged.count { !it.read }

        val unreadMsgNotifsByProfile = firestoreList
            .filter { !it.read && it.type == NotificationDocument.TYPE_NEW_MESSAGE }
            .groupingBy { it.profileUid.ifBlank { it.actorUid } }
            .eachCount()

        val combinedMsgCountsByProfile = LinkedHashMap<String, Int>()
        val allChatIds = (latestUnreadConvCountsByProfile.keys + unreadMsgNotifsByProfile.keys)
            .filter { it.isNotBlank() && it != activeChatProfileId }
        for (chatProfileId in allChatIds) {
            val convUnread = latestUnreadConvCountsByProfile[chatProfileId] ?: 0
            val notifUnread = unreadMsgNotifsByProfile[chatProfileId] ?: 0
            val best = maxOf(convUnread, notifUnread)
            if (best > 0) {
                combinedMsgCountsByProfile[chatProfileId] = best
            }
        }

        val notifMsgTotal = unreadMsgNotifsByProfile.values.sum()
        val convMsgTotal = latestUnreadConvCountsByProfile.values.sum()
        val profileSumTotal = combinedMsgCountsByProfile.values.sum()
        val totalUnreadMessages = maxOf(notifMsgTotal, convMsgTotal, profileSumTotal, latestRoomUnreadCount)

        _uiState.update { state ->
            state.copy(
                notifications = merged,
                unreadNotificationsCount = unreadCount,
                unreadMessagesCount = totalUnreadMessages,
                unreadMessageCountsByProfile = combinedMsgCountsByProfile
            )
        }
    }

    /**
     * Start real-time Firestore notification observation for authenticated user
     */
    fun observeNotifications(userId: String) {
        if (userId.isBlank()) return
        notificationsJob?.cancel()
        knownNotificationIds.clear()
        isInitialNotificationEmission = true
        notificationsJob = viewModelScope.launch {
            try {
                notificationRepository.observeNotifications(limit = 50L).collect { notifList ->
                    latestFirestoreNotifications = notifList
                    publishMergedNotifications()

                    if (isInitialNotificationEmission) {
                        notifList.forEach { if (it.notificationId.isNotBlank()) knownNotificationIds.add(it.notificationId) }
                        isInitialNotificationEmission = false
                    } else {
                        for (notif in notifList) {
                            val id = notif.notificationId
                            if (id.isBlank() || id in knownNotificationIds) continue
                            knownNotificationIds.add(id)
                            if (notif.read || notif.actorUid == userId) continue

                            val relatedProfileId = notif.profileUid.ifBlank { notif.actorUid }
                            val isViewingSameChat = notif.type == NotificationDocument.TYPE_NEW_MESSAGE &&
                                activeChatProfileId != null &&
                                activeChatProfileId == relatedProfileId
                            if (isViewingSameChat) continue

                            val title = notif.title.ifBlank {
                                when (notif.type) {
                                    NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST -> "Photo Access Request"
                                    NotificationDocument.TYPE_PHOTO_ACCESS_ACCEPTED -> "Photo Access Granted!"
                                    NotificationDocument.TYPE_CONNECTION_REQUEST -> "New Connection Request"
                                    NotificationDocument.TYPE_CONNECTION_ACCEPTED -> "Interest Accepted!"
                                    NotificationDocument.TYPE_CHAT_REQUEST -> "Chat Request"
                                    NotificationDocument.TYPE_NEW_MESSAGE -> "New Message"
                                    NotificationDocument.TYPE_SHORTLIST -> "Profile Shortlisted!"
                                    NotificationDocument.TYPE_LIKE -> "New Profile Like!"
                                    else -> "Gulmate Notification"
                                }
                            }
                            NotificationHelper.showNotification(
                                context = getApplication(),
                                title = title,
                                message = notif.body.ifBlank { "Open Gulmate to view details." },
                                notificationId = id.hashCode(),
                                notificationType = notif.type,
                                actorUid = notif.actorUid,
                                profileUid = notif.profileUid,
                                conversationId = notif.conversationId,
                                requestId = notif.requestId,
                                notificationDocId = id
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Notification stream error: ${e.message}")
            }
        }
    }

    /**
     * Start real-time Firestore observation for received requests and mutual matches.
     * Guarantees real-time updates when other members send, accept, decline, or cancel requests.
     */
    fun observeIncomingRequests(userId: String) {
        val safeUid = userId.trim().ifBlank { currentAuthUid.trim() }
        Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Listener START UID = $safeUid")
        Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Receiver Firebase UID = $safeUid")
        if (safeUid.isBlank()) {
            Log.w("CONNECT_DEBUG", "[CONNECT_DEBUG] Blank UID provided to observeIncomingRequests, aborting")
            return
        }

        requestsJob?.cancel()
        requestsJob = viewModelScope.launch {
            try {
                interactionRepository.observeReceivedRequests(
                    status = null,
                    receiverUid = safeUid
                ).collect { requestList ->
                    Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] ViewModel received requests count = ${requestList.size}")

                    val pendingSenderUids = mutableSetOf<String>()
                    val pendingPhotoRequests = mutableListOf<RequestDocument>()
                    val pendingBellNotifs = mutableListOf<NotificationDocument>()

                    for (req in requestList) {
                        val isReceiver = req.receiverUid.trim() == safeUid
                        val isSender = req.senderUid.trim() == safeUid

                        if (req.isPhotoAccessRequest()) {
                            if (isReceiver && req.status.equals(RequestDocument.STATUS_PENDING, ignoreCase = true)) {
                                pendingPhotoRequests.add(req)
                                val senderUid = req.senderUid.trim()
                                if (senderUid.isNotBlank()) {
                                    val cached = db.matrimonyProfileDao().getProfileByIdSync(senderUid)
                                    val senderName = cached?.name?.ifBlank { null }
                                        ?: req.customNote.trim().ifBlank { "Gulmate Member" }
                                    val senderPhoto = if (cached?.isPhotoLocked == true) "" else cached?.photoUrl.orEmpty()
                                    pendingBellNotifs.add(
                                        NotificationDocument(
                                            notificationId = "synth_${req.requestId}",
                                            recipientUid = safeUid,
                                            actorUid = senderUid,
                                            actorName = senderName,
                                            actorPhotoUrl = senderPhoto,
                                            type = NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST,
                                            title = "Photo Access Request",
                                            body = "$senderName requested access to view your shielded photos.",
                                            read = false,
                                            targetType = NotificationDocument.TARGET_PHOTO_ACCESS,
                                            targetId = req.requestId,
                                            profileUid = senderUid,
                                            requestId = req.requestId,
                                            actionStatus = RequestDocument.STATUS_PENDING,
                                            createdAtEpochMs = req.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                                        )
                                    )
                                }
                            }
                            if (isSender && req.status.equals(RequestDocument.STATUS_ACCEPTED, ignoreCase = true)) {
                                val targetOwnerUid = req.receiverUid.trim()
                                if (targetOwnerUid.isNotBlank()) {
                                    val existing = db.matrimonyProfileDao().getProfileByIdSync(targetOwnerUid)
                                    ensureProfileCachedInRoom(
                                        uid = targetOwnerUid,
                                        interestStatus = existing?.interestStatus ?: "NONE",
                                        isInterestSent = existing?.isInterestSent ?: false
                                    )
                                }
                            }
                            continue
                        }

                        if (isReceiver) {
                            val senderUid = req.senderUid.trim()
                            if (senderUid.isNotBlank()) {
                                when (req.status.uppercase()) {
                                    RequestDocument.STATUS_PENDING -> {
                                        pendingSenderUids.add(senderUid)
                                        ensureProfileCachedInRoom(senderUid, interestStatus = "RECEIVED", isInterestSent = false)
                                        val cached = db.matrimonyProfileDao().getProfileByIdSync(senderUid)
                                        val senderName = cached?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                                        val senderPhoto = if (cached?.isPhotoLocked == true) "" else cached?.photoUrl.orEmpty()
                                        pendingBellNotifs.add(
                                            NotificationDocument(
                                                notificationId = "synth_${req.requestId}",
                                                recipientUid = safeUid,
                                                actorUid = senderUid,
                                                actorName = senderName,
                                                actorPhotoUrl = senderPhoto,
                                                type = NotificationDocument.TYPE_CONNECTION_REQUEST,
                                                title = "New Connection Request",
                                                body = "$senderName sent you an interest & chat request.",
                                                read = false,
                                                targetType = NotificationDocument.TARGET_REQUEST,
                                                targetId = req.requestId,
                                                profileUid = senderUid,
                                                requestId = req.requestId,
                                                actionStatus = RequestDocument.STATUS_PENDING,
                                                createdAtEpochMs = req.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    RequestDocument.STATUS_ACCEPTED -> {
                                        ensureProfileCachedInRoom(senderUid, interestStatus = "ACCEPTED", isInterestSent = false)
                                    }
                                    RequestDocument.STATUS_DECLINED -> {
                                        ensureProfileCachedInRoom(senderUid, interestStatus = "DECLINED", isInterestSent = false)
                                    }
                                    RequestDocument.STATUS_CANCELLED -> {
                                        ensureProfileCachedInRoom(senderUid, interestStatus = "NONE", isInterestSent = false)
                                    }
                                }
                            }
                        }

                        if (isSender) {
                            val receiverUid = req.receiverUid.trim()
                            if (receiverUid.isNotBlank()) {
                                when (req.status.uppercase()) {
                                    RequestDocument.STATUS_PENDING -> {
                                        ensureProfileCachedInRoom(receiverUid, interestStatus = "SENT", isInterestSent = true)
                                    }
                                    RequestDocument.STATUS_ACCEPTED -> {
                                        ensureProfileCachedInRoom(receiverUid, interestStatus = "ACCEPTED", isInterestSent = true)
                                    }
                                    RequestDocument.STATUS_DECLINED -> {
                                        ensureProfileCachedInRoom(receiverUid, interestStatus = "DECLINED", isInterestSent = true)
                                    }
                                    RequestDocument.STATUS_CANCELLED -> {
                                        ensureProfileCachedInRoom(receiverUid, interestStatus = "NONE", isInterestSent = false)
                                    }
                                }
                            }
                        }
                    }

                    latestPendingRequestNotifications = pendingBellNotifs
                    publishMergedNotifications()

                    _uiState.update {
                        it.copy(pendingPhotoAccessRequests = pendingPhotoRequests.sortedByDescending { r -> r.createdAt })
                    }

                    // Authoritative Room snapshot reconciliation:
                    // Any profile in Room currently marked as "RECEIVED" that is no longer in pendingSenderUids
                    // must be reconciled so it does not remain stuck as an active pending request.
                    val roomReceived = db.matrimonyProfileDao().getReceivedInterestProfilesSync()
                    for (stale in roomReceived) {
                        if (stale.id !in pendingSenderUids) {
                            val matchingReq = requestList.find {
                                !it.isPhotoAccessRequest() &&
                                    it.receiverUid.trim() == safeUid &&
                                    it.senderUid.trim() == stale.id
                            }
                            val targetStatus = when (matchingReq?.status?.uppercase()) {
                                RequestDocument.STATUS_ACCEPTED -> "ACCEPTED"
                                RequestDocument.STATUS_DECLINED -> "DECLINED"
                                RequestDocument.STATUS_CANCELLED -> "NONE"
                                else -> "NONE"
                            }
                            db.matrimonyProfileDao().updateInterestStatus(stale.id, targetStatus, isSent = false)
                            Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Reconciled stale RECEIVED profile: ${stale.id} -> $targetStatus")
                        }
                    }

                    val finalReceived = db.matrimonyProfileDao().getReceivedInterestProfilesSync()
                    Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Final UI request count = ${finalReceived.size}")
                }
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Requests stream error: ${e.message}")
            }
        }

        matchesJob?.cancel()
        matchesJob = viewModelScope.launch {
            try {
                interactionRepository.observeMatches().collect { matchList ->
                    for (match in matchList) {
                        val otherUid = match.getOtherParticipantUid(safeUid)
                        if (otherUid.isNotBlank()) {
                            ensureProfileCachedInRoom(otherUid, interestStatus = "ACCEPTED", isInterestSent = true)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Matches stream error: ${e.message}")
            }
        }

        observeConversations()
    }

    fun stopObservingRequests() {
        Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Listener STOP UID = $currentAuthUid")
        Log.d("CONNECT_DEBUG", "[CONNECT_DEBUG] Listener cancellation")
        requestsJob?.cancel()
        requestsJob = null
        matchesJob?.cancel()
        matchesJob = null
        stopObservingConversations()
    }

    fun markNotificationAsRead(notificationId: String) {
        if (notificationId.isBlank()) return
        if (notificationId.startsWith("synth_")) {
            readSyntheticNotificationIds.add(notificationId)
        } else {
            latestFirestoreNotifications = latestFirestoreNotifications.map {
                if (it.notificationId == notificationId) it.copy(read = true) else it
            }
        }
        publishMergedNotifications()
        viewModelScope.launch {
            try {
                notificationRepository.markAsRead(notificationId)
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Failed to mark notification read: ${e.message}")
            }
        }
    }

    fun markAllNotificationsAsRead() {
        latestPendingRequestNotifications.forEach { readSyntheticNotificationIds.add(it.notificationId) }
        latestFirestoreNotifications = latestFirestoreNotifications.map { it.copy(read = true) }
        publishMergedNotifications()
        viewModelScope.launch {
            try {
                notificationRepository.markAllAsRead()
            } catch (e: Exception) {
                Log.w("MatrimonyViewModel", "Failed to mark all notifications read: ${e.message}")
            }
        }
    }

    fun stopObservingNotifications() {
        notificationsJob?.cancel()
        notificationsJob = null
        knownNotificationIds.clear()
        latestFirestoreNotifications = emptyList()
        latestPendingRequestNotifications = emptyList()
        readSyntheticNotificationIds.clear()
        isInitialNotificationEmission = true
        _uiState.update { it.copy(notifications = emptyList(), unreadNotificationsCount = 0) }
    }

    fun syncFcmToken(uid: String = currentAuthUid) {
        val safeUid = uid.trim()
        if (safeUid.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            SafeFcmManager.syncTokenToUserDocument(
                uid = safeUid,
                context = getApplication()
            )
        }
    }

    private suspend fun dispatchCloudNotification(
        notificationId: String,
        recipientUid: String,
        actorName: String,
        type: String,
        title: String,
        body: String,
        targetType: String,
        targetId: String,
        profileUid: String,
        requestId: String = "",
        conversationId: String = "",
        actionStatus: String = ""
    ) {
        val actorProfile = _uiState.value.userProfile
        val safePhotoUrl = if (actorProfile?.isPhotoLocked == true) {
            ""
        } else {
            actorProfile?.effectivePrimaryPhoto?.takeIf { it.startsWith("http") }.orEmpty()
        }
        val doc = NotificationDocument(
            notificationId = notificationId,
            recipientUid = recipientUid,
            actorUid = currentAuthUid,
            actorName = actorName,
            actorPhotoUrl = safePhotoUrl,
            type = type,
            title = title,
            body = body,
            read = false,
            targetType = targetType,
            targetId = targetId,
            profileUid = profileUid,
            conversationId = conversationId,
            requestId = requestId,
            actionStatus = actionStatus,
            createdAtEpochMs = System.currentTimeMillis()
        )
        notificationRepository.createNotification(doc)
    }

    suspend fun resolveProfileForNotification(notification: NotificationDocument): MatrimonyProfileEntity? {
        val relatedUid = notification.profileUid.ifBlank { notification.actorUid }.trim()
        if (relatedUid.isBlank()) return null

        _uiState.value.allProfiles.find { it.id == relatedUid }?.let { return it }

        return withContext(Dispatchers.IO) {
            val existing = db.matrimonyProfileDao().getProfileByIdSync(relatedUid)
            if (existing != null) return@withContext existing

            val defaultInterest = when (notification.type) {
                NotificationDocument.TYPE_CONNECTION_REQUEST,
                NotificationDocument.TYPE_CHAT_REQUEST -> "RECEIVED"
                NotificationDocument.TYPE_CONNECTION_ACCEPTED,
                NotificationDocument.TYPE_MATCH_CREATED,
                NotificationDocument.TYPE_NEW_MESSAGE -> "ACCEPTED"
                else -> "NONE"
            }
            ensureProfileCachedInRoom(
                uid = relatedUid,
                interestStatus = defaultInterest,
                isInterestSent = false
            )
            db.matrimonyProfileDao().getProfileByIdSync(relatedUid)
                ?: MatrimonyProfileEntity(
                    id = relatedUid,
                    name = notification.actorName.ifBlank { "Gulmate Member" },
                    age = 25,
                    height = "",
                    gender = "",
                    religion = "",
                    motherTongue = "",
                    caste = "",
                    city = "",
                    state = "",
                    country = "India",
                    education = "",
                    profession = "",
                    company = "",
                    annualIncome = "",
                    familyType = "",
                    familyValues = "",
                    diet = "",
                    manglik = "",
                    bio = "",
                    photoUrl = notification.actorPhotoUrl,
                    interestStatus = defaultInterest
                )
        }
    }

    private fun markLocalNotificationActionStatus(notificationId: String, actionStatus: String) {
        if (notificationId.isBlank()) return
        if (notificationId.startsWith("synth_")) {
            readSyntheticNotificationIds.add(notificationId)
        } else {
            latestFirestoreNotifications = latestFirestoreNotifications.map {
                if (it.notificationId == notificationId) {
                    it.copy(actionStatus = actionStatus, read = true)
                } else {
                    it
                }
            }
        }
        publishMergedNotifications()
    }

    fun acceptNotificationRequest(notification: NotificationDocument) {
        val actorUid = notification.profileUid.ifBlank { notification.actorUid }.trim()
        val currentUid = currentAuthUid.trim()
        if (actorUid.isBlank() || currentUid.isBlank()) return

        viewModelScope.launch {
            markLocalNotificationActionStatus(notification.notificationId, RequestDocument.STATUS_ACCEPTED)
            notificationRepository.updateNotificationActionStatus(
                notificationId = notification.notificationId,
                actionStatus = RequestDocument.STATUS_ACCEPTED,
                markRead = true
            )

            if (notification.type == NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST) {
                val requestId = notification.requestId.ifBlank {
                    RequestDocument.buildPhotoAccessRequestId(actorUid, currentUid)
                }
                val matchedReq = _uiState.value.pendingPhotoAccessRequests.find {
                    it.requestId == requestId || it.senderUid == actorUid
                } ?: RequestDocument(
                    requestId = requestId,
                    senderUid = actorUid,
                    receiverUid = currentUid,
                    status = RequestDocument.STATUS_PENDING,
                    customNote = notification.actorName.ifBlank { "Gulmate Member" },
                    type = RequestDocument.TYPE_PHOTO_ACCESS
                )
                acceptPhotoAccessRequest(matchedReq)
            } else {
                val profile = resolveProfileForNotification(notification)
                if (profile != null) {
                    acceptInterest(profile)
                }
            }
        }
    }

    fun declineNotificationRequest(notification: NotificationDocument) {
        val actorUid = notification.profileUid.ifBlank { notification.actorUid }.trim()
        val currentUid = currentAuthUid.trim()
        if (actorUid.isBlank() || currentUid.isBlank()) return

        viewModelScope.launch {
            markLocalNotificationActionStatus(notification.notificationId, RequestDocument.STATUS_DECLINED)
            notificationRepository.updateNotificationActionStatus(
                notificationId = notification.notificationId,
                actionStatus = RequestDocument.STATUS_DECLINED,
                markRead = true
            )

            if (notification.type == NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST) {
                val requestId = notification.requestId.ifBlank {
                    RequestDocument.buildPhotoAccessRequestId(actorUid, currentUid)
                }
                val matchedReq = _uiState.value.pendingPhotoAccessRequests.find {
                    it.requestId == requestId || it.senderUid == actorUid
                } ?: RequestDocument(
                    requestId = requestId,
                    senderUid = actorUid,
                    receiverUid = currentUid,
                    status = RequestDocument.STATUS_PENDING,
                    customNote = notification.actorName.ifBlank { "Gulmate Member" },
                    type = RequestDocument.TYPE_PHOTO_ACCESS
                )
                declinePhotoAccessRequest(matchedReq)
            } else {
                val profile = resolveProfileForNotification(notification)
                if (profile != null) {
                    declineInterest(profile)
                }
            }
        }
    }

    fun openProfileSetupFlow() {
        _uiState.update { it.copy(showProfileSetupFlow = true) }
    }

    fun saveUserProfile(profile: UserProfileEntity, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                val previous = _uiState.value.userProfile
                val safeUserId = currentAuthUid.ifBlank { profile.authUserId }.trim()
                if (safeUserId.isBlank()) {
                    Log.w("MatrimonyViewModel", "Cannot save profile: User not authenticated")
                    showToast("❌ Please sign in to save profile changes.")
                    return@launch
                }

                // 1. Upload ALL remaining local content:// or file:// URIs to Firebase Storage BEFORE saving Room/Firestore
                val slotPairs = profile.allGalleryPhotos.mapIndexed { idx, uri -> (idx + 1) to uri }
                val uploadingSlots = slotPairs
                    .filter { FirebaseStoragePhotoUploader.isLocalUriOrPath(it.second) }
                    .map { it.first }
                    .toSet()

                _uiState.update {
                    it.copy(
                        isSavingProfile = true,
                        profileSaveError = null,
                        photoUploadError = null,
                        uploadingPhotoSlots = uploadingSlots
                    )
                }

                val uploadOutcome = photoUploader.uploadGallerySlots(
                    context = getApplication(),
                    uid = safeUserId,
                    slotUris = slotPairs
                ).getOrElse { err ->
                    val errMsg = err.message ?: "Failed to upload photos to cloud storage. Changes not saved."
                    Log.e("MatrimonyViewModel", "saveUserProfile aborted due to photo upload failure: $errMsg", err)
                    _uiState.update {
                        it.copy(
                            isSavingProfile = false,
                            uploadingPhotoSlots = emptySet(),
                            profileSaveError = errMsg,
                            photoUploadError = errMsg
                        )
                    }
                    showToast("❌ $errMsg")
                    return@launch
                }

                val uploadedGallery = uploadOutcome.uploadedUrls

                // 2. Delete cloud photos removed by the user after replacement uploads succeed
                if (previous != null) {
                    val removedUrls = previous.allGalleryPhotos.filter { it !in uploadedGallery }
                    for (removedUrl in removedUrls) {
                        if (FirebaseStoragePhotoUploader.isRemoteHttpUrl(removedUrl)) {
                            storageRepository.deletePhoto(safeUserId, removedUrl)
                        }
                    }
                }

                // 3. Remap shielded photos and preserve lock/allowedViewerUids strictly with HTTPS URLs
                val preservedShielded = profile.shieldedPhotoUrlsList
                    .map { raw -> uploadOutcome.localToRemoteUrlMap[raw] ?: raw }
                    .filter { it in uploadedGallery }
                    .distinct()

                val updated = profile.copy(
                    authUserId = safeUserId,
                    photo1 = uploadedGallery.getOrNull(0).orEmpty(),
                    photo2 = uploadedGallery.getOrNull(1).orEmpty(),
                    photo3 = uploadedGallery.getOrNull(2).orEmpty(),
                    additionalPhotoUrls = if (uploadedGallery.size > 3) uploadedGallery.drop(3).joinToString(",") else "",
                    shieldedPhotoUrls = preservedShielded.joinToString(","),
                    isPhotoLocked = if (preservedShielded.isNotEmpty()) true else profile.isPhotoLocked,
                    isProfileCompleted = true,
                    isLoggedIn = true,
                    isVerified = if (uploadedGallery.isEmpty()) false else profile.isVerified
                )

                // 4. Sync public_profiles/{uid}, detailed_profiles/{uid}, private_details/{uid}, and users/{uid}
                withContext(Dispatchers.IO) {
                    profileSyncManager.syncPublicProfileEdit(safeUserId, updated, replacePhotos = true)
                    profileSyncManager.syncDetailedProfileEdit(safeUserId, updated, replacePhotos = true)
                    profileSyncManager.syncPrivateDetailsEdit(safeUserId, updated)
                    profileSyncManager.syncAccountMetadata(safeUserId, updated)
                }

                // 5. Update local Room cache strictly with resolved HTTPS URLs
                repository.updateUserProfile(updated)
                _uiState.update {
                    it.copy(
                        userProfile = updated,
                        showProfileSetupFlow = false,
                        isSavingProfile = false,
                        uploadingPhotoSlots = emptySet(),
                        isPhotoPrivacyShieldActive = updated.isPhotoLocked,
                        profileSaveError = null,
                        photoUploadError = null
                    )
                }

                val defaultTargetGender = if (updated.gender == "GROOM") "BRIDE" else "GROOM"
                setGenderFilter(defaultTargetGender)

                showToast("✅ Profile updated and synced to cloud!")
                onComplete()
            } catch (e: Exception) {
                val errMsg = "Failed to save profile: ${e.localizedMessage ?: "Unknown error"}"
                Log.e("MatrimonyViewModel", errMsg, e)
                _uiState.update {
                    it.copy(
                        isSavingProfile = false,
                        uploadingPhotoSlots = emptySet(),
                        profileSaveError = errMsg
                    )
                }
                showToast("❌ $errMsg")
            }
        }
    }

    fun toggleFilterDialog(show: Boolean) {
        _uiState.update { it.copy(showFilterDialog = show) }
    }

    fun toggleUpgradeDialog(show: Boolean) {
        _uiState.update { it.copy(showUpgradeDialog = show) }
    }

    fun togglePrivacyPolicyDialog(show: Boolean) {
        _uiState.update { it.copy(showPrivacyPolicyDialog = show) }
    }

    fun toggleAboutUsDialog(show: Boolean) {
        _uiState.update { it.copy(showAboutUsDialog = show) }
    }

    fun toggleDeleteAccountDialog(show: Boolean) {
        _uiState.update { it.copy(showDeleteAccountDialog = show) }
    }

    fun toggleReAuthenticationDialog(show: Boolean) {
        _uiState.update { it.copy(showReAuthenticationDialog = show) }
    }

    fun togglePhotoPrivacyShield(isLocked: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentProfile = _uiState.value.userProfile
            val currentUid = FirebaseAuth.getInstance().currentUser?.uid 
                ?: currentProfile?.authUserId?.takeIf { it.isNotBlank() }
                ?: ""

            val photos = currentProfile?.allGalleryPhotos ?: emptyList()
            val newShielded = if (isLocked) photos else emptyList()

            // 1. Update local Room profile
            if (currentProfile != null) {
                val updated = currentProfile.copy(
                    isPhotoLocked = isLocked,
                    shieldedPhotoUrls = newShielded.joinToString(",")
                )
                repository.updateUserProfile(updated)
                _uiState.update { it.copy(userProfile = updated, isPhotoPrivacyShieldActive = isLocked) }
            }

            // 2. Atomically update Firestore users/{uid} and public_profiles/{uid}
            if (currentUid.isNotBlank() && !currentUid.startsWith("USER_MY_PROFILE")) {
                val res = firestoreRepository.updatePhotoLock(currentUid, isLocked, newShielded)
                if (res is FirestoreResult.Success) {
                    Log.d("MatrimonyViewModel", "Photo privacy shield atomically updated to $isLocked for UID: $currentUid")
                } else if (res is FirestoreResult.Error) {
                    Log.w("MatrimonyViewModel", "Firestore updatePhotoLock warning: ${res.message}")
                }
            }

            withContext(Dispatchers.Main) {
                showToast(
                    if (isLocked) "Photo Privacy Shield Enabled (Photos Protected)"
                    else "Photo Privacy Shield Disabled (All Photos Public)"
                )
            }
        }
    }

    fun toggleIndividualPhotoShield(photoUrl: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentProfile = _uiState.value.userProfile ?: return@launch
            val currentUid = FirebaseAuth.getInstance().currentUser?.uid 
                ?: currentProfile.authUserId.takeIf { it.isNotBlank() }
                ?: ""

            val effectiveInitialShielded = if (currentProfile.shieldedPhotoUrlsList.isNotEmpty()) {
                currentProfile.shieldedPhotoUrlsList
            } else if (currentProfile.isPhotoLocked) {
                currentProfile.allGalleryPhotos
            } else {
                emptyList()
            }
            val currentShielded = effectiveInitialShielded.toMutableList()
            val trimmedTarget = photoUrl.trim()
            if (currentShielded.any { it.trim() == trimmedTarget }) {
                currentShielded.removeAll { it.trim() == trimmedTarget }
            } else if (trimmedTarget.isNotBlank()) {
                currentShielded.add(trimmedTarget)
            }
            val isLocked = currentShielded.isNotEmpty()
            val updated = currentProfile.copy(
                isPhotoLocked = isLocked,
                shieldedPhotoUrls = currentShielded.joinToString(",")
            )
            repository.updateUserProfile(updated)
            _uiState.update { it.copy(userProfile = updated, isPhotoPrivacyShieldActive = isLocked) }

            if (currentUid.isNotBlank() && !currentUid.startsWith("USER_MY_PROFILE")) {
                firestoreRepository.updatePhotoLock(currentUid, isLocked, currentShielded)
            }

            withContext(Dispatchers.Main) {
                val status = if (currentShielded.any { it.trim() == trimmedTarget }) "Shielded (Private to Members)" else "Public (Visible)"
                showToast("Photo status updated: $status")
            }
        }
    }

    fun requestPhotoAccess(targetProfile: MatrimonyProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentProfile = _uiState.value.userProfile
            val currentUid = (FirebaseAuth.getInstance().currentUser?.uid ?: currentProfile?.authUserId.orEmpty()).trim()
            val targetUid = targetProfile.id.trim()
            val currentName = currentProfile?.name?.ifBlank { "A Gulmate Member" } ?: "A Gulmate Member"

            var toastMsg = "Photo access request sent to ${targetProfile.name}."
            if (currentUid.isNotBlank() && targetUid.isNotBlank() && currentUid != targetUid) {
                try {
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val requestId = RequestDocument.buildPhotoAccessRequestId(currentUid, targetUid)
                    val requestRef = firestore.collection(com.example.data.firebase.firestore.FirestoreCollections.REQUESTS).document(requestId)
                    val existingSnap = try {
                        requestRef.get().await()
                    } catch (_: Exception) {
                        null
                    }
                    val now = System.currentTimeMillis()
                    if (existingSnap != null && existingSnap.exists()) {
                        val existingStatus = existingSnap.getString("status") ?: ""
                        when (existingStatus.uppercase()) {
                            RequestDocument.STATUS_PENDING -> {
                                val lastNotified = photoAccessNotificationCooldowns[targetUid] ?: 0L
                                if (now - lastNotified >= 60_000L) {
                                    photoAccessNotificationCooldowns[targetUid] = now
                                    dispatchCloudNotification(
                                        notificationId = "${targetUid}_${NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST}_${currentUid}_${requestId}",
                                        recipientUid = targetUid,
                                        actorName = currentName,
                                        type = NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST,
                                        title = "Photo Access Request",
                                        body = "$currentName requested access to view your shielded photos.",
                                        targetType = NotificationDocument.TARGET_PHOTO_ACCESS,
                                        targetId = requestId,
                                        profileUid = currentUid,
                                        requestId = requestId,
                                        actionStatus = RequestDocument.STATUS_PENDING
                                    )
                                }
                                toastMsg = "Photo access request already pending for ${targetProfile.name}."
                            }
                            RequestDocument.STATUS_ACCEPTED -> {
                                val existingRoom = db.matrimonyProfileDao().getProfileByIdSync(targetUid)
                                ensureProfileCachedInRoom(
                                    uid = targetUid,
                                    interestStatus = existingRoom?.interestStatus ?: "NONE",
                                    isInterestSent = existingRoom?.isInterestSent ?: false
                                )
                                toastMsg = "Photo access already granted by ${targetProfile.name}."
                            }
                            else -> {
                                requestRef.update(
                                    mapOf<String, Any?>(
                                        "type" to RequestDocument.TYPE_PHOTO_ACCESS,
                                        "status" to RequestDocument.STATUS_PENDING,
                                        "customNote" to currentName.take(300),
                                        "createdAt" to now,
                                        "updatedAt" to now,
                                        "resolvedAt" to null
                                    )
                                ).await()
                                dispatchCloudNotification(
                                    notificationId = "${targetUid}_${NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST}_${currentUid}_${requestId}",
                                    recipientUid = targetUid,
                                    actorName = currentName,
                                    type = NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST,
                                    title = "Photo Access Request",
                                    body = "$currentName requested access to view your shielded photos.",
                                    targetType = NotificationDocument.TARGET_PHOTO_ACCESS,
                                    targetId = requestId,
                                    profileUid = currentUid,
                                    requestId = requestId,
                                    actionStatus = RequestDocument.STATUS_PENDING
                                )
                            }
                        }
                    } else {
                        val requestDoc = hashMapOf<String, Any?>(
                            "requestId" to requestId,
                            "type" to RequestDocument.TYPE_PHOTO_ACCESS,
                            "senderUid" to currentUid,
                            "receiverUid" to targetUid,
                            "status" to RequestDocument.STATUS_PENDING,
                            "customNote" to currentName.take(300),
                            "createdAt" to now,
                            "updatedAt" to now,
                            "resolvedAt" to null
                        )
                        requestRef.set(requestDoc).await()
                        dispatchCloudNotification(
                            notificationId = "${targetUid}_${NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST}_${currentUid}_${requestId}",
                            recipientUid = targetUid,
                            actorName = currentName,
                            type = NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST,
                            title = "Photo Access Request",
                            body = "$currentName requested access to view your shielded photos.",
                            targetType = NotificationDocument.TARGET_PHOTO_ACCESS,
                            targetId = requestId,
                            profileUid = currentUid,
                            requestId = requestId,
                            actionStatus = RequestDocument.STATUS_PENDING
                        )
                    }
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Firestore photo access request error: ${e.message}")
                }
            }

            withContext(Dispatchers.Main) {
                showToast(toastMsg)
            }
        }
    }

    fun acceptPhotoAccessRequest(request: RequestDocument) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentProfile = _uiState.value.userProfile
            val ownerUid = (FirebaseAuth.getInstance().currentUser?.uid ?: currentProfile?.authUserId.orEmpty()).trim()
            val viewerUid = request.senderUid.trim()
            if (ownerUid.isBlank() || viewerUid.isBlank()) return@launch

            val acceptRes = interactionRepository.acceptRequest(request.requestId)
            if (acceptRes is FirestoreResult.Success) {
                val grantRes = firestoreRepository.grantPhotoAccess(ownerUid, viewerUid)
                if (grantRes is FirestoreResult.Success && currentProfile != null) {
                    val updatedAllowed = (currentProfile.allowedViewerUidsList + viewerUid).distinct().joinToString(",")
                    val updatedProfile = currentProfile.copy(allowedViewerUids = updatedAllowed)
                    repository.updateUserProfile(updatedProfile)
                    _uiState.update { state ->
                        state.copy(
                            userProfile = updatedProfile,
                            pendingPhotoAccessRequests = state.pendingPhotoAccessRequests.filterNot { it.requestId == request.requestId }
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            pendingPhotoAccessRequests = state.pendingPhotoAccessRequests.filterNot { it.requestId == request.requestId }
                        )
                    }
                }
                notificationRepository.updateNotificationStatusByRequestId(
                    requestId = request.requestId,
                    actionStatus = RequestDocument.STATUS_ACCEPTED
                )
                val ownerName = currentProfile?.name?.ifBlank { "Gulmate Member" } ?: "Gulmate Member"
                dispatchCloudNotification(
                    notificationId = "${viewerUid}_${NotificationDocument.TYPE_PHOTO_ACCESS_ACCEPTED}_${ownerUid}_${request.requestId}",
                    recipientUid = viewerUid,
                    actorName = ownerName,
                    type = NotificationDocument.TYPE_PHOTO_ACCESS_ACCEPTED,
                    title = "Photo Access Granted!",
                    body = "$ownerName allowed you to view their shielded photos.",
                    targetType = NotificationDocument.TARGET_PHOTO_ACCESS,
                    targetId = request.requestId,
                    profileUid = ownerUid,
                    requestId = request.requestId,
                    actionStatus = RequestDocument.STATUS_ACCEPTED
                )
                withContext(Dispatchers.Main) {
                    val requesterName = request.customNote.ifBlank { "Member" }
                    showToast("Photo access granted to $requesterName.")
                }
            } else if (acceptRes is FirestoreResult.Error) {
                withContext(Dispatchers.Main) {
                    showToast(acceptRes.exception.message ?: "Could not approve photo access request.")
                }
            }
        }
    }

    fun declinePhotoAccessRequest(request: RequestDocument) {
        viewModelScope.launch(Dispatchers.IO) {
            val declineRes = interactionRepository.declineRequest(request.requestId)
            if (declineRes is FirestoreResult.Success) {
                notificationRepository.updateNotificationStatusByRequestId(
                    requestId = request.requestId,
                    actionStatus = RequestDocument.STATUS_DECLINED
                )
                _uiState.update { state ->
                    state.copy(
                        pendingPhotoAccessRequests = state.pendingPhotoAccessRequests.filterNot { it.requestId == request.requestId }
                    )
                }
                withContext(Dispatchers.Main) {
                    showToast("Photo access request declined.")
                }
            }
        }
    }

    /**
     * Diagnostic inspection function verifying Firestore `public_profiles/{uid}` document schema,
     * `'photos'` / `'photoUrls'` / `'profilePhotoUrl'` HTTPS URLs, and app retrieval parity.
     */
    suspend fun inspectPublicProfileDiagnostics(
        uid: String
    ): com.example.data.firebase.discovery.PublicProfileDiagnosticReport {
        return com.example.data.firebase.discovery.PublicProfileDiagnostics.inspectPublicProfile(
            uid = uid,
            firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        )
    }

    fun confirmReAuthenticationAndDelete(passwordOrOtp: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(showReAuthenticationDialog = false, isAuthenticating = true) }
            val currentUser = FirebaseAuth.getInstance().currentUser
            if (currentUser != null && passwordOrOtp.isNotBlank()) {
                try {
                    val email = currentUser.email
                    if (!email.isNullOrBlank()) {
                        val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, passwordOrOtp)
                        currentUser.reauthenticate(credential).await()
                    }
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Reauthentication attempt error: ${e.message}")
                }
            }
            deleteUserAccountAndData()
        }
    }

    private val isAccountDeletionInProgress = java.util.concurrent.atomic.AtomicBoolean(false)

    fun deleteUserAccountAndData() {
        if (!isAccountDeletionInProgress.compareAndSet(false, true)) {
            showToast("Account deletion is already in progress.")
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAuthenticating = true,
                    showDeleteAccountDialog = false
                )
            }

            // 1. Cancel all active jobs and listeners
            photoUploadJobs.values.forEach { it.cancel() }
            photoUploadJobs.clear()
            closeActiveChat()
            stopObservingNotifications()

            val currentUser = FirebaseAuth.getInstance().currentUser
            val uid = currentUser?.uid ?: _uiState.value.userProfile?.authUserId.orEmpty()

            try {
                // 2. Comprehensive cleanup in Firestore: delete users/{uid}, public_profiles/{uid}, detailed_profiles/{uid}, private_details/{uid}
                if (uid.isNotBlank() && !uid.startsWith("USER_MY_PROFILE")) {
                    try {
                        firestoreRepository.deleteProfile(uid)
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Firestore deleteProfile error: ${e.message}")
                    }

                    // Clean up user photos from Firebase Storage
                    try {
                        storageRepository.deletePhoto(uid, "users/$uid/photos/profile_1.jpg")
                        storageRepository.deletePhoto(uid, "users/$uid/photos/profile_2.jpg")
                        storageRepository.deletePhoto(uid, "users/$uid/photos/profile_3.jpg")
                        storageRepository.deletePhoto(uid, "users/$uid/photos/selfie_verification.jpg")
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Storage deletePhoto error: ${e.message}")
                    }
                }

                // 3. Delete Firebase Auth account with FirebaseAuthRecentLoginRequiredException handling
                if (currentUser != null) {
                    try {
                        currentUser.delete().await()
                        CrashlyticsManager.log("Account successfully deleted by Firebase Auth for UID: $uid")
                    } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
                        Log.w("MatrimonyViewModel", "Recent login required: ${e.message}")
                        _uiState.update {
                            it.copy(
                                isAuthenticating = false,
                                showReAuthenticationDialog = true
                            )
                        }
                        showToast("⚠️ Security Check: Recent login required. Please confirm your credentials to delete your account.")
                        isAccountDeletionInProgress.set(false)
                        return@launch
                    } catch (e: Exception) {
                        Log.w("MatrimonyViewModel", "Direct auth delete error, falling back to service: ${e.message}")
                        try {
                            accountDeletionService.executeAccountDeletion()
                        } catch (_: Exception) {}
                    }
                }

                CrashlyticsManager.clearUserId()

                // 4. Clear local Room database tables completely
                try {
                    repository.clearUserProfile()
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Clear user profile error: ${e.message}")
                }
                try {
                    repository.clearAllProfiles()
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Clear all profiles error: ${e.message}")
                }
                try {
                    repository.clearAllMessages()
                } catch (e: Exception) {
                    Log.w("MatrimonyViewModel", "Clear all messages error: ${e.message}")
                }

                // 5. Terminate Firebase sessions and listeners
                lastObservedUid = null
                closeActiveChat()
                stopObservingNotifications()
                stopObservingRequests()
                try {
                    firebasePhoneAuthService.signOut()
                } catch (_: Exception) {}
                try {
                    FirebaseAuth.getInstance().signOut()
                } catch (_: Exception) {}

                // 6. Reset UI state to clean logged-out state
                _uiState.update {
                    it.copy(
                        userProfile = null,
                        isLoggedIn = false,
                        isAuthenticating = false,
                        showDeleteAccountDialog = false,
                        showReAuthenticationDialog = false,
                        allProfiles = emptyList(),
                        filteredProfiles = emptyList(),
                        paginatedProfiles = emptyList(),
                        shortlistedProfiles = emptyList(),
                        sentInterests = emptyList(),
                        receivedInterests = emptyList(),
                        acceptedMatches = emptyList(),
                        recentConversations = emptyList(),
                        notifications = emptyList(),
                        unreadNotificationsCount = 0,
                        selectedProfile = null,
                        showOnboardingFlow = false,
                        showProfileSetupFlow = false,
                        showOtpVerificationStep = false,
                        pendingOtpEmailOrPhone = "",
                        pendingOtpRequestId = "",
                        authError = null,
                        authSuccessMsg = null
                    )
                }
                showToast("Your account and data have been completely deleted.")
            } catch (e: Exception) {
                _uiState.update { it.copy(isAuthenticating = false) }
                CrashlyticsManager.recordException(e)
                showToast("❌ Account deletion failed. Please try again.")
            } finally {
                isAccountDeletionInProgress.set(false)
            }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    private fun normalizeReligion(religionStr: String): String {
        if (religionStr.isBlank()) return ""
        val cleaned = religionStr.trim().lowercase().replace("\\s+".toRegex(), " ")
        return when {
            cleaned.contains("hindu") -> "hindu"
            cleaned.contains("muslim") || cleaned.contains("islam") -> "muslim"
            cleaned.contains("christian") -> "christian"
            cleaned.contains("sikh") -> "sikh"
            cleaned.contains("jain") -> "jain"
            cleaned.contains("buddhist") || cleaned.contains("buddhism") -> "buddhist"
            cleaned.contains("parsi") || cleaned.contains("zoroastrian") -> "parsi"
            else -> cleaned
        }
    }

    private fun getNormalizedGenderCategory(rawGender: String): String {
        if (rawGender.isBlank()) return "GROOM"
        val clean = rawGender.trim().uppercase()
        return when {
            clean in listOf("GROOM", "MALE", "MAN", "M", "BOY") -> "GROOM"
            clean in listOf("BRIDE", "FEMALE", "WOMAN", "F", "GIRL") -> "BRIDE"
            else -> clean
        }
    }

    private data class ComputedMatchFeed(
        val profiles: List<MatrimonyProfileEntity>,
        val aiSummaries: Map<String, AiMatchSummary>,
        val distances: Map<String, Double>
    )

    fun currentMatchFilterCriteria(): MatchFilterCriteria = _uiState.value.toMatchFilterCriteria()

    private fun MatrimonyUiState.toMatchFilterCriteria(): MatchFilterCriteria = MatchFilterCriteria(
        religionMode = religionFilterMode,
        specificReligion = if (religionFilterMode == ReligionFilterMode.SPECIFIC) religionFilter else "",
        distanceKm = distanceFilterKm,
        maritalStatuses = selectedMaritalStatuses,
        minAge = ageMinFilter,
        maxAge = ageMaxFilter,
        profession = professionFilter,
        city = cityFilter,
        caste = casteFilter,
        education = educationFilter,
        isVerifiedOnly = isVerifiedOnlyFilter
    )

    private fun computeMatchFeed(
        all: List<MatrimonyProfileEntity>,
        currentUser: UserProfileEntity?,
        gender: String,
        query: String,
        criteria: MatchFilterCriteria,
        blockedIds: Set<String>,
        isAiMatchActive: Boolean
    ): ComputedMatchFeed {
        val result = MatchFilterAndAiEngine.filterMatches(
            all = all,
            currentUser = currentUser,
            genderFilter = gender,
            query = query,
            criteria = criteria,
            blockedIds = blockedIds
        )
        if (!isAiMatchActive) {
            return ComputedMatchFeed(
                profiles = result.filteredProfiles,
                aiSummaries = emptyMap(),
                distances = result.distancesByProfileId
            )
        }

        val summaries = LinkedHashMap<String, AiMatchSummary>()
        val scored = result.filteredProfiles.map { candidate ->
            val dist = result.distancesByProfileId[candidate.id]
            val summary = MatchFilterAndAiEngine.computeAiMatchSummary(
                user = currentUser,
                candidate = candidate,
                distanceKm = dist
            )
            summaries[candidate.id] = summary
            candidate to summary
        }
            .sortedByDescending { it.second.matchPercentage }
            .map { it.first }

        return ComputedMatchFeed(
            profiles = scored,
            aiSummaries = summaries,
            distances = result.distancesByProfileId
        )
    }

    override fun onCleared() {
        super.onCleared()
        closeActiveChat()
        stopObservingNotifications()
        stopObservingRequests()
        try {
            FirebaseAuth.getInstance().removeAuthStateListener(authStateListener)
        } catch (_: Exception) {}
    }

    companion object {
        internal fun resolveUpdatedShieldedUrlsOnUpload(
            current: UserProfileEntity,
            isGlobalPrivacyShieldActive: Boolean,
            oldSlotUrl: String,
            downloadUrl: String,
            cleanedGallery: List<String>
        ): List<String> {
            val existingGallery = current.allGalleryPhotos
            val existingShielded = current.shieldedPhotoUrlsList
            val allExistingShielded = existingGallery.isNotEmpty() && existingGallery.all { g ->
                existingShielded.any { it.trim() == g.trim() }
            }
            val shouldAutoShieldNewPhoto = current.isPhotoLocked ||
                isGlobalPrivacyShieldActive ||
                allExistingShielded

            val remapped = existingShielded
                .map { url -> if (oldSlotUrl.isNotBlank() && url.trim() == oldSlotUrl.trim()) downloadUrl else url.trim() }
                .filter { it in cleanedGallery }

            return (if (shouldAutoShieldNewPhoto && downloadUrl.isNotBlank()) {
                remapped + downloadUrl
            } else {
                remapped
            }).filter { it in cleanedGallery }.distinct()
        }

        internal fun resolveMarkUserVerifiedProfile(
            current: UserProfileEntity,
            isVerified: Boolean,
            confidence: Int = 95,
            reason: String = "",
            repairedPrimaryPhotoUrl: String = "",
            resolvedPhotoUrls: List<String> = emptyList(),
            selfieStorageUrl: String = ""
        ): UserProfileEntity {
            val rawMergedPhotos = buildList {
                if (repairedPrimaryPhotoUrl.isNotBlank()) add(repairedPrimaryPhotoUrl.trim())
                resolvedPhotoUrls.forEach { if (it.isNotBlank() && !contains(it.trim())) add(it.trim()) }
                current.allGalleryPhotos.forEach { if (it.isNotBlank() && !contains(it.trim())) add(it.trim()) }
            }
            val hasNetworkPhotos = rawMergedPhotos.any { com.example.util.PhotoUrlNormalizer.isNetworkPhotoUrl(it) }
            val mergedPhotos = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
                rawMergedPhotos,
                isRemoteCandidate = hasNetworkPhotos
            )
            val preserveExistingBadge = current.isVerified && !isVerified
            val effectiveIsVerified = current.isVerified || isVerified
            return current.copy(
                photo1 = mergedPhotos.getOrNull(0) ?: current.photo1,
                photo2 = mergedPhotos.getOrNull(1) ?: current.photo2,
                photo3 = mergedPhotos.getOrNull(2) ?: current.photo3,
                additionalPhotoUrls = if (mergedPhotos.size > 3) mergedPhotos.drop(3).joinToString(",") else current.additionalPhotoUrls,
                selfiePhoto = if (preserveExistingBadge) current.selfiePhoto else selfieStorageUrl.ifBlank { current.selfiePhoto },
                isVerified = effectiveIsVerified,
                isPhotoVerified = current.isPhotoVerified || isVerified,
                photoMatchScore = when {
                    preserveExistingBadge -> current.photoMatchScore
                    isVerified -> confidence.coerceAtLeast(72)
                    else -> confidence
                },
                verificationReason = when {
                    preserveExistingBadge -> current.verificationReason
                    reason.isNotBlank() -> reason
                    isVerified -> "Verified Member via Live CameraX Selfie ($confidence% match)"
                    else -> "Verification Pending"
                }
            )
        }
    }
}
