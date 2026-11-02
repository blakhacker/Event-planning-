package com.example.viewmodel

import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cad.CadGeometryEngine
import com.example.cad.UndoRedoManager
import com.example.cad.ViewportState
import com.example.data.local.CustomProfileEntity
import com.example.data.local.DimensionAnnotationEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.StructuralComponentEntity
import com.example.data.repository.EventStructRepository
import com.example.model.AlignmentMode
import com.example.model.CadTool
import com.example.model.CanvasBoundsMode
import com.example.model.ComponentCategory
import com.example.model.ComponentPreset
import com.example.model.MaterialGrade
import com.example.model.MeasurementReadout
import com.example.model.SnapResult
import com.example.model.SnapType
import com.example.model.StructuralLayer
import com.example.model.WorkspaceMode
import com.example.model.WorldPoint
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlannerUiState(
    val project: ProjectEntity? = null,
    val components: List<StructuralComponentEntity> = emptyList(),
    val pinnedDimensions: List<DimensionAnnotationEntity> = emptyList(),
    val versions: List<ProjectVersionEntity> = emptyList(),
    val selectedComponentIds: Set<String> = emptySet(),
    val clipboardCount: Int = 0,
    val workspaceMode: WorkspaceMode = WorkspaceMode.CAD,
    val canvasBoundsMode: CanvasBoundsMode = CanvasBoundsMode.FIXED_VENUE,
    val activeCadTool: CadTool = CadTool.SELECT_MOVE,
    val viewport: ViewportState = ViewportState(),
    val viewportInitialized: Boolean = false,
    val gridSpacingMm: Double = 762.0, // 2.5 ft reference grid
    val activePresetForCadDraw: ComponentPreset = EventStructRepository.standardPresets.first(),
    val hiddenLayers: Set<StructuralLayer> = emptySet(),
    val lockedLayers: Set<StructuralLayer> = emptySet(),
    val draftStartMm: WorldPoint? = null,
    val draftCurrentMm: WorldPoint? = null,
    val activeSnapIndicator: SnapResult? = null,
    val activeMeasurement: MeasurementReadout? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val lastSavedTimestampMillis: Long? = null,
    val showInspectorSheet: Boolean = false,
    val showLayersSheet: Boolean = false,
    val showExactInputDialog: Boolean = false,
    val showVersionsSheet: Boolean = false
) {
    val selectedComponentId: String?
        get() = selectedComponentIds.firstOrNull()

    val selectedComponent: StructuralComponentEntity?
        get() = selectedComponentId?.let { id -> components.firstOrNull { it.id == id } }

    val selectedComponents: List<StructuralComponentEntity>
        get() = components.filter { it.id in selectedComponentIds }

    val visibleComponents: List<StructuralComponentEntity>
        get() = components.filter { StructuralLayer.fromKey(it.layer) !in hiddenLayers }
}

