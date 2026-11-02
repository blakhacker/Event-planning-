package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.cad.CadGeometryEngine
import com.example.data.local.ProjectEntity
import com.example.data.local.StructuralComponentEntity
import com.example.model.CadTool
import com.example.model.CanvasBoundsMode
import com.example.model.ComponentCategory
import com.example.model.ComponentPreset
import com.example.model.MeasurementUnit
import com.example.model.SnapResult
import com.example.model.SnapType
import com.example.model.StructuralLayer
import com.example.model.WorkspaceMode
import com.example.model.WorldPoint
import com.example.ui.theme.CadExtendedColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCadColors
import com.example.viewmodel.PlannerUiState
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private enum class ActivePointerGesture {
    NONE,
    PAN_OR_PINCH,
    DRAG_SELECTED,
    ROTATE_SELECTED,
    CAD_DRAFT
}

@Composable
fun CadCanvasView(
    state: PlannerUiState,
    project: ProjectEntity,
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
    modifier: Modifier = Modifier,
    dropPreviewPreset: ComponentPreset? = null,
    dropPreviewWorldPoint: WorldPoint? = null,
    dropPreviewSnap: SnapResult? = null,
    lastDroppedWorldPoint: WorldPoint? = null,
    dropPulseProgress: Float = 0f
) {
    val cadColors = LocalCadColors.current
    val textMeasurer = rememberTextMeasurer()
    val unitSymbol = stringResource(displayUnit.shortRes)

    var canvasWidthPx by remember { mutableFloatStateOf(0f) }
    var canvasHeightPx by remember { mutableFloatStateOf(0f) }

    val currentState by rememberUpdatedState(state)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cadColors.canvasBackground)
            .onSizeChanged { intSize ->
                canvasWidthPx = intSize.width.toFloat()
                canvasHeightPx = intSize.height.toFloat()
                if (canvasWidthPx > 10f && canvasHeightPx > 10f) {
                    onCanvasReadyOrFit(canvasWidthPx, canvasHeightPx, false)
                }
            }
            .testTag("cad_drawing_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(project.id) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val startScreen = firstDown.position
                        val s0 = currentState
                        val vp0 = s0.viewport
                        val startWorld = vp0.screenToWorld(startScreen)
                        // Subtle 14px node snap radius so dragging freely is smooth without magnetic jumps
                        val nodeSnapMm = (14f / vp0.scalePxPerMm).toDouble().coerceIn(30.0, 220.0)
                        val hitToleranceMm = (18f / vp0.scalePxPerMm).toDouble().coerceAtLeast(80.0)

                        var gestureKind = ActivePointerGesture.NONE
                        var dragGrabOffsetMm = WorldPoint(0.0, 0.0)
                        var movedSignificantly = false

                        val selectedComp = s0.selectedComponent
                        if (selectedComp != null &&
                            s0.selectedComponentIds.size == 1 &&
                            StructuralLayer.fromKey(selectedComp.layer) !in s0.lockedLayers &&
                            (s0.workspaceMode == WorkspaceMode.DRAG_AND_DROP || s0.activeCadTool == CadTool.SELECT_MOVE)
                        ) {
                            val handleScreen = computeRotationHandleScreenPos(selectedComp, vp0)
                            if ((startScreen - handleScreen).getDistance() <= 38f) {
                                gestureKind = ActivePointerGesture.ROTATE_SELECTED
                            }
                        }

                        if (gestureKind == ActivePointerGesture.NONE) {
                            val effectiveTool = if (s0.workspaceMode == WorkspaceMode.DRAG_AND_DROP) {
                                CadTool.SELECT_MOVE
                            } else {
                                s0.activeCadTool
                            }
                            when (effectiveTool) {
                                CadTool.PAN_VIEW -> {
                                    gestureKind = ActivePointerGesture.PAN_OR_PINCH
                                }

                                CadTool.SELECT_MOVE -> {
                                    val hitComp = s0.visibleComponents.asReversed().firstOrNull { comp ->
                                        CadGeometryEngine.hitTestComponent(startWorld, comp, hitToleranceMm)
                                    }
                                    if (hitComp != null) {
                                        // If already part of multi-selection, preserve multi-selection so whole set drags
                                        if (hitComp.id !in s0.selectedComponentIds) {
                                            onSelectComponent(hitComp.id, false)
                                        }
                                        val anchor = if (hitComp.id in s0.selectedComponentIds) {
                                            s0.selectedComponent ?: hitComp
                                        } else {
                                            hitComp
                                        }
                                        val isLocked = StructuralLayer.fromKey(anchor.layer) in s0.lockedLayers
                                        if (!isLocked) {
                                            gestureKind = ActivePointerGesture.DRAG_SELECTED
                                            dragGrabOffsetMm = WorldPoint(
                                                xMm = anchor.xMm - startWorld.xMm,
                                                yMm = anchor.yMm - startWorld.yMm
                                            )
                                        } else {
                                            gestureKind = ActivePointerGesture.PAN_OR_PINCH
                                        }
                                    } else {
                                        gestureKind = ActivePointerGesture.PAN_OR_PINCH
                                    }
                                }

                                CadTool.MULTI_SELECT -> {
                                    val hitComp = s0.visibleComponents.asReversed().firstOrNull { comp ->
                                        CadGeometryEngine.hitTestComponent(startWorld, comp, hitToleranceMm)
                                    }
                                    if (hitComp != null) {
                                        onSelectComponent(hitComp.id, true)
                                        gestureKind = ActivePointerGesture.NONE
                                    } else {
                                        gestureKind = ActivePointerGesture.CAD_DRAFT
                                        onStartCadDraft(startWorld, nodeSnapMm)
                                    }
                                }

                                CadTool.DRAW_TRUSS_LINE,
                                CadTool.DRAW_RECT_FRAME,
                                CadTool.DRAW_CIRCLE,
                                CadTool.PIN_DIMENSION,
                                CadTool.MEASURE -> {
                                    gestureKind = ActivePointerGesture.CAD_DRAFT
                                    onStartCadDraft(startWorld, nodeSnapMm)
                                }
                            }
                        }

                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                if (gestureKind == ActivePointerGesture.DRAG_SELECTED ||
                                    gestureKind == ActivePointerGesture.ROTATE_SELECTED
                                ) {
                                    onEndTransformGesture()
                                }
                                gestureKind = ActivePointerGesture.PAN_OR_PINCH
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (zoom != 1f || pan != Offset.Zero) {
                                    movedSignificantly = true
                                    onPanAndZoom(pan, zoom, centroid, size.width.toFloat(), size.height.toFloat())
                                }
                                event.changes.forEach { it.consume() }
                            } else if (pressedCount == 1) {
                                val change = event.changes.first { it.pressed }
                                val pos = change.position
                                if ((pos - startScreen).getDistance() > 4f) {
                                    movedSignificantly = true
                                }
                                val latestState = currentState
                                val latestVp = latestState.viewport
                                val worldPos = latestVp.screenToWorld(pos)
                                val snapRadiusMm = (14f / latestVp.scalePxPerMm).toDouble().coerceIn(30.0, 220.0)

                                when (gestureKind) {
                                    ActivePointerGesture.PAN_OR_PINCH -> {
                                        val pan = event.calculatePan()
                                        if (pan != Offset.Zero) {
                                            onPanAndZoom(
                                                pan,
                                                1f,
                                                pos,
                                                size.width.toFloat(),
                                                size.height.toFloat()
                                            )
                                        }
                                    }

                                    ActivePointerGesture.DRAG_SELECTED -> {
                                        if (movedSignificantly) {
                                            val targetCenter = WorldPoint(
                                                xMm = worldPos.xMm + dragGrabOffsetMm.xMm,
                                                yMm = worldPos.yMm + dragGrabOffsetMm.yMm
                                            )
                                            onMoveSelectedTo(targetCenter, snapRadiusMm)
                                        }
                                    }

                                    ActivePointerGesture.ROTATE_SELECTED -> {
                                        onRotateSelectedToward(worldPos)
                                    }

                                    ActivePointerGesture.CAD_DRAFT -> {
                                        onUpdateCadDraft(worldPos, snapRadiusMm)
                                    }

                                    ActivePointerGesture.NONE -> Unit
                                }
                                change.consume()
                            }
                        } while (event.changes.any { it.pressed })

                        when (gestureKind) {
                            ActivePointerGesture.PAN_OR_PINCH -> {
                                if (!movedSignificantly &&
                                    (currentState.workspaceMode == WorkspaceMode.DRAG_AND_DROP ||
                                        currentState.activeCadTool == CadTool.SELECT_MOVE)
                                ) {
                                    onSelectComponent(null, false)
                                }
                            }

                            ActivePointerGesture.DRAG_SELECTED,
                            ActivePointerGesture.ROTATE_SELECTED -> {
                                onEndTransformGesture()
                            }

                            ActivePointerGesture.CAD_DRAFT -> {
                                onCommitCadDraft()
                            }

                            ActivePointerGesture.NONE -> Unit
                        }
                    }
                }
        ) {
            val vp = state.viewport
            val venueTopLeft = vp.worldToScreen(0.0, 0.0)
            val venueBottomRight = vp.worldToScreen(project.venueLengthMm, project.venueWidthMm)
            val venueScreenW = (venueBottomRight.x - venueTopLeft.x).coerceAtLeast(1f)
            val venueScreenH = (venueBottomRight.y - venueTopLeft.y).coerceAtLeast(1f)

            // 1. Background & Fixed Venue Mask
            if (state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE) {
                drawRect(color = cadColors.canvasOutsideVenue, size = size)
                drawRect(
                    color = cadColors.canvasBackground,
                    topLeft = venueTopLeft,
                    size = Size(venueScreenW, venueScreenH)
                )
            }

            // 2. Technical Grid
            if (showGrid) {
                drawTechnicalGrid(
                    state = state,
                    project = project,
                    cadColors = cadColors
                )
            }

            // 3. Venue Boundary & Dimension Rulers
            val borderEffect = if (state.canvasBoundsMode == CanvasBoundsMode.OPEN_CANVAS) {
                PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
            } else {
                null
            }
            drawRect(
                color = cadColors.venueBorder,
                topLeft = venueTopLeft,
                size = Size(venueScreenW, venueScreenH),
                style = Stroke(width = 2.2f, pathEffect = borderEffect)
            )

            val venueLabelText = "${displayUnit.formatMm(project.venueLengthMm)} × ${displayUnit.formatMm(project.venueWidthMm)} $unitSymbol"
            drawTechnicalPillLabel(
                textMeasurer = textMeasurer,
                text = venueLabelText,
                anchor = Offset(
                    (venueTopLeft.x + 8f).coerceAtLeast(36.dp.toPx()),
                    (venueTopLeft.y - 26f).coerceAtLeast(26.dp.toPx())
                ),
                bgColor = cadColors.selectionBadgeBg,
                textColor = cadColors.selectionBadgeText
            )

            // 3b. Origin (0, 0) Datum Crosshair & +X / +Y Axis Arrows
            drawOriginDatum(
                originScreen = venueTopLeft,
                cadColors = cadColors
            )

            // 4. Live Wall Clearance Guides for Selected Component (shows exact preferred distance!)
            state.selectedComponent?.let { sel ->
                drawLiveClearanceGuides(
                    comp = sel,
                    project = project,
                    vp = vp,
                    cadColors = cadColors,
                    displayUnit = displayUnit,
                    unitSymbol = unitSymbol,
                    textMeasurer = textMeasurer
                )
            }

            // 5. Placed Structural & Decorative Components
            for (comp in state.visibleComponents) {
                val isSelected = comp.id in state.selectedComponentIds
                val isPrimarySelected = comp.id == state.selectedComponentId && state.selectedComponentIds.size == 1
                val isLocked = StructuralLayer.fromKey(comp.layer) in state.lockedLayers
                val withinVenue = CadGeometryEngine.isComponentWithinVenue(
                    comp,
                    project.venueLengthMm,
                    project.venueWidthMm
                )
                drawStructuralComponentCad(
                    comp = comp,
                    vp = vp,
                    cadColors = cadColors,
                    isSelected = isSelected,
                    showRotationHandle = isPrimarySelected && !isLocked,
                    isLocked = isLocked,
                    isOutOfVenue = !withinVenue && state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE,
                    displayUnit = displayUnit,
                    unitSymbol = unitSymbol,
                    textMeasurer = textMeasurer
                )
            }

            // 6. Permanent Pinned Dimension Annotations
            for (dim in state.pinnedDimensions) {
                val distMm = hypot(dim.endXMm - dim.startXMm, dim.endYMm - dim.startYMm)
                drawDimensionLine(
                    startMm = WorldPoint(dim.startXMm, dim.startYMm),
                    endMm = WorldPoint(dim.endXMm, dim.endYMm),
                    label = "${displayUnit.formatMm(distMm)} $unitSymbol",
                    vp = vp,
                    cadColors = cadColors,
                    textMeasurer = textMeasurer
                )
            }

            // 7. Live CAD Draft Preview (Line, Rect, Circle, Pin Dimension, Measure, Multi-Select Marquee)
            val draftStart = state.draftStartMm
            val draftEnd = state.draftCurrentMm
            if (draftStart != null && draftEnd != null) {
                drawCadDraftOverlay(
                    tool = state.activeCadTool,
                    startMm = draftStart,
                    endMm = draftEnd,
                    crossSectionMm = state.activePresetForCadDraw.widthMm,
                    vp = vp,
                    cadColors = cadColors,
                    displayUnit = displayUnit,
                    unitSymbol = unitSymbol,
                    textMeasurer = textMeasurer
                )
            }

            // 8. Active Temporary Measurement Overlay
            state.activeMeasurement?.let { readout ->
                if (state.draftStartMm == null) {
                    drawDimensionLine(
                        startMm = readout.startMm,
                        endMm = readout.endMm,
                        label = "${displayUnit.formatMm(readout.distanceMm)} $unitSymbol (${String.format(Locale.US, "%.1f", readout.angleDeg)}°)",
                        vp = vp,
                        cadColors = cadColors,
                        textMeasurer = textMeasurer
                    )
                }
            }

            // 9. Active Snap Node Highlight (for CAD tools, dragging placed objects, or live palette drop)
            val activeSnap = dropPreviewSnap?.takeIf { it.snapType != SnapType.NONE } ?: state.activeSnapIndicator
            activeSnap?.let { snap ->
                val snapScreen = vp.worldToScreen(snap.point.xMm, snap.point.yMm)
                drawCircle(
                    color = cadColors.snapHighlight,
                    radius = 11f,
                    center = snapScreen,
                    style = Stroke(width = 2.4f)
                )
                drawCircle(
                    color = cadColors.snapHighlight,
                    radius = 3.8f,
                    center = snapScreen
                )
            }

            // 10. Live Drag-and-Drop Blueprint Ghost Preview on the 2D Coordinate Grid
            if (dropPreviewPreset != null && dropPreviewWorldPoint != null) {
                val previewComp = StructuralComponentEntity(
                    id = "ghost_preview",
                    projectId = project.id,
                    profileId = dropPreviewPreset.id,
                    name = dropPreviewPreset.name,
                    category = dropPreviewPreset.category.key,
                    xMm = dropPreviewWorldPoint.xMm,
                    yMm = dropPreviewWorldPoint.yMm,
                    zElevationMm = dropPreviewPreset.defaultElevationZMm,
                    lengthMm = dropPreviewPreset.lengthMm,
                    widthMm = dropPreviewPreset.widthMm,
                    heightMm = dropPreviewPreset.heightMm,
                    rotationDeg = 0.0,
                    materialGrade = dropPreviewPreset.defaultMaterial.key,
                    layer = dropPreviewPreset.defaultLayer.key
                )
                val withinBounds = CadGeometryEngine.isComponentWithinVenue(
                    previewComp,
                    project.venueLengthMm,
                    project.venueWidthMm
                )
                val ghostScreen = vp.worldToScreen(dropPreviewWorldPoint.xMm, dropPreviewWorldPoint.yMm)
                val rulerGuideDash = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)

                // Projection hairlines directly to Left Y-Ruler and Top X-Ruler
                drawLine(
                    color = cadColors.selectionGlow.copy(alpha = 0.65f),
                    start = Offset(30.dp.toPx(), ghostScreen.y),
                    end = ghostScreen,
                    strokeWidth = 1.3f,
                    pathEffect = rulerGuideDash
                )
                drawLine(
                    color = cadColors.selectionGlow.copy(alpha = 0.65f),
                    start = Offset(ghostScreen.x, 22.dp.toPx()),
                    end = ghostScreen,
                    strokeWidth = 1.3f,
                    pathEffect = rulerGuideDash
                )

                drawStructuralComponentCad(
                    comp = previewComp,
                    vp = vp,
                    cadColors = cadColors,
                    isSelected = true,
                    showRotationHandle = false,
                    isLocked = false,
                    isOutOfVenue = !withinBounds && state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE,
                    displayUnit = displayUnit,
                    unitSymbol = unitSymbol,
                    textMeasurer = textMeasurer
                )

                val dropCoordText = "${dropPreviewPreset.name}  •  (${displayUnit.formatMm(dropPreviewWorldPoint.xMm)}, ${displayUnit.formatMm(dropPreviewWorldPoint.yMm)} $unitSymbol)"
                drawTechnicalPillLabel(
                    textMeasurer = textMeasurer,
                    text = dropCoordText,
                    anchor = Offset(
                        ghostScreen.x - 68f,
                        (ghostScreen.y - ((dropPreviewPreset.widthMm * vp.scalePxPerMm).toFloat() / 2f) - 52f)
                            .coerceAtLeast(28.dp.toPx())
                    ),
                    bgColor = cadColors.selectionBadgeBg,
                    textColor = cadColors.selectionBadgeText
                )
            }

            // 11. Animated Drop Confirmation Ring
            if (lastDroppedWorldPoint != null && dropPulseProgress in 0.01f..0.99f) {
                val pulseCenter = vp.worldToScreen(lastDroppedWorldPoint.xMm, lastDroppedWorldPoint.yMm)
                val radiusPx = 12f + 44f * dropPulseProgress
                drawCircle(
                    color = cadColors.selectionGlow.copy(alpha = (1f - dropPulseProgress) * 0.7f),
                    radius = radiusPx,
                    center = pulseCenter,
                    style = Stroke(width = 2.4f)
                )
            }

            // 12. 2D Coordinate System Rulers (Top X-Axis & Left Y-Axis)
            drawCoordinateSystemRulers(
                vp = vp,
                gridSpacingMm = state.gridSpacingMm,
                cadColors = cadColors,
                displayUnit = displayUnit,
                unitSymbol = unitSymbol,
                textMeasurer = textMeasurer,
                highlightWorldPoint = dropPreviewWorldPoint ?: state.selectedComponent?.let { WorldPoint(it.xMm, it.yMm) }
            )
        }

        // Floating HUD: World Scale & Zoom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            FilledTonalIconButton(
                onClick = { onZoomStep(1.25f, canvasWidthPx, canvasHeightPx) },
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_cad_zoom_in")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cad_zoom_in))
            }
            FilledTonalIconButton(
                onClick = { onZoomStep(0.8f, canvasWidthPx, canvasHeightPx) },
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_cad_zoom_out")
            ) {
                Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.cad_zoom_out))
            }
            FilledTonalIconButton(
                onClick = { onCanvasReadyOrFit(canvasWidthPx, canvasHeightPx, true) },
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_cad_fit_venue")
            ) {
                Icon(
                    Icons.Default.CenterFocusStrong,
                    contentDescription = stringResource(R.string.cad_fit_venue)
                )
            }
        }

        // Top-Left Coordinate & Movement Mode Badge (positioned cleanly inside X/Y Rulers)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 36.dp, top = 28.dp, end = 10.dp)
                .testTag("canvas_coordinate_hud")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (snapToGrid) {
                        "SNAP: ${displayUnit.formatMm(state.gridSpacingMm)} $unitSymbol"
                    } else {
                        stringResource(R.string.cad_free_move_active).uppercase()
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                val activeCoord = dropPreviewWorldPoint
                    ?: state.selectedComponent?.let { WorldPoint(it.xMm, it.yMm) }
                if (activeCoord != null) {
                    Text(
                        text = "X:${displayUnit.formatMm(activeCoord.xMm)} Y:${displayUnit.formatMm(activeCoord.yMm)} $unitSymbol",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawOriginDatum(
    originScreen: Offset,
    cadColors: CadExtendedColors
) {
    val axisLen = 22f
    drawCircle(
        color = cadColors.venueBorder,
        radius = 4.5f,
        center = originScreen
    )
    // +X axis indicator
    drawLine(
        color = cadColors.venueBorder,
        start = originScreen,
        end = Offset(originScreen.x + axisLen, originScreen.y),
        strokeWidth = 2.2f
    )
    // +Y axis indicator
    drawLine(
        color = cadColors.venueBorder,
        start = originScreen,
        end = Offset(originScreen.x, originScreen.y + axisLen),
        strokeWidth = 2.2f
    )
}

private fun DrawScope.drawCoordinateSystemRulers(
    vp: com.example.cad.ViewportState,
    gridSpacingMm: Double,
    cadColors: CadExtendedColors,
    displayUnit: MeasurementUnit,
    unitSymbol: String,
    textMeasurer: TextMeasurer,
    highlightWorldPoint: WorldPoint?
) {
    val topH = 22.dp.toPx()
    val leftW = 30.dp.toPx()

    // Ruler gutter backgrounds
    drawRect(
        color = cadColors.canvasOutsideVenue.copy(alpha = 0.96f),
        topLeft = Offset(leftW, 0f),
        size = Size((size.width - leftW).coerceAtLeast(0f), topH)
    )
    drawRect(
        color = cadColors.canvasOutsideVenue.copy(alpha = 0.96f),
        topLeft = Offset(0f, topH),
        size = Size(leftW, (size.height - topH).coerceAtLeast(0f))
    )
    // Origin corner block
    drawRect(
        color = cadColors.selectionBadgeBg,
        topLeft = Offset.Zero,
        size = Size(leftW, topH)
    )

    val unitTag = textMeasurer.measure(
        text = unitSymbol.uppercase(),
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = cadColors.selectionBadgeText
        )
    )
    drawText(
        textLayoutResult = unitTag,
        topLeft = Offset(
            ((leftW - unitTag.size.width) / 2f).coerceAtLeast(2f),
            ((topH - unitTag.size.height) / 2f).coerceAtLeast(2f)
        )
    )

    // Determine readable ruler tick step in mm
    var tickStepMm = gridSpacingMm.coerceAtLeast(304.8)
    while (tickStepMm * vp.scalePxPerMm < 48f) {
        tickStepMm *= 2.0
    }

    val rulerTextStyle = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 8.5.sp,
        fontWeight = FontWeight.Medium,
        color = cadColors.venueBorder
    )

    // Horizontal X-Axis ticks
    val worldLeft = vp.screenToWorld(Offset(leftW, 0f)).xMm
    val worldRight = vp.screenToWorld(Offset(size.width, 0f)).xMm
    val firstCol = ceil(worldLeft / tickStepMm).toLong()
    val lastCol = floor(worldRight / tickStepMm).toLong()
    if (lastCol - firstCol <= 120) {
        for (col in firstCol..lastCol) {
            val worldX = col * tickStepMm
            val screenX = vp.worldToScreen(worldX, 0.0).x
            if (screenX in leftW..(size.width - 4f)) {
                drawLine(
                    color = cadColors.venueBorder.copy(alpha = 0.7f),
                    start = Offset(screenX, topH - 6f),
                    end = Offset(screenX, topH),
                    strokeWidth = 1.2f
                )
                val label = displayUnit.formatMm(worldX)
                val measured = textMeasurer.measure(label, style = rulerTextStyle)
                if (screenX + measured.size.width + 4f < size.width) {
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(screenX + 3f, 2f)
                    )
                }
            }
        }
    }

    // Vertical Y-Axis ticks
    val worldTop = vp.screenToWorld(Offset(0f, topH)).yMm
    val worldBottom = vp.screenToWorld(Offset(0f, size.height)).yMm
    val firstRow = ceil(worldTop / tickStepMm).toLong()
    val lastRow = floor(worldBottom / tickStepMm).toLong()
    if (lastRow - firstRow <= 120) {
        for (row in firstRow..lastRow) {
            val worldY = row * tickStepMm
            val screenY = vp.worldToScreen(0.0, worldY).y
            if (screenY in topH..(size.height - 4f)) {
                drawLine(
                    color = cadColors.venueBorder.copy(alpha = 0.7f),
                    start = Offset(leftW - 6f, screenY),
                    end = Offset(leftW, screenY),
                    strokeWidth = 1.2f
                )
                val label = displayUnit.formatMm(worldY)
                val measured = textMeasurer.measure(label, style = rulerTextStyle)
                if (screenY + measured.size.height + 2f < size.height) {
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(2f, screenY + 2f)
                    )
                }
            }
        }
    }

    // Active X/Y cursor marker ticks on rulers
    highlightWorldPoint?.let { pt ->
        val hx = vp.worldToScreen(pt.xMm, 0.0).x
        val hy = vp.worldToScreen(0.0, pt.yMm).y
        if (hx in leftW..size.width) {
            drawCircle(color = cadColors.selectionGlow, radius = 3.5f, center = Offset(hx, topH - 3.5f))
        }
        if (hy in topH..size.height) {
            drawCircle(color = cadColors.selectionGlow, radius = 3.5f, center = Offset(leftW - 3.5f, hy))
        }
    }

    // Crisp hairline borders separating rulers from grid
    drawLine(
        color = cadColors.venueBorder.copy(alpha = 0.45f),
        start = Offset(leftW, topH),
        end = Offset(size.width, topH),
        strokeWidth = 1f
    )
    drawLine(
        color = cadColors.venueBorder.copy(alpha = 0.45f),
        start = Offset(leftW, topH),
        end = Offset(leftW, size.height),
        strokeWidth = 1f
    )
}

