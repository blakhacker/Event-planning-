package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cad.CadGeometryEngine
import com.example.data.local.ProjectWithComponents
import com.example.data.preferences.UserPreferences
import com.example.model.AlignmentMode
import com.example.model.CadTool
import com.example.model.CanvasBoundsMode
import com.example.model.ComponentPreset
import com.example.model.MeasurementUnit
import com.example.model.StructuralLayer
import com.example.model.WorkspaceMode
import com.example.ui.components.Cad3DCanvasView
import com.example.ui.components.ExactPlacementDialog
import com.example.ui.components.ProjectCanvas
import com.example.ui.components.PropertyInspectorPanel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.PlannerUiState
import com.example.viewmodel.PlannerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    state: PlannerUiState,
    plannerViewModel: PlannerViewModel,
    allProjects: List<ProjectWithComponents>,
    allPresets: List<ComponentPreset>,
    preferences: UserPreferences,
    onBack: () -> Unit,
    onCreateNewProject: () -> Unit,
    onSelectProjectId: (String) -> Unit,
    onOpenMaterialCalculator: (String) -> Unit,
    onOpenReports: (String) -> Unit,
    onCycleUnit: () -> Unit,
    onToggleGridSnap: (Boolean) -> Unit,
    onToggleNodeSnap: (Boolean) -> Unit,
    onToggleShowGrid: (Boolean) -> Unit,
    onSetPreferredMoveStepMm: (Double) -> Unit
) {
    BackHandler(onBack = onBack)

    val project = state.project
    if (project == null) {
        ProjectPickerFallback(
            allProjects = allProjects,
            displayUnit = preferences.displayUnit,
            onBack = onBack,
            onCreateNewProject = onCreateNewProject,
            onSelectProjectId = onSelectProjectId
        )
        return
    }

    val unit = preferences.displayUnit
    val unitSymbol = stringResource(unit.shortRes)

    var showMoveStepDialog by remember { mutableStateOf(false) }

    val outOfBoundsCount = remember(state.visibleComponents, project.venueLengthMm, project.venueWidthMm) {
        state.visibleComponents.count {
            !CadGeometryEngine.isComponentWithinVenue(it, project.venueLengthMm, project.venueWidthMm)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = project.eventName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${unit.formatMm(project.venueLengthMm)} × ${unit.formatMm(project.venueWidthMm)} $unitSymbol  •  ${state.components.size} obj  •  v${project.version}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("planner_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { plannerViewModel.undo() },
                            enabled = state.canUndo,
                            modifier = Modifier.testTag("btn_cad_undo")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = stringResource(R.string.cad_undo)
                            )
                        }
                        IconButton(
                            onClick = { plannerViewModel.redo() },
                            enabled = state.canRedo,
                            modifier = Modifier.testTag("btn_cad_redo")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = stringResource(R.string.cad_redo)
                            )
                        }
                        AssistChip(
                            onClick = onCycleUnit,
                            label = {
                                Text(
                                    text = unitSymbol.uppercase(),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier.testTag("planner_unit_chip")
                        )
                        IconButton(
                            onClick = { plannerViewModel.toggleVersionsSheet(true) },
                            modifier = Modifier.testTag("btn_cad_versions")
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = stringResource(R.string.cad_versions)
                            )
                        }
                        IconButton(
                            onClick = { plannerViewModel.toggleLayersSheet(true) },
                            modifier = Modifier.testTag("btn_cad_layers")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = stringResource(R.string.cad_layers)
                            )
                        }
                        IconButton(
                            onClick = { onOpenReports(project.id) },
                            modifier = Modifier.testTag("btn_planner_open_reports")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = stringResource(R.string.nav_reports_exports)
                            )
                        }
                        IconButton(
                            onClick = { onOpenMaterialCalculator(project.id) },
                            modifier = Modifier.testTag("btn_planner_open_calculator")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = stringResource(R.string.nav_material_calculator)
                            )
                        }
                        IconButton(
                            onClick = { plannerViewModel.manualSaveNow() },
                            modifier = Modifier.testTag("btn_planner_manual_save")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = stringResource(R.string.action_save),
                                tint = MaterialTheme.colorScheme.primary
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
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Mode (2D CAD / Library / 3D View) + Free Move / Grid Snap + Bounds Strip
                PlannerModeAndSnapStrip(
                    state = state,
                    preferences = preferences,
                    displayUnit = unit,
                    onSwitchWorkspaceMode = { plannerViewModel.setWorkspaceMode(it) },
                    onSwitchCanvasBounds = { plannerViewModel.setCanvasBoundsMode(it) },
                    onToggleGridSnap = onToggleGridSnap,
                    onToggleNodeSnap = onToggleNodeSnap,
                    onToggleShowGrid = onToggleShowGrid,
                    onOpenMoveStepDialog = { showMoveStepDialog = true },
                    onCycleGridSpacing = {
                        val nextGridMm = when {
                            state.gridSpacingMm < 1000.0 -> 1524.0
                            state.gridSpacingMm < 2000.0 -> 3048.0
                            else -> 762.0
                        }
                        plannerViewModel.setGridSpacingMm(nextGridMm)
                    }
                )

                // Out-of-bounds warning banner
                AnimatedVisibility(
                    visible = state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE && outOfBoundsCount > 0,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.cad_out_of_bounds_warning, outOfBoundsCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Active Measurement Readout Banner
                AnimatedVisibility(
                    visible = state.activeMeasurement != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    state.activeMeasurement?.let { m ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.cad_measure_result,
                                        "${unit.formatMm(m.distanceMm)} $unitSymbol",
                                        unit.formatMm(m.deltaXMm),
                                        unit.formatMm(m.deltaYMm),
                                        String.format(Locale.US, "%.1f", m.angleDeg)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { plannerViewModel.clearMeasurement() }) {
                                    Text(stringResource(R.string.cad_clear_measurement))
                                }
                            }
                        }
                    }
                }

                // Preferred-Distance Move, Group/Ungroup, Copy/Paste & Alignment Bar
                AnimatedVisibility(
                    visible = state.selectedComponentIds.isNotEmpty() || state.clipboardCount > 0,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    SelectionAndPreferredMoveBar(
                        state = state,
                        displayUnit = unit,
                        preferredStepMm = preferences.preferredMoveStepMm,
                        onNudge = { dx, dy -> plannerViewModel.nudgeSelectedBy(dx, dy) },
                        onOpenStepDialog = { showMoveStepDialog = true },
                        onOpenInspector = { plannerViewModel.toggleInspectorSheet(true) },
                        onRotate90 = { plannerViewModel.rotateSelectedBy(90.0) },
                        onDuplicate = { plannerViewModel.duplicateSelectedComponent() },
                        onCopy = { plannerViewModel.copySelectedComponents() },
                        onPaste = { plannerViewModel.pasteCopiedComponents() },
                        onGroup = { plannerViewModel.groupSelectedComponents() },
                        onUngroup = { plannerViewModel.ungroupSelectedComponents() },
                        onAlign = { mode -> plannerViewModel.alignSelectedComponents(mode) },
                        onDelete = { plannerViewModel.deleteSelectedComponent() }
                    )
                }

                // Main Adaptive Workspace (2D CAD / 3D Studio + Side Inspector on Tablets)
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val isWideScreen = maxWidth >= 760.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            AnimatedContent(
                                targetState = state.workspaceMode == WorkspaceMode.VIEW_3D,
                                transitionSpec = {
                                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                                },
                                label = "workspace_2d_3d_switch"
                            ) { is3D ->
                                if (is3D) {
                                    Cad3DCanvasView(
                                        project = project,
                                        visibleComponents = state.visibleComponents,
                                        selectedIds = state.selectedComponentIds,
                                        displayUnit = unit,
                                        onSelectComponent = { id ->
                                            plannerViewModel.selectComponent(
                                                componentId = id,
                                                toggleMulti = false,
                                                openInspector = false
                                            )
                                        }
                                    )
                                } else {
                                    ProjectCanvas(
                                        state = state,
                                        project = project,
                                        presets = allPresets,
                                        displayUnit = unit,
                                        showGrid = preferences.showGrid,
                                        snapToGrid = preferences.snapToGrid,
                                        snapToNodes = preferences.snapToNodes,
                                        onCanvasReadyOrFit = { w, h, force ->
                                            plannerViewModel.initializeOrFitViewport(w, h, force)
                                        },
                                        onPanAndZoom = { pan, zoom, centroid, w, h ->
                                            plannerViewModel.panAndZoomViewport(pan, zoom, centroid, w, h)
                                        },
                                        onZoomStep = { factor, w, h ->
                                            plannerViewModel.zoomByStep(factor, w, h)
                                        },
                                        onSelectComponent = { id, toggleMulti ->
                                            plannerViewModel.selectComponent(
                                                componentId = id,
                                                toggleMulti = toggleMulti,
                                                openInspector = false
                                            )
                                        },
                                        onMoveSelectedTo = { targetCenterMm, snapRadiusMm ->
                                            plannerViewModel.moveSelectedComponentTo(
                                                rawTargetCenterMm = targetCenterMm,
                                                snapToGrid = preferences.snapToGrid,
                                                snapToNodes = preferences.snapToNodes,
                                                nodeSnapRadiusMm = snapRadiusMm
                                            )
                                        },
                                        onRotateSelectedToward = { worldCursor ->
                                            plannerViewModel.rotateSelectedComponentToward(worldCursor)
                                        },
                                        onEndTransformGesture = {
                                            plannerViewModel.endComponentTransformGesture()
                                        },
                                        onStartCadDraft = { worldPt, snapRadius ->
                                            plannerViewModel.startCadDraftGesture(
                                                rawWorldPoint = worldPt,
                                                snapToGrid = preferences.snapToGrid,
                                                snapToNodes = preferences.snapToNodes,
                                                nodeSnapRadiusMm = snapRadius
                                            )
                                        },
                                        onUpdateCadDraft = { worldPt, snapRadius ->
                                            plannerViewModel.updateCadDraftGesture(
                                                rawWorldPoint = worldPt,
                                                snapToGrid = preferences.snapToGrid,
                                                snapToNodes = preferences.snapToNodes,
                                                nodeSnapRadiusMm = snapRadius
                                            )
                                        },
                                        onCommitCadDraft = {
                                            plannerViewModel.commitCadDraftGesture()
                                        },
                                        onDropPresetOnGrid = { droppedPreset, targetWorldPoint ->
                                            plannerViewModel.placePresetComponent(
                                                preset = droppedPreset,
                                                targetWorldPoint = targetWorldPoint,
                                                snapToGrid = preferences.snapToGrid,
                                                snapToNodes = preferences.snapToNodes
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (isWideScreen) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .width(330.dp)
                                    .fillMaxHeight()
                            ) {
                                val sel = state.selectedComponent
                                val locked = sel != null && StructuralLayer.fromKey(sel.layer) in state.lockedLayers
                                PropertyInspectorPanel(
                                    selectedComponent = sel,
                                    displayUnit = unit,
                                    isLayerLocked = locked,
                                    onApplyProperties = { name, x, y, z, l, w, h, rot, mat, lyr ->
                                        plannerViewModel.updateSelectedComponentProperties(
                                            name, x, y, z, l, w, h, rot, mat, lyr
                                        )
                                    },
                                    onRotateBy = { plannerViewModel.rotateSelectedBy(it) },
                                    onDuplicate = { plannerViewModel.duplicateSelectedComponent() },
                                    onSaveToLibrary = { plannerViewModel.saveSelectedAsCustomProfile() },
                                    onDelete = { plannerViewModel.deleteSelectedComponent() }
                                )
                            }
                        }
                    }
                }

                // Bottom CAD Drafting Tool Dock (in CAD mode; Drag-and-Drop Tray is built right into ProjectCanvas)
                AnimatedVisibility(
                    visible = state.workspaceMode == WorkspaceMode.CAD,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        CadBottomToolDock(
                            activeTool = state.activeCadTool,
                            hasPinnedDimensions = state.pinnedDimensions.isNotEmpty(),
                            onSelectTool = { plannerViewModel.setActiveCadTool(it) },
                            onOpenExactInput = { plannerViewModel.toggleExactInputDialog(true) },
                            onClearPinnedDimensions = { plannerViewModel.clearPinnedDimensions() }
                        )
                    }
                }
            }
        }
    }

    // Preferred Move / Nudge Step Distance Dialog
    if (showMoveStepDialog) {
        var stepText by remember(preferences.preferredMoveStepMm, unit) {
            mutableStateOf(unit.formatMm(preferences.preferredMoveStepMm))
        }
        AlertDialog(
            onDismissRequest = { showMoveStepDialog = false },
            title = { Text(stringResource(R.string.cad_custom_step_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = stepText,
                        onValueChange = { stepText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = { Text(stringResource(R.string.cad_move_step_label, unitSymbol)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_preferred_move_step")
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Quick architectural presets: 3 in, 6 in, 1 ft, 2.5 ft, 5 ft
                        listOf(76.2, 152.4, 304.8, 762.0, 1524.0).forEach { presetMm ->
                            AssistChip(
                                onClick = { stepText = unit.formatMm(presetMm) },
                                label = { Text("${unit.formatMm(presetMm)} $unitSymbol") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedMm = unit.parseInputToMm(stepText)
                        if (parsedMm != null && parsedMm > 0.0) {
                            onSetPreferredMoveStepMm(parsedMm)
                            showMoveStepDialog = false
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_move_step")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showMoveStepDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Compact-screen Property Inspector ModalBottomSheet
    if (state.showInspectorSheet) {
        ModalBottomSheet(
            onDismissRequest = { plannerViewModel.toggleInspectorSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            val sel = state.selectedComponent
            val locked = sel != null && StructuralLayer.fromKey(sel.layer) in state.lockedLayers
            PropertyInspectorPanel(
                selectedComponent = sel,
                displayUnit = unit,
                isLayerLocked = locked,
                onApplyProperties = { name, x, y, z, l, w, h, rot, mat, lyr ->
                    plannerViewModel.updateSelectedComponentProperties(
                        name, x, y, z, l, w, h, rot, mat, lyr
                    )
                    plannerViewModel.toggleInspectorSheet(false)
                },
                onRotateBy = { plannerViewModel.rotateSelectedBy(it) },
                onDuplicate = { plannerViewModel.duplicateSelectedComponent() },
                onSaveToLibrary = { plannerViewModel.saveSelectedAsCustomProfile() },
                onDelete = { plannerViewModel.deleteSelectedComponent() }
            )
        }
    }

    // CAD Layers Sheet
    if (state.showLayersSheet) {
        ModalBottomSheet(
            onDismissRequest = { plannerViewModel.toggleLayersSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.layers_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                StructuralLayer.entries.forEach { lyr ->
                    val isHidden = lyr in state.hiddenLayers
                    val isLocked = lyr in state.lockedLayers
                    val countOnLayer = state.components.count { it.layer == lyr.key }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(lyr.labelRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.label_components_count, countOnLayer),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = { plannerViewModel.toggleLayerVisibility(lyr) }) {
                                    Icon(
                                        imageVector = if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = stringResource(
                                            if (isHidden) R.string.layer_hidden else R.string.layer_visible
                                        ),
                                        tint = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { plannerViewModel.toggleLayerLock(lyr) }) {
                                    Icon(
                                        imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = stringResource(
                                            if (isLocked) R.string.layer_locked else R.string.layer_unlocked
                                        ),
                                        tint = if (isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Project Version History Sheet (Phase 3)
    if (state.showVersionsSheet) {
        var snapshotLabel by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { plannerViewModel.toggleVersionsSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.versions_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = snapshotLabel,
                        onValueChange = { snapshotLabel = it },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.versions_label_hint)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_version_snapshot_label")
                    )
                    Button(
                        onClick = {
                            plannerViewModel.saveVersionSnapshot(snapshotLabel)
                            snapshotLabel = ""
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("btn_save_version_snapshot")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }

                if (state.versions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.versions_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(260.dp)
                    ) {
                        items(state.versions, key = { it.id }) { ver ->
                            val ts = remember(ver.createdAtMillis) {
                                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ver.createdAtMillis))
                            }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "v${ver.versionNumber} — ${ver.label}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = ts,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { plannerViewModel.restoreVersionSnapshot(ver) },
                                        modifier = Modifier.testTag("btn_restore_version_${ver.versionNumber}")
                                    ) {
                                        Text(stringResource(R.string.versions_restore))
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Exact Coordinate Input & Inner/Outer Gazebo Builder Dialog
    if (state.showExactInputDialog) {
        ExactPlacementDialog(
            venueLengthMm = project.venueLengthMm,
            venueWidthMm = project.venueWidthMm,
            availableHeightMm = project.availableHeightMm,
            displayUnit = unit,
            onDismiss = { plannerViewModel.toggleExactInputDialog(false) },
            onPlaceSingleComponent = { name, cat, x, y, z, l, w, h, rot, mat, lyr ->
                plannerViewModel.placeExactComponent(name, cat, x, y, z, l, w, h, rot, mat, lyr)
            },
            onPlaceRectFrame = { cx, cy, spanX, spanY, crossW, lyr, mat ->
                plannerViewModel.placeExactRectangularFrame(cx, cy, spanX, spanY, crossW, lyr, mat)
            },
            onPlaceGazeboAssembly = { cx, cy, outL, outW, inL, inW, pillarH, crossW, mat ->
                plannerViewModel.placeCompleteGazeboStructure(
                    centerXMm = cx,
                    centerYMm = cy,
                    outerLengthMm = outL,
                    outerWidthMm = outW,
                    innerLengthMm = inL,
                    innerWidthMm = inW,
                    pillarHeightMm = pillarH,
                    trussCrossSectionMm = crossW,
                    material = mat
                )
            }
        )
    }
}

@Composable
private fun SelectionAndPreferredMoveBar(
    state: PlannerUiState,
    displayUnit: MeasurementUnit,
    preferredStepMm: Double,
    onNudge: (Double, Double) -> Unit,
    onOpenStepDialog: () -> Unit,
    onOpenInspector: () -> Unit,
    onRotate90: () -> Unit,
    onDuplicate: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onGroup: () -> Unit,
    onUngroup: () -> Unit,
    onAlign: (AlignmentMode) -> Unit,
    onDelete: () -> Unit
) {
    val unitSymbol = stringResource(displayUnit.shortRes)
    val selectedList = state.selectedComponents
    val hasSelection = selectedList.isNotEmpty()
    val hasGroupedMember = selectedList.any { it.groupId != null }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hasSelection) {
                // Preferred-distance Nudge Controls (Exact step in ANY unit)
                AssistChip(
                    onClick = onOpenStepDialog,
                    label = {
                        Text(
                            text = "±${displayUnit.formatMm(preferredStepMm)} $unitSymbol",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier.testTag("btn_edit_move_step")
                )
                FilledTonalIconButton(
                    onClick = { onNudge(-preferredStepMm, 0.0) },
                    modifier = Modifier.size(38.dp).testTag("btn_nudge_left")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move Left")
                }
                FilledTonalIconButton(
                    onClick = { onNudge(0.0, -preferredStepMm) },
                    modifier = Modifier.size(38.dp).testTag("btn_nudge_up")
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up")
                }
                FilledTonalIconButton(
                    onClick = { onNudge(0.0, preferredStepMm) },
                    modifier = Modifier.size(38.dp).testTag("btn_nudge_down")
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down")
                }
                FilledTonalIconButton(
                    onClick = { onNudge(preferredStepMm, 0.0) },
                    modifier = Modifier.size(38.dp).testTag("btn_nudge_right")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move Right")
                }

                AssistChip(
                    onClick = onOpenInspector,
                    label = { Text(stringResource(R.string.cad_properties)) },
                    leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("btn_open_property_inspector")
                )

                FilledTonalIconButton(
                    onClick = onRotate90,
                    modifier = Modifier.size(38.dp).testTag("quick_btn_rotate_90")
                ) {
                    Icon(Icons.Default.RotateRight, contentDescription = stringResource(R.string.prop_rotate_90))
                }

                FilledTonalIconButton(
                    onClick = onDuplicate,
                    modifier = Modifier.size(38.dp).testTag("quick_btn_duplicate")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.prop_duplicate))
                }

                AssistChip(
                    onClick = onCopy,
                    label = { Text(stringResource(R.string.cad_copy)) },
                    modifier = Modifier.testTag("btn_cad_copy")
                )
            }

            if (state.clipboardCount > 0) {
                AssistChip(
                    onClick = onPaste,
                    label = { Text("${stringResource(R.string.cad_paste)} (${state.clipboardCount})") },
                    leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("btn_cad_paste")
                )
            }

            if (selectedList.size >= 2) {
                AssistChip(
                    onClick = onGroup,
                    label = { Text(stringResource(R.string.cad_group)) },
                    leadingIcon = { Icon(Icons.Default.GroupWork, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("btn_cad_group")
                )
                AssistChip(
                    onClick = { onAlign(AlignmentMode.LEFT) },
                    label = { Text(stringResource(R.string.cad_align_left)) },
                    modifier = Modifier.testTag("btn_align_left")
                )
                AssistChip(
                    onClick = { onAlign(AlignmentMode.CENTER_X) },
                    label = { Text(stringResource(R.string.cad_align_center_x)) },
                    modifier = Modifier.testTag("btn_align_center_x")
                )
                AssistChip(
                    onClick = { onAlign(AlignmentMode.RIGHT) },
                    label = { Text(stringResource(R.string.cad_align_right)) }
                )
                AssistChip(
                    onClick = { onAlign(AlignmentMode.TOP) },
                    label = { Text(stringResource(R.string.cad_align_top)) }
                )
                AssistChip(
                    onClick = { onAlign(AlignmentMode.MIDDLE_Y) },
                    label = { Text(stringResource(R.string.cad_align_center_y)) }
                )
                AssistChip(
                    onClick = { onAlign(AlignmentMode.BOTTOM) },
                    label = { Text(stringResource(R.string.cad_align_bottom)) }
                )
            }

            if (hasGroupedMember) {
                AssistChip(
                    onClick = onUngroup,
                    label = { Text(stringResource(R.string.cad_ungroup)) },
                    modifier = Modifier.testTag("btn_cad_ungroup")
                )
            }

            if (hasSelection) {
                FilledTonalIconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(38.dp).testTag("quick_btn_delete")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.prop_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlannerModeAndSnapStrip(
    state: PlannerUiState,
    preferences: UserPreferences,
    displayUnit: MeasurementUnit,
    onSwitchWorkspaceMode: (WorkspaceMode) -> Unit,
    onSwitchCanvasBounds: (CanvasBoundsMode) -> Unit,
    onToggleGridSnap: (Boolean) -> Unit,
    onToggleNodeSnap: (Boolean) -> Unit,
    onToggleShowGrid: (Boolean) -> Unit,
    onOpenMoveStepDialog: () -> Unit,
    onCycleGridSpacing: () -> Unit
) {
    val unitSymbol = stringResource(displayUnit.shortRes)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SingleChoiceSegmentedButtonRow {
            SegmentedButton(
                selected = state.workspaceMode == WorkspaceMode.CAD,
                onClick = { onSwitchWorkspaceMode(WorkspaceMode.CAD) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                modifier = Modifier.testTag("mode_switch_cad")
            ) {
                Text(stringResource(R.string.mode_cad))
            }
            SegmentedButton(
                selected = state.workspaceMode == WorkspaceMode.DRAG_AND_DROP,
                onClick = { onSwitchWorkspaceMode(WorkspaceMode.DRAG_AND_DROP) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                modifier = Modifier.testTag("mode_switch_drag_drop")
            ) {
                Text(stringResource(R.string.mode_drag_drop))
            }
            SegmentedButton(
                selected = state.workspaceMode == WorkspaceMode.VIEW_3D,
                onClick = { onSwitchWorkspaceMode(WorkspaceMode.VIEW_3D) },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                modifier = Modifier.testTag("mode_switch_3d")
            ) {
                Text(stringResource(R.string.mode_3d_view))
            }
        }

        if (state.workspaceMode != WorkspaceMode.VIEW_3D) {
            // Prominent Free Move vs Grid Snap toggle so trusses move freely at ANY preferred distance
            FilterChip(
                selected = !preferences.snapToGrid,
                onClick = { onToggleGridSnap(!preferences.snapToGrid) },
                label = {
                    Text(
                        if (!preferences.snapToGrid) {
                            stringResource(R.string.cad_free_move_active)
                        } else {
                            stringResource(R.string.cad_snap_grid)
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (!preferences.snapToGrid) Icons.Default.GridOff else Icons.Default.GridOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("chip_toggle_grid_snap")
            )

            FilterChip(
                selected = preferences.snapToNodes,
                onClick = { onToggleNodeSnap(!preferences.snapToNodes) },
                label = { Text(stringResource(R.string.cad_snap_node)) }
            )

            AssistChip(
                onClick = onOpenMoveStepDialog,
                label = {
                    Text("Step: ${displayUnit.formatMm(preferences.preferredMoveStepMm)} $unitSymbol")
                }
            )

            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE,
                    onClick = { onSwitchCanvasBounds(CanvasBoundsMode.FIXED_VENUE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("canvas_switch_fixed")
                ) {
                    Text(stringResource(R.string.canvas_fixed_venue))
                }
                SegmentedButton(
                    selected = state.canvasBoundsMode == CanvasBoundsMode.OPEN_CANVAS,
                    onClick = { onSwitchCanvasBounds(CanvasBoundsMode.OPEN_CANVAS) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("canvas_switch_open")
                ) {
                    Text(stringResource(R.string.canvas_open_workspace))
                }
            }

            AssistChip(
                onClick = onCycleGridSpacing,
                label = { Text("Grid: ${displayUnit.formatMm(state.gridSpacingMm)} $unitSymbol") }
            )

            FilterChip(
                selected = preferences.showGrid,
                onClick = { onToggleShowGrid(!preferences.showGrid) },
                label = { Text(stringResource(R.string.cad_grid_visible)) }
            )
        }
    }
}

@Composable
private fun CadBottomToolDock(
    activeTool: CadTool,
    hasPinnedDimensions: Boolean,
    onSelectTool: (CadTool) -> Unit,
    onOpenExactInput: () -> Unit,
    onClearPinnedDimensions: () -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = activeTool == CadTool.SELECT_MOVE,
                onClick = { onSelectTool(CadTool.SELECT_MOVE) },
                label = { Text(stringResource(R.string.tool_select)) },
                leadingIcon = { Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_select")
            )
            FilterChip(
                selected = activeTool == CadTool.MULTI_SELECT,
                onClick = { onSelectTool(CadTool.MULTI_SELECT) },
                label = { Text(stringResource(R.string.tool_multi_select)) },
                leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_multi_select")
            )
            FilterChip(
                selected = activeTool == CadTool.DRAW_TRUSS_LINE,
                onClick = { onSelectTool(CadTool.DRAW_TRUSS_LINE) },
                label = { Text(stringResource(R.string.tool_draw_truss)) },
                leadingIcon = { Icon(Icons.Default.Timeline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_draw_truss")
            )
            FilterChip(
                selected = activeTool == CadTool.DRAW_RECT_FRAME,
                onClick = { onSelectTool(CadTool.DRAW_RECT_FRAME) },
                label = { Text(stringResource(R.string.tool_draw_rect)) },
                leadingIcon = { Icon(Icons.Default.CropSquare, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_draw_rect")
            )
            FilterChip(
                selected = activeTool == CadTool.DRAW_CIRCLE,
                onClick = { onSelectTool(CadTool.DRAW_CIRCLE) },
                label = { Text(stringResource(R.string.tool_draw_circle)) },
                leadingIcon = { Icon(Icons.Default.RadioButtonUnchecked, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_draw_circle")
            )
            FilterChip(
                selected = activeTool == CadTool.PIN_DIMENSION,
                onClick = { onSelectTool(CadTool.PIN_DIMENSION) },
                label = { Text(stringResource(R.string.tool_dimension_pin)) },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_pin_dimension")
            )
            FilterChip(
                selected = activeTool == CadTool.MEASURE,
                onClick = { onSelectTool(CadTool.MEASURE) },
                label = { Text(stringResource(R.string.tool_measure)) },
                leadingIcon = { Icon(Icons.Default.Straighten, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_measure")
            )
            FilterChip(
                selected = activeTool == CadTool.PAN_VIEW,
                onClick = { onSelectTool(CadTool.PAN_VIEW) },
                label = { Text(stringResource(R.string.tool_pan)) },
                leadingIcon = { Icon(Icons.Default.PanTool, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_pan")
            )
            AssistChip(
                onClick = onOpenExactInput,
                label = { Text(stringResource(R.string.tool_exact_input)) },
                leadingIcon = { Icon(Icons.Default.PinDrop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("cad_tool_exact_input")
            )
            if (hasPinnedDimensions) {
                AssistChip(
                    onClick = onClearPinnedDimensions,
                    label = { Text(stringResource(R.string.cad_clear_dims)) },
                    modifier = Modifier.testTag("cad_btn_clear_dims")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectPickerFallback(
    allProjects: List<ProjectWithComponents>,
    displayUnit: MeasurementUnit,
    onBack: () -> Unit,
    onCreateNewProject: () -> Unit,
    onSelectProjectId: (String) -> Unit
) {
    val unitSymbol = stringResource(displayUnit.shortRes)
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_structural_planner), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.cad_no_project_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.cad_no_project_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onCreateNewProject,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("planner_fallback_create_project")
            ) {
                Icon(Icons.Default.AddCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.nav_create_project))
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(allProjects, key = { it.project.id }) { item ->
                    Card(
                        onClick = { onSelectProjectId(item.project.id) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.project.eventName, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${displayUnit.formatMm(item.project.venueLengthMm)} × ${displayUnit.formatMm(item.project.venueWidthMm)} $unitSymbol",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(Icons.Default.Architecture, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
