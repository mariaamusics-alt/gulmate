package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.algorithm.AiMatchSummary
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LuxuryGoldGradient
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen
import com.example.util.LocationDistanceHelper

@Composable
fun ProfileCard(
    profile: MatrimonyProfileEntity,
    onClick: () -> Unit,
    onShortlistToggle: () -> Unit,
    onSendInterest: () -> Unit,
    onAiInsightsClick: () -> Unit,
    onKundaliClick: () -> Unit = {},
    currentViewerUid: String = "",
    onRequestPhotoAccess: () -> Unit = {},
    aiMatchSummary: AiMatchSummary? = null,
    distanceKm: Double? = null,
    modifier: Modifier = Modifier
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_card_${profile.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column {
            // Interactive Swipeable Multi-Photo Carousel
            ProfilePhotoCarousel(
                photos = profile.effectivePhotos,
                userName = profile.name,
                initials = profile.initials,
                avatarColorHex = profile.avatarColorHex,
                isVerified = profile.isVerified,
                verificationStatus = profile.verificationStatus,
                matchScore = aiMatchSummary?.matchPercentage ?: profile.matchScore,
                carouselHeight = 260.dp,
                isPhotoLocked = profile.isPhotoLocked,
                shieldedPhotoUrls = profile.shieldedPhotoList,
                isAccessGranted = isAccessGranted,
                onRequestPhotoAccess = onRequestPhotoAccess,
                onPhotoClick = { onClick() }
            )

            // Card Body Details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick() }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            if (profile.isVerified) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Blue Verified Badge",
                                    tint = Color(0xFF1DA1F2),
                                    modifier = Modifier
                                        .size(19.dp)
                                        .testTag("blue_verified_badge_${profile.id}")
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("not_verified_badge_${profile.id}")
                                ) {
                                    Text(
                                        text = "Not Verified",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${profile.age} yrs • ${profile.height} • ${profile.religion}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MatrimonyBurgundy,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Shortlist Favorite Icon Button
                    val heartColor by animateColorAsState(
                        if (profile.isShortlisted) Color(0xFFE91E63) else Color.Gray,
                        label = "heartColor"
                    )
                    IconButton(
                        onClick = onShortlistToggle,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            .testTag("shortlist_button_${profile.id}")
                    ) {
                        Icon(
                            imageVector = if (profile.isShortlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Shortlist Profile",
                            tint = heartColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Detail Items Grid (Community, Marital Status, Profession, Education, Location)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    DetailRow(
                        icon = Icons.Default.People,
                        label = "Community",
                        text = "${profile.caste} (${profile.religion})"
                    )
                    DetailRow(
                        icon = Icons.Default.Info,
                        label = "Marital Status",
                        text = profile.maritalStatus.ifBlank { profile.familyValues.ifBlank { "Never Married" } }
                    )
                    DetailRow(
                        icon = Icons.Default.BusinessCenter,
                        label = "Profession",
                        text = if (profile.company.isNotBlank()) "${profile.profession} at ${profile.company}" else profile.profession
                    )
                    DetailRow(
                        icon = Icons.Default.School,
                        label = "Education",
                        text = profile.education
                    )
                    DetailRow(
                        icon = Icons.Default.LocationOn,
                        label = "City",
                        text = if (profile.state.isNotBlank()) "${profile.city}, ${profile.state}" else profile.city
                    )
                }

                // Distance badge (only shown when distance filter is active)
                val formattedDistance = LocationDistanceHelper.formatDistanceBadge(distanceKm)
                if (formattedDistance != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MatrimonyBurgundy.copy(alpha = 0.09f),
                        modifier = Modifier.testTag("profile_distance_badge_${profile.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Distance",
                                tint = MatrimonyBurgundy,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = formattedDistance,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MatrimonyBurgundy
                            )
                        }
                    }
                }

                // AI Match % Badge & Match Reasons (only shown when AI Match mode is active)
                if (aiMatchSummary != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoldAccent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_ai_match_card_${profile.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MatrimonyBurgundy,
                                modifier = Modifier.testTag("profile_ai_match_badge_${profile.id}")
                            ) {
                                Text(
                                    text = "${aiMatchSummary.matchPercentage}% AI Match",
                                    color = GoldAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = aiMatchSummary.summaryLine,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Buttons Row (AI Report & Send Interest)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onAiInsightsClick,
                        modifier = Modifier
                            .weight(0.45f)
                            .testTag("ai_insights_button_${profile.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MatrimonyBurgundy,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI Report", fontSize = 12.sp, color = MatrimonyBurgundy)
                    }

                    val isConnected = profile.interestStatus == "ACCEPTED"
                    val isPending = profile.interestStatus == "SENT"
                    Button(
                        onClick = if (isConnected) onClick else onSendInterest,
                        enabled = !isPending,
                        modifier = Modifier
                            .weight(0.55f)
                            .testTag("send_interest_button_${profile.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isConnected) VerifiedGreen else MatrimonyBurgundy,
                            disabledContainerColor = Color(0xFF800020).copy(alpha = 0.25f),
                            disabledContentColor = Color.LightGray
                        )
                    ) {
                        Icon(
                            imageVector = when {
                                isConnected -> Icons.AutoMirrored.Filled.Send
                                isPending -> Icons.Default.Favorite
                                else -> Icons.AutoMirrored.Filled.Send
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isConnected -> "Chat Now 💬"
                                isPending -> "Interest Sent"
                                else -> "Send Interest"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    text: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MatrimonyBurgundy,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 12.sp
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Overload of ProfileCard accepting the User domain model.
 */
@Composable
fun ProfileCard(
    user: com.example.data.model.User,
    onClick: () -> Unit,
    onShortlistToggle: () -> Unit,
    onSendInterest: () -> Unit,
    onAiInsightsClick: () -> Unit,
    onKundaliClick: () -> Unit = {},
    currentViewerUid: String = "",
    onRequestPhotoAccess: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ProfileCard(
        profile = user.toProfileEntity(),
        onClick = onClick,
        onShortlistToggle = onShortlistToggle,
        onSendInterest = onSendInterest,
        onAiInsightsClick = onAiInsightsClick,
        onKundaliClick = onKundaliClick,
        currentViewerUid = currentViewerUid,
        onRequestPhotoAccess = onRequestPhotoAccess,
        modifier = modifier
    )
}