private fun DrawScope.drawLiveClearanceGuides(
    comp: StructuralComponentEntity,
    project: ProjectEntity,
    vp: com.example.cad.ViewportState,
    cadColors: CadExtendedColors,
    displayUnit: MeasurementUnit,
    unitSymbol: String,
    textMeasurer: TextMeasurer
) {
    if (comp.xMm <= 0.0 || comp.yMm <= 0.0 ||
        comp.xMm >= project.venueLengthMm || comp.yMm >= project.venueWidthMm
    ) return

    val centerPx = vp.worldToScreen(comp.xMm, comp.yMm)
    val leftWallPx = vp.worldToScreen(0.0, comp.yMm)
    val topWallPx = vp.worldToScreen(comp.xMm, 0.0)
    val guideDash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
    val guideColor = cadColors.measureLine.copy(alpha = 0.55f)

    // X clearance from Left Venue Wall
    drawLine(guideColor, leftWallPx, centerPx, strokeWidth = 1.1f, pathEffect = guideDash)
    if ((centerPx.x - leftWallPx.x) > 42f) {
        drawTechnicalPillLabel(
            textMeasurer = textMeasurer,
            text = "X: ${displayUnit.formatMm(comp.xMm)} $unitSymbol",
            anchor = Offset((leftWallPx.x + centerPx.x) / 2f - 28f, centerPx.y + 6f),
            bgColor = cadColors.selectionBadgeBg.copy(alpha = 0.78f),
            textColor = cadColors.selectionBadgeText
        )
    }

    // Y clearance from Top Venue Wall
    drawLine(guideColor, topWallPx, centerPx, strokeWidth = 1.1f, pathEffect = guideDash)
    if ((centerPx.y - topWallPx.y) > 42f) {
        drawTechnicalPillLabel(
            textMeasurer = textMeasurer,
            text = "Y: ${displayUnit.formatMm(comp.yMm)} $unitSymbol",
            anchor = Offset(centerPx.x + 8f, (topWallPx.y + centerPx.y) / 2f - 10f),
            bgColor = cadColors.selectionBadgeBg.copy(alpha = 0.78f),
            textColor = cadColors.selectionBadgeText
        )
    }
}

