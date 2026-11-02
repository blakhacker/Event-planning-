package com.example.ui.screens

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ManualQtyOverrideEntity
import com.example.data.local.ProjectWithComponents
import com.example.data.repository.EventStructRepository
import com.example.export.GeneratedExportResult
import com.example.export.ReportExportGenerator
import com.example.model.MeasurementUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsExportScreen(
    projects: List<ProjectWithComponents>,
    selectedProjectId: String?,
    overrides: List<ManualQtyOverrideEntity>,
    inventory: List<InventoryItemEntity>,
    checklist: List<ChecklistItemEntity>,
    stockBarLengthMm: Double,
    displayUnit: MeasurementUnit,
    onBack: () -> Unit,
    onSelectProject: (String) -> Unit,
    onOpenPlanner: (String) -> Unit,
    onToggleChecklistItem: (ChecklistItemEntity) -> Unit,
    onAddChecklistItem: (String, String) -> Unit,
    onDeleteChecklistItem: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val unitSymbol = stringResource(displayUnit.shortRes)
    val exportSuccessTemplate = stringResource(R.string.export_success_msg)

    val activeItem = remember(projects, selectedProjectId) {
        projects.firstOrNull { it.project.id == selectedProjectId } ?: projects.firstOrNull()
    }

    LaunchedEffect(activeItem?.project?.id) {
        val resolvedId = activeItem?.project?.id
        if (resolvedId != null && resolvedId != selectedProjectId) {
            onSelectProject(resolvedId)
        }
    }

    val summaryRows = remember(activeItem, overrides, inventory) {
        if (activeItem == null) {
            emptyList()
        } else {
            EventStructRepository.calculateMaterialSummary(
                components = activeItem.components,
                overrides = overrides,
                inventory = inventory
            )
        }
    }

    val stockOptimization = remember(summaryRows, stockBarLengthMm) {
        EventStructRepository.optimizeLinearTrussStock(summaryRows, stockBarLengthMm)
    }

    fun executeExportAndShare(generatorBlock: () -> GeneratedExportResult) {
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                generatorBlock()
            }
            try {
                ReportExportGenerator.shareGeneratedExport(context, result)
            } catch (_: ActivityNotFoundException) {
                // Safe fallback in headless test environments
            }
            snackbarHostState.showSnackbar(String.format(exportSuccessTemplate, result.displayName))
        }
    }

    var newChecklistStep by remember { mutableStateOf("") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.reports_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reports_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    activeItem?.let { active ->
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
                if (projects.isEmpty() || activeItem == null) {
                    item {
                        Text(
                            text = stringResource(R.string.empty_projects_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val activeProj = activeItem.project

                    item(key = "reports_project_selector") {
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

                    // 1. 2D Structural Drawing PDF
                    item(key = "export_2d_pdf") {
                        ReportDeliverableCard(
                            title = stringResource(R.string.report_2d_pdf_title),
                            description = stringResource(R.string.report_2d_pdf_desc),
                            icon = Icons.Default.PictureAsPdf,
                            buttonTag = "btn_export_2d_pdf",
                            onExport = {
                                executeExportAndShare {
                                    ReportExportGenerator.generate2DStructuralDrawingPdf(
                                        context = context,
                                        project = activeProj,
                                        components = activeItem.components,
                                        dimensions = activeItem.dimensions,
                                        unit = displayUnit,
                                        unitSymbol = unitSymbol
                                    )
                                }
                            }
                        )
                    }

                    // 2. Material Quantity Report PDF
                    item(key = "export_bom_pdf") {
                        ReportDeliverableCard(
                            title = stringResource(R.string.report_bom_pdf_title),
                            description = stringResource(R.string.report_bom_pdf_desc),
                            icon = Icons.Default.Description,
                            buttonTag = "btn_export_bom_pdf",
                            onExport = {
                                executeExportAndShare {
                                    ReportExportGenerator.generateMaterialQuantityReportPdf(
                                        context = context,
                                        project = activeProj,
                                        summaryRows = summaryRows,
                                        stockOptimization = stockOptimization,
                                        unit = displayUnit,
                                        unitSymbol = unitSymbol
                                    )
                                }
                            }
                        )
                    }

                    // 3. Inventory Shortage Report PDF
                    item(key = "export_shortage_pdf") {
                        ReportDeliverableCard(
                            title = stringResource(R.string.report_shortage_pdf_title),
                            description = stringResource(R.string.report_shortage_pdf_desc),
                            icon = Icons.Default.Inventory2,
                            buttonTag = "btn_export_shortage_pdf",
                            onExport = {
                                executeExportAndShare {
                                    ReportExportGenerator.generateInventoryShortageReportPdf(
                                        context = context,
                                        project = activeProj,
                                        summaryRows = summaryRows,
                                        unit = displayUnit,
                                        unitSymbol = unitSymbol
                                    )
                                }
                            }
                        )
                    }

                    // 4. Project Information Sheet PDF
                    item(key = "export_info_pdf") {
                        ReportDeliverableCard(
                            title = stringResource(R.string.report_info_pdf_title),
                            description = stringResource(R.string.report_info_pdf_desc),
                            icon = Icons.Default.Architecture,
                            buttonTag = "btn_export_info_pdf",
                            onExport = {
                                executeExportAndShare {
                                    ReportExportGenerator.generateProjectInfoSheetPdf(
                                        context = context,
                                        project = activeProj,
                                        components = activeItem.components,
                                        unit = displayUnit,
                                        unitSymbol = unitSymbol
                                    )
                                }
                            }
                        )
                    }

                    // 5. High-Resolution 2D Drawing Image (PNG)
                    item(key = "export_2d_png") {
                        ReportDeliverableCard(
                            title = stringResource(R.string.report_image_png_title),
                            description = stringResource(R.string.report_image_png_desc),
                            icon = Icons.Default.Image,
                            buttonTag = "btn_export_2d_png",
                            onExport = {
                                executeExportAndShare {
                                    ReportExportGenerator.generateHighRes2DImagePng(
                                        context = context,
                                        project = activeProj,
                                        components = activeItem.components,
                                        dimensions = activeItem.dimensions,
                                        unit = displayUnit,
                                        unitSymbol = unitSymbol
                                    )
                                }
                            }
                        )
                    }

                    // 6. Interactive Installation Execution Checklist + PDF Export
                    item(key = "checklist_header") {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Checklist, contentDescription = null)
                                Text(
                                    text = stringResource(R.string.report_checklist_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    executeExportAndShare {
                                        ReportExportGenerator.generateChecklistPdf(
                                            context = context,
                                            project = activeProj,
                                            checklist = checklist
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("btn_export_checklist_pdf")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.report_checklist_export_pdf))
                            }
                        }
                    }

                    item(key = "checklist_add_row") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newChecklistStep,
                                onValueChange = { newChecklistStep = it },
                                singleLine = true,
                                placeholder = { Text(stringResource(R.string.checklist_add_hint)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("checklist_add_input")
                            )
                            Button(
                                onClick = {
                                    if (newChecklistStep.isNotBlank()) {
                                        onAddChecklistItem(activeProj.id, newChecklistStep)
                                        newChecklistStep = ""
                                    }
                                },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("btn_add_checklist_item")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                            }
                        }
                    }

                    items(checklist, key = { it.id }) { step ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = step.isCompleted,
                                    onCheckedChange = { onToggleChecklistItem(step) },
                                    modifier = Modifier.testTag("checkbox_step_${step.id}")
                                )
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (step.isCompleted) TextDecoration.LineThrough else null,
                                    color = if (step.isCompleted) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onDeleteChecklistItem(step.id) }) {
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
            }
        }
    }
}

@Composable
private fun ReportDeliverableCard(
    title: String,
    description: String,
    icon: ImageVector,
    buttonTag: String,
    onExport: () -> Unit
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onExport,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(buttonTag)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_share_export))
            }
        }
    }
}
