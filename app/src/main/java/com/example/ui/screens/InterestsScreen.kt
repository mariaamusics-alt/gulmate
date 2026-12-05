package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.components.MatrimonyAvatar
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@Composable
fun InterestsScreen(
    receivedInterests: List<MatrimonyProfileEntity>,
    sentInterests: List<MatrimonyProfileEntity>,
    acceptedMatches: List<MatrimonyProfileEntity>,
    shortlistedProfiles: List<MatrimonyProfileEntity>,
    onAcceptInterest: (MatrimonyProfileEntity) -> Unit,
    onDeclineInterest: (MatrimonyProfileEntity) -> Unit,
    onStartChat: (MatrimonyProfileEntity) -> Unit,
    onProfileClick: (MatrimonyProfileEntity) -> Unit,
    onRemoveShortlist: (MatrimonyProfileEntity) -> Unit,
    onCancelInterest: ((MatrimonyProfileEntity) -> Unit)? = null,
    currentViewerUid: String = "",
    modifier: Modifier = Modifier
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Received (${receivedInterests.size})",
        "Accepted (${acceptedMatches.size})",
        "Sent (${sentInterests.size})",
        "Shortlisted (${shortlistedProfiles.size})"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("interests_screen")
    ) {
        // Header Title
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Interests & Connections",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Track incoming proposals, active chats, and shortlisted profiles",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Sub-tabs
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MatrimonyBurgundy,
            indicator = { tabPositions ->
                if (selectedTabIndex < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = MatrimonyBurgundy
                    )
                }
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    modifier = Modifier.testTag("interests_tab_$index"),
                    text = {
                        Text(
                            text = title,
                            fontSize = 12.sp,
                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        // Tab Content List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTabIndex) {
                0 -> {
                    if (receivedInterests.isEmpty()) {
                        item { EmptyStateView("No Pending Received Interests", "When other members express interest in your profile, proposals will show here.") }
                    } else {
                        items(receivedInterests, key = { it.id }) { profile ->
                            ReceivedInterestCard(
                                profile = profile,
                                currentViewerUid = currentViewerUid,
                                onAccept = { onAcceptInterest(profile) },
                                onDecline = { onDeclineInterest(profile) },
                                onClick = { onProfileClick(profile) }
                            )
                        }
                    }
                }
                1 -> {
                    if (acceptedMatches.isEmpty()) {
                        item { EmptyStateView("No Connected Matches Yet", "Accepted proposals will unlock direct chat conversations.") }
                    } else {
                        items(acceptedMatches, key = { it.id }) { profile ->
                            AcceptedMatchCard(
                                profile = profile,
                                currentViewerUid = currentViewerUid,
                                onStartChat = { onStartChat(profile) },
                                onClick = { onProfileClick(profile) }
                            )
                        }
                    }
                }
                2 -> {
                    if (sentInterests.isEmpty()) {
                        item { EmptyStateView("No Sent Interests", "Browse daily recommendations and tap 'Send Interest' to express your interest.") }
                    } else {
                        items(sentInterests, key = { it.id }) { profile ->
                            SentInterestCard(
                                profile = profile,
                                currentViewerUid = currentViewerUid,
                                onCancel = onCancelInterest?.let { { it(profile) } },
                                onClick = { onProfileClick(profile) }
                            )
                        }
                    }
                }
                3 -> {
                    if (shortlistedProfiles.isEmpty()) {
                        item { EmptyStateView("No Shortlisted Profiles", "Tap the heart icon on any card to bookmark profiles for review later.") }
                    } else {
                        items(shortlistedProfiles, key = { it.id }) { profile ->
                            ShortlistedProfileCard(
                                profile = profile,
                                currentViewerUid = currentViewerUid,
                                onRemove = { onRemoveShortlist(profile) },
                                onClick = { onProfileClick(profile) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceivedInterestCard(
    profile: MatrimonyProfileEntity,
    currentViewerUid: String = "",
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onClick: () -> Unit
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("received_card_${profile.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()
                MatrimonyAvatar(
                    initials = profile.initials,
                    colorHex = profile.avatarColorHex,
                    size = 52.dp,
                    isVerified = profile.isVerified,
                    photoUrl = primaryPhoto,
                    isPhotoLocked = profile.isPhotoShielded(primaryPhoto, 0),
                    isAccessGranted = isAccessGranted
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${profile.age} yrs • ${profile.profession}",
                        fontSize = 13.sp,
                        color = MatrimonyBurgundy,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${profile.city} • ${profile.religion}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    modifier = Modifier.weight(0.4f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Decline", fontSize = 12.sp)
                }

                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(0.6f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Accept Interest", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AcceptedMatchCard(
    profile: MatrimonyProfileEntity,
    currentViewerUid: String = "",
    onStartChat: () -> Unit,
    onClick: () -> Unit
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()
            MatrimonyAvatar(
                initials = profile.initials,
                colorHex = profile.avatarColorHex,
                size = 52.dp,
                isVerified = profile.isVerified,
                isOnline = true,
                photoUrl = primaryPhoto,
                isPhotoLocked = profile.isPhotoShielded(primaryPhoto, 0),
                isAccessGranted = isAccessGranted
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Connected Match • ${profile.city}",
                    fontSize = 12.sp,
                    color = VerifiedGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Button(
                onClick = onStartChat,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Chat", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SentInterestCard(
    profile: MatrimonyProfileEntity,
    currentViewerUid: String = "",
    onCancel: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()
            MatrimonyAvatar(
                initials = profile.initials,
                colorHex = profile.avatarColorHex,
                size = 48.dp,
                isVerified = profile.isVerified,
                photoUrl = primaryPhoto,
                isPhotoLocked = profile.isPhotoShielded(primaryPhoto, 0),
                isAccessGranted = isAccessGranted
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "${profile.age} yrs • ${profile.profession}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onCancel != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MatrimonyBurgundy.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = "Pending",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = MatrimonyBurgundy,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onCancel,
                        shape = CircleShape,
                        modifier = Modifier.height(30.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("Cancel", fontSize = 11.sp)
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = MatrimonyBurgundy.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "Interest Sent",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        color = MatrimonyBurgundy,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortlistedProfileCard(
    profile: MatrimonyProfileEntity,
    currentViewerUid: String = "",
    onRemove: () -> Unit,
    onClick: () -> Unit
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()
            MatrimonyAvatar(
                initials = profile.initials,
                colorHex = profile.avatarColorHex,
                size = 48.dp,
                isVerified = profile.isVerified,
                photoUrl = primaryPhoto,
                isPhotoLocked = profile.isPhotoShielded(primaryPhoto, 0),
                isAccessGranted = isAccessGranted
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "${profile.age} yrs • ${profile.education}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onRemove,
                shape = CircleShape,
                modifier = Modifier.height(32.dp)
            ) {
                Icon(imageVector = Icons.Default.Favorite, contentDescription = null, tint = Color(0xFFE91E63), modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Saved", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun EmptyStateView(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = null,
                    tint = MatrimonyBurgundy,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
