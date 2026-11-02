package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cad.CadGeometryEngine
import com.example.cad.ViewportState
import com.example.data.local.ProjectEntity
import com.example.data.local.StructuralComponentEntity
import com.example.data.repository.EventStructRepository
import com.example.model.CadTool
import com.example.model.ComponentCategory
import com.example.model.ComponentPreset
import com.example.model.MeasurementUnit
import com.example.model.SnapResult
import com.example.model.WorkspaceMode
import com.example.model.WorldPoint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.PlannerUiState
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Interactive 2D Coordinate System & Drag-and-Drop Structural Canvas (`ProjectCanvas`).
 *
 * Combines:
 * - Scaled X/Y 2D coordinate system rulers, `(0, 0)` datum origin, and dynamic technical grid
 * - Smooth pan, pinch-zoom, free preferred-distance movement, and optional Grid / Node snapping
 * - Instant drag-and-drop of truss segments, stage platforms, pillars, roof spans, and decor
 *   onto the 2D coordinate grid with real-time to-scale blueprint ghosting & X/Y ruler hairlines
 */
@Composable
fun ProjectCanvas(
    state: PlannerUiState,
    project: ProjectEntity,
    presets: List<ComponentPreset>,
    displayUnit: MeasurementUnit,
    showGrid: Boolean,
    snapToGrid: Boolean,
    snapToNodes: Boolean,
    onCanvasReadyOrFit: (widthPx: Float, heightPx: Float, forceFit: Boolean) -> Unit,
    onPanAndZoom: (panDelta: Offset, zoomFactor: Float, centroid: Offset, w: Float, h: Float) -> Unit,
    onZoomStep: (factor: Float, w: Float, h: Float) -> Unit,
    onSelectComponent: (id: String?, toggleMulti: Boolean) -> Unit,
    onMoveSelectedTo: (WorldPoint, Double) -> Unit,
    onRotateSelectedToward: (WorldPoint) -> Unit,
    onEndTransformGesture: () -> Unit,
    onStartCadDraft: (WorldPoint, Double) -> Unit,
    onUpdateCadDraft: (WorldPoint, Double) -> Unit,
    onCommitCadDraft: () -> Unit,
    onDropPresetOnGrid: (preset: ComponentPreset, targetWorldPoint: WorldPoint?) -> Unit,
    modifier: Modifier = Modifier
) {
    val unitSymbol = stringResource(displayUnit.shortRes)
    val coroutineScope = rememberCoroutineScope()

    var rootBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var canvasAreaBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    var draggingPreset by remember { mutableStateOf<ComponentPreset?>(null) }
    var dragFingerRootPos by remember { mutableStateOf(Offset.Zero) }
    var quickTrayOpenInCad by remember { mutableStateOf(true) }

    var lastDroppedWorldPoint by remember { mutableStateOf<WorldPoint?>(null) }
    val dropPulseAnim = remember { Animatable(0f) }

    // Compute live world coordinates & node/grid snap preview while dragging a component over the grid
    val liveDropSnap: SnapResult? = remember(
        draggingPreset,
        dragFingerRootPos,
        canvasAreaBoundsInRoot,
        state.viewport,
        state.gridSpacingMm,
        state.visibleComponents,
        snapToGrid,
        snapToNodes
    ) {
        val activePreset = draggingPreset ?: return@remember null
        if (!canvasAreaBoundsInRoot.contains(dragFingerRootPos)) return@remember null

        val localOffset = Offset(
            x = dragFingerRootPos.x - canvasAreaBoundsInRoot.left,
            y = dragFingerRootPos.y - canvasAreaBoundsInRoot.top
        )
        val rawWorld = state.viewport.screenToWorld(localOffset)
        val tempEntity = StructuralComponentEntity(
            id = "drop_probe",
            projectId = project.id,
            profileId = activePreset.id,
            name = activePreset.name,
            category = activePreset.category.key,
            xMm = rawWorld.xMm,
            yMm = rawWorld.yMm,
            zElevationMm = activePreset.defaultElevationZMm,
            lengthMm = activePreset.lengthMm,
            widthMm = activePreset.widthMm,
            heightMm = activePreset.heightMm,
            rotationDeg = 0.0,
            materialGrade = activePreset.defaultMaterial.key,
            layer = activePreset.defaultLayer.key
        )
        val nodeSnapRadiusMm = (18f / state.viewport.scalePxPerMm).toDouble().coerceIn(60.0, 400.0)
        CadGeometryEngine.snapDraggedComponentCenter(
            proposedCenter = rawWorld,
            movingComponent = tempEntity,
            gridSpacingMm = state.gridSpacingMm,
            snapToGrid = snapToGrid,
            snapToNodes = snapToNodes,
            otherComponents = state.visibleComponents,
            nodeSnapRadiusMm = nodeSnapRadiusMm
        )
    }

    val isTrayVisible = state.workspaceMode == WorkspaceMode.DRAG_AND_DROP || quickTrayOpenInCad

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootBoundsInRoot = coords.boundsInRoot()
            }
            .testTag("project_canvas")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Interactive 2D Coordinate Grid & CAD Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        canvasAreaBoundsInRoot = coords.boundsInRoot()
                    }
            ) {
                CadCanvasView(
                    state = state,
                    project = project,
                    displayUnit = displayUnit,
                    showGrid = showGrid,
                    snapToGrid = snapToGrid,
                    snapToNodes = snapToNodes,
                    onCanvasReadyOrFit = onCanvasReadyOrFit,
                    onPanAndZoom = onPanAndZoom,
                    onZoomStep = onZoomStep,
                    onSelectComponent = onSelectComponent,
                    onMoveSelectedTo = onMoveSelectedTo,
                    onRotateSelectedToward = onRotateSelectedToward,
                    onEndTransformGesture = onEndTransformGesture,
                    onStartCadDraft = onStartCadDraft,
                    onUpdateCadDraft = onUpdateCadDraft,
                    onCommitCadDraft = onCommitCadDraft,
                    dropPreviewPreset = draggingPreset,
                    dropPreviewWorldPoint = liveDropSnap?.point,
                    dropPreviewSnap = liveDropSnap,
                    lastDroppedWorldPoint = lastDroppedWorldPoint,
                    dropPulseProgress = dropPulseAnim.value
                )

                // Quick toggle in Top-End (below X-Axis ruler) to open/hide Truss & Stage Drag-Drop Tray in CAD mode
                if (state.workspaceMode == WorkspaceMode.CAD) {
                    AssistChip(
                        onClick = { quickTrayOpenInCad = !quickTrayOpenInCad },
                        label = {
                            Text(
                                text = stringResource(
                                    if (quickTrayOpenInCad) R.string.canvas_quick_tray_hide
                                    else R.string.canvas_quick_tray_show
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (quickTrayOpenInCad) Icons.Default.ExpandLess else Icons.Default.ViewModule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 26.dp, end = 12.dp)
                            .testTag("btn_toggle_project_canvas_tray")
                    )
                }
            }

            // 2. Integrated Drag-and-Drop Truss & Stage Component Tray
            AnimatedVisibility(
                visible = isTrayVisible,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                ProjectCanvasComponentTray(
                    presets = presets,
                    displayUnit = displayUnit,
                    applyNavBarPadding = state.workspaceMode == WorkspaceMode.DRAG_AND_DROP,
                    onTapPlacePreset = { preset ->
                        onDropPresetOnGrid(preset, null)
                    },
                    onStartDragPreset = { preset, fingerRoot ->
                        draggingPreset = preset
                        dragFingerRootPos = fingerRoot
                    },
                    onUpdateDragPreset = { fingerRoot ->
                        dragFingerRootPos = fingerRoot
                    },
                    onFinishDragPreset = {
                        val dropped = draggingPreset
                        if (dropped != null && canvasAreaBoundsInRoot.contains(dragFingerRootPos)) {
                            val localCanvasOffset = Offset(
                                x = dragFingerRootPos.x - canvasAreaBoundsInRoot.left,
                                y = dragFingerRootPos.y - canvasAreaBoundsInRoot.top
                            )
                            val worldTarget = state.viewport.screenToWorld(localCanvasOffset)
                            val finalCoord = liveDropSnap?.point ?: worldTarget
                            onDropPresetOnGrid(dropped, worldTarget)
                            lastDroppedWorldPoint = finalCoord
                            coroutineScope.launch {
                                dropPulseAnim.snapTo(0f)
                                dropPulseAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                                )
                                dropPulseAnim.snapTo(0f)
                            }
                        }
                        draggingPreset = null
                    },
                    onCancelDragPreset = {
                        draggingPreset = null
                    }
                )
            }
        }

        // 3. Floating Tactile Drag Badge Following the User's Finger
        draggingPreset?.let { preset ->
            val localFingerX = dragFingerRootPos.x - rootBoundsInRoot.left
            val localFingerY = dragFingerRootPos.y - rootBoundsInRoot.top
            val coordBadge = liveDropSnap?.point?.let { pt ->
                stringResource(
                    R.string.canvas_drop_at_coords,
                    displayUnit.formatMm(pt.xMm),
                    displayUnit.formatMm(pt.yMm),
                    unitSymbol
                )
            } ?: "${preset.name} (${displayUnit.formatMm(preset.lengthMm)} $unitSymbol)"

            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.extraSmall,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onPrimary),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (localFingerX - 88f).roundToInt(),
                            y = (localFingerY - 64f).roundToInt()
                        )
                    }
                    .testTag("project_canvas_drag_ghost")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = coordBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

