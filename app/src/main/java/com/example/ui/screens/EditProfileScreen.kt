package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

/**
 * Controlled Profile Editing Screen with Strict Security & Privacy Rules:
 * 1. Full Name: Strictly READ-ONLY with a lock icon (prevents identity tampering).
 * 2. Age / Date of Birth: Strictly READ-ONLY with a lock icon (protects member integrity).
 * 3. Editable Fields: Bio / About Me, Profession, Education, City, and Photo Slot Management.
 * 4. Atomic "Save Changes" action committed to Room and Cloud Firestore via ViewModel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    userProfile: UserProfileEntity,
    onSaveProfile: (UserProfileEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    uploadingSlots: Set<Int> = emptySet(),
    uploadError: String? = null,
    onUploadPhotoSlot: (suspend (slot: Int, uri: android.net.Uri) -> Result<String>)? = null
) {
    // Editable state fields
    var bio by remember(userProfile.bio) { mutableStateOf(userProfile.bio) }
    var profession by remember(userProfile.profession) { mutableStateOf(userProfile.profession) }
    var education by remember(userProfile.education) { mutableStateOf(userProfile.education) }
    var city by remember(userProfile.city) { mutableStateOf(userProfile.city) }

    val coroutineScope = rememberCoroutineScope()
    var photo1 by remember(userProfile.photo1) { mutableStateOf(userProfile.photo1) }
    var photo2 by remember(userProfile.photo2) { mutableStateOf(userProfile.photo2) }
    var photo3 by remember(userProfile.photo3) { mutableStateOf(userProfile.photo3) }
    val parsedAdditionalPhotos = remember(userProfile.additionalPhotoUrls) {
        userProfile.additionalPhotoUrls.split(",").map { it.trim() }.filter { it.isNotBlank() }
    }
    var photo4 by remember(userProfile.additionalPhotoUrls) {
        mutableStateOf(parsedAdditionalPhotos.firstOrNull().orEmpty())
    }
    val preservedExtraPhotos = remember(parsedAdditionalPhotos) {
        parsedAdditionalPhotos.drop(1)
    }

    var localUploadingSlots by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var localUploadError by remember { mutableStateOf<String?>(null) }
    val activeUploadingSlots = uploadingSlots + localUploadingSlots
    val displayedUploadError = localUploadError ?: uploadError

    val currentPhotoCount = listOf(photo1, photo2, photo3, photo4).count { it.isNotBlank() }
    val totalGalleryPhotoCount = (listOf(photo1, photo2, photo3, photo4) + preservedExtraPhotos)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .size
    val canDeletePhotos = totalGalleryPhotoCount > 2

    var activePhotoSlot by remember { mutableStateOf(1) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val targetSlot = activePhotoSlot
            if (onUploadPhotoSlot != null) {
                localUploadingSlots = localUploadingSlots + targetSlot
                localUploadError = null
                coroutineScope.launch {
                    val res = onUploadPhotoSlot(targetSlot, uri)
                    localUploadingSlots = localUploadingSlots - targetSlot
                    res.onSuccess { httpsUrl ->
                        when (targetSlot) {
                            1 -> photo1 = httpsUrl
                            2 -> photo2 = httpsUrl
                            3 -> photo3 = httpsUrl
                            4 -> photo4 = httpsUrl
                        }
                    }.onFailure { err ->
                        localUploadError = err.message ?: "Failed to upload photo to cloud storage."
                    }
                }
            } else {
                localUploadError = "Cloud photo upload is unavailable. Please sign in and check your connection before adding photos."
            }
        }
    }

    val isFormValid = activeUploadingSlots.isEmpty() && bio.trim().isNotBlank() && profession.trim().isNotBlank() && totalGalleryPhotoCount >= 2

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("edit_profile_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Edit Profile",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("edit_profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            val remainingPhotos = (listOf(photo1, photo2, photo3, photo4) + preservedExtraPhotos)
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .distinct()
                            val remainingShielded = userProfile.shieldedPhotoUrlsList
                                .filter { remainingPhotos.contains(it) }
                            val updated = userProfile.copy(
                                bio = bio.trim(),
                                profession = profession.trim(),
                                education = education.trim(),
                                city = city.trim(),
                                photo1 = remainingPhotos.getOrNull(0).orEmpty(),
                                photo2 = remainingPhotos.getOrNull(1).orEmpty(),
                                photo3 = remainingPhotos.getOrNull(2).orEmpty(),
                                additionalPhotoUrls = if (remainingPhotos.size > 3) remainingPhotos.drop(3).joinToString(",") else "",
                                shieldedPhotoUrls = remainingShielded.joinToString(","),
                                isPhotoLocked = remainingShielded.isNotEmpty()
                            )
                            onSaveProfile(updated)
                            onBack()
                        },
                        enabled = isFormValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MatrimonyBurgundy,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("edit_profile_lazy_column"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Profile Integrity & Security",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MatrimonyBurgundy
                )
                Text(
                    text = "Key identity attributes are read-only to prevent tampering after member verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // =========================================================================
            // 1. READ-ONLY LOCKED FIELDS (FULL NAME & AGE)
            // =========================================================================
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Full Name (Read-Only)
                        OutlinedTextField(
                            value = userProfile.name.ifBlank { "Registered Member" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Full Name (Locked)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Locked Field",
                                    tint = MatrimonyBurgundy,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            supportingText = {
                                Text(
                                    text = "🔒 Verified identity name cannot be altered after registration.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("readonly_full_name"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                disabledTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Age / DOB (Read-Only)
                        OutlinedTextField(
                            value = "${userProfile.age} Years",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Age / Date of Birth (Locked)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Locked Field",
                                    tint = MatrimonyBurgundy,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            supportingText = {
                                Text(
                                    text = "🔒 Age is calculated from official DOB to safeguard matrimony integrity.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("readonly_age"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                disabledTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }

            // =========================================================================
            // 2. EDITABLE FIELDS: BIO & CAREER
            // =========================================================================
            item {
                Text(
                    text = "Personal Details & Biodata",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item {
                // About Me (Bio)
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 1000) bio = it },
                    label = { Text("About Me / Biodata *") },
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (bio.trim().length >= 20) "✓ Great introduction" else "Minimum 20 characters recommended",
                                color = if (bio.trim().length >= 20) VerifiedGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                            Text(text = "${bio.length}/1000", fontSize = 11.sp)
                        }
                    },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_bio_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            item {
                // Profession / Job Title
                OutlinedTextField(
                    value = profession,
                    onValueChange = { profession = it },
                    label = { Text("Profession / Job Title *") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Work,
                            contentDescription = null,
                            tint = MatrimonyBurgundy,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profession_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            item {
                // Education / Qualification
                OutlinedTextField(
                    value = education,
                    onValueChange = { education = it },
                    label = { Text("Highest Qualification / Degree") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MatrimonyBurgundy,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_education_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            item {
                // City / Current Location
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City / Current Location") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_city_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // =========================================================================
            // 3. PHOTO MANAGEMENT (ADD / DELETE)
            // =========================================================================
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Photo Gallery Management ($currentPhotoCount/4)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Minimum 2 photos required. Add up to 4 photos; Slot 1 serves as your primary profile photo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                if (!displayedUploadError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFD32F2F).copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_photo_error_banner")
                    ) {
                        Text(
                            text = displayedUploadError,
                            fontSize = 12.sp,
                            color = Color(0xFFD32F2F),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditablePhotoSlot(
                        slotNumber = 1,
                        label = "Primary Photo *",
                        photoUrl = photo1,
                        canDelete = canDeletePhotos,
                        isUploading = 1 in activeUploadingSlots,
                        onAddClick = {
                            activePhotoSlot = 1
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        onDeleteClick = { if (canDeletePhotos) photo1 = "" },
                        modifier = Modifier.weight(1f)
                    )

                    EditablePhotoSlot(
                        slotNumber = 2,
                        label = "Photo 2 *",
                        photoUrl = photo2,
                        canDelete = canDeletePhotos,
                        isUploading = 2 in activeUploadingSlots,
                        onAddClick = {
                            activePhotoSlot = 2
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        onDeleteClick = { if (canDeletePhotos) photo2 = "" },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditablePhotoSlot(
                        slotNumber = 3,
                        label = "Photo 3",
                        photoUrl = photo3,
                        canDelete = canDeletePhotos,
                        isUploading = 3 in activeUploadingSlots,
                        onAddClick = {
                            activePhotoSlot = 3
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        onDeleteClick = { if (canDeletePhotos) photo3 = "" },
                        modifier = Modifier.weight(1f)
                    )

                    EditablePhotoSlot(
                        slotNumber = 4,
                        label = "Photo 4",
                        photoUrl = photo4,
                        canDelete = canDeletePhotos,
                        isUploading = 4 in activeUploadingSlots,
                        onAddClick = {
                            activePhotoSlot = 4
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        onDeleteClick = { if (canDeletePhotos) photo4 = "" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun EditablePhotoSlot(
    slotNumber: Int,
    label: String,
    photoUrl: String,
    onAddClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    canDelete: Boolean = true,
    isUploading: Boolean = false
) {
    Card(
        modifier = modifier
            .height(140.dp)
            .testTag("editable_photo_slot_$slotNumber"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isUploading) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                        .testTag("edit_photo_slot_uploading_$slotNumber"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MatrimonyBurgundy,
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Uploading...",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MatrimonyBurgundy
                    )
                }
            } else if (photoUrl.isNotBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = label,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onAddClick() },
                    contentScale = ContentScale.Crop
                )

                // Delete button overlay
                if (canDelete) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove Photo",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Slot tag
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(topEnd = 8.dp),
                    modifier = Modifier.align(Alignment.BottomStart)
                ) {
                    Text(
                        text = "Slot $slotNumber",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                // Empty Slot: Click to Add
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onAddClick() }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AddAPhoto,
                        contentDescription = "Add Photo",
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
