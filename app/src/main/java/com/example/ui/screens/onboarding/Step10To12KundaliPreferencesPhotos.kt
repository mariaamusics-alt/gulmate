package com.example.ui.screens.onboarding

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MatrimonyMasterData
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Step10KundaliScreen(
    state: AccountCreationState,
    onTimeOfBirthChange: (String) -> Unit,
    onPlaceOfBirthChange: (String) -> Unit,
    onManglikChange: (String) -> Unit,
    onRashiChange: (String) -> Unit,
    onNakshatraChange: (String) -> Unit
) {
    var rashiExpanded by remember { mutableStateOf(false) }
    var nakshatraExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Kundali & Horoscope",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Astrological details for horoscope and Kundali matching.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Time of Birth
        OutlinedTextField(
            value = state.timeOfBirth,
            onValueChange = onTimeOfBirthChange,
            label = { Text("Time of Birth (e.g. 08:30 AM)") },
            leadingIcon = { Icon(Icons.Default.AccessTime, contentDescription = null, tint = MatrimonyBurgundy) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Place of Birth
        OutlinedTextField(
            value = state.placeOfBirth,
            onValueChange = onPlaceOfBirthChange,
            label = { Text("Place of Birth (City, State)") },
            leadingIcon = { Icon(Icons.Default.LocationCity, contentDescription = null, tint = MatrimonyBurgundy) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Manglik Status
        Text(text = "Manglik Status *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MatrimonyMasterData.MANGLIK_OPTIONS.forEach { mOpt ->
                FilterChip(
                    selected = state.manglik == mOpt,
                    onClick = { onManglikChange(mOpt) },
                    label = { Text(mOpt) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Rashi (Moon Sign)
        ExposedDropdownMenuBox(
            expanded = rashiExpanded,
            onExpandedChange = { rashiExpanded = !rashiExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.rashi,
                onValueChange = {},
                readOnly = true,
                label = { Text("Rashi (Moon Sign)") },
                leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = rashiExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = rashiExpanded,
                onDismissRequest = { rashiExpanded = false }
            ) {
                MatrimonyMasterData.RASHIS.forEach { r ->
                    DropdownMenuItem(
                        text = { Text(r) },
                        onClick = {
                            onRashiChange(r)
                            rashiExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Nakshatra
        ExposedDropdownMenuBox(
            expanded = nakshatraExpanded,
            onExpandedChange = { nakshatraExpanded = !nakshatraExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.nakshatra,
                onValueChange = {},
                readOnly = true,
                label = { Text("Nakshatra") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = nakshatraExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = nakshatraExpanded,
                onDismissRequest = { nakshatraExpanded = false }
            ) {
                MatrimonyMasterData.NAKSHATRAS.forEach { n ->
                    DropdownMenuItem(
                        text = { Text(n) },
                        onClick = {
                            onNakshatraChange(n)
                            nakshatraExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Step11PartnerPreferencesScreen(
    state: AccountCreationState,
    onPartnerAgeRangeChange: (min: Int, max: Int) -> Unit,
    onPartnerReligionChange: (String) -> Unit,
    onPartnerCommunityChange: (String) -> Unit,
    onTogglePartnerMaritalStatus: (String) -> Unit
) {
    var sliderPosition by remember {
        mutableStateOf(state.partnerAgeMin.toFloat()..state.partnerAgeMax.toFloat())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Partner Preferences",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Help us understand what you are looking for in your ideal match.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Age Range Slider
        Text(
            text = "Preferred Age: ${sliderPosition.start.toInt()} to ${sliderPosition.endInclusive.toInt()} years",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Spacer(modifier = Modifier.height(6.dp))
        RangeSlider(
            value = sliderPosition,
            onValueChange = { range ->
                sliderPosition = range
                onPartnerAgeRangeChange(range.start.toInt(), range.endInclusive.toInt())
            },
            valueRange = 18f..65f,
            steps = 46,
            colors = SliderDefaults.colors(
                thumbColor = MatrimonyBurgundy,
                activeTrackColor = MatrimonyBurgundy,
                inactiveTrackColor = MatrimonyBurgundy.copy(alpha = 0.24f)
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Partner Religion
        Text(text = "Preferred Religion", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Hindu", "Muslim", "Sikh", "Christian", "Jain", "Open to All Religions").forEach { rel ->
                FilterChip(
                    selected = state.partnerReligion == rel,
                    onClick = { onPartnerReligionChange(rel) },
                    label = { Text(rel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Partner Community Openness
        Text(text = "Community Openness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Same Community Only", "Open to All Communities").forEach { pref ->
                FilterChip(
                    selected = state.partnerCommunity == pref,
                    onClick = { onPartnerCommunityChange(pref) },
                    label = { Text(pref) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Marital Status Background Open To (Respectful, non-stigmatized multi-select)
        Text(text = "Marital Status Open To", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Select all backgrounds you are open to considering.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MatrimonyMasterData.MARITAL_STATUSES.forEach { mStatus ->
                val isSelected = state.partnerMaritalStatuses.contains(mStatus)
                FilterChip(
                    selected = isSelected,
                    onClick = { onTogglePartnerMaritalStatus(mStatus) },
                    label = { Text(mStatus) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }
    }
}

@Composable
fun Step12BiodataPhotosScreen(
    state: AccountCreationState,
    onBioChange: (String) -> Unit,
    onPhotoUpdated: (slot: Int, uriOrPreset: String) -> Unit,
    onPhotoRemoved: (slot: Int) -> Unit,
    onTogglePhotoShield: (slot: Int) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var activeSlotForPicker by remember { mutableStateOf(1) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val persistedUri = com.example.data.firebase.storage.ProfilePhotoCompressor.persistPickedPhotoUri(
                context = context,
                uri = uri,
                slotHint = activeSlotForPicker
            )
            onPhotoUpdated(activeSlotForPicker, persistedUri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Biodata & Photos",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Write your introduction and upload minimum 2 profile photos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Biodata / About Me (Mandatory, min 20 chars, max 1000 chars)
        OutlinedTextField(
            value = state.bio,
            onValueChange = { if (it.length <= 1000) onBioChange(it) },
            label = { Text("About Me / Biodata * (Min 20 characters)") },
            supportingText = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (state.bio.trim().length < 20) {
                        Text(
                            text = "Needs ${20 - state.bio.trim().length} more characters",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text(text = "✓ Valid introduction length", color = VerifiedGreen)
                    }
                    Text(text = "${state.bio.length}/1000")
                }
            },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_onboarding_bio"),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Photo Upload Section: Min 2, Max 4
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Profile Photos (${state.photoCount}/4 uploaded)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MatrimonyBurgundy
                )
                Text(
                    text = "Minimum 2 photos required. Instant removal supported.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.hasMinimumPhotos) VerifiedGreen else MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4 Photo Slots Grid (2x2)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PhotoSlotCard(
                modifier = Modifier.weight(1f),
                slotNumber = 1,
                label = "Photo 1 *",
                photoValue = state.photo1,
                canRemove = state.canDeletePhotos,
                isShielded = state.shieldedPhotoSlots.contains(1),
                onToggleShield = { onTogglePhotoShield(1) },
                onPickClicked = {
                    activeSlotForPicker = 1
                    photoPickerLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(1) }
            )
            PhotoSlotCard(
                modifier = Modifier.weight(1f),
                slotNumber = 2,
                label = "Photo 2 *",
                photoValue = state.photo2,
                canRemove = state.canDeletePhotos,
                isShielded = state.shieldedPhotoSlots.contains(2),
                onToggleShield = { onTogglePhotoShield(2) },
                onPickClicked = {
                    activeSlotForPicker = 2
                    photoPickerLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(2) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PhotoSlotCard(
                modifier = Modifier.weight(1f),
                slotNumber = 3,
                label = "Photo 3 (Optional)",
                photoValue = state.photo3,
                canRemove = state.canDeletePhotos,
                isShielded = state.shieldedPhotoSlots.contains(3),
                onToggleShield = { onTogglePhotoShield(3) },
                onPickClicked = {
                    activeSlotForPicker = 3
                    photoPickerLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(3) }
            )
            PhotoSlotCard(
                modifier = Modifier.weight(1f),
                slotNumber = 4,
                label = "Photo 4 (Optional)",
                photoValue = state.photo4,
                canRemove = state.canDeletePhotos,
                isShielded = state.shieldedPhotoSlots.contains(4),
                onToggleShield = { onTogglePhotoShield(4) },
                onPickClicked = {
                    activeSlotForPicker = 4
                    photoPickerLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveClicked = { if (state.canDeletePhotos) onPhotoRemoved(4) }
            )
        }
    }
}

@Composable
fun PhotoSlotCard(
    modifier: Modifier = Modifier,
    slotNumber: Int,
    label: String,
    photoValue: String,
    onPickClicked: () -> Unit,
    onRemoveClicked: () -> Unit,
    isShielded: Boolean = false,
    onToggleShield: (() -> Unit)? = null,
    canRemove: Boolean = true
) {
    Card(
        modifier = modifier
            .aspectRatio(0.9f)
            .testTag("photo_slot_$slotNumber"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (photoValue.isNotBlank()) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (photoValue.isNotBlank()) MatrimonyBurgundy else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (photoValue.isNotBlank()) {
                // Display photo or avatar indicator
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (photoValue.startsWith("http") || photoValue.startsWith("content") || photoValue.startsWith("file")) {
                        AsyncImage(
                            model = photoValue,
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        // Preset Matrimonial Avatar
                        Surface(
                            modifier = Modifier.size(54.dp),
                            shape = CircleShape,
                            color = MatrimonyBurgundy.copy(alpha = 0.15f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (slotNumber % 2 == 0) "📸" else "✨",
                                    fontSize = 24.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy
                        )
                        Text(
                            text = "Photo Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = VerifiedGreen
                        )
                    }
                }

                // Instant Photo Removal Button (disabled when at or below minimum 2 photos)
                IconButton(
                    onClick = { if (canRemove) onRemoveClicked() },
                    enabled = canRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(28.dp)
                        .background(
                            Color.Black.copy(alpha = if (canRemove) 0.6f else 0.25f),
                            CircleShape
                        )
                        .testTag("remove_photo_$slotNumber")
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = if (canRemove) "Remove Photo" else "Minimum 2 Photos Required",
                        tint = Color.White.copy(alpha = if (canRemove) 1f else 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Privacy Shield Toggle Button on the slot card
                if (onToggleShield != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isShielded) Color.Black.copy(alpha = 0.80f) else VerifiedGreen.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, if (isShielded) GoldAccent else Color.Transparent),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                            .clickable { onToggleShield() }
                            .testTag("toggle_shield_slot_$slotNumber")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isShielded) Icons.Default.Lock else Icons.Default.Visibility,
                                contentDescription = if (isShielded) "Shielded Photo" else "Public Photo",
                                tint = if (isShielded) GoldAccent else Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isShielded) "Shielded" else "Public",
                                color = if (isShielded) GoldAccent else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                // Empty slot -> Tap to add
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onPickClicked)
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Add Photo",
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap to upload",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}