/**
 * Self-contained stateful `ProjectCanvas` overload for standalone usage and Compose UI testing.
 * Provides a complete interactive 2D coordinate system with grid, rulers, pan/zoom, object dragging,
 * rotation, and drag-and-drop placement of truss segments and stage components.
 */
@Composable
fun ProjectCanvas(
    modifier: Modifier = Modifier,
    projectId: String = "standalone_project",
    venueLengthMm: Double = 18288.0,
    venueWidthMm: Double = 12192.0,
    availableHeightMm: Double = 5486.4,
    initialComponents: List<StructuralComponentEntity> = emptyList(),
    presets: List<ComponentPreset> = EventStructRepository.standardPresets,
    displayUnit: MeasurementUnit = MeasurementUnit.FEET,
    showGrid: Boolean = true,
    initialGridSpacingMm: Double = 762.0,
    initialSnapToGrid: Boolean = false,
    initialSnapToNodes: Boolean = true,
    onComponentsChanged: (List<StructuralComponentEntity>) -> Unit = {}
) {
    val syntheticProject = remember(projectId, venueLengthMm, venueWidthMm, availableHeightMm, initialGridSpacingMm) {
        ProjectEntity(
            id = projectId,
            eventName = "Interactive 2D Layout",
            clientName = "",
            eventTypeKey = "STAGE_RIGGING",
            venueName = "Main Venue",
            venueLocation = "",
            eventDate = "",
            venueLengthMm = venueLengthMm,
            venueWidthMm = venueWidthMm,
            availableHeightMm = availableHeightMm,
            isOutdoor = true,
            notes = "",
            gridSpacingMm = initialGridSpacingMm
        )
    }

    var uiState by remember(projectId) {
        mutableStateOf(
            PlannerUiState(
                project = syntheticProject,
                components = initialComponents,
                workspaceMode = WorkspaceMode.DRAG_AND_DROP,
                activeCadTool = CadTool.SELECT_MOVE,
                gridSpacingMm = initialGridSpacingMm
            )
        )
    }

    LaunchedEffect(venueLengthMm, venueWidthMm, availableHeightMm, initialGridSpacingMm) {
        uiState = uiState.copy(project = syntheticProject, gridSpacingMm = initialGridSpacingMm)
    }

    fun updateComponents(updated: List<StructuralComponentEntity>, selectedIds: Set<String> = uiState.selectedComponentIds) {
        uiState = uiState.copy(components = updated, selectedComponentIds = selectedIds)
        onComponentsChanged(updated)
    }

    ProjectCanvas(
        state = uiState,
        project = syntheticProject,
        presets = presets,
        displayUnit = displayUnit,
        showGrid = showGrid,
        snapToGrid = initialSnapToGrid,
        snapToNodes = initialSnapToNodes,
        onCanvasReadyOrFit = { w, h, force ->
            if (!uiState.viewportInitialized || force) {
                uiState = uiState.copy(
                    viewport = ViewportState.fitVenue(w, h, venueLengthMm, venueWidthMm),
                    viewportInitialized = true
                )
            }
        },
        onPanAndZoom = { panDelta, zoomFactor, centroid, w, h ->
            val currentVp = uiState.viewport
            val newScale = (currentVp.scalePxPerMm * zoomFactor)
                .coerceIn(ViewportState.MIN_SCALE, ViewportState.MAX_SCALE)
            val effectiveZoom = newScale / currentVp.scalePxPerMm
            val focus = if (centroid == Offset.Zero) Offset(w / 2f, h / 2f) else centroid
            val newPan = Offset(
                x = focus.x - (focus.x - currentVp.panOffsetPx.x) * effectiveZoom + panDelta.x,
                y = focus.y - (focus.y - currentVp.panOffsetPx.y) * effectiveZoom + panDelta.y
            )
            uiState = uiState.copy(viewport = ViewportState(newScale, newPan))
        },
        onZoomStep = { factor, w, h ->
            val currentVp = uiState.viewport
            val newScale = (currentVp.scalePxPerMm * factor)
                .coerceIn(ViewportState.MIN_SCALE, ViewportState.MAX_SCALE)
            val effectiveZoom = newScale / currentVp.scalePxPerMm
            val center = Offset(w / 2f, h / 2f)
            val newPan = Offset(
                x = center.x - (center.x - currentVp.panOffsetPx.x) * effectiveZoom,
                y = center.y - (center.y - currentVp.panOffsetPx.y) * effectiveZoom
            )
            uiState = uiState.copy(viewport = ViewportState(newScale, newPan))
        },
        onSelectComponent = { id, toggleMulti ->
            val newSet = when {
                id == null -> emptySet()
                toggleMulti -> if (id in uiState.selectedComponentIds) uiState.selectedComponentIds - id else uiState.selectedComponentIds + id
                else -> setOf(id)
            }
            uiState = uiState.copy(selectedComponentIds = newSet)
        },
        onMoveSelectedTo = { rawTargetCenterMm, snapRadiusMm ->
            val anchor = uiState.selectedComponent ?: return@ProjectCanvas
            val others = uiState.visibleComponents.filterNot { it.id in uiState.selectedComponentIds }
            val snapped = CadGeometryEngine.snapDraggedComponentCenter(
                proposedCenter = rawTargetCenterMm,
                movingComponent = anchor,
                gridSpacingMm = uiState.gridSpacingMm,
                snapToGrid = initialSnapToGrid,
                snapToNodes = initialSnapToNodes,
                otherComponents = others,
                nodeSnapRadiusMm = snapRadiusMm
            )
            val dx = snapped.point.xMm - anchor.xMm
            val dy = snapped.point.yMm - anchor.yMm
            val moved = uiState.components.map { comp ->
                if (comp.id in uiState.selectedComponentIds) {
                    comp.copy(xMm = comp.xMm + dx, yMm = comp.yMm + dy)
                } else {
                    comp
                }
            }
            updateComponents(moved)
        },
        onRotateSelectedToward = { worldCursor ->
            val sel = uiState.selectedComponent ?: return@ProjectCanvas
            val angleDeg = CadGeometryEngine.normalizeAngleDeg(
                Math.toDegrees(atan2(worldCursor.yMm - sel.yMm, worldCursor.xMm - sel.xMm)) + 90.0
            )
            val rotated = uiState.components.map { comp ->
                if (comp.id == sel.id) comp.copy(rotationDeg = angleDeg) else comp
            }
            updateComponents(rotated)
        },
        onEndTransformGesture = {
            uiState = uiState.copy(activeSnapIndicator = null)
        },
        onStartCadDraft = { _, _ -> },
        onUpdateCadDraft = { _, _ -> },
        onCommitCadDraft = {},
        onDropPresetOnGrid = { preset, targetWorldPoint ->
            val baseWorld = targetWorldPoint ?: WorldPoint(venueLengthMm / 2.0, venueWidthMm / 2.0)
            val draftComp = StructuralComponentEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                profileId = preset.id,
                name = preset.name,
                category = preset.category.key,
                xMm = baseWorld.xMm,
                yMm = baseWorld.yMm,
                zElevationMm = preset.defaultElevationZMm,
                lengthMm = preset.lengthMm,
                widthMm = preset.widthMm,
                heightMm = preset.heightMm,
                rotationDeg = 0.0,
                materialGrade = preset.defaultMaterial.key,
                layer = preset.defaultLayer.key
            )
            val nodeSnapRadiusMm = (18f / uiState.viewport.scalePxPerMm).toDouble().coerceIn(60.0, 400.0)
            val snapped = CadGeometryEngine.snapDraggedComponentCenter(
                proposedCenter = baseWorld,
                movingComponent = draftComp,
                gridSpacingMm = uiState.gridSpacingMm,
                snapToGrid = initialSnapToGrid,
                snapToNodes = initialSnapToNodes,
                otherComponents = uiState.visibleComponents,
                nodeSnapRadiusMm = nodeSnapRadiusMm
            )
            val placed = draftComp.copy(xMm = snapped.point.xMm, yMm = snapped.point.yMm)
            updateComponents(uiState.components + placed, selectedIds = setOf(placed.id))
        },
        modifier = modifier
    )
}

