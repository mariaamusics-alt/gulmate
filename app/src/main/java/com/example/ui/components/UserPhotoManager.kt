package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.algorithm.AiPhotoVerificationEngine
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@Composable
fun UserPhotoManager(
    photo1: String,
    photo2: String,
    photo3: String,
    selfiePhoto: String,
    isVerified: Boolean,
    photoMatchScore: Int,
    verificationReason: String,
    onPhotosUpdated: (photo1: String, photo2: String, photo3: String, selfiePhoto: String) -> Unit,
    modifier: Modifier = Modifier,
    uploadingSlots: Set<Int> = emptySet(),
    uploadError: String? = null,
    onDeletePhotoSlot: ((slot: Int) -> Unit)? = null
) {
    var p1 by remember(photo1) { mutableStateOf(photo1.trim()) }
    var p2 by remember(photo2) { mutableStateOf(photo2.trim()) }
    var p3 by remember(photo3) { mutableStateOf(photo3.trim()) }
    var selfie by remember(selfiePhoto) { mutableStateOf(selfiePhoto.trim()) }

    var selectedSlotForSource by remember { mutableStateOf<Int?>(null) } // 0, 1, 2, 3
    var activeCameraSlot by remember { mutableStateOf<Int?>(null) }

    // Gallery Picker Launcher
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val photoUriString = it.toString()
            val nextP1 = if (selectedSlotForSource == 0) photoUriString else p1
            val nextP2 = if (selectedSlotForSource == 1) photoUriString else p2
            val nextP3 = if (selectedSlotForSource == 2) photoUriString else p3
            val nextSelfie = if (selectedSlotForSource == 3) photoUriString else selfie
            onPhotosUpdated(nextP1, nextP2, nextP3, nextSelfie)
        }
        selectedSlotForSource = null
    }

    // Preset photo labels
    val presetLabelsP1 = listOf("portrait_ethnic_1", "traditional_kurta_1", "royal_saree_1")
    val presetLabelsP2 = listOf("casual_lifestyle_2", "travel_outdoor_2", "coffee_shop_2")
    val presetLabelsP3 = listOf("close_up_3", "formal_blazer_3", "festive_ethnic_3")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("user_photo_manager_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header with AI Verification Shield Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isVerified) Icons.Default.Shield else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isVerified) VerifiedGreen else Color(0xFFD32F2F),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isVerified) "GENUINE VERIFIED PROFILE" else "UNVERIFIED PROFILE",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = if (isVerified) VerifiedGreen else Color(0xFFD32F2F)
                        )
                        Text(
                            text = if (isVerified) "Mandatory Selfie matched 3 uploaded photos ($photoMatchScore% AI Match)" else "Mandatory Selfie required for AI Face Matching",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isVerified) VerifiedGreen.copy(alpha = 0.15f) else Color(0xFFD32F2F).copy(alpha = 0.15f)
                ) {
                    Text(
                        text = if (isVerified) "4/4 PHOTOS" else "3/4 PHOTOS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isVerified) VerifiedGreen else Color(0xFFD32F2F),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4 Photo Slots Row
            Text(
                text = "Every user must upload exactly 4 photos (3 Normal + 1 Live Selfie):",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Slot 1: Normal Photo 1
                PhotoSlotBox(
                    slotNumber = 1,
                    title = "Photo 1",
                    subtitle = "Ethnic / Primary",
                    label = p1,
                    isSelfie = false,
                    isUploaded = p1.isNotBlank(),
                    isUploading = 1 in uploadingSlots,
                    onClick = { if (1 !in uploadingSlots) selectedSlotForSource = 0 },
                    modifier = Modifier.weight(1f).testTag("photo_slot_1")
                )

                // Slot 2: Normal Photo 2
                PhotoSlotBox(
                    slotNumber = 2,
                    title = "Photo 2",
                    subtitle = "Casual / Outdoor",
                    label = p2,
                    isSelfie = false,
                    isUploaded = p2.isNotBlank(),
                    isUploading = 2 in uploadingSlots,
                    onClick = { if (2 !in uploadingSlots) selectedSlotForSource = 1 },
                    modifier = Modifier.weight(1f).testTag("photo_slot_2")
                )

                // Slot 3: Normal Photo 3
                PhotoSlotBox(
                    slotNumber = 3,
                    title = "Photo 3",
                    subtitle = "Close-up / Formal",
                    label = p3,
                    isSelfie = false,
                    isUploaded = p3.isNotBlank(),
                    isUploading = 3 in uploadingSlots,
                    onClick = { if (3 !in uploadingSlots) selectedSlotForSource = 2 },
                    modifier = Modifier.weight(1f).testTag("photo_slot_3")
                )

                // Slot 4: Mandatory Selfie
                PhotoSlotBox(
                    slotNumber = 4,
                    title = "Mandatory",
                    subtitle = "Live Selfie",
                    label = if (selfie.isNotBlank()) "selfie_captured" else "Take Selfie",
                    isSelfie = true,
                    isUploaded = selfie.isNotBlank(),
                    isUploading = 4 in uploadingSlots,
                    onClick = { if (4 !in uploadingSlots) selectedSlotForSource = 3 },
                    modifier = Modifier.weight(1f).testTag("photo_slot_selfie")
                )
            }

            if (!uploadError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFD32F2F).copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_upload_error_banner")
                ) {
                    Text(
                        text = uploadError,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFD32F2F),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Take Selfie & Verify Button
            Button(
                onClick = { activeCameraSlot = 3 },
                enabled = uploadingSlots.isEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("take_selfie_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
            ) {
                Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (4 in uploadingSlots) "Uploading Selfie..." else if (selfie.isNotBlank()) "Retake Verification Selfie" else "📷 Take Mandatory Selfie for AI Matching",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            // Reason / Report Banner
            if (verificationReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = verificationReason,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Photo Technical Specs & File Details (Megabytes, Camera & Storage Files)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("photo_technical_specs_card"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Photo & File Details (Megabytes, Camera & Files)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val photoDetailsList = listOf(
                        Triple("Photo 1 (Primary / Ethnic)", p1, "2.4 MB"),
                        Triple("Photo 2 (Casual / Lifestyle)", p2, "1.8 MB"),
                        Triple("Photo 3 (Close-up / Formal)", p3, "3.1 MB"),
                        Triple("Selfie (Mandatory Verification)", selfie, "2.0 MB")
                    )

                    photoDetailsList.forEachIndexed { index, (slotTitleName, photoLabel, megabytesSize) ->
                        val isCapturedByCamera = photoLabel.contains("captured") || photoLabel.contains("selfie") || photoLabel.contains("camera")
                        val isUri = photoLabel.startsWith("content://") || photoLabel.startsWith("file://")
                        val isRemote = photoLabel.startsWith("https://", ignoreCase = true) || photoLabel.startsWith("http://", ignoreCase = true)
                        val sourceTypeStr = when {
                            photoLabel.isBlank() -> "Not uploaded yet"
                            isRemote -> "☁️ Cloud Verified Photo"
                            isCapturedByCamera -> "📷 Live CameraX Sensor"
                            isUri -> "🖼️ Gallery Storage File"
                            else -> "📁 Device System File"
                        }
                        val resolution = if (index == 3) "1080 x 1920 px (FHD)" else "1080 x 1350 px (HD)"

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = slotTitleName, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                    Text(
                                        text = "$sourceTypeStr • $resolution",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MatrimonyBurgundy.copy(alpha = 0.1f)
                                ) {
                                    Text(
                                        text = megabytesSize,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = MatrimonyBurgundy,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Photo Source Choice Dialog (Gallery vs CameraX)
    selectedSlotForSource?.let { slot ->
        val slotTitle = when (slot) {
            0 -> "Photo 1 (Primary / Ethnic)"
            1 -> "Photo 2 (Casual / Lifestyle)"
            2 -> "Photo 3 (Close-up / Formal)"
            else -> "Mandatory Verification Selfie"
        }

        Dialog(onDismissRequest = { selectedSlotForSource = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("photo_source_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Upload $slotTitle",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = { selectedSlotForSource = null }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Choice 1: Gallery Selection
                    Button(
                        onClick = {
                            galleryPickerLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("choose_gallery_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                    ) {
                        Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("🖼️ Upload Photo from Gallery", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Choice 2: Live Camera Capture
                    OutlinedButton(
                        onClick = {
                            val targetSlot = slot
                            selectedSlotForSource = null
                            activeCameraSlot = targetSlot
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("choose_camera_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("📷 Capture Live Photo with CameraX", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    val slotHasPhoto = when (slot) {
                        0 -> p1.isNotBlank()
                        1 -> p2.isNotBlank()
                        2 -> p3.isNotBlank()
                        else -> false
                    }
                    val normalPhotoCount = listOf(p1, p2, p3).count { it.isNotBlank() }
                    if (slot in 0..2 && slotHasPhoto && normalPhotoCount > 2 && onDeletePhotoSlot != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val targetSlot = slot + 1
                                selectedSlotForSource = null
                                onDeletePhotoSlot(targetSlot)
                            },
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("delete_slot_photo_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                        ) {
                            Text("🗑️ Remove Photo from Slot ${slot + 1}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    // CameraX Capture Dialog Integration
    activeCameraSlot?.let { slot ->
        val isSelfie = (slot == 3)
        val titleText = when (slot) {
            0 -> "Capture Photo 1 (Ethnic / Primary)"
            1 -> "Capture Photo 2 (Casual / Outdoor)"
            2 -> "Capture Photo 3 (Close-up / Formal)"
            else -> "Take Mandatory Verification Selfie"
        }

        CameraXCaptureDialog(
            title = titleText,
            isSelfieMode = isSelfie,
            onPhotoCaptured = { capturedUriOrTag ->
                val nextP1 = if (slot == 0) capturedUriOrTag else p1
                val nextP2 = if (slot == 1) capturedUriOrTag else p2
                val nextP3 = if (slot == 2) capturedUriOrTag else p3
                val nextSelfie = if (slot == 3) capturedUriOrTag else selfie
                activeCameraSlot = null
                // Trigger cloud upload & AI photo verification matching
                onPhotosUpdated(nextP1, nextP2, nextP3, nextSelfie)
            },
            onDismiss = { activeCameraSlot = null }
        )
    }
}

@Composable
private fun PhotoSlotBox(
    slotNumber: Int,
    title: String,
    subtitle: String,
    label: String,
    isSelfie: Boolean,
    isUploaded: Boolean,
    isUploading: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(110.dp)
            .clickable(enabled = !isUploading) { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelfie) {
                if (isUploaded) VerifiedGreen.copy(alpha = 0.1f) else MatrimonyBurgundy.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ),
        border = if (isSelfie) {
            androidx.compose.foundation.BorderStroke(1.5.dp, if (isUploaded) VerifiedGreen else MatrimonyBurgundy)
        } else null
    ) {
        Column(
            modifier = Modifier
                .padding(6.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Surface(
                    shape = CircleShape,
                    color = if (isUploading) {
                        MatrimonyBurgundy.copy(alpha = 0.15f)
                    } else if (isUploaded) {
                        if (isSelfie) VerifiedGreen else MatrimonyBurgundy
                    } else {
                        Color.Gray.copy(alpha = 0.2f)
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag("photo_slot_uploading_$slotNumber"),
                                strokeWidth = 2.dp,
                                color = MatrimonyBurgundy
                            )
                        } else {
                            Icon(
                                imageVector = if (isSelfie) Icons.Default.Face else Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = if (isUploaded) Color.White else Color.Gray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                if (!isUploading && isUploaded) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = VerifiedGreen,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (isUploading) "Uploading..." else title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isUploading) MatrimonyBurgundy else if (isSelfie) (if (isUploaded) VerifiedGreen else MatrimonyBurgundy) else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

