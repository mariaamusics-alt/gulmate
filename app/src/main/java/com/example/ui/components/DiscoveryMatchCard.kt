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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy

/**
 * Public profile data model representing a match in the Discovery feed.
 * Normalizes field differences ('photoUrls' vs 'photos' vs 'profilePhotoUrl').
 */
data class PublicProfile(
    val uid: String = "",
    val fullName: String = "",
    val name: String = "",
    val age: Int = 0,
    val city: String = "",
    val profession: String = "",
    val photoUrls: List<String>? = null,
    val photos: List<String>? = null,
    val profilePhotoUrl: String? = null,
    val isPhotoLocked: Boolean = false,
    val allowedViewerUids: List<String>? = null
) {
    val displayName: String
        get() = fullName.ifBlank { name }.ifBlank { "Member" }
}

/**
 * Discovery Match Card for candidate browsing in Bandhan Matrimony.
 *
 * Solves:
 * 1. Robust image resolution across 'photoUrls', 'photos', and 'profilePhotoUrl'.
 * 2. Coil AsyncImage with Crossfade(true), ContentScale.Crop, and loading/error states.
 * 3. Photo Privacy Shield: 20.dp blur with center lock icon and "Photo Protected" badge if locked.
 * 4. Clean bottom gradient overlay with user's fullName, age, city, and profession.
 */
@Composable
fun DiscoveryMatchCard(
    profile: PublicProfile,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentViewerUid: String = "",
    onRequestPhotoAccess: (() -> Unit)? = null
) {
    // 1. Robust image URL resolution logic
    val displayPhotoUrl = profile.photoUrls?.firstOrNull { it.isNotBlank() }
        ?: profile.photos?.firstOrNull { it.isNotBlank() }
        ?: profile.profilePhotoUrl?.takeIf { it.isNotBlank() }

    // 2. Privacy check: evaluate if viewer has access or if photo is protected
    val hasAccess = (currentViewerUid.isNotBlank() && profile.allowedViewerUids?.contains(currentViewerUid) == true) ||
        (currentViewerUid.isNotBlank() && currentViewerUid == profile.uid)
    val isLocked = profile.isPhotoLocked && !hasAccess

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(420.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onCardClick)
            .testTag("discovery_match_card_${profile.uid}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E0A12)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background / Photo Layer
            if (!displayPhotoUrl.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(displayPhotoUrl, isLocked) {
                    ImageRequest.Builder(context)
                        .data(displayPhotoUrl)
                        .crossfade(true)
                        .apply {
                            if (isLocked) {
                                transformations(com.example.util.BlurBitmapTransformation(radius = 22))
                            }
                        }
                        .build()
                }
                SubcomposeAsyncImage(
                    model = imageRequest,
                    contentDescription = "Profile Photo of ${profile.displayName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isLocked) Modifier.blur(20.dp) else Modifier),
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
                                "DiscoveryMatchCard failed loading url=$displayPhotoUrl for ${profile.uid}: ${errorState.result.throwable.message}",
                                errorState.result.throwable
                            )
                        } catch (_: Throwable) {}
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF4A0014), Color(0xFF2C141C))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.size(80.dp),
                                shape = CircleShape,
                                color = MatrimonyBurgundy.copy(alpha = 0.5f),
                                border = BorderStroke(2.dp, GoldAccent)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            } else {
                // Placeholder fallback if no photo URL exists
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF4A0014), Color(0xFF2C141C))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(80.dp),
                            shape = CircleShape,
                            color = MatrimonyBurgundy.copy(alpha = 0.5f),
                            border = BorderStroke(2.dp, GoldAccent)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Photo Available on Request",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // 3. Photo Privacy Shield Overlay
            if (isLocked) {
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
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.75f),
                            border = BorderStroke(1.5.dp, GoldAccent)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Photo Protected",
                                    tint = GoldAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.80f),
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "Photo Protected",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Request access to view photos",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )

                        if (onRequestPhotoAccess != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onRequestPhotoAccess,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MatrimonyBurgundy,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("discovery_request_photo_access_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(14.dp)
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

            // 4. Bottom Info Gradient Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.90f)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Name & Age Row
                    val ageText = if (profile.age > 0) ", ${profile.age}" else ""
                    Text(
                        text = "${profile.displayName}$ageText",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Profession Row
                    if (profile.profession.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BusinessCenter,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = profile.profession,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // City Row
                    if (profile.city.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFFEF9A9A),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = profile.city,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mapper extension to convert [PublicProfileDocument] to [PublicProfile].
 */
fun PublicProfileDocument.toPublicProfile(): PublicProfile = PublicProfile(
    uid = uid,
    fullName = name,
    name = name,
    age = age,
    city = city,
    profession = professionSummary,
    photoUrls = photoUrls,
    photos = photoUrls,
    profilePhotoUrl = profilePhotoUrl,
    isPhotoLocked = isPhotoLocked,
    allowedViewerUids = allowedViewerUids
)

/**
 * Mapper extension to convert [MatrimonyProfileEntity] to [PublicProfile].
 */
fun MatrimonyProfileEntity.toPublicProfile(): PublicProfile = PublicProfile(
    uid = id,
    fullName = name,
    name = name,
    age = age,
    city = city,
    profession = profession,
    photoUrls = effectivePhotos,
    photos = effectivePhotos,
    profilePhotoUrl = photoUrl,
    isPhotoLocked = isPhotoLocked,
    allowedViewerUids = allowedViewerUidsList
)