@Composable
private fun ProjectCanvasComponentTray(
    presets: List<ComponentPreset>,
    displayUnit: MeasurementUnit,
    applyNavBarPadding: Boolean,
    onTapPlacePreset: (ComponentPreset) -> Unit,
    onStartDragPreset: (ComponentPreset, Offset) -> Unit,
    onUpdateDragPreset: (Offset) -> Unit,
    onFinishDragPreset: () -> Unit,
    onCancelDragPreset: () -> Unit
) {
    val unitSymbol = stringResource(displayUnit.shortRes)
    var selectedFilter by remember { mutableIntStateOf(0) }

    val filteredPresets = remember(presets, selectedFilter) {
        when (selectedFilter) {
            1 -> presets.filter {
                it.category == ComponentCategory.SQUARE_BOX_TRUSS ||
                    it.category == ComponentCategory.CIRCULAR_TRUSS ||
                    it.category == ComponentCategory.CORNER_JUNCTION ||
                    it.category == ComponentCategory.BEAM
            }
            2 -> presets.filter {
                it.category == ComponentCategory.STAGE_PLATFORM ||
                    it.category == ComponentCategory.ROOF_FRAME ||
                    it.category == ComponentCategory.ENTRY_GATE
            }
            3 -> presets.filter {
                it.category == ComponentCategory.PILLAR || !it.category.isStructural
            }
            else -> presets
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (applyNavBarPadding) Modifier.navigationBarsPadding() else Modifier)
            .testTag("project_canvas_component_tray")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == 0,
                    onClick = { selectedFilter = 0 },
                    label = { Text(stringResource(R.string.canvas_filter_all)) },
                    modifier = Modifier.testTag("tray_filter_all")
                )
                FilterChip(
                    selected = selectedFilter == 1,
                    onClick = { selectedFilter = 1 },
                    label = { Text(stringResource(R.string.canvas_filter_trusses)) },
                    modifier = Modifier.testTag("tray_filter_trusses")
                )
                FilterChip(
                    selected = selectedFilter == 2,
                    onClick = { selectedFilter = 2 },
                    label = { Text(stringResource(R.string.canvas_filter_stages)) },
                    modifier = Modifier.testTag("tray_filter_stages")
                )
                FilterChip(
                    selected = selectedFilter == 3,
                    onClick = { selectedFilter = 3 },
                    label = { Text(stringResource(R.string.canvas_filter_pillars_decor)) },
                    modifier = Modifier.testTag("tray_filter_pillars")
                )
                Text(
                    text = stringResource(R.string.canvas_drag_up_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("project_canvas_palette_row")
            ) {
                items(filteredPresets, key = { it.id }) { preset ->
                    DraggableComponentCard(
                        preset = preset,
                        displayUnit = displayUnit,
                        unitSymbol = unitSymbol,
                        onTapPlace = { onTapPlacePreset(preset) },
                        onStartDrag = { rootPos -> onStartDragPreset(preset, rootPos) },
                        onUpdateDrag = onUpdateDragPreset,
                        onFinishDrag = onFinishDragPreset,
                        onCancelDrag = onCancelDragPreset
                    )
                }
            }
        }
    }
}

