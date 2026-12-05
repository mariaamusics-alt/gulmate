package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LuxuryGoldGradient
import com.example.ui.theme.MatrimonyBurgundy
import kotlinx.coroutines.launch

/**
 * Interactive Profile Photo Carousel for Matrimonial Match & Profile Cards.
 *
 * Features:
 * - Smooth HorizontalPager for multi-photo swiping.
 * - Per-photo privacy shield: public photos render clearly, while shielded photos
 *   appear softly blurred with an individual lock overlay and access request action.
 * - Whole carousel remains freely swipeable even when specific photos are shielded.
 * - Dynamic bottom dot indicators and counter pill (e.g., "1/4").
 * - Non-intrusive left/right arrow affordances for convenient one-tap navigation.
 * - Clean touch handling without gesture-intercepting transparent overlays.
 * - Fallback avatar for zero-photos profiles.
 */
@Composable
fun ProfilePhotoCarousel(
    photos: List<String>,
    modifier: Modifier = Modifier,
    userName: String = "Candidate",
    initials: String = "BM",
    avatarColorHex: String = "#800020",
    isVerified: Boolean = false,
    verificationStatus: String = "ID & Photo Verified",
    matchScore: Int? = null,
    carouselHeight: Dp = 260.dp,
    isPhotoLocked: Boolean = false,
    shieldedPhotoUrls: List<String> = emptyList(),
    isAccessGranted: Boolean = true,
    onRequestPhotoAccess: () -> Unit = {},
    onPhotoClick: ((Int) -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val validPhotos = remember(photos) { photos.filter { it.isNotBlank() } }
    var isFullScreenViewerOpen by remember { androidx.compose.runtime.mutableStateOf(false) }
    var selectedPhotoIndex by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(carouselHeight)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(Color(0xFF2B0A12))
    ) {
        if (validPhotos.isEmpty()) {
            // Fallback avatar icon when user has zero photos
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF4A0014),
                                Color(0xFF800020),
                                Color(0xFF5B2C6F)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    MatrimonyAvatar(
                        initials = initials,
                        colorHex = avatarColorHex,
                        size = 84.dp,
                        isVerified = isVerified
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Photos Available Upon Request",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        } else {
            // Horizontal Pager for swiping multiple profile photos
            val pagerState = rememberPagerState(pageCount = { validPhotos.size })

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("photo_carousel_pager"),
                userScrollEnabled = validPhotos.size > 1
            ) { page ->
                val photoUrl = validPhotos[page]

                // Determine photo shield status: if shieldedPhotoUrls is non-empty, only lock those specific photos;
                // otherwise fall back to overall profile isPhotoLocked flag.
                val isPhotoShielded = if (shieldedPhotoUrls.isNotEmpty()) {
                    shieldedPhotoUrls.contains(photoUrl) || shieldedPhotoUrls.contains(page.toString())
                } else {
                    isPhotoLocked
                }
                val isPageRestricted = isPhotoShielded && !isAccessGranted

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (!isPageRestricted) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (onPhotoClick != null) {
                                        onPhotoClick(page)
                                    } else {
                                        selectedPhotoIndex = page
                                        isFullScreenViewerOpen = true
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    // Photo Async Image
                    val context = LocalContext.current
                    val imageRequest = remember(photoUrl, isPageRestricted) {
                        ImageRequest.Builder(context)
                            .data(photoUrl)
                            .crossfade(true)
                            .apply {
                                if (isPageRestricted) {
                                    transformations(com.example.util.BlurBitmapTransformation(radius = 22))
                                }
                            }
                            .build()
                    }
                    SubcomposeAsyncImage(
                        model = imageRequest,
                        contentDescription = "Photo ${page + 1} of $userName",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (isPageRestricted) Modifier.blur(26.dp) else Modifier),
                        loading = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF2C141C)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = GoldAccent,
                                    modifier = Modifier.size(32.dp),
                                    strokeWidth = 2.5.dp
                                )
                            }
                        },
                        error = { errorState ->
                            try {
                                android.util.Log.w(
                                    "PHOTO_LOAD_DEBUG",
                                    "ProfilePhotoCarousel failed loading url=$photoUrl for $userName: ${errorState.result.throwable.message}",
                                    errorState.result.throwable
                                )
                            } catch (_: Throwable) {}
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF4A0014), Color(0xFF800020))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                MatrimonyAvatar(
                                    initials = initials,
                                    colorHex = avatarColorHex,
                                    size = 76.dp,
                                    isVerified = isVerified
                                )
                            }
                        }
                    )

                    // Individual Photo Privacy Lock Overlay for Shielded Photos
                    if (isPageRestricted) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.40f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.70f),
                                    border = BorderStroke(1.5.dp, GoldAccent),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Photo Protected by Member",
                                            tint = GoldAccent,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = "Photo Protected by Member",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = "This photo is protected by Photo Privacy Shield.\nRequest access to view.",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Button(
                                    onClick = onRequestPhotoAccess,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MatrimonyBurgundy,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("request_photo_access_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Request Access",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Top scrim gradient for badge readability (passive overlay)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.60f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Bottom scrim gradient for indicators and page counters (passive overlay)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
            )

            // Left / Right Navigation Arrow Buttons for multi-photo sliding
            if (validPhotos.size > 1) {
                if (pagerState.currentPage > 0) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 6.dp)
                            .size(34.dp)
                            .background(Color.Black.copy(alpha = 0.40f), CircleShape)
                            .testTag("carousel_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Photo",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (pagerState.currentPage < validPhotos.size - 1) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp)
                            .size(34.dp)
                            .background(Color.Black.copy(alpha = 0.40f), CircleShape)
                            .testTag("carousel_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Photo",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Overlaid Dot Indicators centered at bottom
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("carousel_dot_indicators"),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    validPhotos.indices.forEach { index ->
                        val isSelected = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 18.dp else 6.dp,
                            label = "dotWidth_$index"
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) GoldAccent else Color.White.copy(alpha = 0.45f)
                                )
                        )
                    }
                }

                // Overlaid Counter Pill (e.g., "1/4") bottom-right
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.60f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 8.dp)
                        .testTag("carousel_counter_pill")
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1}/${validPhotos.size}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Top Left Verification Tag Badge
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.Black.copy(alpha = 0.60f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = verificationStatus,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Top Right Match Score Pill
        if (matchScore != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .background(LuxuryGoldGradient, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF1F1600),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$matchScore% Match",
                        color = Color(0xFF1F1600),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }

    if (isFullScreenViewerOpen && validPhotos.isNotEmpty()) {
        FullScreenPhotoGalleryViewer(
            photos = validPhotos,
            initialIndex = selectedPhotoIndex,
            userName = userName,
            isPhotoLocked = isPhotoLocked,
            shieldedPhotoUrls = shieldedPhotoUrls,
            isAccessGranted = isAccessGranted,
            onRequestPhotoAccess = onRequestPhotoAccess,
            onDismiss = { isFullScreenViewerOpen = false }
        )
    }
}
