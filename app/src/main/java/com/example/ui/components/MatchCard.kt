package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.model.User
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

/**
 * Matrimonial "Matches" discovery feed card with interactive multi-photo swipe carousel.
 *
 * Requirements satisfied:
 * - Supports list of photos from user.photoUrls / user.effectivePhotos
 * - HorizontalPager swipe carousel with rememberPagerState
 * - Dot indicators (PagerIndicator) overlaid on the image
 * - Coil SubcomposeAsyncImage with ContentScale.Crop and placeholder/error states
 * - Smooth gesture coexistence with LazyColumn
 * - Fallback avatar icon if user has 0 photos
 */
@Composable
fun MatchCard(
    user: User,
    onClick: () -> Unit = {},
    onShortlistToggle: () -> Unit = {},
    onSendInterest: () -> Unit = {},
    onAiInsightsClick: () -> Unit = {},
    currentViewerUid: String = "",
    onRequestPhotoAccess: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && user.allowedViewerUids.contains(currentViewerUid)) ||
        user.id == currentViewerUid ||
        user.id.startsWith("USER_MY_PROFILE")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("match_card_${user.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column {
            // Interactive Multiple Photos Carousel
            ProfilePhotoCarousel(
                photos = user.effectivePhotos,
                userName = user.name,
                initials = user.initials,
                avatarColorHex = user.avatarColorHex,
                isVerified = user.isVerified,
                verificationStatus = user.verificationStatus,
                matchScore = user.matchScore,
                carouselHeight = 260.dp,
                isPhotoLocked = user.isPhotoLocked,
                shieldedPhotoUrls = user.shieldedPhotoUrls,
                isAccessGranted = isAccessGranted,
                onRequestPhotoAccess = onRequestPhotoAccess,
                onPhotoClick = { onClick() }
            )

            // Candidate Information Details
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
                                text = user.fullName.ifBlank { user.name.ifBlank { "Verified Member" } },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            if (user.isVerified) {
                                // Material 3 Blue Verified Tick
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Blue Verified Badge",
                                    tint = Color(0xFF1DA1F2),
                                    modifier = Modifier
                                        .size(19.dp)
                                        .testTag("blue_verified_badge_${user.id}")
                                )
                            } else {
                                // Subtle Not Verified Badge
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("not_verified_badge_${user.id}")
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
                            text = "${user.age} yrs • ${user.height.ifBlank { "Average Height" }} • ${user.religion}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MatrimonyBurgundy,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Shortlist Button
                    val heartColor by animateColorAsState(
                        if (user.isShortlisted) Color(0xFFE91E63) else Color.Gray,
                        label = "heartColor"
                    )
                    IconButton(
                        onClick = onShortlistToggle,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            .testTag("match_card_shortlist_${user.id}")
                    ) {
                        Icon(
                            imageVector = if (user.isShortlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Shortlist Candidate",
                            tint = heartColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Detail Items Grid
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    MatchDetailRow(
                        icon = Icons.Default.People,
                        label = "Community",
                        text = if (user.caste.isNotBlank()) "${user.caste} (${user.religion})" else user.religion
                    )
                    MatchDetailRow(
                        icon = Icons.Default.Info,
                        label = "Marital Status",
                        text = user.maritalStatus.ifBlank { "Never Married" }
                    )
                    MatchDetailRow(
                        icon = Icons.Default.BusinessCenter,
                        label = "Profession",
                        text = if (user.company.isNotBlank()) "${user.profession} at ${user.company}" else user.profession.ifBlank { "Professional" }
                    )
                    MatchDetailRow(
                        icon = Icons.Default.School,
                        label = "Education",
                        text = user.education.ifBlank { "Graduate" }
                    )
                    MatchDetailRow(
                        icon = Icons.Default.LocationOn,
                        label = "Location",
                        text = if (user.state.isNotBlank()) "${user.city}, ${user.state}" else user.city.ifBlank { "India" }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Buttons Row (AI Kundali Report & Send Interest)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onAiInsightsClick,
                        modifier = Modifier
                            .weight(0.45f)
                            .testTag("match_card_ai_report_${user.id}"),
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

                    val isConnected = user.interestStatus == "ACCEPTED"
                    val isPending = user.interestStatus == "SENT"
                    Button(
                        onClick = if (isConnected) onClick else onSendInterest,
                        enabled = !isPending,
                        modifier = Modifier
                            .weight(0.55f)
                            .testTag("match_card_connect_${user.id}"),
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

/**
 * Convenience overload of MatchCard accepting MatrimonyProfileEntity.
 */
@Composable
fun MatchCard(
    profile: MatrimonyProfileEntity,
    onClick: () -> Unit = {},
    onShortlistToggle: () -> Unit = {},
    onSendInterest: () -> Unit = {},
    onAiInsightsClick: () -> Unit = {},
    currentViewerUid: String = "",
    onRequestPhotoAccess: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    MatchCard(
        user = profile.toUser(),
        onClick = onClick,
        onShortlistToggle = onShortlistToggle,
        onSendInterest = onSendInterest,
        onAiInsightsClick = onAiInsightsClick,
        currentViewerUid = currentViewerUid,
        onRequestPhotoAccess = onRequestPhotoAccess,
        modifier = modifier
    )
}

@Composable
private fun MatchDetailRow(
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