@Composable
private fun DraggableComponentCard(
    preset: ComponentPreset,
    displayUnit: MeasurementUnit,
    unitSymbol: String,
    onTapPlace: () -> Unit,
    onStartDrag: (Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onFinishDrag: () -> Unit,
    onCancelDrag: () -> Unit
) {
    val touchSlop = LocalViewConfiguration.current.touchSlop
    var cardRootTopLeft by remember { mutableStateOf(Offset.Zero) }
    val currentCardRoot by rememberUpdatedState(cardRootTopLeft)
    val currentOnTap by rememberUpdatedState(onTapPlace)
    val currentOnStartDrag by rememberUpdatedState(onStartDrag)
    val currentOnUpdateDrag by rememberUpdatedState(onUpdateDrag)
    val currentOnFinishDrag by rememberUpdatedState(onFinishDrag)
    val currentOnCancelDrag by rememberUpdatedState(onCancelDrag)

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .width(184.dp)
            .onGloballyPositioned { coords ->
                cardRootTopLeft = coords.boundsInRoot().topLeft
            }
            .pointerInput(preset.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startLocal = down.position
                    var isDraggingToCanvas = false
                    var latestLocal = startLocal

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (isDraggingToCanvas) {
                                change.consume()
                                currentOnFinishDrag()
                            } else {
                                val dist = hypot(change.position.x - startLocal.x, change.position.y - startLocal.y)
                                if (dist <= touchSlop * 1.4f) {
                                    change.consume()
                                    currentOnTap()
                                }
                            }
                            break
                        }

                        latestLocal = change.position
                        val dx = latestLocal.x - startLocal.x
                        val dy = latestLocal.y - startLocal.y

                        if (!isDraggingToCanvas) {
                            val moved = hypot(dx, dy)
                            if (moved > touchSlop * 0.75f) {
                                // Horizontal gesture scrolls the LazyRow; upward/vertical gesture lifts item onto grid
                                if (abs(dx) > abs(dy) * 1.25f && dy > -10f) {
                                    break
                                } else {
                                    isDraggingToCanvas = true
                                    change.consume()
                                    currentOnStartDrag(currentCardRoot + latestLocal)
                                }
                            }
                        } else {
                            change.consume()
                            currentOnUpdateDrag(currentCardRoot + latestLocal)
                        }
                    }

                    if (isDraggingToCanvas && currentEvent.changes.any { it.pressed }) {
                        currentOnCancelDrag()
                    }
                }
            }
            .testTag("palette_item_${preset.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniComponentSchematic(
                    category = preset.category,
                    modifier = Modifier.size(width = 44.dp, height = 20.dp)
                )
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.action_save),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = preset.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${displayUnit.formatMm(preset.lengthMm)} × ${displayUnit.formatMm(preset.widthMm)} $unitSymbol",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(preset.category.labelRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniComponentSchematic(
    category: ComponentCategory,
    modifier: Modifier = Modifier
) {
    val ink = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (category) {
            ComponentCategory.SQUARE_BOX_TRUSS,
            ComponentCategory.BEAM,
            ComponentCategory.ROOF_FRAME,
            ComponentCategory.ENTRY_GATE -> {
                val top = h * 0.2f
                val bot = h * 0.8f
                val rectH = bot - top
                drawRect(color = ink, topLeft = Offset(1f, top), size = Size(w - 2f, rectH), style = Stroke(1.4f))
                val bays = 4
                val step = (w - 2f) / bays
                for (i in 0 until bays) {
                    val x0 = 1f + i * step
                    val x1 = x0 + step
                    val y0 = if (i % 2 == 0) top else bot
                    val y1 = if (i % 2 == 0) bot else top
                    drawLine(ink, Offset(x0, y0), Offset(x1, y1), strokeWidth = 1.1f)
                }
            }

            ComponentCategory.STAGE_PLATFORM -> {
                drawRect(color = ink.copy(alpha = 0.14f), topLeft = Offset(2f, 2f), size = Size(w - 4f, h - 4f))
                drawRect(color = ink, topLeft = Offset(2f, 2f), size = Size(w - 4f, h - 4f), style = Stroke(1.5f))
                drawLine(ink.copy(alpha = 0.5f), Offset(2f, h / 2f), Offset(w - 2f, h / 2f), strokeWidth = 1f)
                drawLine(ink.copy(alpha = 0.5f), Offset(w / 2f, 2f), Offset(w / 2f, h - 2f), strokeWidth = 1f)
            }

            ComponentCategory.PILLAR,
            ComponentCategory.CORNER_JUNCTION -> {
                val side = h - 2f
                val left = (w - side) / 2f
                drawRect(color = ink, topLeft = Offset(left, 1f), size = Size(side, side), style = Stroke(1.5f))
                drawLine(ink, Offset(left, 1f), Offset(left + side, 1f + side), strokeWidth = 1.2f)
                drawLine(ink, Offset(left, 1f + side), Offset(left + side, 1f), strokeWidth = 1.2f)
            }

            ComponentCategory.CIRCULAR_TRUSS,
            ComponentCategory.CHANDELIER,
            ComponentCategory.FURNITURE -> {
                val r = (h / 2f) - 1.5f
                drawCircle(color = ink, radius = r, center = Offset(w / 2f, h / 2f), style = Stroke(1.5f))
                drawCircle(color = ink, radius = r * 0.55f, center = Offset(w / 2f, h / 2f), style = Stroke(1f))
            }

            else -> {
                drawRect(color = ink, topLeft = Offset(2f, h * 0.28f), size = Size(w - 4f, h * 0.44f), style = Stroke(1.3f))
            }
        }
    }
}
