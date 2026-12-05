package com.example.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.validation.DateOfBirthHelper
import com.example.data.validation.EmailValidator
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@Composable
fun OnboardingReviewAndSubmitScreen(
    state: AccountCreationState,
    onNavigateToStep: (OnboardingStep) -> Unit,
    onCreateAccountClicked: () -> Unit
) {
    val dobResult = DateOfBirthHelper.validateAndCalculateAge(state.dobRawDigits)
    val isEmailValid = EmailValidator.isValidEmail(state.email)
    val isNameValid = state.fullName.trim().length >= 2
    val hasMinPhotos = state.hasMinimumPhotos
    val isBioValid = state.bio.trim().length >= 20 || state.bio.trim().isEmpty()

    val isAllValid = state.isPhoneVerified &&
            isEmailValid &&
            isNameValid &&
            dobResult.isValid &&
            hasMinPhotos &&
            isBioValid

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Profile Review",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Please review your matrimonial profile details before creating your account.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Readiness & Verification Checklist Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isAllValid) VerifiedGreen.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (isAllValid) VerifiedGreen.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Profile Completion Checklist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isAllValid) VerifiedGreen else MatrimonyBurgundy
                )
                Spacer(modifier = Modifier.height(10.dp))

                ChecklistRow(label = "Mobile verified via Firebase SMS OTP", isSatisfied = state.isPhoneVerified)
                ChecklistRow(label = "Mandatory email address verified format", isSatisfied = isEmailValid)
                ChecklistRow(label = "Legal Name and verified DOB (18+ years)", isSatisfied = isNameValid && dobResult.isValid)
                ChecklistRow(label = "Minimum 2 Profile Photos (${state.photoCount}/4 uploaded)", isSatisfied = hasMinPhotos)
                ChecklistRow(label = "About Me Biodata (min 20 characters)", isSatisfied = isBioValid)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section 1: Intent & Basic Identity
        ReviewSectionCard(
            title = "Identity & Intent",
            icon = Icons.Default.AccountCircle,
            onEdit = { onNavigateToStep(OnboardingStep.LOOKING_FOR) }
        ) {
            ReviewItem(label = "Intent", value = if (state.lookingFor == "BRIDE") "Looking for a Bride (I am a Groom)" else "Looking for a Groom (I am a Bride)")
            ReviewItem(label = "Full Name", value = state.fullName.ifBlank { "Not specified" })
            ReviewItem(label = "Date of Birth", value = if (dobResult.isValid) "${dobResult.formattedIsoDate} (Age: ${dobResult.age} yrs)" else "Pending")
            ReviewItem(label = "Height", value = state.height)
            ReviewItem(label = "Mother Tongue", value = state.motherTongue)
            ReviewItem(label = "Mobile", value = "+91 ${state.phoneNumber} (Firebase Verified)")
            ReviewItem(label = "Email", value = state.email)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Section 2: Marital & Community
        ReviewSectionCard(
            title = "Marital & Community",
            icon = Icons.Default.Security,
            onEdit = { onNavigateToStep(OnboardingStep.MARITAL_STATUS) }
        ) {
            ReviewItem(label = "Marital Status", value = state.maritalStatus)
            if (state.maritalStatus != "Never Married" && state.hasChildren == "Yes") {
                ReviewItem(label = "Children", value = "${state.numberOfChildren} (Living with you: ${state.childrenLivingWithYou})")
            }
            ReviewItem(label = "Religion", value = state.religion)
            ReviewItem(label = "Caste / Community", value = state.effectiveCommunity)
            if (state.gotra.isNotBlank()) {
                ReviewItem(label = "Gotra", value = state.gotra)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Section 3: Location
        ReviewSectionCard(
            title = "Location",
            icon = Icons.Default.LocationOn,
            onEdit = { onNavigateToStep(OnboardingStep.LOCATION) }
        ) {
            ReviewItem(label = "State", value = state.state)
            ReviewItem(label = "District", value = state.district)
            ReviewItem(label = "City / Town", value = state.city)
            ReviewItem(label = "Country", value = state.country)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Section 4: Education & Profession
        ReviewSectionCard(
            title = "Education & Career",
            icon = Icons.Default.School,
            onEdit = { onNavigateToStep(OnboardingStep.CAREER_EDUCATION) }
        ) {
            ReviewItem(label = "Qualification", value = state.effectiveEducation)
            ReviewItem(label = "Profession", value = state.effectiveProfession)
            ReviewItem(label = "Company / Employer", value = state.effectiveCompany.ifBlank { "Self-Employed / None" })
            ReviewItem(label = "Annual Income", value = state.annualIncome)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Section 5: Photos & Biodata
        ReviewSectionCard(
            title = "Photos & Biodata",
            icon = Icons.Default.PhotoLibrary,
            onEdit = { onNavigateToStep(OnboardingStep.BIODATA_PHOTOS) }
        ) {
            ReviewItem(label = "Photos", value = "${state.photoCount} uploaded (Min 2 required)")
            ReviewItem(
                label = "Biometric Verification",
                value = if (state.isVerified) "✓ Biometrically Verified (Blue Tick unlocked)" else "Not Verified (Can verify in Profile later)"
            )
            ReviewItem(label = "About Me", value = if (state.bio.isNotBlank()) state.bio else "Looking for a compatible life partner with shared values.")
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (state.creationError != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = state.creationError, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Final "CREATE ACCOUNT" Button
        Button(
            onClick = onCreateAccountClicked,
            enabled = isAllValid && !state.isCreatingAccount,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("button_final_create_account"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MatrimonyBurgundy,
                disabledContainerColor = MatrimonyBurgundy.copy(alpha = 0.4f)
            )
        ) {
            if (state.isCreatingAccount) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Creating Your Profile...", fontWeight = FontWeight.Bold)
            } else {
                Text("CREATE ACCOUNT", fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun ChecklistRow(label: String, isSatisfied: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isSatisfied) Icons.Default.CheckCircle else Icons.Default.Error,
            contentDescription = null,
            tint = if (isSatisfied) VerifiedGreen else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (isSatisfied) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun ReviewSectionCard(
    title: String,
    icon: ImageVector,
    onEdit: () -> Unit,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MatrimonyBurgundy)
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit $title", tint = GoldAccent, modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            content()
        }
    }
}

@Composable
private fun ReviewItem(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.6f))
    }
}