private fun computeRotationHandleScreenPos(
    comp: StructuralComponentEntity,
    vp: com.example.cad.ViewportState
): Offset {
    val center = vp.worldToScreen(comp.xMm, comp.yMm)
    val halfWidthPx = ((comp.widthMm / 2.0) * vp.scalePxPerMm).toFloat()
    val handleDistPx = max(halfWidthPx + 30f, 38f)
    val normalAngleRad = Math.toRadians(comp.rotationDeg - 90.0)
    return Offset(
        x = center.x + (handleDistPx * cos(normalAngleRad)).toFloat(),
        y = center.y + (handleDistPx * sin(normalAngleRad)).toFloat()
    )
}

private fun DrawScope.drawTechnicalGrid(
    state: PlannerUiState,
    project: ProjectEntity,
    cadColors: CadExtendedColors
) {
    val vp = state.viewport
    var stepMm = state.gridSpacingMm.coerceAtLeast(100.0)
    while (stepMm * vp.scalePxPerMm < 14f) {
        stepMm *= 2.0
    }

    val minWorld = if (state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE) {
        WorldPoint(0.0, 0.0)
    } else {
        vp.screenToWorld(Offset.Zero)
    }
    val maxWorld = if (state.canvasBoundsMode == CanvasBoundsMode.FIXED_VENUE) {
        WorldPoint(project.venueLengthMm, project.venueWidthMm)
    } else {
        vp.screenToWorld(Offset(size.width, size.height))
    }

    val startCol = ceil(minWorld.xMm / stepMm).toLong()
    val endCol = floor(maxWorld.xMm / stepMm).toLong()
    val startRow = ceil(minWorld.yMm / stepMm).toLong()
    val endRow = floor(maxWorld.yMm / stepMm).toLong()

    val topY = vp.worldToScreen(0.0, minWorld.yMm).y.coerceIn(0f, size.height)
    val bottomY = vp.worldToScreen(0.0, maxWorld.yMm).y.coerceIn(0f, size.height)
    val leftX = vp.worldToScreen(minWorld.xMm, 0.0).x.coerceIn(0f, size.width)
    val rightX = vp.worldToScreen(maxWorld.xMm, 0.0).x.coerceIn(0f, size.width)

    if (endCol - startCol <= 400) {
        for (col in startCol..endCol) {
            val xPx = vp.worldToScreen(col * stepMm, 0.0).x
            if (xPx in 0f..size.width) {
                val isMajor = col % 4L == 0L
                drawLine(
                    color = if (isMajor) cadColors.gridMajor else cadColors.gridMinor,
                    start = Offset(xPx, topY),
                    end = Offset(xPx, bottomY),
                    strokeWidth = if (isMajor) 1.3f else 0.8f
                )
            }
        }
    }

    if (endRow - startRow <= 400) {
        for (row in startRow..endRow) {
            val yPx = vp.worldToScreen(0.0, row * stepMm).y
            if (yPx in 0f..size.height) {
                val isMajor = row % 4L == 0L
                drawLine(
                    color = if (isMajor) cadColors.gridMajor else cadColors.gridMinor,
                    start = Offset(leftX, yPx),
                    end = Offset(rightX, yPx),
                    strokeWidth = if (isMajor) 1.3f else 0.8f
                )
            }
        }
    }
}

