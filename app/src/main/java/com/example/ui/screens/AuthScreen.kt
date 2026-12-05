package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.PhoneNumberValidator
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen
import kotlinx.coroutines.delay

/**
 * Production-ready Bandhan Matrimony Authentication Screen.
 *
 * Exclusively provides Firebase Phone Authentication (+91 Indian Mobile Number + 6-Digit SMS OTP).
 * All legacy mechanisms (Email/Password, Email OTP, Mock OTP) have been
 * completely removed per security policy.
 */
@Composable
fun AuthScreen(
    onRequestFreshInstallPermissions: () -> Unit = {},
    isAuthenticating: Boolean = false,
    authError: String? = null,
    authSuccessMsg: String? = null,
    showOtpVerificationStep: Boolean = false,
    pendingOtpEmailOrPhone: String = "",
    onOpenOnboardingFlow: (() -> Unit)? = null,
    onSendLoginPhoneOtp: (phone: String, onSent: (String) -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _ -> },
    onVerifyLoginPhoneOtp: (verificationId: String, otpCode: String, phone: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onCancelOtpStep: () -> Unit = {},
    onClearError: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Mobile Phone OTP Login state
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var phoneValidationError by remember { mutableStateOf<String?>(null) }
    var verificationIdState by rememberSaveable { mutableStateOf("") }
    var otpCodeInput by rememberSaveable { mutableStateOf("") }
    var isSendingOtp by remember { mutableStateOf(false) }
    var isVerifyingOtp by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    // Ensure loading indicators clear if state updates while returning from RecaptchaActivity
    LaunchedEffect(showOtpVerificationStep, authError) {
        if (showOtpVerificationStep || authError != null) {
            isSendingOtp = false
        }
        if (authError != null) {
            isVerifyingOtp = false
        }
    }

    // Resend countdown timer (60s)
    var resendCooldown by rememberSaveable { mutableIntStateOf(60) }

    LaunchedEffect(showOtpVerificationStep) {
        if (showOtpVerificationStep) {
            resendCooldown = 60
            while (resendCooldown > 0) {
                delay(1000L)
                resendCooldown--
            }
        }
    }

    // Intercept back button when on OTP verification step
    BackHandler(enabled = showOtpVerificationStep) {
        onCancelOtpStep()
        otpCodeInput = ""
        localError = null
    }

    val displayError = localError ?: authError?.let { sanitizeAuthError(it) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("auth_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ==========================================
            // 1. ROYAL HEADER BANNER
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MatrimonyBurgundy,
                                Color(0xFF4A0A1C)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(top = 32.dp, bottom = 28.dp, start = 20.dp, end = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                ) {
                    // Royal Emblem
                    Surface(
                        shape = CircleShape,
                        color = GoldAccent.copy(alpha = 0.2f),
                        border = BorderStroke(1.5.dp, GoldAccent),
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "GULMATE",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 2.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Find Your Soulmate",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = GoldAccent.copy(alpha = 0.95f),
                        letterSpacing = 0.5.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Trust Badges Pill
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = VerifiedGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "100% Verified Profiles • 100% Confidential",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // ==========================================
            // 2. MAIN CARD: PHONE NUMBER & OTP
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Global Error Banner
                AnimatedVisibility(
                    visible = displayError != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (displayError != null) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Error,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = displayError,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            localError = null
                                            onClearError()
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (displayError.contains("Account does not exist", ignoreCase = true)) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            localError = null
                                            onClearError()
                                            onOpenOnboardingFlow?.invoke()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("button_error_create_account"),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                                    ) {
                                        Text("Create Account", fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Global Success Banner
                AnimatedVisibility(
                    visible = authSuccessMsg != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (authSuccessMsg != null) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = VerifiedGreen.copy(alpha = 0.12f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = VerifiedGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = authSuccessMsg,
                                    color = VerifiedGreen,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp)
                    ) {
                        if (!showOtpVerificationStep) {
                            // ==========================================
                            // STAGE 1: ENTER INDIAN MOBILE NUMBER (+91)
                            // ==========================================
                            Text(
                                text = "Log In with Mobile Number",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Enter your 10-digit Indian mobile number to receive a secure Firebase SMS OTP.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            // Phone Number Field with +91 Indian Prefix
                            val isPhoneFormatValid = phoneInput.length == 10 && phoneInput.firstOrNull() in listOf('6', '7', '8', '9')

                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { input ->
                                    val cleaned = PhoneNumberValidator.extractClean10Digits(input)
                                    phoneInput = cleaned
                                    phoneValidationError = null
                                    localError = null
                                },
                                label = { Text("Mobile Number") },
                                placeholder = { Text("Enter 10-digit number") },
                                leadingIcon = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 12.dp, end = 8.dp)
                                    ) {
                                        Text(
                                            text = "🇮🇳 +91",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MatrimonyBurgundy
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(20.dp)
                                                .background(Color.LightGray)
                                        )
                                    }
                                },
                                trailingIcon = {
                                    if (isPhoneFormatValid) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Valid Mobile Number",
                                            tint = VerifiedGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                isError = phoneValidationError != null,
                                supportingText = {
                                    if (phoneValidationError != null) {
                                        Text(
                                            text = phoneValidationError ?: "",
                                            color = MaterialTheme.colorScheme.error,
                                            fontSize = 12.sp
                                        )
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_phone_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MatrimonyBurgundy,
                                    focusedLabelColor = MatrimonyBurgundy,
                                    cursorColor = MatrimonyBurgundy
                                )
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Action: Send OTP
                            Button(
                                onClick = {
                                    val normRes = PhoneNumberValidator.normalizeIndianPhoneNumber(phoneInput)
                                    if (normRes.isFailure) {
                                        phoneValidationError = normRes.exceptionOrNull()?.message ?: "Please enter a valid 10-digit Indian mobile number"
                                        return@Button
                                    }
                                    val normalized = normRes.getOrThrow()
                                    isSendingOtp = true
                                    localError = null
                                    onClearError()
                                    onSendLoginPhoneOtp(
                                        normalized,
                                        { vId ->
                                            isSendingOtp = false
                                            verificationIdState = vId
                                        },
                                        { err ->
                                            isSendingOtp = false
                                            localError = err
                                        }
                                    )
                                },
                                enabled = isPhoneFormatValid && !isSendingOtp && !isAuthenticating,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("button_send_phone_otp"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MatrimonyBurgundy,
                                    disabledContainerColor = MatrimonyBurgundy.copy(alpha = 0.4f)
                                )
                            ) {
                                if (isSendingOtp || isAuthenticating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Sending SMS Code...", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Send Verification OTP",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            // Trust Features Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                FeatureBullet(icon = Icons.Default.Phone, label = "Instant SMS OTP")
                                FeatureBullet(icon = Icons.Default.Lock, label = "No Passwords")
                                FeatureBullet(icon = Icons.Default.Security, label = "100% Secure")
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(20.dp))

                            // New User Registration Link
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "New to Gulmate?",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                TextButton(
                                    onClick = { onOpenOnboardingFlow?.invoke() },
                                    modifier = Modifier.testTag("button_create_account")
                                ) {
                                    Text(
                                        text = "Create Account",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MatrimonyBurgundy
                                    )
                                }
                            }
                        } else {
                            // ==========================================
                            // STAGE 2: 6-DIGIT SMS OTP VERIFICATION
                            // ==========================================
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = {
                                        onCancelOtpStep()
                                        otpCodeInput = ""
                                        localError = null
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MatrimonyBurgundy
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Change Number",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MatrimonyBurgundy,
                                    modifier = Modifier.clickable {
                                        onCancelOtpStep()
                                        otpCodeInput = ""
                                        localError = null
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Enter 6-Digit SMS Code",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            val effectivePhone = if (phoneInput.isNotBlank()) "+91 $phoneInput" else pendingOtpEmailOrPhone
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Code sent to ",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = effectivePhone,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // 6-Digit OTP Code Input
                            OutlinedTextField(
                                value = otpCodeInput,
                                onValueChange = { input ->
                                    val digitsOnly = input.filter { it.isDigit() }.take(6)
                                    otpCodeInput = digitsOnly
                                    localError = null
                                },
                                label = { Text("6-Digit OTP Code") },
                                placeholder = { Text("• • • • • •") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = null,
                                        tint = MatrimonyBurgundy,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (otpCodeInput.length == 6) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Code Complete",
                                            tint = VerifiedGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_login_otp"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MatrimonyBurgundy,
                                    focusedLabelColor = MatrimonyBurgundy,
                                    cursorColor = MatrimonyBurgundy
                                )
                            )


                            Spacer(modifier = Modifier.height(16.dp))

                            // Action: Verify OTP & Sign In
                            Button(
                                onClick = {
                                    if (otpCodeInput.length != 6) {
                                        localError = "Please enter the complete 6-digit SMS verification code"
                                        return@Button
                                    }
                                    isVerifyingOtp = true
                                    localError = null
                                    onClearError()
                                    onVerifyLoginPhoneOtp(
                                        verificationIdState,
                                        otpCodeInput,
                                        phoneInput,
                                        {
                                            isVerifyingOtp = false
                                        },
                                        { err ->
                                            isVerifyingOtp = false
                                            localError = err
                                        }
                                    )
                                },
                                enabled = otpCodeInput.length == 6 && !isVerifyingOtp && !isAuthenticating,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("button_verify_otp"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MatrimonyBurgundy,
                                    disabledContainerColor = MatrimonyBurgundy.copy(alpha = 0.4f)
                                )
                            ) {
                                if (isVerifyingOtp || isAuthenticating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Verifying...", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                } else {
                                    Text(
                                        text = "Verify & Log In",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            // Resend OTP Section with Cooldown Timer
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (resendCooldown > 0) {
                                    Text(
                                        text = "Resend OTP in ${resendCooldown}s",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    TextButton(
                                        onClick = {
                                            val normRes = PhoneNumberValidator.normalizeIndianPhoneNumber(phoneInput)
                                            val normalized = normRes.getOrNull() ?: phoneInput
                                            isSendingOtp = true
                                            localError = null
                                            onClearError()
                                            onSendLoginPhoneOtp(
                                                normalized,
                                                { vId ->
                                                    isSendingOtp = false
                                                    verificationIdState = vId
                                                    resendCooldown = 60
                                                },
                                                { err ->
                                                    isSendingOtp = false
                                                    localError = err
                                                }
                                            )
                                        },
                                        enabled = !isSendingOtp,
                                        modifier = Modifier.testTag("button_resend_otp")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            tint = MatrimonyBurgundy,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Resend SMS OTP",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MatrimonyBurgundy
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Legal Footer with Clickable Privacy Policy Link
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "By continuing, you agree to our",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onPrivacyPolicyClick,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("auth_privacy_policy_link")
                    ) {
                        Text(
                            text = "Privacy Policy",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureBullet(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MatrimonyBurgundy.copy(alpha = 0.08f),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MatrimonyBurgundy,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Sanitizes technical or internal error messages into respectful, user-friendly text.
 */
fun sanitizeAuthError(rawError: String): String {
    val lower = rawError.lowercase()
    if (com.example.data.firebase.FirebasePhoneAuthService.isUserCancelledError(rawError) ||
        lower.contains("verification was canceled") ||
        lower.contains("verification was cancelled")
    ) {
        return com.example.data.firebase.FirebasePhoneAuthService.USER_CANCELLED_FRIENDLY_MESSAGE
    }
    return when {
        lower.contains("captcha") || lower.contains("recaptcha") -> {
            "Verification service challenge encountered. Please retry sending OTP."
        }
        lower.contains("invalidcredentials") || lower.contains("invalid-credential") ||
        lower.contains("bad verification code") || lower.contains("invalid otp") ||
        lower.contains("code you entered is invalid") -> {
            "Invalid OTP. Please check the 6-digit code and try again."
        }
        lower.contains("session-expired") || lower.contains("code has expired") ||
        lower.contains("expired") -> {
            "The verification code has expired. Please request a new OTP."
        }
        lower.contains("invalid phone") || lower.contains("invalid-phone") ||
        lower.contains("phone number") -> {
            "Please enter a valid 10-digit Indian mobile number."
        }
        lower.contains("toomanyrequests") || lower.contains("too-many-requests") ||
        lower.contains("too many") || lower.contains("quota") -> {
            "Too many attempts. Please try again in a few minutes."
        }
        lower.contains("network") || lower.contains("connection") || lower.contains("offline") -> {
            "Unable to connect. Please check your internet connection."
        }
        lower.contains("timeout") || lower.contains("time out") -> {
            "Request timed out. Please try again."
        }
        lower.contains("sha-1") || lower.contains("app verification failed") -> {
            rawError
        }
        lower.contains("app-not-authorized") || lower.contains("safetynet") || lower.contains("play services") -> {
            "Verification service unavailable. Please ensure Google Play Services are enabled."
        }
        lower.contains("exception") -> {
            "Authentication failed. Please try again."
        }
        else -> rawError
    }
}
