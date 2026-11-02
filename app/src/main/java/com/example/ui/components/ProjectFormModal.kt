package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.model.EventStructureType
import com.example.model.MeasurementUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectFormModal(
    initialProject: ProjectEntity?,
    initialDisplayUnit: MeasurementUnit,
    onDismiss: () -> Unit,
    onConfirmSave: (
        existingId: String?,
        eventName: String,
        clientName: String,
        eventTypeKey: String,
        venueName: String,
        venueLocation: String,
        eventDate: String,
        venueLengthMm: Double,
        venueWidthMm: Double,
        availableHeightMm: Double,
        isOutdoor: Boolean,
        notes: String
    ) -> Unit
) {
    var activeUnit by remember(initialDisplayUnit) { mutableStateOf(initialDisplayUnit) }

    var eventName by remember(initialProject) { mutableStateOf(initialProject?.eventName ?: "") }
    var clientName by remember(initialProject) { mutableStateOf(initialProject?.clientName ?: "") }
    var eventType by remember(initialProject) {
        mutableStateOf(EventStructureType.fromKey(initialProject?.eventTypeKey))
    }
    var venueName by remember(initialProject) { mutableStateOf(initialProject?.venueName ?: "") }
    var venueLocation by remember(initialProject) { mutableStateOf(initialProject?.venueLocation ?: "") }
    var eventDate by remember(initialProject) {
        mutableStateOf(
            initialProject?.eventDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        )
    }
    var isOutdoor by remember(initialProject) { mutableStateOf(initialProject?.isOutdoor ?: true) }
    var notes by remember(initialProject) { mutableStateOf(initialProject?.notes ?: "") }

    // Canonical physical dimensions in millimetres (default: 60 ft x 40 ft x 16 ft)
    var lengthMm by remember(initialProject) {
        mutableDoubleStateOf(initialProject?.venueLengthMm ?: 18288.0)
    }
    var widthMm by remember(initialProject) {
        mutableDoubleStateOf(initialProject?.venueWidthMm ?: 12192.0)
    }
    var heightMm by remember(initialProject) {
        mutableDoubleStateOf(initialProject?.availableHeightMm ?: 4876.8)
    }

    var lengthText by remember(initialProject) {
        mutableStateOf(activeUnit.formatMm(lengthMm))
    }
    var widthText by remember(initialProject) {
        mutableStateOf(activeUnit.formatMm(widthMm))
    }
    var heightText by remember(initialProject) {
        mutableStateOf(activeUnit.formatMm(heightMm))
    }

    var validationError by remember { mutableStateOf(false) }

    // Switching unit updates displayed text without altering underlying physical mm values
    fun switchFormUnit(newUnit: MeasurementUnit) {
        activeUnit = newUnit
        lengthText = newUnit.formatMm(lengthMm)
        widthText = newUnit.formatMm(widthMm)
        heightText = newUnit.formatMm(heightMm)
    }

    val unitShortLabel = stringResource(activeUnit.shortRes)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(
                                    if (initialProject == null) {
                                        R.string.form_create_title
                                    } else {
                                        R.string.form_edit_title
                                    }
                                ),
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_project_form_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.action_close)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (validationError) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.error_required_fields),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = eventName,
                        onValueChange = {
                            eventName = it
                            validationError = false
                        },
                        label = { Text(stringResource(R.string.field_event_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_event_name")
                    )

                    OutlinedTextField(
                        value = clientName,
                        onValueChange = {
                            clientName = it
                            validationError = false
                        },
                        label = { Text(stringResource(R.string.field_client_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_client_name")
                    )

                    Text(
                        text = stringResource(R.string.field_event_type),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EventStructureType.entries.forEach { type ->
                            FilterChip(
                                selected = eventType == type,
                                onClick = { eventType = type },
                                label = { Text(stringResource(type.labelRes)) },
                                modifier = Modifier.testTag("chip_event_type_${type.key}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = venueName,
                            onValueChange = {
                                venueName = it
                                validationError = false
                            },
                            label = { Text(stringResource(R.string.field_venue_name)) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_venue_name")
                        )
                        OutlinedTextField(
                            value = eventDate,
                            onValueChange = { eventDate = it },
                            label = { Text(stringResource(R.string.field_event_date)) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_event_date")
                        )
                    }

                    OutlinedTextField(
                        value = venueLocation,
                        onValueChange = { venueLocation = it },
                        label = { Text(stringResource(R.string.field_venue_location)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_venue_location")
                    )

                    // Venue Environment (Indoor / Outdoor)
                    Text(
                        text = stringResource(R.string.field_venue_env),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = isOutdoor,
                            onClick = { isOutdoor = true },
                            label = { Text(stringResource(R.string.env_outdoor)) },
                            modifier = Modifier.testTag("chip_env_outdoor")
                        )
                        FilterChip(
                            selected = !isOutdoor,
                            onClick = { isOutdoor = false },
                            label = { Text(stringResource(R.string.env_indoor)) },
                            modifier = Modifier.testTag("chip_env_indoor")
                        )
                    }

                    // Unit Selector for Venue Dimensions
                    Text(
                        text = stringResource(R.string.section_dimensions_unit),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MeasurementUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = activeUnit == unit,
                                onClick = { switchFormUnit(unit) },
                                label = { Text(stringResource(unit.labelRes)) },
                                modifier = Modifier.testTag("form_unit_${unit.code}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = lengthText,
                            onValueChange = { raw ->
                                lengthText = raw
                                activeUnit.parseInputToMm(raw)?.let { if (it > 0.0) lengthMm = it }
                                validationError = false
                            },
                            label = { Text(stringResource(R.string.field_venue_length, unitShortLabel)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_venue_length")
                        )
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { raw ->
                                widthText = raw
                                activeUnit.parseInputToMm(raw)?.let { if (it > 0.0) widthMm = it }
                                validationError = false
                            },
                            label = { Text(stringResource(R.string.field_venue_width, unitShortLabel)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_venue_width")
                        )
                    }

                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { raw ->
                            heightText = raw
                            activeUnit.parseInputToMm(raw)?.let { if (it > 0.0) heightMm = it }
                            validationError = false
                        },
                        label = { Text(stringResource(R.string.field_available_height, unitShortLabel)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_venue_height")
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.field_project_notes)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_project_notes")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("cancel_project_form_button")
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }

                        Button(
                            onClick = {
                                val parsedL = activeUnit.parseInputToMm(lengthText)
                                val parsedW = activeUnit.parseInputToMm(widthText)
                                val parsedH = activeUnit.parseInputToMm(heightText)
                                if (eventName.isBlank() ||
                                    clientName.isBlank() ||
                                    venueName.isBlank() ||
                                    parsedL == null || parsedL <= 100.0 ||
                                    parsedW == null || parsedW <= 100.0 ||
                                    parsedH == null || parsedH <= 100.0
                                ) {
                                    validationError = true
                                } else {
                                    onConfirmSave(
                                        initialProject?.id,
                                        eventName,
                                        clientName,
                                        eventType.key,
                                        venueName,
                                        venueLocation,
                                        eventDate,
                                        parsedL,
                                        parsedW,
                                        parsedH,
                                        isOutdoor,
                                        notes
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("submit_project_form_button")
                        ) {
                            Text(
                                text = stringResource(
                                    if (initialProject == null) R.string.action_create else R.string.action_save
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