private fun DrawScope.drawStructuralComponentCad(
    comp: StructuralComponentEntity,
    vp: com.example.cad.ViewportState,
    cadColors: CadExtendedColors,
    isSelected: Boolean,
    showRotationHandle: Boolean,
    isLocked: Boolean,
    isOutOfVenue: Boolean,
    displayUnit: MeasurementUnit,
    unitSymbol: String,
    textMeasurer: TextMeasurer
) {
    val centerPx = vp.worldToScreen(comp.xMm, comp.yMm)
    val wPx = ((comp.lengthMm * vp.scalePxPerMm).toFloat()).coerceAtLeast(6f)
    val hPx = ((comp.widthMm * vp.scalePxPerMm).toFloat()).coerceAtLeast(6f)
    val category = ComponentCategory.fromKey(comp.category)

    val baseStroke = when {
        isOutOfVenue -> cadColors.outOfBoundsStroke
        isSelected -> cadColors.selectionGlow
        category == ComponentCategory.PILLAR -> cadColors.pillarStroke
        category == ComponentCategory.STAGE_PLATFORM -> cadColors.stageStroke
        !category.isStructural -> cadColors.decorStroke
        else -> cadColors.trussStroke
    }.let { if (isLocked) it.copy(alpha = 0.42f) else it }

    val baseFill = when {
        isSelected -> cadColors.selectionGlow.copy(alpha = 0.14f)
        category == ComponentCategory.STAGE_PLATFORM -> cadColors.stageFill
        category == ComponentCategory.PILLAR -> cadColors.pillarStroke.copy(alpha = 0.18f)
        !category.isStructural -> cadColors.decorStroke.copy(alpha = 0.12f)
        else -> cadColors.trussFill
    }

    if (category == ComponentCategory.CIRCULAR_TRUSS ||
        category == ComponentCategory.CHANDELIER ||
        category == ComponentCategory.FURNITURE
    ) {
        val outerR = (wPx / 2f).coerceAtLeast(6f)
        drawCircle(color = baseFill, radius = outerR, center = centerPx)
        drawCircle(
            color = baseStroke,
            radius = outerR,
            center = centerPx,
            style = Stroke(width = if (isSelected) 2.8f else 1.8f)
        )
        if (category == ComponentCategory.CIRCULAR_TRUSS && outerR > 8f) {
            val innerR = (outerR - hPx).coerceAtLeast(outerR * 0.65f)
            drawCircle(
                color = baseStroke,
                radius = innerR,
                center = centerPx,
                style = Stroke(width = 1.4f)
            )
        } else if (category == ComponentCategory.CHANDELIER) {
            drawCircle(color = baseStroke, radius = outerR * 0.35f, center = centerPx, style = Stroke(1.2f))
        }
    } else {
        withTransform({
            rotate(degrees = comp.rotationDeg.toFloat(), pivot = centerPx)
        }) {
            val left = centerPx.x - wPx / 2f
            val top = centerPx.y - hPx / 2f
            val right = centerPx.x + wPx / 2f
            val bottom = centerPx.y + hPx / 2f

            drawRect(
                color = baseFill,
                topLeft = Offset(left, top),
                size = Size(wPx, hPx)
            )
            drawRect(
                color = baseStroke,
                topLeft = Offset(left, top),
                size = Size(wPx, hPx),
                style = Stroke(width = if (isSelected) 2.8f else 1.7f)
            )

            when (category) {
                ComponentCategory.SQUARE_BOX_TRUSS,
                ComponentCategory.BEAM,
                ComponentCategory.ROOF_FRAME,
                ComponentCategory.ENTRY_GATE -> {
                    val bayPx = hPx.coerceIn(8f, 36f)
                    val bayCount = (wPx / bayPx).toInt().coerceIn(1, 80)
                    val actualBay = wPx / bayCount
                    for (i in 0 until bayCount) {
                        val x0 = left + i * actualBay
                        val x1 = x0 + actualBay
                        val yStart = if (i % 2 == 0) top else bottom
                        val yEnd = if (i % 2 == 0) bottom else top
                        drawLine(
                            color = baseStroke.copy(alpha = 0.78f),
                            start = Offset(x0, yStart),
                            end = Offset(x1, yEnd),
                            strokeWidth = 1.15f
                        )
                    }
                    drawCircle(color = baseStroke, radius = 3.0f, center = Offset(left, centerPx.y))
                    drawCircle(color = baseStroke, radius = 3.0f, center = Offset(right, centerPx.y))
                }

                ComponentCategory.CORNER_JUNCTION,
                ComponentCategory.PILLAR -> {
                    drawLine(baseStroke, Offset(left, top), Offset(right, bottom), strokeWidth = 1.5f)
                    drawLine(baseStroke, Offset(left, bottom), Offset(right, top), strokeWidth = 1.5f)
                    if (category == ComponentCategory.PILLAR) {
                        drawCircle(
                            color = baseStroke,
                            radius = min(wPx, hPx) * 0.26f,
                            center = centerPx
                        )
                    }
                }

                ComponentCategory.STAGE_PLATFORM -> {
                    drawLine(
                        color = baseStroke.copy(alpha = 0.4f),
                        start = Offset(left, centerPx.y),
                        end = Offset(right, centerPx.y),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = baseStroke.copy(alpha = 0.4f),
                        start = Offset(centerPx.x, top),
                        end = Offset(centerPx.x, bottom),
                        strokeWidth = 1f
                    )
                }

                else -> {
                    val dotCount = (wPx / 18f).toInt().coerceIn(1, 20)
                    val step = wPx / (dotCount + 1)
                    for (i in 1..dotCount) {
                        drawCircle(
                            color = baseStroke,
                            radius = 2.4f,
                            center = Offset(left + i * step, centerPx.y)
                        )
                    }
                }
            }
        }
    }

    if (showRotationHandle) {
        val handlePos = computeRotationHandleScreenPos(comp, vp)
        drawLine(
            color = cadColors.selectionGlow,
            start = centerPx,
            end = handlePos,
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
        )
        drawCircle(
            color = cadColors.canvasBackground,
            radius = 9f,
            center = handlePos
        )
        drawCircle(
            color = cadColors.selectionGlow,
            radius = 9f,
            center = handlePos,
            style = Stroke(width = 2.3f)
        )
    }

    if (isSelected) {
        val dimBadge = "${displayUnit.formatMm(comp.lengthMm)} × ${displayUnit.formatMm(comp.widthMm)} $unitSymbol | ${comp.rotationDeg.toInt()}°"
        drawTechnicalPillLabel(
            textMeasurer = textMeasurer,
            text = dimBadge,
            anchor = Offset(centerPx.x - 48f, (centerPx.y - hPx / 2f - 28f).coerceAtLeast(8f)),
            bgColor = cadColors.selectionBadgeBg,
            textColor = cadColors.selectionBadgeText
        )
    }
}

