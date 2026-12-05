package com.example.ui.screens.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

/**
 * Account Creation Photo Step Screen.
 *
 * Requirements:
 * 1. Step 1: Upload Profile Photos (Minimum 2 photos required, up to 4 slots).
 * 2. Photo Privacy Shield control available for each uploaded photo so users
 *    can choose which photos are public and which are private.
 * 3. Selfie verification is completely removed from account creation; users can finish
 *    registration without selfie verification and verify optionally later in Profile.
 * 4. Transparent progress feedback and clean navigation forward.
 */
@Composable
fun AccountCreationPhotoStepScreen(
    state: AccountCreationState,
    onBioChange: (String) -> Unit = {},
    onPhotoUpdated: (slot: Int, uriOrPreset: String) -> Unit = { _, _ -> },
    onPhotoRemoved: (slot: Int) -> Unit = {},
    onTogglePhotoShield: (slot: Int) -> Unit = {},
    onVerificationStatusUpdated: (isVerified: Boolean, status: String, selfieUrl: String) -> Unit = { _, _, _ -> },
    onNavigateForward: () -> Unit = {},
    onSkipVerification: () -> Unit = {},
    onNavigateToMain: () -> Unit = onNavigateForward,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var activeSlotForPicker by remember { mutableStateOf(1) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val persistedUri = com.example.data.firebase.storage.ProfilePhotoCompressor.persistPickedPhotoUri(
                context = context,
                uri = uri,
                slotHint = activeSlotForPicker
            )
            onPhotoUpdated(activeSlotForPicker, persistedUri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("account_creation_photo_step_screen")
    ) {
        // Top Header
        Text(
            text = "Biodata & Photos",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Upload profile photos and introduce yourself to potential matches.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Biodata / About Me Input
        OutlinedTextField(
            value = state.bio,
            onValueChange = { if (it.length <= 1000) onBioChange(it) },
            label = { Text("About Me / Biodata * (Min 20 characters)") },
            placeholder = { Text("Looking for a compatible life partner with shared values.") },
            supportingText = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (state.bio.trim().isNotEmpty() && state.bio.trim().length < 20) {
                        Text(
                            text = "Needs ${20 - state.bio.trim().length} more characters (or default applied)",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.sp
                        )
                    } else if (state.bio.trim().length >= 20) {
                        Text(
                            text = "✓ Valid introduction length",
                            color = VerifiedGreen,
                            fontSize = 11.sp
                        )
                    } else {
                        Text(
                            text = "Optional: Default summary will be applied if blank",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                    Text(text = "${state.bio.length}/1000", fontSize = 11.sp)
                }
            },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_onboarding_bio"),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        // =========================================================================
        // STEP 1: UPLOAD PROFILE PHOTOS (GALLERY) + PER-PHOTO PRIVACY SHIELD
        // =========================================================================
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("step1_gallery_photo_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MatrimonyBurgundy.copy(alpha = 0.12f),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "1",
                                    fontWeight = FontWeight.Bold,
                                    color = MatrimonyBurgundy,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Profile Photos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MatrimonyBurgundy
                            )
                            Text(
                                text = "Upload minimum 2 photos (${state.photoCount}/4 uploaded)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.hasMinimumPhotos) VerifiedGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (state.hasMinimumPhotos) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Photos satisfied",
                            tint = VerifiedGreen,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2x2 Photo Slots Grid with Privacy Shield Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PhotoSlotCard(
                        modifier = Modifier.weight(1f),
                        slotNumber = 1,
                        label = "Photo 1 * (Primary)",
                        photoValue = state.photo1,
                        canRemove = state.canDeletePhotos,
                        isShielded = state.shieldedPhotoSlots.contains(1),
                        onToggleShield = { onTogglePhotoShield(1) },
                        onPickClicked = {
                            activeSlotForPicker = 1
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(1) }
                    )
                    PhotoSlotCard(
                        modifier = Modifier.weight(1f),
                        slotNumber = 2,
                        label = "Photo 2 *",
                        photoValue = state.photo2,
                        canRemove = state.canDeletePhotos,
                        isShielded = state.shieldedPhotoSlots.contains(2),
                        onToggleShield = { onTogglePhotoShield(2) },
                        onPickClicked = {
                            activeSlotForPicker = 2
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(2) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PhotoSlotCard(
                        modifier = Modifier.weight(1f),
                        slotNumber = 3,
                        label = "Photo 3 (Optional)",
                        photoValue = state.photo3,
                        canRemove = state.canDeletePhotos,
                        isShielded = state.shieldedPhotoSlots.contains(3),
                        onToggleShield = { onTogglePhotoShield(3) },
                        onPickClicked = {
                            activeSlotForPicker = 3
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(3) }
                    )
                    PhotoSlotCard(
                        modifier = Modifier.weight(1f),
                        slotNumber = 4,
                        label = "Photo 4 (Optional)",
                        photoValue = state.photo4,
                        canRemove = state.canDeletePhotos,
                        isShielded = state.shieldedPhotoSlots.contains(4),
                        onToggleShield = { onTogglePhotoShield(4) },
                        onPickClicked = {
                            activeSlotForPicker = 4
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(4) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =========================================================================
        // PHOTO PRIVACY SHIELD EXPLANATION & CONTROLS CARD
        // =========================================================================
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account_creation_photo_privacy_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Photo Privacy Shield",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Tap 'Public' or 'Shielded' on any uploaded photo to set its individual privacy before completing registration. Shielded photos will appear softly blurred until you grant access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =========================================================================
        // SELFIE VERIFICATION NOTE (SEPARATED FROM ACCOUNT CREATION)
        // =========================================================================
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("selfie_verification_info_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(1.dp, Color(0xFF1DA1F2).copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1DA1F2).copy(alpha = 0.12f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = Color(0xFF1DA1F2),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Selfie Verification (Optional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Selfie verification is optional during registration. You can verify your live selfie anytime from your Profile section to earn the Blue Verified Badge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Forward Navigation Action (Review Profile / Complete)
        val canProceed = state.hasMinimumPhotos

        if (!canProceed) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Please upload at least 2 profile photos (${state.photoCount}/2 uploaded) to proceed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Button(
            onClick = {
                if (state.bio.trim().length < 20) {
                    onBioChange("Looking for a compatible life partner with shared values.")
                }
                onNavigateForward()
            },
            enabled = canProceed,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("button_photo_step_continue"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MatrimonyBurgundy,
                disabledContainerColor = MatrimonyBurgundy.copy(alpha = 0.35f)
            )
        ) {
            Text(
                text = "Review Profile & Complete",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
