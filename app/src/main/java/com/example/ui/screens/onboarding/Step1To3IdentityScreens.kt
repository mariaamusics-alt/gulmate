package com.example.ui.screens.onboarding

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.PhoneNumberValidator
import com.example.data.model.MatrimonyMasterData
import com.example.data.validation.DateOfBirthHelper
import com.example.data.validation.EmailValidator
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen
import kotlinx.coroutines.delay

@Composable
fun Step1LookingForScreen(
    state: AccountCreationState,
    onUpdateLookingFor: (lookingFor: String, profileGender: String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Welcome to Gulmate",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "What are you looking for today?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "This will personalize your matchmaking discovery and onboarding profile.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))

        // Option A: Looking for a Bride
        val isBrideSelected = state.lookingFor == "BRIDE"
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUpdateLookingFor("BRIDE", "GROOM") }
                .testTag("option_looking_for_bride"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isBrideSelected) MatrimonyBurgundy.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(
                width = if (isBrideSelected) 2.dp else 1.dp,
                color = if (isBrideSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.outlineVariant
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isBrideSelected) 4.dp else 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isBrideSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = "👰", fontSize = 28.sp)
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Looking for a Bride",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isBrideSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "I am a Groom seeking a suitable bride for marriage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isBrideSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Option B: Looking for a Groom
        val isGroomSelected = state.lookingFor == "GROOM"
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUpdateLookingFor("GROOM", "BRIDE") }
                .testTag("option_looking_for_groom"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isGroomSelected) MatrimonyBurgundy.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(
                width = if (isGroomSelected) 2.dp else 1.dp,
                color = if (isGroomSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.outlineVariant
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isGroomSelected) 4.dp else 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isGroomSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = "🤵", fontSize = 28.sp)
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Looking for a Groom",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isGroomSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "I am a Bride seeking a suitable groom for marriage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isGroomSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun Step2AuthContactScreen(
    state: AccountCreationState,
    onPhoneNumberChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onOtpCodeChange: (String) -> Unit,
    onRequestOtp: (Activity) -> Unit,
    onVerifyOtp: () -> Unit,
    onResendOtp: (Activity) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var countdown by remember(state.verificationId) {
        mutableIntStateOf(if (state.verificationId.isNotBlank()) 60 else state.otpResendCountdown)
    }

    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000)
            countdown--
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Mobile & Email Verification",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Gulmate requires authentic mobile verification via Firebase SMS OTP.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Phone Number Input
        OutlinedTextField(
            value = state.phoneNumber,
            onValueChange = { input ->
                val digits = PhoneNumberValidator.extractClean10Digits(input)
                onPhoneNumberChange(digits)
            },
            label = { Text("Mobile Number (10 Digits)") },
            leadingIcon = {
                Text(
                    text = "+91 ",
                    fontWeight = FontWeight.Bold,
                    color = MatrimonyBurgundy,
                    modifier = Modifier.padding(start = 12.dp)
                )
            },
            trailingIcon = {
                if (state.isPhoneVerified) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Verified", tint = VerifiedGreen)
                } else {
                    Icon(Icons.Default.Phone, contentDescription = null, tint = MatrimonyBurgundy)
                }
            },
            placeholder = { Text("Enter 10-digit number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            enabled = !state.isPhoneVerified && !state.isOtpSending,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_onboarding_phone"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MatrimonyBurgundy,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        // Email Address Input (MANDATORY - NO OTP SENT TO EMAIL)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = { Text("Email Address (Mandatory)") },
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = MatrimonyBurgundy) },
            supportingText = {
                Text(
                    text = state.emailError ?: "Your email is required for account communication and recovery. (No OTP will be sent to email)",
                    color = if (state.emailError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                )
            },
            isError = state.emailError != null,
            placeholder = { Text("name@example.com") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_onboarding_email"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MatrimonyBurgundy,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        // OTP Request / Verification Section
        if (!state.isPhoneVerified) {
            if (state.verificationId.isBlank()) {
                val isPhoneValid = PhoneNumberValidator.isValidIndianPhoneNumber(state.phoneNumber)
                Button(
                    onClick = { activity?.let { onRequestOtp(it) } },
                    enabled = isPhoneValid && !state.isOtpSending && activity != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("button_send_phone_otp"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                ) {
                    if (state.isOtpSending) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sending SMS OTP...")
                    } else {
                        Icon(Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Firebase SMS OTP", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (state.otpError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.otpError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                // OTP code input
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Enter 6-Digit SMS Verification Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Sent to +91 ${state.phoneNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = state.otpCode,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(6)
                                onOtpCodeChange(digits)
                            },
                            label = { Text("6-Digit OTP") },
                            placeholder = { Text("• • • • • •") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_onboarding_otp"),
                            shape = RoundedCornerShape(10.dp)
                        )


                        if (state.otpError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = state.otpError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (countdown <= 0 && activity != null) {
                                        onResendOtp(activity)
                                        countdown = 60
                                    }
                                },
                                enabled = countdown <= 0 && !state.isOtpSending && activity != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (countdown > 0) {
                                    Text("Resend in ${countdown}s", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Resend Code", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            Button(
                                onClick = onVerifyOtp,
                                enabled = state.otpCode.length == 6 && !state.isOtpVerifying,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("button_verify_phone_otp"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                            ) {
                                if (state.isOtpVerifying) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text("Verify & Link", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Already verified banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = VerifiedGreen.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, VerifiedGreen.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VerifiedGreen, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Phone Verified Successfully!",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VerifiedGreen
                        )
                        Text(
                            text = "+91 ${state.phoneNumber} is authenticated with Firebase.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Step3BasicIdentityScreen(
    state: AccountCreationState,
    onFullNameChange: (String) -> Unit,
    onDobRawDigitsChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onMotherTongueChange: (String) -> Unit
) {
    val dobValidation = remember(state.dobRawDigits) {
        DateOfBirthHelper.validateAndCalculateAge(state.dobRawDigits)
    }

    var heightExpanded by remember { mutableStateOf(false) }
    var motherTongueExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Basic Identity",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Tell us about yourself. Date of birth automatically calculates your verified age.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Full Name
        OutlinedTextField(
            value = state.fullName,
            onValueChange = onFullNameChange,
            label = { Text("Full Legal Name *") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = MatrimonyBurgundy) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_onboarding_name"),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Date of Birth (CRITICAL UI: DD/MM/YYYY with zero cursor jumping & automatic age calculation)
        OutlinedTextField(
            value = state.dobRawDigits,
            onValueChange = { input ->
                val digits = DateOfBirthHelper.filterRawDigits(input)
                onDobRawDigitsChange(digits)
            },
            visualTransformation = DateOfBirthHelper.visualTransformation,
            label = { Text("Date of Birth (DD/MM/YYYY) *") },
            placeholder = { Text("12/06/1999") },
            leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MatrimonyBurgundy) },
            trailingIcon = {
                if (dobValidation.isValid) {
                    Surface(
                        color = GoldAccent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Age: ${dobValidation.age} yrs",
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            },
            supportingText = {
                if (state.dobRawDigits.length >= 8 && !dobValidation.isValid) {
                    Text(
                        text = dobValidation.errorMessage ?: "Invalid date of birth",
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (dobValidation.isValid) {
                    Text(
                        text = "Calculated Age: ${dobValidation.age} years. (Auto-updates with DOB)",
                        color = VerifiedGreen
                    )
                } else {
                    Text(text = "Type numbers only: 12061999 -> formats as 12/06/1999")
                }
            },
            isError = state.dobRawDigits.length >= 8 && !dobValidation.isValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_onboarding_dob"),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Height Dropdown
        ExposedDropdownMenuBox(
            expanded = heightExpanded,
            onExpandedChange = { heightExpanded = !heightExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.height,
                onValueChange = {},
                readOnly = true,
                label = { Text("Height *") },
                leadingIcon = { Icon(Icons.Default.Height, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = heightExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = heightExpanded,
                onDismissRequest = { heightExpanded = false }
            ) {
                MatrimonyMasterData.HEIGHTS.forEach { h ->
                    DropdownMenuItem(
                        text = { Text(h) },
                        onClick = {
                            onHeightChange(h)
                            heightExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Mother Tongue Dropdown
        ExposedDropdownMenuBox(
            expanded = motherTongueExpanded,
            onExpandedChange = { motherTongueExpanded = !motherTongueExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.motherTongue,
                onValueChange = {},
                readOnly = true,
                label = { Text("Mother Tongue *") },
                leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = motherTongueExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = motherTongueExpanded,
                onDismissRequest = { motherTongueExpanded = false }
            ) {
                MatrimonyMasterData.MOTHER_TONGUES.forEach { tongue ->
                    DropdownMenuItem(
                        text = { Text(tongue) },
                        onClick = {
                            onMotherTongueChange(tongue)
                            motherTongueExpanded = false
                        }
                    )
                }
            }
        }
    }
}
