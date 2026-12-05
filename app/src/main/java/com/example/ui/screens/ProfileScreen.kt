package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LuxuryGoldGradient
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

/**
 * Matrimonial Profile & Account Management Screen.
 *
 * Implements:
 * 1. Centered circular avatar with Blue Tick badge if verified / Unverified pill if not.
 * 2. Actionable "Get Blue Tick Verified" banner when unverified (triggers CameraX live selfie check).
 * 3. Photo Privacy Shield toggle with 8.dp blur preview & lock overlay for protected privacy.
 * 4. "How Others See Your Profile" Public Preview Card strictly hiding Phone Number and Email ID.
 * 5. Clean Account Settings list (About Us, Privacy Policy, Logout, Destructive Delete Account with AlertDialog).
 */
@Composable
fun ProfileScreen(
    userProfile: UserProfileEntity,
    onNavigateToVerification: () -> Unit = {},
    onEditProfileClick: () -> Unit = {},
    onAboutUsClick: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    onHelpSupportClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onTogglePhotoPrivacyShield: (Boolean) -> Unit = {},
    onToggleIndividualPhotoShield: (String) -> Unit = {},
    onDeletePhotoClick: (String) -> Unit = {},
    pendingPhotoAccessRequests: List<com.example.data.firebase.model.RequestDocument> = emptyList(),
    onAcceptPhotoAccessRequest: (com.example.data.firebase.model.RequestDocument) -> Unit = {},
    onDeclinePhotoAccessRequest: (com.example.data.firebase.model.RequestDocument) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isPhotoLocked by remember(userProfile.isPhotoLocked) { mutableStateOf(userProfile.isPhotoLocked) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showFullScreenGallery by remember { mutableStateOf(false) }
    var fullScreenStartIndex by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var photoPendingDeletion by remember { mutableStateOf<String?>(null) }

    val allPhotos = remember(
        userProfile.photo1,
        userProfile.photo2,
        userProfile.photo3,
        userProfile.additionalPhotoUrls,
        userProfile.selfiePhoto
    ) {
        userProfile.allGalleryPhotos
    }
    val primaryPhoto = userProfile.effectivePrimaryPhoto
    val initials = remember(userProfile.name) {
        userProfile.name.split(" ")
            .mapNotNull { it.firstOrNull()?.uppercase() }
            .take(2)
            .joinToString("")
            .ifBlank { "BM" }
    }

    // Single root scrolling container to prevent nested scroll conflicts
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =========================================================================
        // 1. PROFILE HEADER: AVATAR, NAME, BLUE TICK / STATUS, SUBTITLES
        // =========================================================================
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_header_section"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Centered circular primary avatar with subtle border and edit indicator
                Box(
                    modifier = Modifier.size(108.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(MatrimonyBurgundy, MatrimonyBurgundy.copy(alpha = 0.75f))
                                )
                            )
                            .border(2.dp, GoldAccent, CircleShape)
                            .clickable(enabled = allPhotos.isNotEmpty()) {
                                fullScreenStartIndex = 0
                                showFullScreenGallery = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (primaryPhoto.isNotBlank()) {
                            AsyncImage(
                                model = primaryPhoto,
                                contentDescription = "Primary Profile Photo",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = initials,
                                color = GoldAccent,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Edit / Change Photo Badge
                    Surface(
                        shape = CircleShape,
                        color = MatrimonyBurgundy,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { onEditProfileClick() }
                            .testTag("edit_avatar_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Profile",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Full Name & Verified Status Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = userProfile.name.ifBlank { "Registered Member" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("profile_full_name")
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    if (userProfile.isVerified) {
                        // Blue Tick Verified Checkmark
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Blue Verified Badge",
                            tint = Color(0xFF1DA1F2),
                            modifier = Modifier
                                .size(22.dp)
                                .testTag("blue_verified_checkmark")
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        // "Verified Member" pill tag
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1DA1F2).copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color(0xFF1DA1F2).copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "Verified Member",
                                color = Color(0xFF1DA1F2),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        // Subtle "Unverified" pill tag
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "Not Verified",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Subtitle: Age, City, Profession
                Text(
                    text = buildString {
                        if (userProfile.age > 0) append("${userProfile.age} yrs • ")
                        append(userProfile.city.ifBlank { "India" })
                        if (userProfile.profession.isNotBlank()) append(" • ${userProfile.profession}")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // =========================================================================
        // 2. SELFIE VERIFICATION BANNER & STATUS CARD
        // =========================================================================
        item {
            if (!userProfile.isVerified) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verification_actionable_banner"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = BorderStroke(1.dp, Color(0xFF1DA1F2).copy(alpha = 0.40f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1DA1F2).copy(alpha = 0.10f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1DA1F2).copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = Color(0xFF1DA1F2),
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Get Blue Tick Verified",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Verify your face with a live selfie comparison against your uploaded profile photos to earn the Verified badge.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 18.sp
                                )
                                if (userProfile.verificationReason.isNotBlank() &&
                                    !userProfile.verificationReason.equals("Verification Pending", ignoreCase = true)
                                ) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = userProfile.verificationReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onNavigateToVerification,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1DA1F2),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("verify_now_cta_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Verify Selfie",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verified_selfie_status_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    border = BorderStroke(1.dp, Color(0xFF1DA1F2).copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = Color(0xFF1DA1F2),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (userProfile.photoMatchScore > 0) {
                                        "Selfie Verified (${userProfile.photoMatchScore}% Match)"
                                    } else {
                                        "Selfie Identity Verified"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Your live selfie is verified against your profile photos.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onNavigateToVerification,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF1DA1F2)),
                            modifier = Modifier.testTag("verify_now_cta_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color(0xFF1DA1F2),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Verify Selfie",
                                color = Color(0xFF1DA1F2),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 3. PHOTO GALLERY, SWIPEABLE CAROUSEL & PRIVACY SHIELD
        // =========================================================================
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("photo_privacy_shield_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Header & Switch Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MatrimonyBurgundy,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "My Photo Gallery (${allPhotos.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Photo Privacy Shield",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MatrimonyBurgundy
                                )
                            }
                        }

                        Switch(
                            checked = isPhotoLocked,
                            onCheckedChange = {
                                isPhotoLocked = it
                                onTogglePhotoPrivacyShield(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MatrimonyBurgundy
                            ),
                            modifier = Modifier.testTag("photo_privacy_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Swipe through all your uploaded photos below, tap any photo to view full-screen, toggle Privacy Shield, or delete unwanted photos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (allPhotos.isNotEmpty()) {
                        // Swipeable Carousel showing all uploaded photos (1 / N) with full-screen tap support
                        com.example.ui.components.ProfilePhotoCarousel(
                            photos = allPhotos,
                            userName = userProfile.name.ifBlank { "My Profile" },
                            initials = initials,
                            isVerified = userProfile.isVerified,
                            verificationStatus = if (userProfile.isVerified) "ID & Photo Verified" else "Primary & Gallery Photos (${allPhotos.size})",
                            carouselHeight = 230.dp,
                            isPhotoLocked = false,
                            shieldedPhotoUrls = emptyList(),
                            isAccessGranted = true,
                            onPhotoClick = { index ->
                                fullScreenStartIndex = index
                                showFullScreenGallery = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .testTag("profile_gallery_carousel")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Horizontal Thumbnail Strip with Primary indicator, Privacy Shield toggle, and Delete button
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_gallery_thumbnail_row")
                        ) {
                            items(allPhotos.size) { index ->
                                val photoUrl = allPhotos[index]
                                val isShielded = userProfile.isPhotoShielded(photoUrl)
                                val isPrimary = index == 0

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(120.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(120.dp, 148.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .border(
                                                width = if (isPrimary) 2.dp else 1.dp,
                                                color = if (isPrimary) GoldAccent else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                fullScreenStartIndex = index
                                                showFullScreenGallery = true
                                            }
                                            .testTag("gallery_photo_card_$index")
                                    ) {
                                        // Owner sees photo clearly
                                        AsyncImage(
                                            model = photoUrl,
                                            contentDescription = if (isPrimary) "Primary Photo" else "Photo ${index + 1}",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )

                                        // Top-Start Badge: Primary vs Photo #N
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isPrimary) MatrimonyBurgundy.copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.70f),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = if (isPrimary) "★ Primary" else "Photo ${index + 1}",
                                                color = if (isPrimary) GoldAccent else Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }

                                        // Top-End Delete Photo Button (enforces minimum 2 profile photos)
                                        if (allPhotos.size > 2) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.Black.copy(alpha = 0.72f),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        photoPendingDeletion = photoUrl
                                                    }
                                                    .testTag("delete_gallery_photo_$index")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteForever,
                                                        contentDescription = "Delete Photo ${index + 1}",
                                                        tint = Color(0xFFFF6B6B),
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Bottom Privacy Shield Toggle Pill
                                        Surface(
                                            color = if (isShielded) Color.Black.copy(alpha = 0.80f) else VerifiedGreen.copy(alpha = 0.88f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .align(Alignment.BottomCenter)
                                                .clickable { onToggleIndividualPhotoShield(photoUrl) }
                                                .testTag("toggle_shield_photo_$index")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp, horizontal = 6.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isShielded) {
                                                    Icon(
                                                        imageVector = Icons.Default.Lock,
                                                        contentDescription = "Shielded Photo",
                                                        tint = GoldAccent,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(
                                                        text = "Shielded • Tap",
                                                        color = GoldAccent,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                } else {
                                                    Text(
                                                        text = "Public • Shield",
                                                        color = Color.White,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "No profile photos uploaded yet. Tap below to upload your photos.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = onEditProfileClick,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add / Manage Photos", fontSize = 13.sp)
                    }

                    if (pendingPhotoAccessRequests.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Photo Access Requests (${pendingPhotoAccessRequests.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        pendingPhotoAccessRequests.forEach { request ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("photo_access_request_${request.senderUid}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = request.customNote.ifBlank { "Gulmate Member" },
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Requested to view shielded photos",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(
                                            onClick = { onDeclinePhotoAccessRequest(request) },
                                            modifier = Modifier.testTag("decline_photo_access_${request.senderUid}")
                                        ) {
                                            Text("Decline", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                        }
                                        Button(
                                            onClick = { onAcceptPhotoAccessRequest(request) },
                                            colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("accept_photo_access_${request.senderUid}")
                                        ) {
                                            Text("Allow", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 4. "HOW OTHERS SEE YOUR PROFILE" (PUBLIC PREVIEW CARD)
        // =========================================================================
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("public_preview_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Public Profile Preview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MatrimonyBurgundy
                            )
                        }

                        TextButton(onClick = onEditProfileClick) {
                            Text("Edit Profile", color = MatrimonyBurgundy, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "This is how matching candidates view your card in candidate discovery feeds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Public Highlights
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Bio
                            Text(
                                text = "About Me",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MatrimonyBurgundy
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = userProfile.bio.ifBlank { "Looking for a compatible life partner with shared values." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 20.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(10.dp))

                            // Key Attributes
                            ProfilePreviewRow(
                                icon = Icons.Default.Work,
                                label = "Career",
                                value = userProfile.profession.ifBlank { "Professional" }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ProfilePreviewRow(
                                icon = Icons.Default.School,
                                label = "Education",
                                value = userProfile.education.ifBlank { "Graduate" }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ProfilePreviewRow(
                                icon = Icons.Default.Person,
                                label = "Community",
                                value = "${userProfile.religion} • ${userProfile.caste}".ifBlank { "Not specified" }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Privacy Guarantee Box (Strictly guarantees Phone & Email are not exposed)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VerifiedGreen.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, VerifiedGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = VerifiedGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "🔒 Your Phone Number & Email ID are kept 100% private and never shared on your public profile.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 5. ACCOUNT SETTINGS & ACTIONS (ABOUT, POLICY, LOGOUT, DELETE DATA)
        // =========================================================================
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_settings_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    SettingsTile(
                        icon = Icons.Default.SupportAgent,
                        title = "Help & Support",
                        subtitle = "FAQs, contact support & report a safety issue",
                        modifier = Modifier.testTag("settings_help_support_tile"),
                        onClick = onHelpSupportClick
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsTile(
                        icon = Icons.Default.PrivacyTip,
                        title = "Privacy Policy",
                        subtitle = "DPDP Act 2023 & Google Play data safety policy",
                        modifier = Modifier.testTag("settings_privacy_policy_tile"),
                        onClick = onPrivacyPolicyClick
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsTile(
                        icon = Icons.Default.Info,
                        title = "About Us",
                        subtitle = "Gulmate mission and authenticity pledge",
                        onClick = onAboutUsClick
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsTile(
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        title = "Logout",
                        subtitle = "Sign out securely from this device",
                        onClick = { showLogoutDialog = true }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Destructive Delete Account Tile (Red tint)
                    SettingsTile(
                        icon = Icons.Default.DeleteForever,
                        title = "Delete Account & Data",
                        subtitle = "Permanently erase photos, matches, and database records",
                        isDestructive = true,
                        onClick = { showDeleteAccountDialog = true }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // =============================================================================
    // LOGOUT CONFIRMATION DIALOG
    // =============================================================================
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = MatrimonyBurgundy
                )
            },
            title = {
                Text(
                    text = "Confirm Logout",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to sign out of Gulmate on this device?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogoutClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                ) {
                    Text("Logout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // =============================================================================
    // MANDATORY DELETE ACCOUNT CONFIRMATION DIALOG
    // =============================================================================
    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete Account & Permanent Data Erase",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                Column {
                    Text(
                        text = "This action is permanent and cannot be undone.",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Deleting your account will permanently erase:\n" +
                                "• All uploaded profile & verification photos from Cloud Storage\n" +
                                "• Your private & public profiles from Firestore\n" +
                                "• Match connections, chat history, and shortlisted candidates\n" +
                                "• Your Firebase Authentication account credentials",
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccountClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Keep Account")
                }
            }
        )
    }

    // =============================================================================
    // DELETE PROFILE PHOTO CONFIRMATION DIALOG
    // =============================================================================
    photoPendingDeletion?.let { targetUrl ->
        val isDeletingPrimary = targetUrl == primaryPhoto
        AlertDialog(
            onDismissRequest = { photoPendingDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = if (isDeletingPrimary) "Delete Primary Profile Photo?" else "Delete Profile Photo?",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = if (isDeletingPrimary && allPhotos.size > 1) {
                        "This photo will be permanently removed from your profile, local cache, and Firebase Storage. Your next gallery photo will automatically become your new Primary Photo."
                    } else {
                        "This photo will be permanently removed from your profile gallery, local cache, and Firebase Storage."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        photoPendingDeletion = null
                        onDeletePhotoClick(targetUrl)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_photo_button")
                ) {
                    Text("Delete Photo")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { photoPendingDeletion = null },
                    modifier = Modifier.testTag("cancel_delete_photo_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // =============================================================================
    // FULL-SCREEN SWIPEABLE PHOTO GALLERY VIEWER
    // =============================================================================
    if (showFullScreenGallery && allPhotos.isNotEmpty()) {
        com.example.ui.components.FullScreenPhotoGalleryViewer(
            photos = allPhotos,
            initialIndex = fullScreenStartIndex.coerceIn(0, allPhotos.lastIndex),
            userName = userProfile.name.ifBlank { "My Profile" },
            isPhotoLocked = false,
            shieldedPhotoUrls = emptyList(),
            isAccessGranted = true,
            onRequestPhotoAccess = {},
            onDismiss = { showFullScreenGallery = false }
        )
    }
}

@Composable
private fun ProfilePreviewRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MatrimonyBurgundy,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val contentColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDestructive) MaterialTheme.colorScheme.error else MatrimonyBurgundy,
            modifier = Modifier.size(24.dp)
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isDestructive) MaterialTheme.colorScheme.error.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * Backwards-compatibility wrapper for callers passing [com.example.data.model.User].
 */
@Composable
fun ProfileScreen(
    user: com.example.data.model.User,
    onNavigateToVerification: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val entity = UserProfileEntity(
        id = 1,
        name = user.fullName,
        age = user.age,
        gender = user.gender,
        religion = user.religion,
        caste = user.caste,
        motherTongue = user.motherTongue,
        city = user.city,
        state = user.state,
        profession = user.profession,
        company = user.company,
        education = user.education,
        bio = user.bio,
        isVerified = user.isVerified,
        photo1 = user.effectivePhotos.firstOrNull().orEmpty(),
        photo2 = user.effectivePhotos.getOrNull(1).orEmpty(),
        photo3 = user.effectivePhotos.getOrNull(2).orEmpty(),
        additionalPhotoUrls = if (user.effectivePhotos.size > 3) user.effectivePhotos.drop(3).joinToString(",") else ""
    )

    ProfileScreen(
        userProfile = entity,
        onNavigateToVerification = onNavigateToVerification,
        modifier = modifier
    )
}
