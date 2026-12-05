package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LuxuryGoldGradient
import com.example.ui.theme.VerifiedGreen

@Composable
fun MatrimonyAvatar(
    initials: String,
    colorHex: String,
    size: Dp = 64.dp,
    isVerified: Boolean = true,
    isOnline: Boolean = false,
    photoUrl: String? = null,
    isPhotoLocked: Boolean = false,
    isAccessGranted: Boolean = true,
    modifier: Modifier = Modifier
) {
    val baseColor = try {
        Color(android.graphics.Color.parseColor(colorHex))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    val gradientBrush = Brush.linearGradient(
        colors = listOf(
            baseColor,
            baseColor.copy(alpha = 0.75f)
        )
    )

    val cleanUrl = photoUrl?.trim()?.takeIf { it.isNotBlank() }
    val isRestricted = cleanUrl != null && isPhotoLocked && !isAccessGranted

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Outer avatar circle with Luxury Gold Ring
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(gradientBrush)
                .border(2.5.dp, LuxuryGoldGradient, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (cleanUrl != null) {
                if (isRestricted) {
                    // Privacy Shield Locked Photo: Frosted Blur + Gold Lock Badge
                    Box(
                        modifier = Modifier
                            .size(size)
                            .background(Color(0xFF2C141C)),
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(cleanUrl)
                                .crossfade(true)
                                .transformations(com.example.util.BlurBitmapTransformation(radius = 22))
                                .build(),
                            contentDescription = "Shielded Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(size)
                                .blur(18.dp),
                            error = { errorState ->
                                try {
                                    android.util.Log.w(
                                        "PHOTO_LOAD_DEBUG",
                                        "MatrimonyAvatar(restricted) failed loading url=$cleanUrl: ${errorState.result.throwable.message}",
                                        errorState.result.throwable
                                    )
                                } catch (_: Throwable) {}
                                Box(
                                    modifier = Modifier
                                        .size(size)
                                        .background(gradientBrush)
                                )
                            }
                        )
                        Box(
                            modifier = Modifier
                                .size(size)
                                .background(Color.Black.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Photo Locked",
                                tint = GoldAccent,
                                modifier = Modifier.size(size * 0.42f)
                            )
                        }
                    }
                } else {
                    // Public or accessible photo
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(cleanUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Avatar Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(size),
                        loading = {
                            Box(
                                modifier = Modifier
                                    .size(size)
                                    .background(gradientBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials.take(2).uppercase(),
                                    color = Color.White,
                                    fontSize = (size.value * 0.38f).sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        },
                        error = { errorState ->
                            try {
                                android.util.Log.w(
                                    "PHOTO_LOAD_DEBUG",
                                    "MatrimonyAvatar failed loading url=$cleanUrl: ${errorState.result.throwable.message}",
                                    errorState.result.throwable
                                )
                            } catch (_: Throwable) {}
                            Box(
                                modifier = Modifier
                                    .size(size)
                                    .background(gradientBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials.take(2).uppercase(),
                                    color = Color.White,
                                    fontSize = (size.value * 0.38f).sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    )
                }
            } else {
                Text(
                    text = initials.take(2).uppercase(),
                    color = Color.White,
                    fontSize = (size.value * 0.38f).sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // Verification Badge (Bottom Right)
        if (isVerified) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .background(Color.White, CircleShape)
                    .padding(1.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Verified Profile",
                    tint = VerifiedGreen,
                    modifier = Modifier.size(size * 0.32f)
                )
            }
        } else if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.28f)
                    .background(Color.White, CircleShape)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(size * 0.22f)
                        .background(Color(0xFF00C853), CircleShape)
                )
            }
        }
    }
}

