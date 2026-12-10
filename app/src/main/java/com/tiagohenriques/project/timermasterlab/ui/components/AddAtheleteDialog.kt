package com.tiagohenriques.project.timermasterlab.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Wc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tiagohenriques.project.timermasterlab.data.models.Athlete
import com.tiagohenriques.project.timermasterlab.data.models.Category
import com.tiagohenriques.project.timermasterlab.data.models.parseDateOfBirth
import com.tiagohenriques.project.timermasterlab.ui.subScreens.DraftStartListItem
import com.tiagohenriques.project.timermasterlab.ui.subScreens.StartListUiState
import com.tiagohenriques.project.timermasterlab.ui.theme.positiveActionColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAthleteDialog(
    athlete: Athlete? = null,
    onDismiss: () -> Unit,
    onConfirm: (DraftStartListItem) -> Unit,
    uiState: StartListUiState,
    isTimeTrial: Boolean,
) {
    val focusManager = LocalFocusManager.current

    var name by remember { mutableStateOf(athlete?.name ?: "") }
    var dateOfBirth by remember { mutableStateOf(athlete?.dateOfBirth ?: "") }

    var gender by remember { mutableStateOf(athlete?.gender ?: "-") }
    var genderExpanded by remember { mutableStateOf(false) }
    val genderOptions = remember { listOf("-", "M", "F") }

    // Keep previous behavior but guard against invalid indexes
    var category by remember { mutableStateOf(athlete?.category ?: 0) }
    var categoryExpanded by remember { mutableStateOf(false) }

    val existingDraft = remember(uiState.draft, athlete?.id) {
        uiState.draft.firstOrNull { it.athlete.id == athlete?.id }
    }

    var distance by remember {
        mutableStateOf(existingDraft?.distanceMeters?.toString()?.removeSuffix(".0") ?: "")
    }
    var startOrder by remember { mutableStateOf(existingDraft?.startOrder?.toString() ?: "") }

    val isEditing = athlete != null
    val titleText = if (isEditing) "Edit athlete" else "Add athlete"

    val categoryEntry = Category.entries.firstOrNull { it.code == category } ?: Category.entries.first()
    val hasValidDateOfBirth = dateOfBirth.isBlank() || parseDateOfBirth(dateOfBirth) != null
    val hasValidDistance = distance.isBlank() || distance.toIntOrNull()?.let { it >= 0 } == true
    val hasValidStartOrder = startOrder.isBlank() || startOrder.toIntOrNull()?.let { it > 0 } == true

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        icon = {
            Icon(
                imageVector = if (isEditing) Icons.Default.Edit else Icons.Default.PersonAdd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    supportingText = { Text("Required.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = dateOfBirth,
                    onValueChange = { dateOfBirth = it },
                    label = { Text("Date of birth (optional)") },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                    supportingText = {
                        Text(if (hasValidDateOfBirth) "YYYY-MM-DD. Leave blank if unknown." else "Enter a valid past or today's date in YYYY-MM-DD format.")
                    },
                    isError = !hasValidDateOfBirth,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                ExposedDropdownMenuBox(
                    expanded = genderExpanded,
                    onExpandedChange = { genderExpanded = !genderExpanded },
                ) {
                    OutlinedTextField(
                        value = when (gender) {
                            "M" -> "Male"
                            "F" -> "Female"
                            else -> "Not specified"
                        },
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Gender (optional)") },
                        leadingIcon = { Icon(Icons.Default.Wc, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(genderExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    )

                    ExposedDropdownMenu(
                        expanded = genderExpanded,
                        onDismissRequest = { genderExpanded = false },
                    ) {
                        genderOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(when (option) {
                                        "M" -> "Male"
                                        "F" -> "Female"
                                        else -> "Not specified"
                                    })
                                },
                                onClick = {
                                    gender = option
                                    genderExpanded = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = distance,
                    onValueChange = { input ->
                        if (input.all(Char::isDigit)) {
                            distance = input
                        }
                    },
                    label = { Text("Distance (m)") },
                    leadingIcon = { Icon(Icons.Default.Straighten, contentDescription = null) },
                    singleLine = true,
                    supportingText = {
                        Text(if (hasValidDistance) "Optional. Leave blank if unknown." else "Enter a whole number of metres.")
                    },
                    isError = !hasValidDistance,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = if (isEditing || !isTimeTrial) ImeAction.Next else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                )

                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = !categoryExpanded },
                ) {
                    OutlinedTextField(
                        value = categoryEntry.displayName,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Category") },
                        leadingIcon = { Icon(Icons.Default.Category, contentDescription = null) },
                        supportingText = { Text("Defaults to Minor.") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    )

                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                    ) {
                        Category.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayName) },
                                onClick = {
                                    category = option.code
                                    categoryExpanded = false
                                },
                            )
                        }
                    }
                }

                if (isEditing || !isTimeTrial) {
                    OutlinedTextField(
                        value = startOrder,
                        onValueChange = { input ->
                            if (input.all(Char::isDigit)) startOrder = input
                        },
                        label = {
                            Text(
                                if (isTimeTrial) "Start order (optional)" else "Start group (optional)",
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.FormatListNumbered, contentDescription = null) },
                        singleLine = true,
                        supportingText = {
                            Text(
                                when {
                                    !hasValidStartOrder -> "Enter a whole number greater than zero."
                                    isTimeTrial -> "Leave blank to add this athlete at the end."
                                    else -> "Use the same number for athletes starting together. Leave blank to use the next athlete number."
                                },
                            )
                        },
                        isError = !hasValidStartOrder,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && hasValidDateOfBirth && hasValidDistance && hasValidStartOrder,
                onClick = {
                    focusManager.clearFocus()

                    val updatedAthlete = athlete?.copy(
                        name = name.trim(),
                        dateOfBirth = dateOfBirth.ifBlank { null },
                        gender = gender,
                        category = category,
                    ) ?: Athlete(
                        name = name.trim(),
                        dateOfBirth = dateOfBirth.ifBlank { null },
                        gender = gender,
                        category = category,
                    )

                    onConfirm(
                        DraftStartListItem(
                            athlete = updatedAthlete,
                            startOrder = startOrder.toIntOrNull() ?: (uiState.draft.size + 1),
                            distanceMeters = distance.toFloatOrNull() ?: 0f,
                        ),
                    )
                },
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    contentColor = positiveActionColors.container,
                ),
            ) {
                Text(if (isEditing) "Update athlete" else "Add athlete")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    focusManager.clearFocus()
                    onDismiss()
                },
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text("Cancel")
            }
        },
    )
}
