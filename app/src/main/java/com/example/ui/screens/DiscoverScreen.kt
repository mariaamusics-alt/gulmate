package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.ui.components.ProfileCard
import com.example.ui.components.ProfileDiscoveryCardStack
import com.example.ui.theme.MatrimonyBurgundy

@Composable
fun DiscoverScreen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    profiles: List<MatrimonyProfileEntity>,
    selectedReligion: String,
    onReligionSelect: (String) -> Unit,
    discoveryViewMode: String,
    onDiscoveryViewModeChange: (String) -> Unit,
    onOpenFilterDialog: () -> Unit,
    onOpenBlockReportDialog: (MatrimonyProfileEntity) -> Unit,
    onProfileClick: (MatrimonyProfileEntity) -> Unit,
    onShortlistToggle: (MatrimonyProfileEntity) -> Unit,
    onSendInterest: (MatrimonyProfileEntity) -> Unit,
    onAiReportClick: (MatrimonyProfileEntity) -> Unit,
    onKundaliReportClick: (MatrimonyProfileEntity) -> Unit,
    isLoading: Boolean = false,
    isLoadingNextPage: Boolean = false,
    errorMessage: String? = null,
    hasMorePages: Boolean = false,
    onLoadNextPage: () -> Unit = {},
    onRefresh: () -> Unit = {},
    currentViewerUid: String = "",
    onRequestPhotoAccess: (MatrimonyProfileEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val quickReligions = listOf("ALL", "Hindu", "Muslim", "Sikh", "Jain", "Christian")

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("discover_screen")
    ) {
        // Search & Filter Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Discover & Search",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "AI Guna Matches & Personalized Filters",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Detailed Filter Action Button
                Button(
                    onClick = onOpenFilterDialog,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                    modifier = Modifier.testTag("open_filter_button")
                ) {
                    Icon(imageVector = Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Filters", fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input"),
                placeholder = { Text("Search by Name, City, Profession, or ID...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MatrimonyBurgundy
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MatrimonyBurgundy,
                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Discovery View Switcher (Card Deck vs List)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Quick Religion Chips
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickReligions.forEach { religion ->
                        FilterChip(
                            selected = selectedReligion == religion,
                            onClick = { onReligionSelect(religion) },
                            label = { Text(religion, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MatrimonyBurgundy,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Mode Toggle Switch (Card Deck vs List)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        IconButton(
                            onClick = { onDiscoveryViewModeChange("CARD_STACK") },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("card_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Style,
                                contentDescription = "Card Deck Mode",
                                tint = if (discoveryViewMode == "CARD_STACK") MatrimonyBurgundy else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDiscoveryViewModeChange("LIST") },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("list_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GridView,
                                contentDescription = "List View Mode",
                                tint = if (discoveryViewMode == "LIST") MatrimonyBurgundy else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Error / Offline Banner
        if (errorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("discovery_error_banner"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Cloud Status",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2
                        )
                    }
                    OutlinedButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("discovery_retry_button"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Retry", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry", fontSize = 11.sp)
                    }
                }
            }
        }

        // Initial Loading State
        if (isLoading && profiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("discovery_initial_loading"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = MatrimonyBurgundy,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Finding verified matrimony profiles from Gulmate Cloud...",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (discoveryViewMode == "CARD_STACK") {
            ProfileDiscoveryCardStack(
                profiles = profiles,
                onProfileClick = onProfileClick,
                onShortlistToggle = onShortlistToggle,
                onSendInterest = onSendInterest,
                onAiReportClick = onAiReportClick,
                onKundaliReportClick = onKundaliReportClick,
                currentViewerUid = currentViewerUid,
                onRequestPhotoAccess = onRequestPhotoAccess,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("discover_screen_lazy_column"),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Matching Profiles (${profiles.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (profiles.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "No matrimony profiles found matching your filters.",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = onRefresh,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                                ) {
                                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh Candidates", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    items(profiles, key = { it.id }) { profile ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Column {
                                ProfileCard(
                                    profile = profile,
                                    onClick = { onProfileClick(profile) },
                                    onShortlistToggle = { onShortlistToggle(profile) },
                                    onSendInterest = { onSendInterest(profile) },
                                    onAiInsightsClick = { onAiReportClick(profile) },
                                    onKundaliClick = { onKundaliReportClick(profile) },
                                    currentViewerUid = currentViewerUid,
                                    onRequestPhotoAccess = { onRequestPhotoAccess(profile) }
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, end = 4.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(
                                        onClick = { onOpenBlockReportDialog(profile) },
                                        modifier = Modifier
                                            .height(30.dp)
                                            .testTag("block_report_trigger_${profile.id}"),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                                    ) {
                                        Icon(imageVector = Icons.Default.Block, contentDescription = null, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Block / Report", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Pagination Footer
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasMorePages) {
                                Button(
                                    onClick = onLoadNextPage,
                                    enabled = !isLoadingNextPage,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                                    modifier = Modifier.testTag("load_more_candidates_button")
                                ) {
                                    if (isLoadingNextPage) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Loading more...", fontSize = 13.sp)
                                    } else {
                                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Load More Candidates", fontSize = 13.sp)
                                    }
                                }
                            } else {
                                Text(
                                    text = "✓ You have viewed all available matching candidates.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

