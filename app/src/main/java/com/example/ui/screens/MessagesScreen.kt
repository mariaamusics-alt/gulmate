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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.ui.components.MatrimonyAvatar
import com.example.ui.theme.MatrimonyBurgundy

@Composable
fun MessagesScreen(
    conversations: List<MessageEntity>,
    pendingRequests: List<MatrimonyProfileEntity> = emptyList(),
    allProfiles: List<MatrimonyProfileEntity>,
    onSelectConversation: (MatrimonyProfileEntity) -> Unit,
    onAcceptRequest: (MatrimonyProfileEntity) -> Unit = {},
    onDeclineRequest: (MatrimonyProfileEntity) -> Unit = {},
    onProfileClick: (MatrimonyProfileEntity) -> Unit = {},
    currentViewerUid: String = "",
    unreadMessagesCount: Int = 0,
    unreadCountByProfile: Map<String, Int> = emptyMap(),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("messages_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Conversations & Messages",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (unreadMessagesCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MatrimonyBurgundy,
                        modifier = Modifier.testTag("messages_header_unread_badge")
                    ) {
                        Text(
                            text = if (unreadMessagesCount > 99) "99+" else unreadMessagesCount.toString(),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(
                text = "Manage incoming proposals and chat directly with accepted matches",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (pendingRequests.isEmpty() && conversations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = MatrimonyBurgundy,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Active Conversations Yet",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Accept incoming interest proposals or send interest to matches to unlock direct messaging.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // 1. Pending Connect Requests Section
                if (pendingRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "Pending Requests (${pendingRequests.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                        )
                    }

                    items(pendingRequests, key = { "req_${it.id}" }) { profile ->
                        PendingRequestCard(
                            profile = profile,
                            currentViewerUid = currentViewerUid,
                            onAccept = { onAcceptRequest(profile) },
                            onDecline = { onDeclineRequest(profile) },
                            onClick = { onProfileClick(profile) }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                // 2. Existing Conversations Section
                val pendingIds = pendingRequests.map { it.id }.toSet()
                val displayConversations = conversations.filter { it.profileId !in pendingIds }

                if (displayConversations.isNotEmpty()) {
                    item {
                        Text(
                            text = "Conversations",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(
                                top = if (pendingRequests.isNotEmpty()) 12.dp else 4.dp,
                                bottom = 8.dp
                            )
                        )
                    }

                    items(displayConversations, key = { it.profileId.ifBlank { "msg_${it.id}" } }) { msg ->
                        val profile = allProfiles.find { it.id == msg.profileId }
                        if (profile != null) {
                            if (profile.interestStatus == "RECEIVED") {
                                PendingRequestCard(
                                    profile = profile,
                                    currentViewerUid = currentViewerUid,
                                    onAccept = { onAcceptRequest(profile) },
                                    onDecline = { onDeclineRequest(profile) },
                                    onClick = { onProfileClick(profile) }
                                )
                            } else {
                                val rowUnreadCount = unreadCountByProfile[profile.id] ?: 0
                                val isUnread = rowUnreadCount > 0 || (!msg.isFromUser && msg.status != "READ")
                                ConversationRow(
                                    profile = profile,
                                    currentViewerUid = currentViewerUid,
                                    lastMessage = msg.text,
                                    isUnread = isUnread,
                                    unreadCount = rowUnreadCount,
                                    onClick = { onSelectConversation(profile) }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingRequestCard(
    profile: MatrimonyProfileEntity,
    currentViewerUid: String = "",
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onClick: () -> Unit
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")
    val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("pending_request_card_${profile.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        fontSize = 15.sp,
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

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    modifier = Modifier
                        .weight(0.4f)
                        .testTag("decline_request_button_${profile.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Decline",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Decline", fontSize = 12.sp)
                }

                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .weight(0.6f)
                        .testTag("accept_request_button_${profile.id}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MatrimonyBurgundy,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Accept",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    profile: MatrimonyProfileEntity,
    currentViewerUid: String = "",
    lastMessage: String,
    isUnread: Boolean = false,
    unreadCount: Int = 0,
    onClick: () -> Unit
) {
    val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")
    val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("conversation_row_${profile.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profile.name,
                        fontWeight = if (isUnread) FontWeight.ExtraBold else FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = profile.lastActive,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lastMessage,
                        fontSize = 13.sp,
                        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MatrimonyBurgundy,
                            modifier = Modifier.testTag("conversation_unread_badge_${profile.id}")
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else if (isUnread) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MatrimonyBurgundy,
                            modifier = Modifier.size(8.dp)
                        ) {}
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

