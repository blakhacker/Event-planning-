package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.local.ManualQtyOverrideEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectWithComponents
import com.example.data.repository.EventStructRepository
import com.example.model.MaterialSummaryRow
import com.example.model.MeasurementUnit
import com.example.model.StructuralReviewStatus
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MaterialCalculatorScreen(
    projects: List<ProjectWithComponents>,
    selectedProjectId: String?,
    overrides: List<ManualQtyOverrideEntity>,
    inventory: List<InventoryItemEntity>,
    stockBarLengthMm: Double,
    displayUnit: MeasurementUnit,
    onBack: () -> Unit,
    onSelectProject: (String) -> Unit,
    onOpenPlanner: (String) -> Unit,
    onOpenReports: (String) -> Unit,
    onUpdateStockBarLengthMm: (Double) -> Unit,
    onSetManualOverride: (projectId: String, groupKey: String, qty: Int?) -> Unit,
    onToggleStockAllocation: (ProjectEntity, List<MaterialSummaryRow>) -> Unit,
    onUpdateReviewStatus: (ProjectEntity, StructuralReviewStatus) -> Unit
) {
    BackHandler(onBack = onBack)

    val activeProjectWithComps = remember(projects, selectedProjectId) {
        projects.firstOrNull { it.project.id == selectedProjectId } ?: projects.firstOrNull()
    }

    LaunchedEffect(activeProjectWithComps?.project?.id) {
        val resolvedId = activeProjectWithComps?.project?.id
        if (resolvedId != null && resolvedId != selectedProjectId) {
            onSelectProject(resolvedId)
        }
    }

    val unitSymbol = stringResource(displayUnit.shortRes)
    var editingOverrideRow by remember { mutableStateOf<MaterialSummaryRow?>(null) }
    var stockInputText by remember(stockBarLengthMm, displayUnit) {
        mutableStateOf(displayUnit.formatMm(stockBarLengthMm))
    }

    val summaryRows = remember(activeProjectWithComps, overrides, inventory) {
        if (activeProjectWithComps == null) {
            emptyList()
        } else {
            EventStructRepository.calculateMaterialSummary(
                components = activeProjectWithComps.components,
                overrides = overrides,
                inventory = inventory
            )
        }
    }

    val structuralRows = remember(summaryRows) { summaryRows.filter { it.category.isStructural } }
    val decorativeRows = remember(summaryRows) { summaryRows.filter { !it.category.isStructural } }

    val stockOptimization = remember(summaryRows, stockBarLengthMm) {
        EventStructRepository.optimizeLinearTrussStock(summaryRows, stockBarLengthMm)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_material_calculator),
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
                actions = {
                    activeProjectWithComps?.let { active ->
                        IconButton(
                            onClick = { onOpenReports(active.project.id) },
                            modifier = Modifier.testTag("btn_calc_open_reports")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = stringResource(R.string.nav_reports_exports)
                            )
                        }
                        TextButton(onClick = { onOpenPlanner(active.project.id) }) {
                            Icon(Icons.Default.Architecture, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.btn_open_planner))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (projects.isEmpty() || activeProjectWithComps == null) {
                    item {
                        Text(
                            text = stringResource(R.string.empty_projects_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val activeProj = activeProjectWithComps.project

                    // Project Selector
                    item(key = "project_selector") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.calc_select_project),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                projects.forEach { proj ->
                                    FilterChip(
                                        selected = proj.project.id == activeProj.id,
                                        onClick = { onSelectProject(proj.project.id) },
                                        label = { Text(proj.project.eventName) }
                                    )
                                }
                            }
                        }
                    }

                    if (summaryRows.isEmpty()) {
                        item(key = "empty_components") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(stringResource(R.string.calc_empty_components))
                                    Button(onClick = { onOpenPlanner(activeProj.id) }) {
                                        Text(stringResource(R.string.btn_open_planner))
                                    }
                                }
                            }
                        }
                    } else {
                        // Explicit Warehouse Stock Allocation Card (Never auto-deducts on save)
                        item(key = "warehouse_allocation_card") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(
                                    width = if (activeProj.isStockAllocated) 1.5.dp else 1.dp,
                                    color = if (activeProj.isStockAllocated) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (activeProj.isStockAllocated) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Default.Inventory2
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (activeProj.isStockAllocated) {
                                                stringResource(R.string.calc_allocated_badge)
                                            } else {
                                                stringResource(R.string.nav_material_inventory)
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.inv_note_no_autodeduct),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (activeProj.isStockAllocated) {
                                            OutlinedButton(
                                                onClick = { onToggleStockAllocation(activeProj, summaryRows) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("btn_toggle_stock_allocation")
                                            ) {
                                                Text(stringResource(R.string.calc_release_stock_btn))
                                            }
                                        } else {
                                            Button(
                                                onClick = { onToggleStockAllocation(activeProj, summaryRows) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("btn_toggle_stock_allocation")
                                            ) {
                                                Text(stringResource(R.string.calc_allocate_stock_btn))
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenReports(activeProj.id) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.btn_open_reports))
                                        }
                                    }
                                }
                            }
                        }

                        // Structural Components Section
                        if (structuralRows.isNotEmpty()) {
                            item(key = "header_structural") {
                                Text(
                                    text = stringResource(R.string.calc_structural_section),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(structuralRows, key = { it.groupKey }) { row ->
                                BomSummaryRowCard(
                                    row = row,
                                    displayUnit = displayUnit,
                                    unitSymbol = unitSymbol,
                                    onAdjustClick = { editingOverrideRow = row },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }

                        // Decorative Components Section
                        if (decorativeRows.isNotEmpty()) {
                            item(key = "header_decorative") {
                                Text(
                                    text = stringResource(R.string.calc_decorative_section),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(decorativeRows, key = { it.groupKey }) { row ->
                                BomSummaryRowCard(
                                    row = row,
                                    displayUnit = displayUnit,
                                    unitSymbol = unitSymbol,
                                    onAdjustClick = { editingOverrideRow = row },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }

                        // Stock-Length Optimization Card
                        item(key = "stock_optimization") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.calc_stock_opt_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedTextField(
                                        value = stockInputText,
                                        onValueChange = { raw ->
                                            stockInputText = raw
                                            displayUnit.parseInputToMm(raw)?.let { parsed ->
                                                if (parsed >= 304.8) onUpdateStockBarLengthMm(parsed)
                                            }
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        label = {
                                            Text(stringResource(R.string.calc_stock_bar_length, unitSymbol))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.calc_total_linear_length,
                                            "${displayUnit.formatMm(stockOptimization.totalTrussLinearMm)} $unitSymbol"
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.calc_stock_bars_needed,
                                            stockOptimization.stockPiecesNeeded
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.calc_leftover_wastage,
                                            "${displayUnit.formatMm(stockOptimization.leftoverMm)} $unitSymbol",
                                            stockOptimization.wastagePercent.toString()
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Mandatory Engineering Safety Disclaimer & Review Status
                    item(key = "safety_disclaimer") {
                        val currentStatus = StructuralReviewStatus.fromKey(activeProj.reviewStatusKey)
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(R.string.safety_banner_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.safety_banner_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Text(
                                    text = stringResource(R.string.review_status_label),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StructuralReviewStatus.entries.forEach { st ->
                                        FilterChip(
                                            selected = currentStatus == st,
                                            onClick = { onUpdateReviewStatus(activeProj, st) },
                                            label = { Text(stringResource(st.labelRes)) }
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

    editingOverrideRow?.let { row ->
        val projectId = activeProjectWithComps?.project?.id ?: return@let
        var qtyInput by remember(row.groupKey) {
            mutableStateOf(row.effectiveRequiredQty.toString())
        }
        AlertDialog(
            onDismissRequest = { editingOverrideRow = null },
            title = { Text(row.componentName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${stringResource(R.string.calc_col_calculated)}: ${row.drawnCount}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(stringResource(R.string.calc_col_final)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (row.isOverridden) {
                        OutlinedButton(
                            onClick = {
                                onSetManualOverride(projectId, row.groupKey, null)
                                editingOverrideRow = null
                            }
                        ) {
                            Text(stringResource(R.string.calc_reset_override))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = qtyInput.trim().toIntOrNull()
                        if (parsed != null && parsed >= 0) {
                            onSetManualOverride(
                                projectId,
                                row.groupKey,
                                if (parsed == row.drawnCount) null else parsed
                            )
                            editingOverrideRow = null
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingOverrideRow = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun BomSummaryRowCard(
    row: MaterialSummaryRow,
    displayUnit: MeasurementUnit,
    unitSymbol: String,
    onAdjustClick: () -> Unit,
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
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.componentName, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${displayUnit.formatMm(row.lengthMm)} × ${displayUnit.formatMm(row.widthMm)} $unitSymbol  •  ${stringResource(row.materialGrade.labelRes)}",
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
                        text = "× ${row.effectiveRequiredQty}",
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
                val stockDelta = row.stockDelta
                val stockLabel = when {
                    stockDelta == null -> stringResource(R.string.inv_status_untracked)
                    stockDelta < 0 -> stringResource(R.string.inv_status_shortage, -stockDelta)
                    else -> stringResource(R.string.inv_status_surplus, stockDelta)
                }
                val stockColor = when {
                    stockDelta == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    stockDelta < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }

                Column {
                    Text(
                        text = stockLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = stockColor
                    )
                    if (row.isOverridden) {
                        Text(
                            text = "${stringResource(R.string.calc_manual_override_badge)} (${stringResource(R.string.calc_col_calculated)}: ${row.drawnCount})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TextButton(onClick = onAdjustClick) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.calc_adjust_qty))
                }
            }
        }
    }
}
