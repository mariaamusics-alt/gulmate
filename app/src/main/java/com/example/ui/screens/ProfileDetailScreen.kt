package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.components.MatrimonyAvatar
import com.example.ui.components.ProfilePhotoCarousel
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileDetailScreen(
    profile: MatrimonyProfileEntity,
    onBack: () -> Unit,
    onShortlistToggle: () -> Unit,
    onLikeToggle: () -> Unit = {},
    onSendInterest: () -> Unit,
    onAcceptInterest: () -> Unit = {},
    onDeclineInterest: () -> Unit = {},
    onStartChat: () -> Unit = {},
    onAiInsightsClick: () -> Unit,
    onKundaliReportClick: () -> Unit = {},
    onBlockReportClick: () -> Unit,
    currentViewerUid: String = "",
    onRequestPhotoAccess: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val detailTabs = listOf("About", "Family", "Career", "Kundli & AI", "Expectations")
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")

    Scaffold(
        modifier = modifier.testTag("profile_detail_screen"),
        topBar = {
            TopAppBar(
                title = { Text(text = profile.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_detail_back")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Like Button
                    IconButton(onClick = onLikeToggle, modifier = Modifier.testTag("profile_detail_like")) {
                        Icon(
                            imageVector = if (profile.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (profile.isLiked) "Unlike Profile" else "Like Profile",
                            tint = if (profile.isLiked) Color(0xFFE91E63) else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Shortlist Button
                    IconButton(onClick = onShortlistToggle, modifier = Modifier.testTag("profile_detail_favorite")) {
                        Icon(
                            imageVector = if (profile.isShortlisted) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (profile.isShortlisted) "Remove Shortlist" else "Shortlist Profile",
                            tint = if (profile.isShortlisted) GoldAccent else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Block & Report
                    IconButton(onClick = onBlockReportClick, modifier = Modifier.testTag("profile_detail_block_report")) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Block or Report Profile",
                            tint = Color(0xFFD32F2F)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            // Bottom Action Bar
            Surface(
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (profile.interestStatus == "RECEIVED") {
                            OutlinedButton(
                                onClick = onDeclineInterest,
                                modifier = Modifier
                                    .weight(0.45f)
                                    .height(48.dp)
                                    .testTag("profile_detail_decline_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Decline",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Button(
                                onClick = onAcceptInterest,
                                modifier = Modifier
                                    .weight(0.55f)
                                    .height(48.dp)
                                    .testTag("profile_detail_accept_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MatrimonyBurgundy,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Accept",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = onAiInsightsClick,
                                modifier = Modifier
                                    .weight(0.45f)
                                    .height(48.dp)
                                    .testTag("profile_detail_ai_report_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI Guna Report", fontSize = 12.sp, color = MatrimonyBurgundy, fontWeight = FontWeight.Bold)
                            }

                            if (profile.interestStatus == "ACCEPTED") {
                                Button(
                                    onClick = onStartChat,
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .height(48.dp)
                                        .testTag("profile_detail_chat_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VerifiedGreen,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Chat Now",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                val interestSent = profile.interestStatus == "SENT"
                                Button(
                                    onClick = onSendInterest,
                                    enabled = !interestSent,
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .height(48.dp)
                                        .testTag("profile_detail_connect_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MatrimonyBurgundy,
                                        disabledContainerColor = VerifiedGreen.copy(alpha = 0.2f),
                                        disabledContentColor = VerifiedGreen
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (interestSent) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (interestSent) "Interest Sent" else "Connect Now",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Hero Multi-Photo Carousel & Profile Header
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfilePhotoCarousel(
                        photos = profile.effectivePhotos,
                        userName = profile.name,
                        initials = profile.initials,
                        avatarColorHex = profile.avatarColorHex,
                        isVerified = profile.isVerified,
                        verificationStatus = profile.verificationStatus,
                        matchScore = profile.matchScore,
                        carouselHeight = 320.dp,
                        isPhotoLocked = profile.isPhotoLocked,
                        shieldedPhotoUrls = profile.shieldedPhotoList,
                        isAccessGranted = isAccessGranted,
                        onRequestPhotoAccess = onRequestPhotoAccess
                    )

                    // Profile identity info banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF4A0014), Color(0xFF2C141C))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile.name,
                                        color = Color.White,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    if (profile.isVerified) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Verified Member",
                                            tint = Color(0xFF1DA1F2),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${profile.age} yrs • ${profile.height} • ${profile.city}, ${profile.state}",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "${profile.profession.ifBlank { "Professional" }} • ID: ${profile.id}",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 11.5.sp
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = GoldAccent
                            ) {
                                Text(
                                    text = "${profile.matchScore}% Match",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }
                    }
                }
            }

            // Tabs Row
            item {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MatrimonyBurgundy,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = MatrimonyBurgundy
                            )
                        }
                    }
                ) {
                    detailTabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title, fontSize = 11.sp, fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
            }

            // Tab Content
            item {
                Column(modifier = Modifier.padding(16.dp)) {
                    when (selectedTab) {
                        0 -> AboutTabContent(profile)
                        1 -> FamilyTabContent(profile)
                        2 -> CareerTabContent(profile)
                        3 -> KundliAiTabContent(profile, onAiInsightsClick, onKundaliReportClick)
                        4 -> ExpectationsTabContent(profile)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutTabContent(profile: MatrimonyProfileEntity) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Verification Box
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = VerifiedGreen.copy(alpha = 0.1f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Default.VerifiedUser, contentDescription = null, tint = VerifiedGreen, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = profile.verificationStatus, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VerifiedGreen)
                    Text(text = "Government ID and live selfie match verified by Gulmate Trust.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Bio section
        Text(text = "About ${profile.name}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(text = profile.bio, fontSize = 14.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurface)

        // Key Profile Attributes
        Text(text = "Personal Details", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AttributeRow("Age & Height", "${profile.age} yrs (${profile.height})")
                AttributeRow("Religion & Caste", "${profile.religion} (${profile.caste})")
                AttributeRow("Mother Tongue", profile.motherTongue)
                AttributeRow("Location", "${profile.city}, ${profile.state}, ${profile.country}")
                AttributeRow("Diet Preference", profile.diet)
                AttributeRow("Manglik Status", profile.manglik)
            }
        }

        // Hobbies section
        Text(text = "Interests & Passions", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            profile.hobbies.split(",").forEach { hobby ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(text = hobby.trim(), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
private fun FamilyTabContent(profile: MatrimonyProfileEntity) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text = "Family Background", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AttributeRow("Family Type", profile.familyType)
                AttributeRow("Family Values", profile.familyValues)
                AttributeRow("Native City", profile.city)
                AttributeRow("Family Status", "Upper Middle Class")
            }
        }
    }
}

@Composable
private fun CareerTabContent(profile: MatrimonyProfileEntity) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text = "Education & Career", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AttributeRow("Education Degree", profile.education)
                AttributeRow("Profession", profile.profession)
                AttributeRow("Company / Employer", profile.company)
                AttributeRow("Annual Income", profile.annualIncome)
            }
        }
    }
}

@Composable
private fun KundliAiTabContent(
    profile: MatrimonyProfileEntity,
    onAiReportClick: () -> Unit,
    onKundaliReportClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text = "Astro Birth Details & Gemini AI Kundali Milan", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF4A148C).copy(alpha = 0.08f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                AttributeRow("Date of Birth", profile.dateOfBirth)
                AttributeRow("Time of Birth", profile.timeOfBirth)
                AttributeRow("Place of Birth", profile.placeOfBirth)
                AttributeRow("Rashi (Moon Sign)", profile.rashi)
                AttributeRow("Nakshatra (Star)", profile.nakshatra)
                AttributeRow("Gotra", profile.gotra)
                AttributeRow("Manglik Status", profile.manglik)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onKundaliReportClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A148C)),
                        modifier = Modifier.weight(1f).testTag("kundali_milan_button")
                    ) {
                        Text("🔮 Calculate Gemini Kundali Score", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpectationsTabContent(profile: MatrimonyProfileEntity) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text = "Partner Expectations", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = profile.partnerExpectations, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun AttributeRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
