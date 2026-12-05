package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@OptIn(ExperimentalAnimationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileDiscoveryCardStack(
    profiles: List<MatrimonyProfileEntity>,
    onProfileClick: (MatrimonyProfileEntity) -> Unit,
    onShortlistToggle: (MatrimonyProfileEntity) -> Unit,
    onSendInterest: (MatrimonyProfileEntity) -> Unit,
    onAiReportClick: (MatrimonyProfileEntity) -> Unit,
    onKundaliReportClick: (MatrimonyProfileEntity) -> Unit,
    currentViewerUid: String = "",
    onRequestPhotoAccess: (MatrimonyProfileEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var currentIndex by remember { mutableIntStateOf(0) }

    if (profiles.isEmpty() || currentIndex >= profiles.size) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MatrimonyBurgundy.copy(alpha = 0.1f),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = MatrimonyBurgundy,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "You've reviewed all discovery cards!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap below to restart discovery or change your search filters.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { currentIndex = 0 },
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Restart Card Stack")
                }
            }
        }
        return
    }

    val currentProfile = profiles[currentIndex]

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 520.dp)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Deck Counter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DISCOVERY DECK • ${currentIndex + 1} OF ${profiles.size}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MatrimonyBurgundy
            )
            Surface(
                shape = CircleShape,
                color = VerifiedGreen.copy(alpha = 0.15f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = VerifiedGreen,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "AI Verified Matches",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = VerifiedGreen
                    )
                }
            }
        }

        // Animated Card Frame
        AnimatedContent(
            targetState = currentProfile,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f)
        ) { profile ->
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onProfileClick(profile) }
                    .testTag("discovery_card_${profile.id}")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
                        profile.id == currentViewerUid ||
                        profile.id.startsWith("USER_MY_PROFILE")

                    // Top Candidate Photo Carousel & Overlay Identity Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    ) {
                        ProfilePhotoCarousel(
                            photos = profile.effectivePhotos,
                            userName = profile.name,
                            initials = profile.initials,
                            avatarColorHex = profile.avatarColorHex,
                            isVerified = profile.isVerified,
                            verificationStatus = profile.verificationStatus,
                            matchScore = profile.matchScore,
                            carouselHeight = 250.dp,
                            isPhotoLocked = profile.isPhotoLocked,
                            shieldedPhotoUrls = profile.shieldedPhotoList,
                            isAccessGranted = isAccessGranted,
                            onRequestPhotoAccess = { onRequestPhotoAccess(profile) },
                            onPhotoClick = { onProfileClick(profile) }
                        )

                        // Bottom scrim for crisp white identity typography over photo
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .align(Alignment.BottomStart)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.72f)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = GoldAccent
                            ) {
                                Text(
                                    text = "✨ ${profile.matchScore}% Guna Score",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${profile.name}, ${profile.age}",
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${profile.religion} (${profile.caste}) • ${profile.city}",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 13.sp
                            )
                        }

                        // Bookmark Floating Action Top-Right
                        IconButton(
                            onClick = { onShortlistToggle(profile) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Icon(
                                imageVector = if (profile.isShortlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Bookmark",
                                tint = if (profile.isShortlisted) Color(0xFFE91E63) else Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // Card Body Details
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.BusinessCenter, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "${profile.profession} @ ${profile.company}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.School, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "${profile.education} (${profile.annualIncome})", fontSize = 13.sp)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "${profile.city}, ${profile.state}", fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Bio: ${profile.bio}",
                            fontSize = 12.sp,
                            maxLines = 3,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )

                        // Hobbies Tags
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            profile.hobbies.split(",").take(3).forEach { hobby ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = hobby.trim(),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Bottom Discovery Action Deck (Pass, AI Insights, Express Interest)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // PASS / NEXT FAB
            FloatingActionButton(
                onClick = { currentIndex = (currentIndex + 1) % profiles.size },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("discovery_pass_button"),
                shape = CircleShape
            ) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Pass profile")
            }

            // AI GUNA REPORT FAB
            OutlinedButton(
                onClick = { onAiReportClick(currentProfile) },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.height(44.dp)
            ) {
                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("AI Match", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MatrimonyBurgundy)
            }

            // KUNDALI REPORT FAB
            Button(
                onClick = { onKundaliReportClick(currentProfile) },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A148C)),
                modifier = Modifier.height(44.dp).testTag("kundali_report_button")
            ) {
                Text("🔮 Kundali", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }

            // EXPRESS INTEREST / CONNECT FAB
            val interestSent = currentProfile.interestStatus == "SENT" || currentProfile.interestStatus == "ACCEPTED"
            FloatingActionButton(
                onClick = {
                    onSendInterest(currentProfile)
                    currentIndex = (currentIndex + 1) % profiles.size
                },
                containerColor = if (interestSent) VerifiedGreen else MatrimonyBurgundy,
                contentColor = Color.White,
                modifier = Modifier.testTag("discovery_connect_button"),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = if (interestSent) Icons.Default.Check else Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Express Interest"
                )
            }
        }
    }
}
