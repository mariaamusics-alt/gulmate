package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

enum class PhotoPrivacyLevel(
    val title: String,
    val description: String,
    val icon: ImageVector
) {
    VISIBLE_TO_ALL(
        title = "Visible to All Members",
        description = "Your verified profile photos are shown to all registered candidates.",
        icon = Icons.Default.Public
    ),
    CONNECTED_MATCHES_ONLY(
        title = "Visible to Connected / Accepted Matches Only",
        description = "Only candidates whose interest you accept can view your profile photos.",
        icon = Icons.Default.Lock
    ),
    BLUR_PHOTOS(
        title = "Blur Photos until Access Request Approved",
        description = "Photos appear blurred with a security watermark until you explicitly grant access.",
        icon = Icons.Default.BlurOn
    ),
    HIDDEN(
        title = "Hide Photos Completely",
        description = "Photos are hidden from public view. Avatar with initials will be displayed.",
        icon = Icons.Default.NoPhotography
    )
}

@Composable
fun PhotoPrivacySettingsCard(
    isPhotoLocked: Boolean = false,
    onPhotoLockChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedPhotoPrivacy by remember(isPhotoLocked) {
        mutableStateOf(
            if (isPhotoLocked) PhotoPrivacyLevel.CONNECTED_MATCHES_ONLY else PhotoPrivacyLevel.VISIBLE_TO_ALL
        )
    }
    var isScreenshotProtectionEnabled by remember { mutableStateOf(true) }
    var isWatermarkEnabled by remember { mutableStateOf(true) }
    var hidePhoneFromUnmatched by remember { mutableStateOf(true) }
    var isIncognitoMode by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("photo_privacy_settings_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MatrimonyBurgundy.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Photo & Profile Privacy Controls",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Customize photo visibility, watermark protection, and search privacy.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // Section 1: Photo Privacy Level
            Text(
                text = "Photo Visibility Level",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MatrimonyBurgundy
            )
            Spacer(modifier = Modifier.height(8.dp))

            PhotoPrivacyLevel.values().forEach { level ->
                val isSelected = selectedPhotoPrivacy == level
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable {
                            selectedPhotoPrivacy = level
                            onPhotoLockChanged(level != PhotoPrivacyLevel.VISIBLE_TO_ALL)
                        }
                        .testTag("photo_privacy_option_${level.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MatrimonyBurgundy.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = androidx.compose.foundation.BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { selectedPhotoPrivacy = level },
                            colors = RadioButtonDefaults.colors(selectedColor = MatrimonyBurgundy)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = level.icon,
                            contentDescription = null,
                            tint = if (isSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = level.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = level.description,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // Section 2: Photo Safety Protections
            Text(
                text = "Photo Protection & Safety Features",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MatrimonyBurgundy
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Screenshot Protection Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PhonelinkLock,
                        contentDescription = null,
                        tint = VerifiedGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Anti-Screenshot Protection",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Prevents profile photos from being screenshotted or saved on Android.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isScreenshotProtectionEnabled,
                    onCheckedChange = { isScreenshotProtectionEnabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MatrimonyBurgundy),
                    modifier = Modifier.testTag("screenshot_protection_switch")
                )
            }

            // Photo Watermark Protection
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = null,
                        tint = VerifiedGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Dynamic Security Watermark",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Overlays your Matrimony Profile ID across images to deter photo misuse.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isWatermarkEnabled,
                    onCheckedChange = { isWatermarkEnabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MatrimonyBurgundy),
                    modifier = Modifier.testTag("watermark_switch")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // Section 3: Contact & Search Privacy
            Text(
                text = "Contact & Search Privacy",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MatrimonyBurgundy
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Hide Phone Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LockReset,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Hide Phone Number",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Only show contact details after explicit mutual interest accept.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = hidePhoneFromUnmatched,
                    onCheckedChange = { hidePhoneFromUnmatched = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MatrimonyBurgundy),
                    modifier = Modifier.testTag("hide_phone_switch")
                )
            }

            // Incognito Browsing Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isIncognitoMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = if (isIncognitoMode) MatrimonyBurgundy else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Incognito Search Mode",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Browse profiles privately without appearing in public recommendations.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isIncognitoMode,
                    onCheckedChange = { isIncognitoMode = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MatrimonyBurgundy),
                    modifier = Modifier.testTag("incognito_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Current Active Privacy Summary Badge
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = VerifiedGreen.copy(alpha = 0.08f),
                border = androidx.compose.foundation.BorderStroke(1.dp, VerifiedGreen.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = VerifiedGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Active Status: Photos set to '${selectedPhotoPrivacy.title}' with Screenshot Protection Active.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
