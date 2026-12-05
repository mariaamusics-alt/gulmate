package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.model.RequestDocument
import com.example.data.firebase.notification.NotificationDocument
import com.example.ui.components.MatrimonyAvatar
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.layout.ContentScale
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<NotificationDocument>,
    onNotificationClick: (NotificationDocument) -> Unit,
    onMarkAllAsRead: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAcceptRequest: (NotificationDocument) -> Unit = {},
    onDeclineRequest: (NotificationDocument) -> Unit = {},
    pendingInterestSenderUids: Set<String> = emptySet(),
    pendingPhotoRequestIds: Set<String> = emptySet(),
    acceptedProfileUids: Set<String> = emptySet(),
    allowedPhotoViewerUids: Set<String> = emptySet()
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("notifications_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Notifications",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        val unreadCount = notifications.count { !it.read }
                        Text(
                            text = if (unreadCount > 0) "$unreadCount unread notifications" else "All caught up",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("notifications_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (notifications.any { !it.read }) {
                        TextButton(
                            onClick = onMarkAllAsRead,
                            modifier = Modifier.testTag("mark_all_read_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MatrimonyBurgundy
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mark all read",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MatrimonyBurgundy
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        if (notifications.isEmpty()) {
            EmptyNotificationsView(modifier = Modifier.padding(paddingValues))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .testTag("notifications_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(notifications, key = { it.notificationId.ifBlank { it.hashCode().toString() } }) { notification ->
                    val resolvedActionStatus = resolveNotificationActionStatus(
                        notification = notification,
                        pendingInterestSenderUids = pendingInterestSenderUids,
                        pendingPhotoRequestIds = pendingPhotoRequestIds,
                        acceptedProfileUids = acceptedProfileUids,
                        allowedPhotoViewerUids = allowedPhotoViewerUids
                    )
                    NotificationItemCard(
                        notification = notification,
                        resolvedActionStatus = resolvedActionStatus,
                        onClick = { onNotificationClick(notification) },
                        onAccept = { onAcceptRequest(notification) },
                        onDecline = { onDeclineRequest(notification) }
                    )
                }
            }
        }
    }
}

private fun resolveNotificationActionStatus(
    notification: NotificationDocument,
    pendingInterestSenderUids: Set<String>,
    pendingPhotoRequestIds: Set<String>,
    acceptedProfileUids: Set<String>,
    allowedPhotoViewerUids: Set<String>
): String {
    if (!notification.isActionableRequestType()) return ""
    val explicit = notification.actionStatus.trim().uppercase()
    if (explicit == RequestDocument.STATUS_ACCEPTED || explicit == RequestDocument.STATUS_DECLINED) {
        return explicit
    }
    val actorId = notification.profileUid.ifBlank { notification.actorUid }.trim()
    return when (notification.type) {
        NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST -> {
            when {
                notification.requestId.isNotBlank() && notification.requestId in pendingPhotoRequestIds -> RequestDocument.STATUS_PENDING
                actorId.isNotBlank() && actorId in allowedPhotoViewerUids -> RequestDocument.STATUS_ACCEPTED
                else -> RequestDocument.STATUS_PENDING
            }
        }
        NotificationDocument.TYPE_CONNECTION_REQUEST,
        NotificationDocument.TYPE_CHAT_REQUEST -> {
            when {
                actorId.isNotBlank() && actorId in acceptedProfileUids -> RequestDocument.STATUS_ACCEPTED
                actorId.isNotBlank() && actorId in pendingInterestSenderUids -> RequestDocument.STATUS_PENDING
                else -> RequestDocument.STATUS_PENDING
            }
        }
        else -> explicit
    }
}

@Composable
private fun NotificationItemCard(
    notification: NotificationDocument,
    resolvedActionStatus: String = "",
    onClick: () -> Unit,
    onAccept: () -> Unit = {},
    onDecline: () -> Unit = {}
) {
    val isUnread = !notification.read

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("notification_item_${notification.notificationId}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnread) {
                MatrimonyBurgundy.copy(alpha = 0.05f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isUnread) 2.dp else 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Actor Avatar or Icon
                Box {
                    val fallbackInitials = notification.actorName
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .map { it.first().uppercase() }
                        .joinToString("")
                        .ifBlank { "U" }

                    if (notification.actorPhotoUrl.isNotBlank()) {
                        SubcomposeAsyncImage(
                            model = notification.actorPhotoUrl,
                            contentDescription = notification.actorName,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            error = {
                                MatrimonyAvatar(
                                    initials = fallbackInitials,
                                    colorHex = "#7B1113",
                                    size = 46.dp
                                )
                            }
                        )
                    } else if (notification.actorName.isNotBlank()) {
                        MatrimonyAvatar(
                            initials = fallbackInitials,
                            colorHex = "#7B1113",
                            size = 46.dp
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = CircleShape,
                            color = getNotificationColor(notification.type).copy(alpha = 0.15f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = getNotificationIcon(notification.type),
                                    contentDescription = null,
                                    tint = getNotificationColor(notification.type),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Type Badge on avatar
                    Surface(
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.BottomEnd),
                        shape = CircleShape,
                        color = getNotificationColor(notification.type)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = getNotificationIcon(notification.type),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Body content
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = notification.title.ifBlank { getNotificationDefaultTitle(notification.type) },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = formatNotificationTime(notification.createdAtEpochMs),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = notification.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Unread dot
                if (isUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MatrimonyBurgundy)
                    )
                }
            }

            if (notification.type == NotificationDocument.TYPE_SHORTLIST ||
                notification.type == NotificationDocument.TYPE_LIKE
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    onClick = onClick,
                    shape = RoundedCornerShape(8.dp),
                    color = getNotificationColor(notification.type).copy(alpha = 0.12f),
                    modifier = Modifier.testTag("notification_view_profile_${notification.notificationId}")
                ) {
                    Text(
                        text = "View Profile →",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = getNotificationColor(notification.type)
                    )
                }
            }

            // Inline Accept / Decline actions OR status receipt badge for actionable request notifications
            if (notification.isActionableRequestType()) {
                Spacer(modifier = Modifier.height(10.dp))
                when (resolvedActionStatus) {
                    RequestDocument.STATUS_ACCEPTED -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VerifiedGreen.copy(alpha = 0.12f),
                            modifier = Modifier.testTag("notification_status_accepted_${notification.notificationId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = VerifiedGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (notification.type == NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST) {
                                        "Photo Access Granted"
                                    } else {
                                        "Accepted • Connected"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VerifiedGreen
                                )
                            }
                        }
                    }
                    RequestDocument.STATUS_DECLINED -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.testTag("notification_status_declined_${notification.notificationId}")
                        ) {
                            Text(
                                text = "Declined",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDecline,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("notification_decline_${notification.notificationId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Decline request",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Decline",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Button(
                                onClick = onAccept,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("notification_accept_${notification.notificationId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Accept request",
                                    modifier = Modifier.size(16.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (notification.type == NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST) {
                                        "Allow Photos"
                                    } else {
                                        "Accept"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyNotificationsView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(80.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.NotificationsNone,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "No Notifications Yet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "When other members like, shortlist, or send connection requests to you, you'll see them here instantly in real time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

private fun getNotificationIcon(type: String): ImageVector {
    return when (type) {
        NotificationDocument.TYPE_LIKE -> Icons.Default.Favorite
        NotificationDocument.TYPE_SHORTLIST -> Icons.Default.Star
        NotificationDocument.TYPE_CONNECTION_REQUEST -> Icons.Default.Group
        NotificationDocument.TYPE_CONNECTION_ACCEPTED -> Icons.Default.Check
        NotificationDocument.TYPE_CHAT_REQUEST -> Icons.AutoMirrored.Filled.Chat
        NotificationDocument.TYPE_MATCH_CREATED -> Icons.Default.Favorite
        NotificationDocument.TYPE_NEW_MESSAGE -> Icons.AutoMirrored.Filled.Chat
        NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST -> Icons.Default.Lock
        NotificationDocument.TYPE_PHOTO_ACCESS_ACCEPTED -> Icons.Default.CheckCircle
        NotificationDocument.TYPE_PHOTO_ACCESS_DECLINED -> Icons.Default.Close
        else -> Icons.Default.Notifications
    }
}

private fun getNotificationColor(type: String): Color {
    return when (type) {
        NotificationDocument.TYPE_LIKE -> Color(0xFFE91E63)
        NotificationDocument.TYPE_SHORTLIST -> GoldAccent
        NotificationDocument.TYPE_CONNECTION_REQUEST -> Color(0xFF2196F3)
        NotificationDocument.TYPE_CONNECTION_ACCEPTED -> Color(0xFF4CAF50)
        NotificationDocument.TYPE_CHAT_REQUEST -> Color(0xFF009688)
        NotificationDocument.TYPE_MATCH_CREATED -> MatrimonyBurgundy
        NotificationDocument.TYPE_NEW_MESSAGE -> Color(0xFF009688)
        NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST -> Color(0xFFE65100)
        NotificationDocument.TYPE_PHOTO_ACCESS_ACCEPTED -> VerifiedGreen
        NotificationDocument.TYPE_PHOTO_ACCESS_DECLINED -> Color(0xFF757575)
        else -> MatrimonyBurgundy
    }
}

private fun getNotificationDefaultTitle(type: String): String {
    return when (type) {
        NotificationDocument.TYPE_LIKE -> "New Like"
        NotificationDocument.TYPE_SHORTLIST -> "Profile Shortlisted"
        NotificationDocument.TYPE_CONNECTION_REQUEST -> "Connection Request"
        NotificationDocument.TYPE_CONNECTION_ACCEPTED -> "Request Accepted"
        NotificationDocument.TYPE_CHAT_REQUEST -> "Chat Request"
        NotificationDocument.TYPE_MATCH_CREATED -> "New Royal Match!"
        NotificationDocument.TYPE_NEW_MESSAGE -> "New Message"
        NotificationDocument.TYPE_PHOTO_ACCESS_REQUEST -> "Photo Access Request"
        NotificationDocument.TYPE_PHOTO_ACCESS_ACCEPTED -> "Photo Access Granted"
        NotificationDocument.TYPE_PHOTO_ACCESS_DECLINED -> "Photo Access Declined"
        else -> "Notification"
    }
}

private fun formatNotificationTime(epochMs: Long): String {
    if (epochMs <= 0) return ""
    val diff = System.currentTimeMillis() - epochMs
    return when {
        diff < 60_000 -> "Just now"
        diff < 3600_000 -> "${diff / 60_000}m ago"
        diff < 86400_000 -> "${diff / 3600_000}h ago"
        diff < 172800_000 -> "Yesterday"
        else -> {
            val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
            sdf.format(Date(epochMs))
        }
    }
}
