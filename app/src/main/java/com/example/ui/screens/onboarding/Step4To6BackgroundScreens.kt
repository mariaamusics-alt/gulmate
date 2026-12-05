package com.example.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.IndiaLocationData
import com.example.data.model.MatrimonyMasterData
import com.example.data.model.ReligionCommunityData
import com.example.ui.theme.MatrimonyBurgundy

@Composable
fun Step4MaritalStatusScreen(
    state: AccountCreationState,
    onMaritalStatusChange: (String) -> Unit,
    onHasChildrenChange: (String) -> Unit,
    onNumberOfChildrenChange: (String) -> Unit,
    onChildrenLivingWithYouChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Marital Status",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Please select your current legal marital status.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Marital Status Options
        MatrimonyMasterData.MARITAL_STATUSES.forEach { status ->
            val isSelected = state.maritalStatus == status
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clickable { onMaritalStatusChange(status) }
                    .testTag("marital_status_$status"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MatrimonyBurgundy.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MatrimonyBurgundy else MaterialTheme.colorScheme.onSurface
                    )
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = "Selected", tint = MatrimonyBurgundy)
                    }
                }
            }
        }

        // Conditional questions for Divorced / Widowed / Divorce in Progress
        AnimatedVisibility(visible = state.maritalStatus != "Never Married") {
            Column(modifier = Modifier.padding(top = 16.dp)) {
                Text(
                    text = "Do you have children?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("No", "Yes").forEach { opt ->
                        FilterChip(
                            selected = state.hasChildren == opt,
                            onClick = { onHasChildrenChange(opt) },
                            label = { Text(opt) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                                selectedLabelColor = MatrimonyBurgundy
                            )
                        )
                    }
                }

                if (state.hasChildren == "Yes") {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Number of Children",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1", "2", "3+").forEach { count ->
                            FilterChip(
                                selected = state.numberOfChildren == count,
                                onClick = { onNumberOfChildrenChange(count) },
                                label = { Text(count) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                                    selectedLabelColor = MatrimonyBurgundy
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Are the children living with you?",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Yes", "No").forEach { living ->
                            FilterChip(
                                selected = state.childrenLivingWithYou == living,
                                onClick = { onChildrenLivingWithYouChange(living) },
                                label = { Text(living) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                                    selectedLabelColor = MatrimonyBurgundy
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Step5ReligionCommunityScreen(
    state: AccountCreationState,
    onReligionChange: (String) -> Unit,
    onCommunityChange: (String) -> Unit,
    onCustomCommunityChange: (String) -> Unit,
    onGotraChange: (String) -> Unit
) {
    var religionExpanded by remember { mutableStateOf(false) }
    var communityExpanded by remember { mutableStateOf(false) }
    var communitySearchQuery by remember { mutableStateOf("") }

    val availableCommunities = remember(state.religion, communitySearchQuery) {
        ReligionCommunityData.searchCommunities(state.religion, communitySearchQuery)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Religion & Community",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Communities are dynamically updated based on your chosen religion.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Religion Dropdown
        ExposedDropdownMenuBox(
            expanded = religionExpanded,
            onExpandedChange = { religionExpanded = !religionExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.religion,
                onValueChange = {},
                readOnly = true,
                label = { Text("Religion *") },
                leadingIcon = { Icon(Icons.Default.Church, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = religionExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_religion"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = religionExpanded,
                onDismissRequest = { religionExpanded = false }
            ) {
                ReligionCommunityData.RELIGIONS.forEach { rel ->
                    DropdownMenuItem(
                        text = { Text(rel) },
                        onClick = {
                            onReligionChange(rel)
                            val firstCommunity = ReligionCommunityData.getCommunitiesForReligion(rel).firstOrNull() ?: "Other"
                            onCommunityChange(firstCommunity)
                            religionExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Community / Caste Dropdown (Searchable)
        ExposedDropdownMenuBox(
            expanded = communityExpanded,
            onExpandedChange = { communityExpanded = !communityExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.community,
                onValueChange = {},
                readOnly = true,
                label = { Text("Caste / Community *") },
                leadingIcon = { Icon(Icons.Default.Group, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = communityExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_community"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = communityExpanded,
                onDismissRequest = { communityExpanded = false }
            ) {
                OutlinedTextField(
                    value = communitySearchQuery,
                    onValueChange = { communitySearchQuery = it },
                    placeholder = { Text("Search community...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp)
                )

                availableCommunities.forEach { comm ->
                    DropdownMenuItem(
                        text = { Text(comm) },
                        onClick = {
                            onCommunityChange(comm)
                            communityExpanded = false
                        }
                    )
                }
            }
        }

        // Custom Community Manual Entry if "Other"
        AnimatedVisibility(visible = state.community.equals("Other", ignoreCase = true)) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                OutlinedTextField(
                    value = state.customCommunity,
                    onValueChange = onCustomCommunityChange,
                    label = { Text("Specify Community / Caste *") },
                    placeholder = { Text("e.g. Saryupareen Brahmin / Custom Caste") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_community"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Gotra / Sub-caste (Optional)
        OutlinedTextField(
            value = state.gotra,
            onValueChange = onGotraChange,
            label = { Text("Gotra (Optional)") },
            placeholder = { Text("e.g. Kashyap, Vashishta, Bharadwaja") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Step6LocationScreen(
    state: AccountCreationState,
    onStateChange: (String) -> Unit,
    onDistrictChange: (String) -> Unit,
    onCityChange: (String) -> Unit
) {
    var stateExpanded by remember { mutableStateOf(false) }
    var stateSearch by remember { mutableStateOf("") }

    var districtExpanded by remember { mutableStateOf(false) }
    var districtSearch by remember { mutableStateOf("") }

    var cityExpanded by remember { mutableStateOf(false) }

    val filteredStates = remember(stateSearch) {
        if (stateSearch.isBlank()) IndiaLocationData.ALL_STATES_AND_UTS
        else IndiaLocationData.ALL_STATES_AND_UTS.filter { it.contains(stateSearch, ignoreCase = true) }
    }

    val availableDistricts = remember(state.state, districtSearch) {
        val list = IndiaLocationData.STATE_DISTRICTS_MAP[state.state] ?: listOf(state.state)
        if (districtSearch.isBlank()) list
        else list.filter { it.contains(districtSearch, ignoreCase = true) }
    }

    val availableCities = remember(state.district) {
        IndiaLocationData.DISTRICT_CITIES_MAP[state.district] ?: listOf(state.district)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Location Details",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Select your current residential location in India.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Country: India (Fixed)
        OutlinedTextField(
            value = "India",
            onValueChange = {},
            readOnly = true,
            label = { Text("Country") },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = MatrimonyBurgundy) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // State / UT Dropdown
        ExposedDropdownMenuBox(
            expanded = stateExpanded,
            onExpandedChange = { stateExpanded = !stateExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.state,
                onValueChange = {},
                readOnly = true,
                label = { Text("State / Union Territory *") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_state"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = stateExpanded,
                onDismissRequest = { stateExpanded = false }
            ) {
                OutlinedTextField(
                    value = stateSearch,
                    onValueChange = { stateSearch = it },
                    placeholder = { Text("Search state...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp)
                )
                filteredStates.forEach { st ->
                    DropdownMenuItem(
                        text = { Text(st) },
                        onClick = {
                            onStateChange(st)
                            val firstDist = IndiaLocationData.STATE_DISTRICTS_MAP[st]?.firstOrNull() ?: st
                            onDistrictChange(firstDist)
                            val firstCity = IndiaLocationData.DISTRICT_CITIES_MAP[firstDist]?.firstOrNull() ?: firstDist
                            onCityChange(firstCity)
                            stateExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // District Dropdown
        ExposedDropdownMenuBox(
            expanded = districtExpanded,
            onExpandedChange = { districtExpanded = !districtExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.district,
                onValueChange = {},
                readOnly = true,
                label = { Text("District *") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_district"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = districtExpanded,
                onDismissRequest = { districtExpanded = false }
            ) {
                OutlinedTextField(
                    value = districtSearch,
                    onValueChange = { districtSearch = it },
                    placeholder = { Text("Search district...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp)
                )
                availableDistricts.forEach { dist ->
                    DropdownMenuItem(
                        text = { Text(dist) },
                        onClick = {
                            onDistrictChange(dist)
                            val firstCity = IndiaLocationData.DISTRICT_CITIES_MAP[dist]?.firstOrNull() ?: dist
                            onCityChange(firstCity)
                            districtExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // City / Town Dropdown or Direct input
        ExposedDropdownMenuBox(
            expanded = cityExpanded,
            onExpandedChange = { cityExpanded = !cityExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.city,
                onValueChange = onCityChange,
                label = { Text("City / Town *") },
                leadingIcon = { Icon(Icons.Default.LocationCity, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cityExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
                    .testTag("input_city"),
                shape = RoundedCornerShape(12.dp)
            )
            if (availableCities.isNotEmpty()) {
                ExposedDropdownMenu(
                    expanded = cityExpanded,
                    onDismissRequest = { cityExpanded = false }
                ) {
                    availableCities.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c) },
                            onClick = {
                                onCityChange(c)
                                cityExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}
