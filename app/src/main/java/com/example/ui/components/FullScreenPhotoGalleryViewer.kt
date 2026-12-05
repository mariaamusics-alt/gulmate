package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import kotlinx.coroutines.launch

/**
 * Fullscreen / High-Comfort Photo Gallery Viewer Dialog.
 *
 * Features:
 * - Displays photos at large, comfortable viewing size while strictly preserving
 *   original aspect ratios with ContentScale.Fit without cropping or stretching.
 * - Smooth horizontal swiping across every uploaded photo.
 * - Explicit photo counter (e.g., 1/5) and swipe indicators.
 * - Per-photo privacy shield handling: public photos remain clear; shielded photos
 *   display a frosted blur and lock overlay to unauthorized viewers with access request button.
 * - Convenient dismiss (X) button and left/right navigation arrows.
 */
@Composable
fun FullScreenPhotoGalleryViewer(
    photos: List<String>,
    initialIndex: Int = 0,
    userName: String = "Candidate",
    isPhotoLocked: Boolean = false,
    shieldedPhotoUrls: List<String> = emptyList(),
    isAccessGranted: Boolean = true,
    onRequestPhotoAccess: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val validPhotos = remember(photos) { photos.filter { it.isNotBlank() } }
    if (validPhotos.isEmpty()) {
        onDismiss()
        return
    }

    val coroutineScope = rememberCoroutineScope()
    val startIndex = initialIndex.coerceIn(0, validPhotos.size - 1)
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { validPhotos.size }
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .testTag("fullscreen_photo_gallery_viewer")
        ) {
            // Horizontal Pager for swiping through all uploaded photos
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("fullscreen_gallery_pager"),
                userScrollEnabled = validPhotos.size > 1
            ) { page ->
                val photoUrl = validPhotos[page]
                val isPhotoShielded = if (shieldedPhotoUrls.isNotEmpty()) {
                    shieldedPhotoUrls.contains(photoUrl) || shieldedPhotoUrls.contains(page.toString())
                } else {
                    isPhotoLocked
                }
                val isPageRestricted = isPhotoShielded && !isAccessGranted

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val context = LocalContext.current
                    val imageRequest = remember(photoUrl, isPageRestricted) {
                        ImageRequest.Builder(context)
                            .data(photoUrl)
                            .crossfade(true)
                            .apply {
                                if (isPageRestricted) {
                                    transformations(com.example.util.BlurBitmapTransformation(radius = 25))
                                }
                            }
                            .build()
                    }
                    SubcomposeAsyncImage(
                        model = imageRequest,
                        contentDescription = "Photo ${page + 1} of $userName",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (isPageRestricted) Modifier.blur(30.dp) else Modifier),
                        loading = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = GoldAccent, strokeWidth = 3.dp)
                            }
                        },
                        error = { errorState ->
                            try {
                                android.util.Log.w(
                                    "PHOTO_LOAD_DEBUG",
                                    "FullScreenPhotoGalleryViewer failed loading url=$photoUrl for $userName: ${errorState.result.throwable.message}",
                                    errorState.result.throwable
                                )
                            } catch (_: Throwable) {}
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Unable to load photo",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 14.sp
                                )
                            }
                        }
                    )

                    // Individual Photo Privacy Lock Overlay for Shielded Photos
                    if (isPageRestricted) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.8f),
                                    border = BorderStroke(2.dp, GoldAccent),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Photo Protected",
                                            tint = GoldAccent,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = "Photo Protected by Member",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "This photo is protected by Photo Privacy Shield.\nRequest access to view the original photo.",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = onRequestPhotoAccess,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MatrimonyBurgundy,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.testTag("fullscreen_request_access_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Request Access", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Top Bar: Back/Close button + Counter Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        .testTag("close_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Gallery",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.testTag("fullscreen_counter_pill")
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1}/${validPhotos.size}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Navigation Arrows (when more than 1 photo)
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
                            .padding(start = 12.dp)
                            .size(46.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .testTag("gallery_prev_arrow")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Photo",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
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
                            .padding(end = 12.dp)
                            .size(46.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .testTag("gallery_next_arrow")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Photo",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}