private fun DrawScope.drawCadDraftOverlay(
    tool: CadTool,
    startMm: WorldPoint,
    endMm: WorldPoint,
    crossSectionMm: Double,
    vp: com.example.cad.ViewportState,
    cadColors: CadExtendedColors,
    displayUnit: MeasurementUnit,
    unitSymbol: String,
    textMeasurer: TextMeasurer
) {
    val startPx = vp.worldToScreen(startMm.xMm, startMm.yMm)
    val endPx = vp.worldToScreen(endMm.xMm, endMm.yMm)
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)

    when (tool) {
        CadTool.DRAW_TRUSS_LINE -> {
            val dx = endMm.xMm - startMm.xMm
            val dy = endMm.yMm - startMm.yMm
            val distMm = hypot(dx, dy)
            val angleDeg = CadGeometryEngine.normalizeAngleDeg(Math.toDegrees(atan2(dy, dx)))
            val wPx = (distMm * vp.scalePxPerMm).toFloat()
            val hPx = (crossSectionMm * vp.scalePxPerMm).toFloat().coerceAtLeast(6f)
            val midPx = Offset((startPx.x + endPx.x) / 2f, (startPx.y + endPx.y) / 2f)

            withTransform({
                rotate(degrees = angleDeg.toFloat(), pivot = midPx)
            }) {
                drawRect(
                    color = cadColors.selectionGlow.copy(alpha = 0.14f),
                    topLeft = Offset(midPx.x - wPx / 2f, midPx.y - hPx / 2f),
                    size = Size(wPx, hPx)
                )
                drawRect(
                    color = cadColors.selectionGlow,
                    topLeft = Offset(midPx.x - wPx / 2f, midPx.y - hPx / 2f),
                    size = Size(wPx, hPx),
                    style = Stroke(width = 2f, pathEffect = dash)
                )
            }
            drawTechnicalPillLabel(
                textMeasurer = textMeasurer,
                text = "${displayUnit.formatMm(distMm)} $unitSymbol @ ${String.format(Locale.US, "%.1f", angleDeg)}°",
                anchor = Offset(midPx.x, (midPx.y - 28f).coerceAtLeast(8f)),
                bgColor = cadColors.selectionBadgeBg,
                textColor = cadColors.selectionBadgeText
            )
        }

        CadTool.DRAW_RECT_FRAME,
        CadTool.MULTI_SELECT -> {
            val left = min(startPx.x, endPx.x)
            val top = min(startPx.y, endPx.y)
            val w = abs(endPx.x - startPx.x)
            val h = abs(endPx.y - startPx.y)
            drawRect(
                color = cadColors.selectionGlow.copy(alpha = 0.08f),
                topLeft = Offset(left, top),
                size = Size(w, h)
            )
            drawRect(
                color = cadColors.selectionGlow,
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = Stroke(width = 2.0f, pathEffect = dash)
            )
            if (tool == CadTool.DRAW_RECT_FRAME) {
                val spanXMm = abs(endMm.xMm - startMm.xMm)
                val spanYMm = abs(endMm.yMm - startMm.yMm)
                drawTechnicalPillLabel(
                    textMeasurer = textMeasurer,
                    text = "FRAME: ${displayUnit.formatMm(spanXMm)} × ${displayUnit.formatMm(spanYMm)} $unitSymbol",
                    anchor = Offset(left + 6f, (top - 26f).coerceAtLeast(8f)),
                    bgColor = cadColors.selectionBadgeBg,
                    textColor = cadColors.selectionBadgeText
                )
            }
        }

        CadTool.DRAW_CIRCLE -> {
            val radiusMm = hypot(endMm.xMm - startMm.xMm, endMm.yMm - startMm.yMm)
            val radiusPx = (radiusMm * vp.scalePxPerMm).toFloat().coerceAtLeast(4f)
            drawCircle(
                color = cadColors.selectionGlow.copy(alpha = 0.1f),
                radius = radiusPx,
                center = startPx
            )
            drawCircle(
                color = cadColors.selectionGlow,
                radius = radiusPx,
                center = startPx,
                style = Stroke(width = 2.2f, pathEffect = dash)
            )
            drawTechnicalPillLabel(
                textMeasurer = textMeasurer,
                text = "Ø ${displayUnit.formatMm(radiusMm * 2.0)} $unitSymbol",
                anchor = Offset(startPx.x - 28f, (startPx.y - radiusPx - 26f).coerceAtLeast(8f)),
                bgColor = cadColors.selectionBadgeBg,
                textColor = cadColors.selectionBadgeText
            )
        }

        CadTool.MEASURE,
        CadTool.PIN_DIMENSION -> {
            val readout = CadGeometryEngine.computeMeasurement(startMm, endMm)
            drawDimensionLine(
                startMm = startMm,
                endMm = endMm,
                label = "${displayUnit.formatMm(readout.distanceMm)} $unitSymbol (${String.format(Locale.US, "%.1f", readout.angleDeg)}°)",
                vp = vp,
                cadColors = cadColors,
                textMeasurer = textMeasurer
            )
        }

        else -> Unit
    }
}