class PlannerViewModel(
    private val repository: EventStructRepository
) : ViewModel() {

    private val undoRedoManager = UndoRedoManager<List<StructuralComponentEntity>>(maxHistory = 60)
    private val _uiState = MutableStateFlow(PlannerUiState())
    val uiState: StateFlow<PlannerUiState> = _uiState.asStateFlow()

    private var activeProjectJob: Job? = null
    private var auxStreamsJob: Job? = null
    private var transformSnapshotRecorded = false
    private var clipboardComponents: List<StructuralComponentEntity> = emptyList()

    fun loadProject(projectId: String?, initialMode: WorkspaceMode = WorkspaceMode.CAD) {
        if (projectId == null) {
            activeProjectJob?.cancel()
            auxStreamsJob?.cancel()
            undoRedoManager.clear()
            _uiState.value = PlannerUiState()
            return
        }
        if (_uiState.value.project?.id == projectId) {
            if (_uiState.value.workspaceMode != initialMode) {
                setWorkspaceMode(initialMode)
            }
            return
        }

        activeProjectJob?.cancel()
        auxStreamsJob?.cancel()
        undoRedoManager.clear()
        transformSnapshotRecorded = false

        activeProjectJob = viewModelScope.launch {
            val loadedProject = repository.getProject(projectId) ?: return@launch
            val loadedComponents = repository.getComponents(projectId)
            val loadedDims = repository.getDimensions(projectId)

            val hiddenSet = loadedProject.hiddenLayersCsv
                .split(",")
                .filter { it.isNotBlank() }
                .map { StructuralLayer.fromKey(it) }
                .toSet()

            val lockedSet = loadedProject.lockedLayersCsv
                .split(",")
                .filter { it.isNotBlank() }
                .map { StructuralLayer.fromKey(it) }
                .toSet()

            _uiState.value = PlannerUiState(
                project = loadedProject,
                components = loadedComponents,
                pinnedDimensions = loadedDims,
                selectedComponentIds = emptySet(),
                clipboardCount = clipboardComponents.size,
                workspaceMode = initialMode,
                canvasBoundsMode = CanvasBoundsMode.fromKey(loadedProject.canvasModeKey),
                activeCadTool = CadTool.SELECT_MOVE,
                viewport = ViewportState(),
                viewportInitialized = false,
                gridSpacingMm = loadedProject.gridSpacingMm,
                hiddenLayers = hiddenSet,
                lockedLayers = lockedSet,
                canUndo = false,
                canRedo = false,
                lastSavedTimestampMillis = loadedProject.updatedAtMillis
            )

            auxStreamsJob = viewModelScope.launch {
                combine(
                    repository.observeDimensions(projectId),
                    repository.observeVersions(projectId)
                ) { dims, vers -> dims to vers }
                    .collectLatest { (dims, vers) ->
                        _uiState.update { it.copy(pinnedDimensions = dims, versions = vers) }
                    }
            }
        }
    }

    /**
     * Seamlessly switches between 2D CAD, Drag-and-Drop Library, and 3D Studio View
     * over the exact same millimetre-accurate structural model.
     */
    fun setWorkspaceMode(mode: WorkspaceMode) {
        _uiState.update { state ->
            state.copy(
                workspaceMode = mode,
                activeCadTool = if (mode == WorkspaceMode.DRAG_AND_DROP) {
                    CadTool.SELECT_MOVE
                } else {
                    state.activeCadTool
                },
                draftStartMm = null,
                draftCurrentMm = null,
                activeSnapIndicator = null
            )
        }
    }

    fun setCanvasBoundsMode(boundsMode: CanvasBoundsMode) {
        val currentProject = _uiState.value.project ?: return
        val updatedProject = currentProject.copy(canvasModeKey = boundsMode.key)
        _uiState.update { it.copy(canvasBoundsMode = boundsMode, project = updatedProject) }
        viewModelScope.launch {
            repository.saveProject(updatedProject)
        }
    }

    fun setActiveCadTool(tool: CadTool) {
        _uiState.update {
            it.copy(
                activeCadTool = tool,
                draftStartMm = null,
                draftCurrentMm = null,
                activeSnapIndicator = null
            )
        }
    }

    fun setActivePresetForCadDraw(preset: ComponentPreset) {
        _uiState.update { it.copy(activePresetForCadDraw = preset) }
    }

    fun setGridSpacingMm(spacingMm: Double) {
        if (spacingMm < 20.0) return
        val currentProject = _uiState.value.project
        val updatedProject = currentProject?.copy(gridSpacingMm = spacingMm)
        _uiState.update { it.copy(gridSpacingMm = spacingMm, project = updatedProject) }
        if (updatedProject != null) {
            viewModelScope.launch { repository.saveProject(updatedProject) }
        }
    }

    // --- Viewport & Camera ---
    fun initializeOrFitViewport(canvasWidthPx: Float, canvasHeightPx: Float, forceFit: Boolean = false) {
        val state = _uiState.value
        val project = state.project ?: return
        if (state.viewportInitialized && !forceFit) return
        if (canvasWidthPx <= 10f || canvasHeightPx <= 10f) return

        val fitted = ViewportState.fitVenue(
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            venueLengthMm = project.venueLengthMm,
            venueWidthMm = project.venueWidthMm
        )
        _uiState.update {
            it.copy(viewport = fitted, viewportInitialized = true)
        }
    }

    fun panAndZoomViewport(
        panDeltaPx: Offset,
        zoomFactor: Float,
        centroidPx: Offset,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ) {
        _uiState.update { state ->
            val oldScale = state.viewport.scalePxPerMm
            val newScale = (oldScale * zoomFactor).coerceIn(
                ViewportState.MIN_SCALE,
                ViewportState.MAX_SCALE
            )
            val actualZoomRatio = newScale / oldScale
            val rawPan = Offset(
                x = centroidPx.x - (centroidPx.x - state.viewport.panOffsetPx.x) * actualZoomRatio + panDeltaPx.x,
                y = centroidPx.y - (centroidPx.y - state.viewport.panOffsetPx.y) * actualZoomRatio + panDeltaPx.y
            )
            val clampedPan = if (state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE && state.project != null) {
                val venueScreenW = (state.project.venueLengthMm * newScale).toFloat()
                val venueScreenH = (state.project.venueWidthMm * newScale).toFloat()
                val marginX = canvasWidthPx * 0.72f
                val marginY = canvasHeightPx * 0.72f
                Offset(
                    x = rawPan.x.coerceIn(canvasWidthPx - venueScreenW - marginX, marginX),
                    y = rawPan.y.coerceIn(canvasHeightPx - venueScreenH - marginY, marginY)
                )
            } else {
                rawPan
            }
            state.copy(viewport = ViewportState(scalePxPerMm = newScale, panOffsetPx = clampedPan))
        }
    }

    fun zoomByStep(factor: Float, canvasWidthPx: Float, canvasHeightPx: Float) {
        panAndZoomViewport(
            panDeltaPx = Offset.Zero,
            zoomFactor = factor,
            centroidPx = Offset(canvasWidthPx / 2f, canvasHeightPx / 2f),
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx
        )
    }

    // --- Selection (Single, Group-Aware & Multi-Select) ---
    fun selectComponent(
        componentId: String?,
        toggleMulti: Boolean = false,
        openInspector: Boolean = false
    ) {
        _uiState.update { state ->
            if (componentId == null) {
                state.copy(selectedComponentIds = emptySet(), showInspectorSheet = false)
            } else {
                val target = state.components.firstOrNull { it.id == componentId }
                val groupMembers = if (target?.groupId != null) {
                    state.visibleComponents
                        .filter { it.groupId == target.groupId }
                        .map { it.id }
                        .toSet()
                } else {
                    setOf(componentId)
                }

                val updatedSet = if (toggleMulti) {
                    if (componentId in state.selectedComponentIds) {
                        state.selectedComponentIds - groupMembers
                    } else {
                        state.selectedComponentIds + groupMembers
                    }
                } else {
                    // Put clicked componentId first so selectedComponent points to the touched item
                    linkedSetOf(componentId).apply { addAll(groupMembers) }
                }

                state.copy(
                    selectedComponentIds = updatedSet,
                    showInspectorSheet = if (updatedSet.isEmpty()) false else (openInspector || state.showInspectorSheet)
                )
            }
        }
    }

    fun toggleInspectorSheet(visible: Boolean) {
        _uiState.update { it.copy(showInspectorSheet = visible) }
    }

    fun toggleLayersSheet(visible: Boolean) {
        _uiState.update { it.copy(showLayersSheet = visible) }
    }

    fun toggleExactInputDialog(visible: Boolean) {
        _uiState.update { it.copy(showExactInputDialog = visible) }
    }

    fun toggleVersionsSheet(visible: Boolean) {
        _uiState.update { it.copy(showVersionsSheet = visible) }
    }

    fun clearMeasurement() {
        _uiState.update { it.copy(activeMeasurement = null) }
    }

    fun clearPinnedDimensions() {
        val pid = _uiState.value.project?.id ?: return
        viewModelScope.launch {
            repository.clearDimensionAnnotations(pid)
        }
    }

    fun isComponentEditable(component: StructuralComponentEntity): Boolean {
        val layer = StructuralLayer.fromKey(component.layer)
        val state = _uiState.value
        return layer !in state.lockedLayers && layer !in state.hiddenLayers
    }

    fun beginComponentTransformGesture() {
        if (!transformSnapshotRecorded) {
            undoRedoManager.recordBeforeMutation(_uiState.value.components)
            transformSnapshotRecorded = true
            syncUndoRedoFlags()
        }
    }

    /**
     * Moves the primary dragged component smoothly to ANY continuous world coordinate when
     * snapToGrid == false, and translates all other selected/grouped components by the exact same delta!
     */
    fun moveSelectedComponentTo(
        rawTargetCenterMm: WorldPoint,
        snapToGrid: Boolean,
        snapToNodes: Boolean,
        nodeSnapRadiusMm: Double
    ) {
        val state = _uiState.value
        val anchor = state.selectedComponent ?: return
        if (!isComponentEditable(anchor)) return

        beginComponentTransformGesture()
        val movingIds = state.selectedComponentIds.filter { id ->
            state.components.firstOrNull { it.id == id }?.let(::isComponentEditable) == true
        }.toSet()
        if (movingIds.isEmpty()) return

        val others = state.visibleComponents.filter { it.id !in movingIds }
        val snapResult = CadGeometryEngine.snapDraggedComponentCenter(
            proposedCenter = rawTargetCenterMm,
            movingComponent = anchor,
            gridSpacingMm = state.gridSpacingMm,
            snapToGrid = snapToGrid,
            snapToNodes = snapToNodes,
            otherComponents = others,
            nodeSnapRadiusMm = nodeSnapRadiusMm
        )

        val dxMm = snapResult.point.xMm - anchor.xMm
        val dyMm = snapResult.point.yMm - anchor.yMm

        val updatedList = state.components.map { comp ->
            if (comp.id in movingIds) {
                comp.copy(xMm = comp.xMm + dxMm, yMm = comp.yMm + dyMm)
            } else {
                comp
            }
        }
        _uiState.update {
            it.copy(
                components = updatedList,
                activeSnapIndicator = if (snapResult.snapType != SnapType.NONE) snapResult else null
            )
        }
    }

    /**
     * Moves selected component(s) or group by an exact preferred step distance in millimetres!
     */
    fun nudgeSelectedBy(dxMm: Double, dyMm: Double) {
        val state = _uiState.value
        val editableIds = state.selectedComponentIds.filter { id ->
            state.components.firstOrNull { it.id == id }?.let(::isComponentEditable) == true
        }.toSet()
        if (editableIds.isEmpty()) return

        val updated = state.components.map { comp ->
            if (comp.id in editableIds) {
                comp.copy(xMm = comp.xMm + dxMm, yMm = comp.yMm + dyMm)
            } else {
                comp
            }
        }
        commitMutation(updated, selectIds = state.selectedComponentIds)
    }

    fun rotateSelectedComponentToward(worldCursorMm: WorldPoint, snap15Deg: Boolean = true) {
        val state = _uiState.value
        val selected = state.selectedComponent ?: return
        if (!isComponentEditable(selected)) return

        beginComponentTransformGesture()
        val dx = worldCursorMm.xMm - selected.xMm
        val dy = worldCursorMm.yMm - selected.yMm
        var angleDeg = CadGeometryEngine.normalizeAngleDeg(Math.toDegrees(atan2(dy, dx)))
        if (snap15Deg) {
            val nearest15 = Math.round(angleDeg / 15.0) * 15.0
            if (abs(angleDeg - nearest15) <= 3.5) {
                angleDeg = CadGeometryEngine.normalizeAngleDeg(nearest15)
            }
        }
        val updatedList = state.components.map { comp ->
            if (comp.id == selected.id) comp.copy(rotationDeg = angleDeg) else comp
        }
        _uiState.update { it.copy(components = updatedList) }
    }

    fun endComponentTransformGesture() {
        if (transformSnapshotRecorded) {
            transformSnapshotRecorded = false
            _uiState.update { it.copy(activeSnapIndicator = null) }
            persistCurrentComponents()
        }
    }

    // --- Group, Ungroup, Copy, Paste, Align (Phase 2) ---
    fun groupSelectedComponents() {
        val state = _uiState.value
        if (state.selectedComponentIds.size < 2) return
        val newGroupId = UUID.randomUUID().toString()
        val updated = state.components.map { comp ->
            if (comp.id in state.selectedComponentIds && isComponentEditable(comp)) {
                comp.copy(groupId = newGroupId)
            } else {
                comp
            }
        }
        commitMutation(updated, selectIds = state.selectedComponentIds)
    }

    fun ungroupSelectedComponents() {
        val state = _uiState.value
        if (state.selectedComponentIds.isEmpty()) return
        val updated = state.components.map { comp ->
            if (comp.id in state.selectedComponentIds && isComponentEditable(comp)) {
                comp.copy(groupId = null)
            } else {
                comp
            }
        }
        commitMutation(updated, selectIds = state.selectedComponentIds)
    }

    fun copySelectedComponents() {
        val selected = _uiState.value.selectedComponents
        if (selected.isEmpty()) return
        clipboardComponents = selected
        _uiState.update { it.copy(clipboardCount = clipboardComponents.size) }
    }

    fun pasteCopiedComponents(offsetMm: Double = 609.6) {
        val state = _uiState.value
        val project = state.project ?: return
        if (clipboardComponents.isEmpty()) return

        val groupMap = mutableMapOf<String, String>()
        val pasted = clipboardComponents.map { src ->
            val mappedGroup = src.groupId?.let { oldGid ->
                groupMap.getOrPut(oldGid) { UUID.randomUUID().toString() }
            }
            src.copy(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                xMm = src.xMm + offsetMm,
                yMm = src.yMm + offsetMm,
                groupId = mappedGroup
            )
        }
        val newIds = pasted.map { it.id }.toSet()
        commitMutation(state.components + pasted, selectIds = newIds)
    }

    fun alignSelectedComponents(mode: AlignmentMode) {
        val state = _uiState.value
        val editableIds = state.selectedComponentIds.filter { id ->
            state.components.firstOrNull { it.id == id }?.let(::isComponentEditable) == true
        }.toSet()
        if (editableIds.size < 2) return

        val aligned = CadGeometryEngine.alignComponents(state.components, editableIds, mode)
        commitMutation(aligned, selectIds = state.selectedComponentIds)
    }

    // --- CAD Drawing, Circle, Dimension Pin & Marquee Multi-Select Gestures ---
    fun startCadDraftGesture(
        rawWorldPoint: WorldPoint,
        snapToGrid: Boolean,
        snapToNodes: Boolean,
        nodeSnapRadiusMm: Double
    ) {
        val state = _uiState.value
        val useSnap = state.activeCadTool != CadTool.MULTI_SELECT
        val snap = if (useSnap) {
            CadGeometryEngine.snapWorldPoint(
                rawPoint = rawWorldPoint,
                gridSpacingMm = state.gridSpacingMm,
                snapToGrid = snapToGrid,
                snapToNodes = snapToNodes,
                otherComponents = state.visibleComponents,
                nodeSnapRadiusMm = nodeSnapRadiusMm
            )
        } else {
            SnapResult(rawWorldPoint, SnapType.NONE)
        }
        _uiState.update {
            it.copy(
                draftStartMm = snap.point,
                draftCurrentMm = snap.point,
                activeSnapIndicator = if (snap.snapType != SnapType.NONE) snap else null
            )
        }
    }

    fun updateCadDraftGesture(
        rawWorldPoint: WorldPoint,
        snapToGrid: Boolean,
        snapToNodes: Boolean,
        nodeSnapRadiusMm: Double
    ) {
        val state = _uiState.value
        val start = state.draftStartMm ?: return
        val useSnap = state.activeCadTool != CadTool.MULTI_SELECT
        val snap = if (useSnap) {
            CadGeometryEngine.snapWorldPoint(
                rawPoint = rawWorldPoint,
                gridSpacingMm = state.gridSpacingMm,
                snapToGrid = snapToGrid,
                snapToNodes = snapToNodes,
                otherComponents = state.visibleComponents,
                nodeSnapRadiusMm = nodeSnapRadiusMm
            )
        } else {
            SnapResult(rawWorldPoint, SnapType.NONE)
        }

        val measurement = if (state.activeCadTool == CadTool.MEASURE || state.activeCadTool == CadTool.PIN_DIMENSION) {
            CadGeometryEngine.computeMeasurement(start, snap.point)
        } else {
            state.activeMeasurement
        }
        _uiState.update {
            it.copy(
                draftCurrentMm = snap.point,
                activeSnapIndicator = if (snap.snapType != SnapType.NONE) snap else null,
                activeMeasurement = measurement
            )
        }
    }

    fun commitCadDraftGesture() {
        val state = _uiState.value
        val project = state.project ?: return
        val start = state.draftStartMm ?: return
        val end = state.draftCurrentMm ?: return

        when (state.activeCadTool) {
            CadTool.DRAW_TRUSS_LINE -> {
                val dx = end.xMm - start.xMm
                val dy = end.yMm - start.yMm
                val spanMm = hypot(dx, dy)
                if (spanMm >= 120.0) {
                    val preset = state.activePresetForCadDraw
                    val angle = CadGeometryEngine.normalizeAngleDeg(Math.toDegrees(atan2(dy, dx)))
                    val newComp = StructuralComponentEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = project.id,
                        profileId = preset.id,
                        name = if (preset.category == ComponentCategory.SQUARE_BOX_TRUSS) {
                            "Square Box Truss"
                        } else {
                            preset.name
                        },
                        category = preset.category.key,
                        xMm = (start.xMm + end.xMm) / 2.0,
                        yMm = (start.yMm + end.yMm) / 2.0,
                        zElevationMm = preset.defaultElevationZMm,
                        lengthMm = spanMm,
                        widthMm = preset.widthMm,
                        heightMm = preset.heightMm,
                        rotationDeg = angle,
                        materialGrade = preset.defaultMaterial.key,
                        layer = preset.defaultLayer.key
                    )
                    commitMutation(state.components + newComp, selectIds = setOf(newComp.id))
                }
            }

            CadTool.DRAW_RECT_FRAME -> {
                val frameTrusses = CadGeometryEngine.buildRectangularTrussFrame(
                    projectId = project.id,
                    startCorner = start,
                    endCorner = end,
                    crossSectionMm = state.activePresetForCadDraw.widthMm,
                    heightMm = state.activePresetForCadDraw.heightMm,
                    zElevationMm = (project.availableHeightMm * 0.75).coerceIn(2743.2, 4876.8),
                    layer = StructuralLayer.OUTER_STRUCTURE,
                    material = state.activePresetForCadDraw.defaultMaterial
                )
                if (frameTrusses.isNotEmpty()) {
                    commitMutation(
                        state.components + frameTrusses,
                        selectIds = frameTrusses.map { it.id }.toSet()
                    )
                }
            }

            CadTool.DRAW_CIRCLE -> {
                val radiusMm = hypot(end.xMm - start.xMm, end.yMm - start.yMm)
                if (radiusMm >= 200.0) {
                    val diameterMm = radiusMm * 2.0
                    val ringComp = StructuralComponentEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = project.id,
                        profileId = "cad_circle_truss",
                        name = "Circular Truss Ring",
                        category = ComponentCategory.CIRCULAR_TRUSS.key,
                        xMm = start.xMm,
                        yMm = start.yMm,
                        zElevationMm = (project.availableHeightMm * 0.78).coerceIn(2743.2, 4876.8),
                        lengthMm = diameterMm,
                        widthMm = 304.8,
                        heightMm = 304.8,
                        rotationDeg = 0.0,
                        materialGrade = MaterialGrade.ALUMINIUM.key,
                        layer = StructuralLayer.ROOF.key
                    )
                    commitMutation(state.components + ringComp, selectIds = setOf(ringComp.id))
                }
            }

            CadTool.PIN_DIMENSION -> {
                val dist = hypot(end.xMm - start.xMm, end.yMm - start.yMm)
                if (dist >= 50.0) {
                    viewModelScope.launch {
                        repository.addDimensionAnnotation(
                            projectId = project.id,
                            startXMm = start.xMm,
                            startYMm = start.yMm,
                            endXMm = end.xMm,
                            endYMm = end.yMm
                        )
                    }
                }
            }

            CadTool.MULTI_SELECT -> {
                val dist = hypot(end.xMm - start.xMm, end.yMm - start.yMm)
                if (dist >= 80.0) {
                    val insideIds = state.visibleComponents
                        .filter { CadGeometryEngine.isComponentInsideWorldRect(it, start, end) }
                        .map { it.id }
                        .toSet()
                    _uiState.update {
                        it.copy(
                            selectedComponentIds = it.selectedComponentIds + insideIds,
                            draftStartMm = null,
                            draftCurrentMm = null,
                            activeSnapIndicator = null
                        )
                    }
                    return
                }
            }

            CadTool.MEASURE -> {
                val readout = CadGeometryEngine.computeMeasurement(start, end)
                _uiState.update {
                    it.copy(
                        draftStartMm = null,
                        draftCurrentMm = null,
                        activeSnapIndicator = null,
                        activeMeasurement = if (readout.distanceMm >= 10.0) readout else it.activeMeasurement
                    )
                }
                return
            }

            else -> Unit
        }

        _uiState.update {
            it.copy(
                draftStartMm = null,
                draftCurrentMm = null,
                activeSnapIndicator = null
            )
        }
    }

    // --- Drag-and-Drop & Preset Placement ---
    fun placePresetComponent(
        preset: ComponentPreset,
        targetWorldPoint: WorldPoint?,
        snapToGrid: Boolean,
        snapToNodes: Boolean
    ) {
        val state = _uiState.value
        val project = state.project ?: return

        val baseWorld = targetWorldPoint ?: WorldPoint(
            xMm = project.venueLengthMm / 2.0,
            yMm = project.venueWidthMm / 2.0
        )

        val dummyEntity = StructuralComponentEntity(
            id = UUID.randomUUID().toString(),
            projectId = project.id,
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

        val nodeSnapRadiusMm = (18f / state.viewport.scalePxPerMm).toDouble().coerceIn(60.0, 400.0)
        val snapped = CadGeometryEngine.snapDraggedComponentCenter(
            proposedCenter = baseWorld,
            movingComponent = dummyEntity,
            gridSpacingMm = state.gridSpacingMm,
            snapToGrid = snapToGrid,
            snapToNodes = snapToNodes,
            otherComponents = state.visibleComponents,
            nodeSnapRadiusMm = nodeSnapRadiusMm
        )

        val overlapsExactCenter = targetWorldPoint == null && state.components.any {
            hypot(it.xMm - snapped.point.xMm, it.yMm - snapped.point.yMm) < 20.0
        }
        val finalX = if (overlapsExactCenter) snapped.point.xMm + preset.widthMm * 1.5 else snapped.point.xMm
        val finalY = if (overlapsExactCenter) snapped.point.yMm + preset.widthMm * 1.5 else snapped.point.yMm

        val placed = dummyEntity.copy(xMm = finalX, yMm = finalY)
        commitMutation(state.components + placed, selectIds = setOf(placed.id))
    }

    // --- Exact Numeric Placement & Inner + Outer Gazebo Builder ---
    fun placeExactComponent(
        name: String,
        category: ComponentCategory,
        xMm: Double,
        yMm: Double,
        zElevationMm: Double,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        rotationDeg: Double,
        material: MaterialGrade,
        layer: StructuralLayer
    ) {
        val state = _uiState.value
        val project = state.project ?: return
        if (lengthMm <= 0.0 || widthMm <= 0.0 || heightMm <= 0.0) return

        val entity = StructuralComponentEntity(
            id = UUID.randomUUID().toString(),
            projectId = project.id,
            profileId = null,
            name = name.trim().ifEmpty { "Square Box Truss" },
            category = category.key,
            xMm = xMm,
            yMm = yMm,
            zElevationMm = zElevationMm,
            lengthMm = lengthMm,
            widthMm = widthMm,
            heightMm = heightMm,
            rotationDeg = CadGeometryEngine.normalizeAngleDeg(rotationDeg),
            materialGrade = material.key,
            layer = layer.key
        )
        commitMutation(state.components + entity, selectIds = setOf(entity.id))
        _uiState.update { it.copy(showExactInputDialog = false) }
    }

    fun placeExactRectangularFrame(
        centerXMm: Double,
        centerYMm: Double,
        frameLengthMm: Double,
        frameWidthMm: Double,
        trussCrossSectionMm: Double,
        layer: StructuralLayer,
        material: MaterialGrade
    ) {
        val state = _uiState.value
        val project = state.project ?: return
        if (frameLengthMm < 300.0 || frameWidthMm < 300.0 || trussCrossSectionMm <= 0.0) return

        val halfL = frameLengthMm / 2.0
        val halfW = frameWidthMm / 2.0
        val trusses = CadGeometryEngine.buildRectangularTrussFrame(
            projectId = project.id,
            startCorner = WorldPoint(centerXMm - halfL, centerYMm - halfW),
            endCorner = WorldPoint(centerXMm + halfL, centerYMm + halfW),
            crossSectionMm = trussCrossSectionMm,
            heightMm = trussCrossSectionMm,
            zElevationMm = (project.availableHeightMm * 0.75).coerceIn(2743.2, 4876.8),
            layer = layer,
            material = material
        )
        if (trusses.isNotEmpty()) {
            commitMutation(state.components + trusses, selectIds = trusses.map { it.id }.toSet())
            _uiState.update { it.copy(showExactInputDialog = false) }
        }
    }

    fun placeCompleteGazeboStructure(
        centerXMm: Double,
        centerYMm: Double,
        outerLengthMm: Double,
        outerWidthMm: Double,
        innerLengthMm: Double,
        innerWidthMm: Double,
        pillarHeightMm: Double,
        trussCrossSectionMm: Double,
        material: MaterialGrade
    ) {
        val state = _uiState.value
        val project = state.project ?: return
        if (outerLengthMm < 1200.0 || outerWidthMm < 1200.0 || pillarHeightMm < 1500.0) return

        val assembly = CadGeometryEngine.buildCompleteGazeboAssembly(
            projectId = project.id,
            centerXMm = centerXMm,
            centerYMm = centerYMm,
            outerLengthMm = outerLengthMm,
            outerWidthMm = outerWidthMm,
            innerLengthMm = innerLengthMm,
            innerWidthMm = innerWidthMm,
            pillarHeightMm = pillarHeightMm,
            trussCrossSectionMm = trussCrossSectionMm,
            material = material
        )
        if (assembly.isNotEmpty()) {
            commitMutation(state.components + assembly, selectIds = assembly.map { it.id }.toSet())
            _uiState.update { it.copy(showExactInputDialog = false) }
        }
    }

    // --- Object Property Panel Mutations ---
    fun updateSelectedComponentProperties(
        name: String,
        xMm: Double,
        yMm: Double,
        zElevationMm: Double,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        rotationDeg: Double,
        material: MaterialGrade,
        layer: StructuralLayer
    ) {
        val state = _uiState.value
        val selected = state.selectedComponent ?: return
        if (lengthMm <= 0.0 || widthMm <= 0.0 || heightMm <= 0.0) return

        val updated = selected.copy(
            name = name.trim().ifEmpty { selected.name },
            xMm = xMm,
            yMm = yMm,
            zElevationMm = zElevationMm,
            lengthMm = lengthMm,
            widthMm = widthMm,
            heightMm = heightMm,
            rotationDeg = CadGeometryEngine.normalizeAngleDeg(rotationDeg),
            materialGrade = material.key,
            layer = layer.key
        )
        val newList = state.components.map { if (it.id == selected.id) updated else it }
        commitMutation(newList, selectIds = setOf(selected.id))
    }

    fun rotateSelectedBy(deltaDeg: Double) {
        val state = _uiState.value
        val editableIds = state.selectedComponentIds.filter { id ->
            state.components.firstOrNull { it.id == id }?.let(::isComponentEditable) == true
        }.toSet()
        if (editableIds.isEmpty()) return

        val newList = state.components.map { comp ->
            if (comp.id in editableIds) {
                comp.copy(rotationDeg = CadGeometryEngine.normalizeAngleDeg(comp.rotationDeg + deltaDeg))
            } else {
                comp
            }
        }
        commitMutation(newList, selectIds = state.selectedComponentIds)
    }

    fun duplicateSelectedComponent() {
        val state = _uiState.value
        val selectedList = state.selectedComponents
        if (selectedList.isEmpty()) return
        val offsetStep = (selectedList.first().widthMm * 1.6).coerceAtLeast(457.2)
        val groupMap = mutableMapOf<String, String>()
        val copies = selectedList.map { comp ->
            val mappedGroup = comp.groupId?.let { oldGid ->
                groupMap.getOrPut(oldGid) { UUID.randomUUID().toString() }
            }
            comp.copy(
                id = UUID.randomUUID().toString(),
                xMm = comp.xMm + offsetStep,
                yMm = comp.yMm + offsetStep,
                groupId = mappedGroup
            )
        }
        commitMutation(state.components + copies, selectIds = copies.map { it.id }.toSet())
    }

    fun deleteSelectedComponent() {
        val state = _uiState.value
        val deletableIds = state.selectedComponentIds.filter { id ->
            state.components.firstOrNull { it.id == id }?.let(::isComponentEditable) == true
        }.toSet()
        if (deletableIds.isEmpty()) return
        val remaining = state.components.filterNot { it.id in deletableIds }
        commitMutation(remaining, selectIds = emptySet())
        _uiState.update { it.copy(showInspectorSheet = false) }
    }

    fun saveSelectedAsCustomProfile(customName: String? = null) {
        val selected = _uiState.value.selectedComponent ?: return
        viewModelScope.launch {
            repository.saveCustomProfile(
                CustomProfileEntity(
                    id = UUID.randomUUID().toString(),
                    name = customName?.trim()?.ifEmpty { null } ?: "${selected.name} (Custom)",
                    categoryKey = selected.category,
                    lengthMm = selected.lengthMm,
                    widthMm = selected.widthMm,
                    heightMm = selected.heightMm,
                    defaultMaterialKey = selected.materialGrade,
                    defaultLayerKey = selected.layer
                )
            )
        }
    }

    // --- Version History Snapshots (Phase 3) ---
    fun saveVersionSnapshot(label: String) {
        val state = _uiState.value
        val project = state.project ?: return
        val snapshot = state.components
        viewModelScope.launch {
            repository.saveVersionHistorySnapshot(project.id, label, snapshot)
        }
    }

    fun restoreVersionSnapshot(version: ProjectVersionEntity) {
        val state = _uiState.value
        val project = state.project ?: return
        val restored = repository.parseVersionSnapshotComponents(project.id, version)
        commitMutation(restored, selectIds = emptySet())
        _uiState.update { it.copy(showVersionsSheet = false) }
    }

    // --- Layer Visibility & Locking ---
    fun toggleLayerVisibility(layer: StructuralLayer) {
        val state = _uiState.value
        val newHidden = if (layer in state.hiddenLayers) {
            state.hiddenLayers - layer
        } else {
            state.hiddenLayers + layer
        }
        persistLayerFlags(newHidden, state.lockedLayers)
    }

    fun toggleLayerLock(layer: StructuralLayer) {
        val state = _uiState.value
        val newLocked = if (layer in state.lockedLayers) {
            state.lockedLayers - layer
        } else {
            state.lockedLayers + layer
        }
        persistLayerFlags(state.hiddenLayers, newLocked)
    }

    private fun persistLayerFlags(hidden: Set<StructuralLayer>, locked: Set<StructuralLayer>) {
        val project = _uiState.value.project ?: return
        val updatedProject = project.copy(
            hiddenLayersCsv = hidden.joinToString(",") { it.key },
            lockedLayersCsv = locked.joinToString(",") { it.key }
        )
        _uiState.update {
            it.copy(
                project = updatedProject,
                hiddenLayers = hidden,
                lockedLayers = locked
            )
        }
        viewModelScope.launch {
            repository.saveProject(updatedProject)
        }
    }

    // --- Undo / Redo & Persistence ---
    fun undo() {
        val current = _uiState.value.components
        val previous = undoRedoManager.undo(current) ?: return
        val validIds = _uiState.value.selectedComponentIds.filter { id -> previous.any { it.id == id } }.toSet()
        _uiState.update {
            it.copy(
                components = previous,
                selectedComponentIds = validIds,
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo
            )
        }
        persistCurrentComponents()
    }

    fun redo() {
        val current = _uiState.value.components
        val next = undoRedoManager.redo(current) ?: return
        val validIds = _uiState.value.selectedComponentIds.filter { id -> next.any { it.id == id } }.toSet()
        _uiState.update {
            it.copy(
                components = next,
                selectedComponentIds = validIds,
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo
            )
        }
        persistCurrentComponents()
    }

    fun manualSaveNow() {
        persistCurrentComponents()
    }

    private fun commitMutation(
        newComponents: List<StructuralComponentEntity>,
        selectIds: Set<String>
    ) {
        undoRedoManager.recordBeforeMutation(_uiState.value.components)
        _uiState.update {
            it.copy(
                components = newComponents,
                selectedComponentIds = selectIds,
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo
            )
        }
        persistCurrentComponents()
    }

    private fun syncUndoRedoFlags() {
        _uiState.update {
            it.copy(
                canUndo = undoRedoManager.canUndo,
                canRedo = undoRedoManager.canRedo
            )
        }
    }

    private fun persistCurrentComponents() {
        val state = _uiState.value
        val project = state.project ?: return
        val snapshot = state.components
        val now = System.currentTimeMillis()
        _uiState.update { it.copy(lastSavedTimestampMillis = now) }
        viewModelScope.launch {
            repository.saveProjectSnapshot(project.id, snapshot)
        }
    }

    class Factory(
        private val repository: EventStructRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlannerViewModel(repository) as T
        }
    }
}
