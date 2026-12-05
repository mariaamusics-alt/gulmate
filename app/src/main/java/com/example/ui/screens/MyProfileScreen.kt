package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.components.MatrimonyAvatar
import com.example.ui.components.UserPhotoManager
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@Composable
fun MyProfileScreen(
    userProfile: UserProfileEntity,
    generatedBio: String?,
    isGeneratingBio: Boolean,
    onSaveProfile: (UserProfileEntity) -> Unit,
    onVerifyPhotos: (photo1: String, photo2: String, photo3: String, selfiePhoto: String) -> Unit,
    onGenerateBio: (name: String, profession: String, values: String, hobbies: String) -> Unit,
    onUpgradeClick: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    onAboutUsClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onEditFullProfileClick: () -> Unit = {},
    onNavigateToVerification: () -> Unit = {},
    onTogglePhotoPrivacyShield: (Boolean) -> Unit = {},
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
    uploadingPhotoSlots: Set<Int> = emptySet(),
    photoUploadError: String? = null,
    onDeleteGallerySlot: ((Int) -> Unit)? = null
) {
    var name by remember(userProfile) { mutableStateOf(userProfile.name) }
    var profession by remember(userProfile) { mutableStateOf(userProfile.profession) }
    var company by remember(userProfile) { mutableStateOf(userProfile.company) }
    var religion by remember(userProfile) { mutableStateOf(userProfile.religion) }
    var caste by remember(userProfile) { mutableStateOf(userProfile.caste) }
    var city by remember(userProfile) { mutableStateOf(userProfile.city) }
    var rashi by remember(userProfile) { mutableStateOf(userProfile.rashi) }
    var nakshatra by remember(userProfile) { mutableStateOf(userProfile.nakshatra) }
    var attireStyle by remember(userProfile) { mutableStateOf(userProfile.attireStyle) }
    var bio by remember(userProfile, generatedBio) { mutableStateOf(generatedBio ?: userProfile.bio) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("my_profile_screen"),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        // User Profile Header Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF880E4F), Color(0xFFC2185B))
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MatrimonyAvatar(
                            initials = name.take(2),
                            colorHex = "#C2185B",
                            size = 64.dp,
                            isVerified = userProfile.isVerified,
                            photoUrl = userProfile.effectivePrimaryPhoto
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = name,
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                if (userProfile.isVerified) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Blue Verified Badge",
                                        tint = Color(0xFF1DA1F2),
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "Verified Member",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "$profession • $city",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = GoldAccent
                            ) {
                                Text(
                                    text = "UNLIMITED ACCESS • ACTIVE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Identity Verification Alert Card: Get Verified (When !userProfile.isVerified)
        if (!userProfile.isVerified) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("my_profile_verification_alert_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1DA1F2).copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1DA1F2).copy(alpha = 0.08f), MaterialTheme.colorScheme.surface)
                                )
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1DA1F2).copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF1DA1F2),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Get Verified",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Add a live selfie to unlock the Blue Tick badge",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onNavigateToVerification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .testTag("verify_profile_now_cta_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1DA1F2),
                                contentColor = Color.White
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify Profile Now", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // Full Profile & S3 Photo Setup Action Card
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Button(
                    onClick = onEditFullProfileClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_full_profile_setup_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit Full Profile Details", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Kundali & Attire Parameters Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("🕉️ My Kundali & Attire Parameters", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MatrimonyBurgundy)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("• Rashi (Moon Sign): $rashi", fontSize = 12.sp)
                    Text("• Nakshatra (Star): $nakshatra", fontSize = 12.sp)
                    Text("• Attire Style: $attireStyle", fontSize = 12.sp)
                    Text("• Target Criteria: ${userProfile.partnerAgeMin}-${userProfile.partnerAgeMax} yrs • ${userProfile.partnerReligion}", fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Uploaded Photos & AI Verification Manager
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                UserPhotoManager(
                    photo1 = userProfile.photo1,
                    photo2 = userProfile.photo2,
                    photo3 = userProfile.photo3,
                    selfiePhoto = userProfile.selfiePhoto,
                    isVerified = userProfile.isPhotoVerified,
                    photoMatchScore = userProfile.photoMatchScore,
                    verificationReason = userProfile.verificationReason,
                    onPhotosUpdated = { p1, p2, p3, selfie ->
                        onVerifyPhotos(p1, p2, p3, selfie)
                    },
                    uploadingSlots = uploadingPhotoSlots,
                    uploadError = photoUploadError,
                    onDeletePhotoSlot = onDeleteGallerySlot
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Photo & Profile Privacy Controls Card
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                com.example.ui.components.PhotoPrivacySettingsCard(
                    isPhotoLocked = userProfile.isPhotoLocked,
                    onPhotoLockChanged = onTogglePhotoPrivacyShield
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Gemini AI Bio Generator Tool
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MatrimonyBurgundy.copy(alpha = 0.05f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "AI Matrimony Bio Generator", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MatrimonyBurgundy)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "Let Gemini AI craft an appealing, graceful matrimony bio tailored to your profession and values.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onGenerateBio(name, profession, userProfile.familyValues, "Coffee, Classical Music, Travel") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_bio_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isGeneratingBio) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MatrimonyBurgundy)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Writing Matrimony Bio...")
                        } else {
                            Text("Generate Bio with Gemini AI", fontWeight = FontWeight.Bold, color = MatrimonyBurgundy)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Edit Profile Form Fields
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "Edit My Profile Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    modifier = Modifier.fillMaxWidth().testTag("profile_input_name"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MatrimonyBurgundy)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profession,
                        onValueChange = { profession = it },
                        label = { Text("Profession") },
                        modifier = Modifier.weight(1f).testTag("profile_input_profession"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = company,
                        onValueChange = { company = it },
                        label = { Text("Company") },
                        modifier = Modifier.weight(1f).testTag("profile_input_company"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rashi,
                        onValueChange = { rashi = it },
                        label = { Text("Rashi (Moon Sign)") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = nakshatra,
                        onValueChange = { nakshatra = it },
                        label = { Text("Nakshatra") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                OutlinedTextField(
                    value = attireStyle,
                    onValueChange = { attireStyle = it },
                    label = { Text("Attire Style") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Profile Bio / About Me") },
                    modifier = Modifier.fillMaxWidth().height(110.dp).testTag("profile_input_bio"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MatrimonyBurgundy),
                    maxLines = 4
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        onSaveProfile(
                            userProfile.copy(
                                name = name,
                                profession = profession,
                                company = company,
                                religion = religion,
                                caste = caste,
                                city = city,
                                rashi = rashi,
                                nakshatra = nakshatra,
                                attireStyle = attireStyle,
                                bio = bio
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                ) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Profile Changes", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Google Play Store Trust, Policy & Account Management Section
                Text(
                    text = "Legal, Trust & Account Settings",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MatrimonyBurgundy
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Privacy Policy
                        OutlinedButton(
                            onClick = onPrivacyPolicyClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("privacy_policy_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.PrivacyTip, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Privacy Policy & Data Safety", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }

                        // About Us
                        OutlinedButton(
                            onClick = onAboutUsClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("about_us_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("About Us & App Details", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }

                        // Delete Account & Data
                        OutlinedButton(
                            onClick = onDeleteAccountClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("delete_account_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                        ) {
                            Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, tint = Color(0xFFD32F2F), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Delete Account & My Data", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Logout Button
                OutlinedButton(
                    onClick = onLogoutClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("logout_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Out of Account", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}