private fun DrawScope.drawDimensionLine(
    startMm: WorldPoint,
    endMm: WorldPoint,
    label: String,
    vp: com.example.cad.ViewportState,
    cadColors: CadExtendedColors,
    textMeasurer: TextMeasurer
) {
    val p1 = vp.worldToScreen(startMm.xMm, startMm.yMm)
    val p2 = vp.worldToScreen(endMm.xMm, endMm.yMm)
    drawLine(
        color = cadColors.measureLine,
        start = p1,
        end = p2,
        strokeWidth = 2.0f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)
    )
    drawCircle(color = cadColors.measureLine, radius = 4.5f, center = p1)
    drawCircle(color = cadColors.measureLine, radius = 4.5f, center = p2)
    val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
    drawTechnicalPillLabel(
        textMeasurer = textMeasurer,
        text = label,
        anchor = Offset(mid.x - 40f, (mid.y - 26f).coerceAtLeast(8f)),
        bgColor = cadColors.selectionBadgeBg,
        textColor = cadColors.selectionBadgeText
    )
}

private fun DrawScope.drawTechnicalPillLabel(
    textMeasurer: TextMeasurer,
    text: String,
    anchor: Offset,
    bgColor: Color,
    textColor: Color
) {
    val result = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    )
    val padX = 6f
    val padY = 3f
    val clampedX = anchor.x.coerceIn(4f, (size.width - result.size.width - padX * 2f - 4f).coerceAtLeast(4f))
    val clampedY = anchor.y.coerceIn(4f, (size.height - result.size.height - padY * 2f - 4f).coerceAtLeast(4f))
    drawRoundRect(
        color = bgColor,
        topLeft = Offset(clampedX, clampedY),
        size = Size(result.size.width + padX * 2f, result.size.height + padY * 2f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(clampedX + padX, clampedY + padY)
    )
}
