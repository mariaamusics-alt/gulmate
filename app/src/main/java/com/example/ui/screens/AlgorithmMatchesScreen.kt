package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.algorithm.KundaliAttireMatchEngine
import com.example.data.algorithm.MatchAlgorithmResult
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.components.MatrimonyAvatar
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@Composable
fun AlgorithmMatchesScreen(
    userProfile: UserProfileEntity,
    profiles: List<MatrimonyProfileEntity>,
    onProfileClick: (MatrimonyProfileEntity) -> Unit,
    onShortlistToggle: (MatrimonyProfileEntity) -> Unit,
    onSendInterest: (MatrimonyProfileEntity) -> Unit,
    onAiReportClick: (MatrimonyProfileEntity) -> Unit,
    onRecalculateAlgorithm: () -> Unit,
    currentViewerUid: String = "",
    modifier: Modifier = Modifier
) {
    var algorithmSortOption by remember { mutableStateOf("ALL") } // "ALL", "KUNDALI", "ATTIRE", "CRITERIA"

    // Calculate dynamic algorithm results for all profiles
    val computedProfiles = remember(userProfile, profiles) {
        profiles.map { candidate ->
            val result = KundaliAttireMatchEngine.computeMatch(userProfile, candidate)
            Pair(candidate, result)
        }
    }

    // Filter & Sort based on option
    val sortedList = remember(computedProfiles, algorithmSortOption) {
        val filtered = when (algorithmSortOption) {
            "KUNDALI" -> computedProfiles.filter { it.second.kundaliGunaScore >= 28 }
            "ATTIRE" -> computedProfiles.filter { it.second.attireMatchScore >= 85 }
            "CRITERIA" -> computedProfiles.filter { it.second.requirementMatchScore >= 80 }
            else -> computedProfiles
        }
        filtered.sortedByDescending { it.second.overallMatchScore }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("algorithm_matches_screen"),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        // Algorithm Explanation Header
        item {
            AlgorithmEngineBanner(
                userProfile = userProfile,
                onRecalculate = onRecalculateAlgorithm
            )
        }

        // Sort & Filter Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = algorithmSortOption == "ALL",
                    onClick = { algorithmSortOption = "ALL" },
                    label = { Text("All Matches (${computedProfiles.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("algo_chip_all")
                )
                FilterChip(
                    selected = algorithmSortOption == "KUNDALI",
                    onClick = { algorithmSortOption = "KUNDALI" },
                    label = { Text("🕉️ Kundali (28+ Gunas)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("algo_chip_kundali")
                )
                FilterChip(
                    selected = algorithmSortOption == "ATTIRE",
                    onClick = { algorithmSortOption = "ATTIRE" },
                    label = { Text("👗 Attire Harmony (85%+)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("algo_chip_attire")
                )
            }
        }

        // Section Title
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Automated AI Recommendations",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${sortedList.size} Candidates Found",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Candidates List with Algorithm Badges
        if (sortedList.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    Text("No profiles match the specific algorithm criteria filter.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(sortedList, key = { it.first.id }) { (candidate, result) ->
                AlgorithmProfileCard(
                    profile = candidate,
                    result = result,
                    currentViewerUid = currentViewerUid.ifBlank { userProfile.authUserId },
                    onClick = { onProfileClick(candidate) },
                    onShortlistToggle = { onShortlistToggle(candidate) },
                    onSendInterest = { onSendInterest(candidate) },
                    onAiReportClick = { onAiReportClick(candidate) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun AlgorithmEngineBanner(
    userProfile: UserProfileEntity,
    onRecalculate: () -> Unit
) {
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
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4A148C),
                            Color(0xFF7B1FA2),
                            Color(0xFF8E24AA)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoldAccent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.Psychology, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("AI MATCHMAKING ENGINE", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }

                    IconButton(onClick = onRecalculate) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Recalculate", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Automated Horoscope, Attire & Requirements Matcher",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Active User Profile: ${userProfile.name} • Star: ${userProfile.nakshatra} (${userProfile.rashi}) • Attire: ${userProfile.attireStyle}",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Breakdown Parameter Pills
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ParameterChip("🕉️ Kundali (36 Gunas)")
                    ParameterChip("👗 Attire Style")
                    ParameterChip("🎯 Target Requirements")
                }
            }
        }
    }
}

@Composable
private fun ParameterChip(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.15f)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun AlgorithmProfileCard(
    profile: MatrimonyProfileEntity,
    result: MatchAlgorithmResult,
    currentViewerUid: String = "",
    onClick: () -> Unit,
    onShortlistToggle: () -> Unit,
    onSendInterest: () -> Unit,
    onAiReportClick: () -> Unit
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() }
            .testTag("algo_profile_card_${profile.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically) {
                MatrimonyAvatar(
                    initials = profile.initials,
                    colorHex = profile.avatarColorHex,
                    size = 56.dp,
                    isVerified = profile.isVerified,
                    photoUrl = primaryPhoto,
                    isPhotoLocked = profile.isPhotoShielded(primaryPhoto, 0),
                    isAccessGranted = isAccessGranted
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = profile.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Overall Match Badge
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MatrimonyBurgundy
                        ) {
                            Text(
                                text = "${result.overallMatchScore}% MATCH",
                                color = GoldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "${profile.age} yrs, ${profile.height} • ${profile.profession}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${profile.city} • ${profile.religion} (${profile.caste})",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Algorithm breakdown metrics row
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🕉️ Kundali Gunas: ${result.kundaliGunaScore}/36",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy
                        )
                        Text(
                            text = "👗 Attire Match: ${result.attireMatchScore}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = VerifiedGreen
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Nakshatra: ${profile.nakshatra} (${profile.rashi}) • Attire: ${profile.attireStyle}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAiReportClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = MatrimonyBurgundy, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Kundali Report", fontSize = 11.sp)
                }

                Button(
                    onClick = onSendInterest,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (profile.isInterestSent) VerifiedGreen else MatrimonyBurgundy
                    )
                ) {
                    Icon(
                        imageVector = if (profile.isInterestSent) Icons.Default.CheckCircle else Icons.Default.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (profile.isInterestSent) "Interest Sent" else "Send Interest",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
