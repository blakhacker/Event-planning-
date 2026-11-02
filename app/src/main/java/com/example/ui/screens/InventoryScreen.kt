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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Edit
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
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ProjectWithComponents
import com.example.model.ComponentCategory
import com.example.model.MeasurementUnit
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
    inventoryItems: List<InventoryItemEntity>,
    activeProject: ProjectWithComponents?,
    displayUnit: MeasurementUnit,
    onBack: () -> Unit,
    onSaveInventoryItem: (
        existingId: String?,
        materialName: String,
        category: ComponentCategory,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        availableQty: Int,
        unitPrice: Double?,
        supplier: String,
        notes: String
    ) -> Unit,
    onDeleteInventoryItem: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val unitSymbol = stringResource(displayUnit.shortRes)

    var showItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InventoryItemEntity?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_material_inventory),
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
                onClick = {
                    editingItem = null
                    showItemDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.inv_add_item)) },
                modifier = Modifier.testTag("fab_add_inventory_item")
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
                item {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.inv_note_no_autodeduct),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (inventoryItems.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.inv_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.inv_empty_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(inventoryItems, key = { it.id }) { item ->
                        val cat = ComponentCategory.fromKey(item.categoryKey)
                        val requiredInActiveProject = activeProject?.components?.count { comp ->
                            comp.category == item.categoryKey &&
                                abs(comp.lengthMm - item.lengthMm) <= 15.0 &&
                                abs(comp.widthMm - item.widthMm) <= 15.0
                        } ?: 0
                        val delta = item.availableQty - requiredInActiveProject

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.materialName, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${displayUnit.formatMm(item.lengthMm)} × ${displayUnit.formatMm(item.widthMm)} $unitSymbol  •  ${stringResource(cat.labelRes)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${item.availableQty}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (activeProject != null) {
                                        Text(
                                            text = if (delta < 0) {
                                                "${activeProject.project.eventName}: ${stringResource(R.string.inv_status_shortage, -delta)}"
                                            } else {
                                                "${activeProject.project.eventName}: ${stringResource(R.string.inv_status_surplus, delta)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (delta < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Spacer(Modifier.width(1.dp))
                                    }

                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingItem = item
                                                showItemDialog = true
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = stringResource(R.string.action_edit)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteInventoryItem(item.id) }
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = stringResource(R.string.action_delete),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showItemDialog) {
        val current = editingItem
        var nameText by remember(current) { mutableStateOf(current?.materialName ?: "10 ft Square Box Truss") }
        var category by remember(current) {
            mutableStateOf(ComponentCategory.fromKey(current?.categoryKey))
        }
        var lenText by remember(current, displayUnit) {
            mutableStateOf(displayUnit.formatMm(current?.lengthMm ?: 3048.0))
        }
        var widText by remember(current, displayUnit) {
            mutableStateOf(displayUnit.formatMm(current?.widthMm ?: 304.8))
        }
        var heiText by remember(current, displayUnit) {
            mutableStateOf(displayUnit.formatMm(current?.heightMm ?: 304.8))
        }
        var qtyText by remember(current) { mutableStateOf((current?.availableQty ?: 20).toString()) }
        var supplierText by remember(current) { mutableStateOf(current?.supplier ?: "") }
        var priceText by remember(current) { mutableStateOf(current?.unitPrice?.toString() ?: "") }

        AlertDialog(
            onDismissRequest = { showItemDialog = false },
            title = { Text(stringResource(R.string.inv_add_item)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.inv_field_name)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inv_input_name")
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
                            modifier = Modifier.weight(1f)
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
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(stringResource(R.string.inv_field_qty)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inv_input_qty")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = supplierText,
                            onValueChange = { supplierText = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.inv_field_supplier)) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text(stringResource(R.string.inv_field_price)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lMm = displayUnit.parseInputToMm(lenText)
                        val wMm = displayUnit.parseInputToMm(widText)
                        val hMm = displayUnit.parseInputToMm(heiText) ?: 304.8
                        val qty = qtyText.trim().toIntOrNull()
                        if (nameText.isNotBlank() &&
                            lMm != null && lMm > 0.0 &&
                            wMm != null && wMm > 0.0 &&
                            qty != null && qty >= 0
                        ) {
                            onSaveInventoryItem(
                                current?.id,
                                nameText,
                                category,
                                lMm,
                                wMm,
                                hMm,
                                qty,
                                priceText.trim().toDoubleOrNull(),
                                supplierText,
                                ""
                            )
                            showItemDialog = false
                        }
                    },
                    modifier = Modifier.testTag("inv_confirm_save_btn")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showItemDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
