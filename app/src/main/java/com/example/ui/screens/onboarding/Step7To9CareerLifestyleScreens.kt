package com.example.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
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
import com.example.data.model.MatrimonyMasterData
import com.example.ui.theme.MatrimonyBurgundy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Step7CareerEducationScreen(
    state: AccountCreationState,
    onEducationChange: (String) -> Unit,
    onCustomEducationChange: (String) -> Unit,
    onProfessionChange: (String) -> Unit,
    onCustomProfessionChange: (String) -> Unit,
    onCompanyChange: (String) -> Unit,
    onCustomCompanyChange: (String) -> Unit,
    onAnnualIncomeChange: (String) -> Unit
) {
    var educationExpanded by remember { mutableStateOf(false) }
    var professionExpanded by remember { mutableStateOf(false) }
    var companyExpanded by remember { mutableStateOf(false) }
    var companySearch by remember { mutableStateOf("") }
    var incomeExpanded by remember { mutableStateOf(false) }

    val filteredCompanies = remember(companySearch) {
        if (companySearch.isBlank()) MatrimonyMasterData.TOP_COMPANIES
        else MatrimonyMasterData.TOP_COMPANIES.filter { it.contains(companySearch, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Education & Profession",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Your academic and professional qualifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Highest Education
        ExposedDropdownMenuBox(
            expanded = educationExpanded,
            onExpandedChange = { educationExpanded = !educationExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.education,
                onValueChange = {},
                readOnly = true,
                label = { Text("Highest Qualification *") },
                leadingIcon = { Icon(Icons.Default.School, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = educationExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_education"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = educationExpanded,
                onDismissRequest = { educationExpanded = false }
            ) {
                MatrimonyMasterData.EDUCATIONS.forEach { edu ->
                    DropdownMenuItem(
                        text = { Text(edu) },
                        onClick = {
                            onEducationChange(edu)
                            educationExpanded = false
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.education == "Other") {
            OutlinedTextField(
                value = state.customEducation,
                onValueChange = onCustomEducationChange,
                label = { Text("Enter Your Degree / Qualification *") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Profession / Occupation
        ExposedDropdownMenuBox(
            expanded = professionExpanded,
            onExpandedChange = { professionExpanded = !professionExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.profession,
                onValueChange = {},
                readOnly = true,
                label = { Text("Profession / Occupation *") },
                leadingIcon = { Icon(Icons.Default.BusinessCenter, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = professionExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_profession"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = professionExpanded,
                onDismissRequest = { professionExpanded = false }
            ) {
                MatrimonyMasterData.PROFESSIONS.forEach { prof ->
                    DropdownMenuItem(
                        text = { Text(prof) },
                        onClick = {
                            onProfessionChange(prof)
                            professionExpanded = false
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.profession == "Other") {
            OutlinedTextField(
                value = state.customProfession,
                onValueChange = onCustomProfessionChange,
                label = { Text("Enter Your Profession / Designation *") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Company / Employer with INSTANT REMOVAL
        ExposedDropdownMenuBox(
            expanded = companyExpanded,
            onExpandedChange = { companyExpanded = !companyExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.company,
                onValueChange = onCompanyChange,
                label = { Text("Company / Employer") },
                leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // CRITICAL: Instant Removal of selected company with single click
                        if (state.company.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    onCompanyChange("")
                                    onCustomCompanyChange("")
                                },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("button_instant_remove_company")
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "Remove company", tint = MaterialTheme.colorScheme.outline)
                            }
                        }
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = companyExpanded)
                    }
                },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("input_company"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = companyExpanded,
                onDismissRequest = { companyExpanded = false }
            ) {
                OutlinedTextField(
                    value = companySearch,
                    onValueChange = { companySearch = it },
                    placeholder = { Text("Search top employers...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp)
                )

                filteredCompanies.forEach { comp ->
                    DropdownMenuItem(
                        text = { Text(comp) },
                        onClick = {
                            onCompanyChange(comp)
                            companyExpanded = false
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.company == "Other") {
            OutlinedTextField(
                value = state.customCompany,
                onValueChange = onCustomCompanyChange,
                label = { Text("Enter Company Name") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Annual Income
        ExposedDropdownMenuBox(
            expanded = incomeExpanded,
            onExpandedChange = { incomeExpanded = !incomeExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.annualIncome,
                onValueChange = {},
                readOnly = true,
                label = { Text("Annual Income *") },
                leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = MatrimonyBurgundy) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = incomeExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_annual_income"),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = incomeExpanded,
                onDismissRequest = { incomeExpanded = false }
            ) {
                MatrimonyMasterData.ANNUAL_INCOMES.forEach { inc ->
                    DropdownMenuItem(
                        text = { Text(inc) },
                        onClick = {
                            onAnnualIncomeChange(inc)
                            incomeExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun Step8FamilyDetailsScreen(
    state: AccountCreationState,
    onFamilyTypeChange: (String) -> Unit,
    onFamilyValuesChange: (String) -> Unit,
    onFatherOccupationChange: (String) -> Unit,
    onMotherOccupationChange: (String) -> Unit,
    onSiblingsChange: (String) -> Unit,
    onFamilyOriginChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Family Background",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Family values and background information.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Family Type
        Text(text = "Family Type *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MatrimonyMasterData.FAMILY_TYPES.forEach { fType ->
                FilterChip(
                    selected = state.familyType == fType,
                    onClick = { onFamilyTypeChange(fType) },
                    label = { Text(fType) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Family Values
        Text(text = "Family Values *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MatrimonyMasterData.FAMILY_VALUES.forEach { fVal ->
                FilterChip(
                    selected = state.familyValues == fVal,
                    onClick = { onFamilyValuesChange(fVal) },
                    label = { Text(fVal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Father's Occupation
        OutlinedTextField(
            value = state.fatherOccupation,
            onValueChange = onFatherOccupationChange,
            label = { Text("Father's Occupation *") },
            placeholder = { Text("e.g. Business / Retired / Govt Officer") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Mother's Occupation
        OutlinedTextField(
            value = state.motherOccupation,
            onValueChange = onMotherOccupationChange,
            label = { Text("Mother's Occupation *") },
            placeholder = { Text("e.g. Homemaker / Teacher / Professor") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Siblings
        OutlinedTextField(
            value = state.siblings,
            onValueChange = onSiblingsChange,
            label = { Text("Siblings Info") },
            placeholder = { Text("e.g. 1 Brother (Married), 1 Sister") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Family Origin / Native City
        OutlinedTextField(
            value = state.familyOrigin,
            onValueChange = onFamilyOriginChange,
            label = { Text("Ancestral / Native Origin") },
            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, tint = MatrimonyBurgundy) },
            placeholder = { Text("e.g. Jaipur, Rajasthan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Step9LifestyleScreen(
    state: AccountCreationState,
    onDietChange: (String) -> Unit,
    onSmokingChange: (String) -> Unit,
    onDrinkingChange: (String) -> Unit,
    onDressingStyleChange: (String) -> Unit,
    onToggleHobby: (String) -> Unit
) {
    val allHobbies = listOf(
        "Reading", "Traveling", "Music", "Cooking", "Yoga",
        "Fitness", "Photography", "Movies", "Tech & Coding",
        "Dance", "Painting", "Gardening", "Trekking", "Writing"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Lifestyle & Habits",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = "Share your personal habits, dietary choices, and hobbies.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Diet
        Text(text = "Dietary Preference *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MatrimonyMasterData.DIETS.forEach { diet ->
                FilterChip(
                    selected = state.diet == diet,
                    onClick = { onDietChange(diet) },
                    label = { Text(diet) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Smoking & Drinking
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Smoking", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                MatrimonyMasterData.SMOKING_OPTIONS.forEach { opt ->
                    FilterChip(
                        selected = state.smoking == opt,
                        onClick = { onSmokingChange(opt) },
                        label = { Text(opt) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                            selectedLabelColor = MatrimonyBurgundy
                        )
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Drinking", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                MatrimonyMasterData.DRINKING_OPTIONS.forEach { opt ->
                    FilterChip(
                        selected = state.drinking == opt,
                        onClick = { onDrinkingChange(opt) },
                        label = { Text(opt) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                            selectedLabelColor = MatrimonyBurgundy
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Dressing / Attire Style
        OutlinedTextField(
            value = state.dressingStyle,
            onValueChange = onDressingStyleChange,
            label = { Text("Attire & Dressing Style") },
            leadingIcon = { Icon(Icons.Default.Style, contentDescription = null, tint = MatrimonyBurgundy) },
            placeholder = { Text("e.g. Modern Indo-Western, Ethnic Traditional") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Hobbies
        Text(text = "Hobbies & Interests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            allHobbies.forEach { hobby ->
                val isSelected = state.selectedHobbies.contains(hobby)
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleHobby(hobby) },
                    label = { Text(hobby) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MatrimonyBurgundy.copy(alpha = 0.15f),
                        selectedLabelColor = MatrimonyBurgundy
                    )
                )
            }
        }
    }
}
