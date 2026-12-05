package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.algorithm.AiMatchSummary
import com.example.data.algorithm.ReligionFilterMode
import com.example.data.firebase.model.RequestDocument
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.components.MatrimonyAvatar
import com.example.ui.components.ProfileCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LuxuryGoldGradient
import com.example.ui.theme.MatrimonyBurgundy

@Composable
fun HomeScreen(
    profiles: List<MatrimonyProfileEntity>,
    totalProfilesCount: Int,
    currentPage: Int,
    pageSize: Int,
    hasMorePages: Boolean,
    isLoadingProfiles: Boolean = false,
    profilesError: String? = null,
    onProfileClick: (MatrimonyProfileEntity) -> Unit,
    onShortlistToggle: (MatrimonyProfileEntity) -> Unit,
    onSendInterest: (MatrimonyProfileEntity) -> Unit,
    onAiReportClick: (MatrimonyProfileEntity) -> Unit,
    onFilterClick: () -> Unit,
    onLoadMoreClick: () -> Unit = {},
    onRetryClick: () -> Unit = {},
    onUpgradeClick: () -> Unit = {},
    currentViewerUid: String = "",
    onRequestPhotoAccess: (MatrimonyProfileEntity) -> Unit = {},
    receivedInterests: List<MatrimonyProfileEntity> = emptyList(),
    pendingPhotoAccessRequests: List<RequestDocument> = emptyList(),
    allProfiles: List<MatrimonyProfileEntity> = emptyList(),
    onAcceptInterest: (MatrimonyProfileEntity) -> Unit = {},
    onDeclineInterest: (MatrimonyProfileEntity) -> Unit = {},
    onAcceptPhotoRequest: (RequestDocument) -> Unit = {},
    onDeclinePhotoRequest: (RequestDocument) -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isAiMatchActive: Boolean = false,
    onToggleAiMatch: () -> Unit = {},
    activeFilterCount: Int = 0,
    onResetFilters: () -> Unit = {},
    isDistanceFilterActive: Boolean = false,
    candidateDistancesKm: Map<String, Double> = emptyMap(),
    aiMatchSummaries: Map<String, AiMatchSummary> = emptyMap(),
    religionFilterMode: ReligionFilterMode = ReligionFilterMode.MY_RELIGION,
    activeReligionLabel: String = "",
    selectedMaritalStatuses: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val incomingRequestsCount = receivedInterests.size + pendingPhotoAccessRequests.size

    Column(modifier = modifier.fillMaxSize()) {
        // Unified Top Header Controls: Search + AI Match + Filter (with active count badge)
        MatchesTopControlsBar(
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            isAiMatchActive = isAiMatchActive,
            onToggleAiMatch = onToggleAiMatch,
            activeFilterCount = activeFilterCount,
            onFilterClick = onFilterClick,
            onResetFilters = onResetFilters,
            religionFilterMode = religionFilterMode,
            activeReligionLabel = activeReligionLabel,
            selectedMaritalStatuses = selectedMaritalStatuses
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("home_screen_lazy_column"),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // Hero Match Banner
            item {
                HeroMatchBanner(onUpgradeClick = onUpgradeClick)
            }

            // Incoming Requests Banner & Actions inside Matches Tab
            if (incomingRequestsCount > 0) {
                incomingRequestsSection(
                    receivedInterests = receivedInterests,
                    pendingPhotoAccessRequests = pendingPhotoAccessRequests,
                    allProfiles = allProfiles,
                    currentViewerUid = currentViewerUid,
                    totalBadgeCount = incomingRequestsCount,
                    onProfileClick = onProfileClick,
                    onAcceptInterest = onAcceptInterest,
                    onDeclineInterest = onDeclineInterest,
                    onAcceptPhotoRequest = onAcceptPhotoRequest,
                    onDeclinePhotoRequest = onDeclinePhotoRequest
                )
            }

            // Section Title & Status
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAiMatchActive) {
                            "AI Perfect Matches ($totalProfilesCount)"
                        } else {
                            "Verified Matches ($totalProfilesCount)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isAiMatchActive) "Sorted by AI Match %" else "Sorted by Match %",
                        fontSize = 12.sp,
                        color = if (isAiMatchActive) MatrimonyBurgundy else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isAiMatchActive) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }

            // 1. Loading State
            if (isLoadingProfiles) {
                item {
                    LoadingProfilesView()
                }
            }
            // 2. Error State
            else if (profilesError != null) {
                item {
                    ErrorProfilesView(errorMsg = profilesError, onRetryClick = onRetryClick)
                }
            }
            // 3. Empty State
            else if (profiles.isEmpty()) {
                item {
                    EmptyMatchesView(
                        hasActiveFilters = activeFilterCount > 0 || searchQuery.isNotBlank(),
                        onOpenFilters = onFilterClick,
                        onResetFilters = onResetFilters,
                        onRefreshClick = onRetryClick
                    )
                }
            }
            // 4. Profiles List & Pagination
            else {
                items(profiles, key = { it.id }) { profile ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        ProfileCard(
                            profile = profile,
                            onClick = { onProfileClick(profile) },
                            onShortlistToggle = { onShortlistToggle(profile) },
                            onSendInterest = { onSendInterest(profile) },
                            onAiInsightsClick = { onAiReportClick(profile) },
                            currentViewerUid = currentViewerUid,
                            onRequestPhotoAccess = { onRequestPhotoAccess(profile) },
                            aiMatchSummary = if (isAiMatchActive) aiMatchSummaries[profile.id] else null,
                            distanceKm = if (isDistanceFilterActive) candidateDistancesKm[profile.id] else null
                        )
                    }
                }

            // Pagination Controls Item
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val countShown = profiles.size
                    Text(
                        text = "Showing $countShown of $totalProfilesCount Verified Profiles (Page $currentPage)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (hasMorePages) {
                        Button(
                            onClick = onLoadMoreClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                            modifier = Modifier.testTag("load_more_profiles_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load More Profiles", fontWeight = FontWeight.Bold)
                        }
                    } else if (totalProfilesCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = "✨ You have viewed all $totalProfilesCount matching profiles",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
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
private fun MatchesTopControlsBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isAiMatchActive: Boolean,
    onToggleAiMatch: () -> Unit,
    activeFilterCount: Int,
    onFilterClick: () -> Unit,
    onResetFilters: () -> Unit,
    religionFilterMode: ReligionFilterMode,
    activeReligionLabel: String,
    selectedMaritalStatuses: Set<String>
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("matches_top_controls"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 520.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MatchesSearchField(
                            searchQuery = searchQuery,
                            onSearchQueryChange = onSearchQueryChange,
                            modifier = Modifier.weight(1f)
                        )
                        AiMatchToggleButton(
                            isAiMatchActive = isAiMatchActive,
                            onClick = onToggleAiMatch
                        )
                        MatchesFilterButton(
                            activeFilterCount = activeFilterCount,
                            onClick = onFilterClick
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MatchesSearchField(
                                searchQuery = searchQuery,
                                onSearchQueryChange = onSearchQueryChange,
                                modifier = Modifier.weight(1f)
                            )
                            AiMatchToggleButton(
                                isAiMatchActive = isAiMatchActive,
                                onClick = onToggleAiMatch
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MatchesDefaultOrAiStatusPill(
                                isAiMatchActive = isAiMatchActive,
                                activeReligionLabel = activeReligionLabel,
                                religionFilterMode = religionFilterMode
                            )
                            MatchesFilterButton(
                                activeFilterCount = activeFilterCount,
                                onClick = onFilterClick
                            )
                        }
                    }
                }
            }

            if (isAiMatchActive) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_match_active_banner"),
                    shape = RoundedCornerShape(10.dp),
                    color = GoldAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MatrimonyBurgundy,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AI Match active: Ranked by religion, profession, age & city compatibility",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onToggleAiMatch,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Turn Off", fontSize = 11.sp, color = MatrimonyBurgundy, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (activeFilterCount > 0) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("matches_active_filters_bar"),
                    shape = RoundedCornerShape(10.dp),
                    color = MatrimonyBurgundy.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MatrimonyBurgundy.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val summaryParts = buildList {
                            add("$activeFilterCount filter${if (activeFilterCount > 1) "s" else ""} applied")
                            if (religionFilterMode == ReligionFilterMode.ALL_RELIGIONS) {
                                add("All Religions")
                            } else if (religionFilterMode == ReligionFilterMode.SPECIFIC && activeReligionLabel.isNotBlank()) {
                                add(activeReligionLabel)
                            }
                            if (selectedMaritalStatuses.isNotEmpty()) {
                                add(selectedMaritalStatuses.joinToString("/"))
                            }
                        }
                        Text(
                            text = summaryParts.joinToString(" • "),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MatrimonyBurgundy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onResetFilters,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("matches_reset_all_button")
                        ) {
                            Text(
                                text = "Reset All",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MatrimonyBurgundy
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
private fun MatchesSearchField(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("matches_search_input"),
        placeholder = {
            Text(
                text = "Search by name, profession, education, city...",
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search matches",
                tint = MatrimonyBurgundy,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.testTag("matches_search_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MatrimonyBurgundy,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        )
    )
}

@Composable
private fun AiMatchToggleButton(
    isAiMatchActive: Boolean,
    onClick: () -> Unit
) {
    if (isAiMatchActive) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MatrimonyBurgundy,
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("matches_ai_match_button")
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "AI Match active",
                tint = GoldAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "AI Match",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    } else {
        FilledTonalButton(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = GoldAccent.copy(alpha = 0.22f),
                contentColor = MatrimonyBurgundy
            ),
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("matches_ai_match_button")
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "Run AI Match",
                tint = MatrimonyBurgundy,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "AI Match",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MatchesFilterButton(
    activeFilterCount: Int,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (activeFilterCount > 0) 1.5.dp else 1.dp,
            color = if (activeFilterCount > 0) MatrimonyBurgundy else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (activeFilterCount > 0) MatrimonyBurgundy.copy(alpha = 0.08f) else Color.Transparent,
            contentColor = MatrimonyBurgundy
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("matches_filter_button")
    ) {
        if (activeFilterCount > 0) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = MatrimonyBurgundy,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("matches_filter_count_badge")
                    ) {
                        Text(
                            text = activeFilterCount.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Filter matches",
                    tint = MatrimonyBurgundy,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Filter matches",
                tint = MatrimonyBurgundy,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Filter",
            color = MatrimonyBurgundy,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MatchesDefaultOrAiStatusPill(
    isAiMatchActive: Boolean,
    activeReligionLabel: String,
    religionFilterMode: ReligionFilterMode
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MatrimonyBurgundy.copy(alpha = 0.08f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isAiMatchActive) Icons.Default.AutoAwesome else Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = MatrimonyBurgundy,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            val statusText = when {
                isAiMatchActive -> "AI Perfect Match Mode"
                religionFilterMode == ReligionFilterMode.MY_RELIGION && activeReligionLabel.isNotBlank() ->
                    "Same Religion ($activeReligionLabel)"
                religionFilterMode == ReligionFilterMode.ALL_RELIGIONS ->
                    "All Religions"
                religionFilterMode == ReligionFilterMode.SPECIFIC && activeReligionLabel.isNotBlank() ->
                    activeReligionLabel
                else -> "Verified Matches"
            }
            Text(
                text = statusText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MatrimonyBurgundy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroMatchBanner(onUpgradeClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("hero_match_banner"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF3B0010),
                            Color(0xFF800020),
                            Color(0xFF5B2C6F)
                        )
                    )
                )
                .padding(22.dp)
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .background(LuxuryGoldGradient, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                            text = "ROYAL ELITE RECOMMENDATION",
                            color = Color(0xFF1F1600),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Find Your Soulmate with Verified Profiles",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 24.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Real-time updates with verified member profiles.",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .background(LuxuryGoldGradient, RoundedCornerShape(12.dp))
                ) {
                    Button(
                        onClick = { },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = Color(0xFF1F1600),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "100% Free & Unlimited Access for All Users",
                            color = Color(0xFF1F1600),
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingProfilesView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = MatrimonyBurgundy,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Finding compatible verified matches...",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Loading matchmaking recommendations",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ErrorProfilesView(errorMsg: String, onRetryClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.size(60.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Unable to Load Matches",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Please check your connection and try again.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRetryClick,
            colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Retry")
        }
    }
}

@Composable
private fun EmptyMatchesView(
    hasActiveFilters: Boolean = false,
    onOpenFilters: () -> Unit,
    onResetFilters: () -> Unit,
    onRefreshClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = null,
                    tint = MatrimonyBurgundy,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No Real-Time Matches Found",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "As more real users register on Gulmate, matching verified profiles will appear here in real time. You can also adjust your filters.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = if (hasActiveFilters) onResetFilters else onOpenFilters,
                colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(if (hasActiveFilters) "Reset Filters" else "Adjust Filters")
            }
            OutlinedButton(
                onClick = onRefreshClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = MatrimonyBurgundy,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh", color = MatrimonyBurgundy)
            }
        }
    }
}

private fun LazyListScope.incomingRequestsSection(
    receivedInterests: List<MatrimonyProfileEntity>,
    pendingPhotoAccessRequests: List<RequestDocument>,
    allProfiles: List<MatrimonyProfileEntity>,
    currentViewerUid: String,
    totalBadgeCount: Int,
    onProfileClick: (MatrimonyProfileEntity) -> Unit,
    onAcceptInterest: (MatrimonyProfileEntity) -> Unit,
    onDeclineInterest: (MatrimonyProfileEntity) -> Unit,
    onAcceptPhotoRequest: (RequestDocument) -> Unit,
    onDeclinePhotoRequest: (RequestDocument) -> Unit
) {
    item(key = "incoming_requests_header") {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("matches_incoming_requests_section"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MatrimonyBurgundy.copy(alpha = 0.08f)
            ),
            border = BorderStroke(1.dp, MatrimonyBurgundy.copy(alpha = 0.2f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Incoming Requests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MatrimonyBurgundy,
                    modifier = Modifier.testTag("matches_incoming_requests_badge")
                ) {
                    Text(
                        text = if (totalBadgeCount > 99) "99+" else totalBadgeCount.toString(),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }

    items(receivedInterests, key = { "home_interest_${it.id}" }) { profile ->
        val isAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
            profile.id == currentViewerUid ||
            profile.id.startsWith("USER_MY_PROFILE")
        val primaryPhoto = profile.effectivePhotos.firstOrNull().orEmpty()

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 5.dp)
                .clickable { onProfileClick(profile) }
                .testTag("home_incoming_interest_${profile.id}"),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MatrimonyBurgundy.copy(alpha = 0.14f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MatrimonyAvatar(
                        initials = profile.initials,
                        colorHex = profile.avatarColorHex,
                        size = 46.dp,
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
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOfNotNull(
                                "${profile.age} yrs",
                                profile.profession.takeIf { it.isNotBlank() } ?: profile.city.takeIf { it.isNotBlank() }
                            ).joinToString(" • "),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Sent you an interest & chat request",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MatrimonyBurgundy
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDeclineInterest(profile) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_decline_interest_${profile.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Decline", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onAcceptInterest(profile) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_accept_interest_${profile.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Accept", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    items(pendingPhotoAccessRequests, key = { "home_photo_req_${it.requestId}" }) { req ->
        val requester = allProfiles.find { it.id == req.senderUid }
        val requesterName = requester?.name?.ifBlank { "Member" } ?: "Member"
        val primaryPhoto = requester?.effectivePhotos?.firstOrNull().orEmpty()
        val isAccessGranted = requester != null &&
            ((currentViewerUid.isNotBlank() && requester.allowedViewerUidsList.contains(currentViewerUid)) ||
                requester.id == currentViewerUid)

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 5.dp)
                .then(
                    if (requester != null) Modifier.clickable { onProfileClick(requester) }
                    else Modifier
                )
                .testTag("home_incoming_photo_req_${req.requestId}"),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MatrimonyBurgundy.copy(alpha = 0.14f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (requester != null) {
                        MatrimonyAvatar(
                            initials = requester.initials,
                            colorHex = requester.avatarColorHex,
                            size = 46.dp,
                            isVerified = requester.isVerified,
                            photoUrl = primaryPhoto,
                            isPhotoLocked = requester.isPhotoShielded(primaryPhoto, 0),
                            isAccessGranted = isAccessGranted
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = GoldAccent.copy(alpha = 0.18f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.LockOpen,
                                    contentDescription = "Photo Access Request",
                                    tint = MatrimonyBurgundy,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = requesterName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Requested access to view your shielded photos",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MatrimonyBurgundy
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDeclinePhotoRequest(req) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_decline_photo_req_${req.requestId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Decline", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onAcceptPhotoRequest(req) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_accept_photo_req_${req.requestId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Allow Photos", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

