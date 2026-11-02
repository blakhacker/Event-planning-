package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomProfileEntity
import com.example.model.ComponentCategory
import com.example.model.ComponentPreset
import com.example.model.MaterialGrade
import com.example.model.MeasurementUnit
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavedComponentsScreen(
    standardPresets: List<ComponentPreset>,
    customProfiles: List<CustomProfileEntity>,
    displayUnit: MeasurementUnit,
    onBack: () -> Unit,
    onCreateCustomProfile: (
        name: String,
        category: ComponentCategory,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        material: MaterialGrade
    ) -> Unit,
    onDeleteCustomProfile: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val unitSymbol = stringResource(displayUnit.shortRes)
    var showCreateDialog by remember { mutableStateOf(false) }

    val structuralPresets = remember(standardPresets) {
        standardPresets.filter { it.category.isStructural }
    }
    val decorativePresets = remember(standardPresets) {
        standardPresets.filter { !it.category.isStructural }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_saved_components),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.btn_create_profile)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_custom_profile")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 880.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header_custom") {
                    Text(
                        text = stringResource(R.string.library_custom_profiles),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (customProfiles.isEmpty()) {
                    item(key = "empty_custom") {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.empty_custom_profiles),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(customProfiles, key = { it.id }) { profile ->
                        val cat = ComponentCategory.fromKey(profile.categoryKey)
                        val mat = MaterialGrade.fromKey(profile.defaultMaterialKey)
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(profile.name, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${displayUnit.formatMm(profile.lengthMm)} × ${displayUnit.formatMm(profile.widthMm)} × ${displayUnit.formatMm(profile.heightMm)} $unitSymbol",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${stringResource(cat.labelRes)}  •  ${stringResource(mat.labelRes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCustomProfile(profile.id) },
                                    modifier = Modifier.testTag("delete_profile_${profile.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                // Section A: Structural Component Library
                item(key = "header_structural") {
                    Text(
                        text = stringResource(R.string.library_standard_trusses),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(structuralPresets, key = { it.id }) { preset ->
                    PresetSpecCard(
                        preset = preset,
                        displayUnit = displayUnit,
                        unitSymbol = unitSymbol,
                        modifier = Modifier.animateItem()
                    )
                }

                // Section B: Decorative, Lighting & Furniture Library
                item(key = "header_decorative") {
                    Text(
                        text = stringResource(R.string.library_decorative_presets),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(decorativePresets, key = { it.id }) { preset ->
                    PresetSpecCard(
                        preset = preset,
                        displayUnit = displayUnit,
                        unitSymbol = unitSymbol,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        var profileName by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(ComponentCategory.SQUARE_BOX_TRUSS) }
        var material by remember { mutableStateOf(MaterialGrade.ALUMINIUM) }
        var lenText by remember { mutableStateOf(displayUnit.formatMm(2438.4)) }
        var widText by remember { mutableStateOf(displayUnit.formatMm(304.8)) }
        var heiText by remember { mutableStateOf(displayUnit.formatMm(304.8)) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(stringResource(R.string.dialog_new_profile_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.prop_component_name)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_profile_name_input")
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ComponentCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(stringResource(cat.labelRes)) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = lenText,
                            onValueChange = { lenText = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text(stringResource(R.string.field_comp_length, unitSymbol)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_profile_length_input")
                        )
                        OutlinedTextField(
                            value = widText,
                            onValueChange = { widText = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text(stringResource(R.string.field_comp_width, unitSymbol)) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = heiText,
                        onValueChange = { heiText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = { Text(stringResource(R.string.field_comp_height, unitSymbol)) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MaterialGrade.entries.forEach { mat ->
                            FilterChip(
                                selected = material == mat,
                                onClick = { material = mat },
                                label = { Text(stringResource(mat.labelRes)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lMm = displayUnit.parseInputToMm(lenText)
                        val wMm = displayUnit.parseInputToMm(widText)
                        val hMm = displayUnit.parseInputToMm(heiText)
                        if (profileName.isNotBlank() &&
                            lMm != null && lMm > 0.0 &&
                            wMm != null && wMm > 0.0 &&
                            hMm != null && hMm > 0.0
                        ) {
                            onCreateCustomProfile(profileName, category, lMm, wMm, hMm, material)
                            showCreateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_create_profile_btn")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun PresetSpecCard(
    preset: ComponentPreset,
    displayUnit: MeasurementUnit,
    unitSymbol: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.name,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (preset.category.isStructural) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = stringResource(preset.category.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (preset.category.isStructural) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "${displayUnit.formatMm(preset.lengthMm)} × ${displayUnit.formatMm(preset.widthMm)} × ${displayUnit.formatMm(preset.heightMm)} $unitSymbol",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(preset.defaultMaterial.labelRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
