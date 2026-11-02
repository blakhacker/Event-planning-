package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.cad.Cad3DRenderer
import com.example.cad.Point3D
import com.example.data.local.ProjectEntity
import com.example.data.local.StructuralComponentEntity
import com.example.model.Camera3DPreset
import com.example.model.MeasurementUnit
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCadColors
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max

@Composable
fun Cad3DCanvasView(
    project: ProjectEntity,
    visibleComponents: List<StructuralComponentEntity>,
    selectedIds: Set<String>,
    displayUnit: MeasurementUnit,
    onSelectComponent: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val cadColors = LocalCadColors.current
    val textMeasurer = rememberTextMeasurer()
    val unitSymbol = stringResource(displayUnit.shortRes)

    var activePreset by remember { mutableStateOf<Camera3DPreset?>(Camera3DPreset.ISOMETRIC) }
    var targetYaw by remember { mutableFloatStateOf(Camera3DPreset.ISOMETRIC.yawDeg) }
    var targetPitch by remember { mutableFloatStateOf(Camera3DPreset.ISOMETRIC.pitchDeg) }
    var perspectiveMode by remember { mutableStateOf(false) }
    var zoomFactor by remember { mutableFloatStateOf(1.0f) }
    var panOffsetPx by remember { mutableStateOf(Offset.Zero) }
    var isDraggingOrbit by remember { mutableStateOf(false) }

    val smoothYaw by animateFloatAsState(
        targetValue = targetYaw,
        animationSpec = if (isDraggingOrbit) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
        },
        label = "yaw3d"
    )
    val smoothPitch by animateFloatAsState(
        targetValue = targetPitch,
        animationSpec = if (isDraggingOrbit) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
        },
        label = "pitch3d"
    )

    val sceneMeshes = remember(project, visibleComponents) {
        Cad3DRenderer.buildSceneMeshes(project, visibleComponents)
    }

    val venueMaxSpanMm = max(project.venueLengthMm, project.venueWidthMm).coerceAtLeast(3000.0)
    val sceneCenter = remember(project.venueLengthMm, project.venueWidthMm, project.availableHeightMm) {
        Point3D(
            x = project.venueLengthMm / 2.0,
            y = project.venueWidthMm / 2.0,
            z = project.availableHeightMm * 0.35
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cadColors.canvasBackground)
            .testTag("cad_3d_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(project.id, visibleComponents.size) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        var moved = false
                        isDraggingOrbit = true

                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (zoom != 1f || pan != Offset.Zero) {
                                    moved = true
                                    zoomFactor = (zoomFactor * zoom).coerceIn(0.35f, 4.5f)
                                    panOffsetPx += pan
                                }
                                event.changes.forEach { it.consume() }
                            } else if (pressedCount == 1) {
                                val pan = event.calculatePan()
                                if (pan.getDistance() > 1.5f) {
                                    moved = true
                                    activePreset = null
                                    targetYaw = (targetYaw + pan.x * 0.36f) % 360f
                                    targetPitch = (targetPitch + pan.y * 0.28f).coerceIn(6f, 89f)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })

                        isDraggingOrbit = false

                        if (!moved) {
                            // Hit-test projected 3D centers for tap selection
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val tappedMesh = sceneMeshes
                                .map { mesh ->
                                    val proj = Cad3DRenderer.projectPoint(
                                        point = mesh.center3D,
                                        targetCenter = sceneCenter,
                                        yawDeg = smoothYaw,
                                        pitchDeg = smoothPitch,
                                        zoomFactor = zoomFactor,
                                        panOffsetPx = panOffsetPx,
                                        canvasWidthPx = w,
                                        canvasHeightPx = h,
                                        venueMaxSpanMm = venueMaxSpanMm,
                                        perspective = perspectiveMode
                                    )
                                    mesh to proj
                                }
                                .filter { (_, p) ->
                                    p.visible && hypot(
                                        (p.screen.x - startPos.x).toDouble(),
                                        (p.screen.y - startPos.y).toDouble()
                                    ) <= 44.0
                                }
                                .minByOrNull { (_, p) -> p.depth }

                            onSelectComponent(tappedMesh?.first?.component?.id)
                        }
                    }
                }
        ) {
            val cw = size.width
            val ch = size.height

            fun proj(pt: Point3D) = Cad3DRenderer.projectPoint(
                point = pt,
                targetCenter = sceneCenter,
                yawDeg = smoothYaw,
                pitchDeg = smoothPitch,
                zoomFactor = zoomFactor,
                panOffsetPx = panOffsetPx,
                canvasWidthPx = cw,
                canvasHeightPx = ch,
                venueMaxSpanMm = venueMaxSpanMm,
                perspective = perspectiveMode
            )

            // 1. Draw 3D Venue Floor Grid (Z = 0)
            val gridStepMm = (project.gridSpacingMm.coerceAtLeast(1524.0)).let { base ->
                if (venueMaxSpanMm / base > 24) venueMaxSpanMm / 16.0 else base
            }
            val cols = ceil(project.venueLengthMm / gridStepMm).toInt().coerceIn(1, 30)
            val rows = ceil(project.venueWidthMm / gridStepMm).toInt().coerceIn(1, 30)

            for (c in 0..cols) {
                val x = (c * gridStepMm).coerceAtMost(project.venueLengthMm)
                val pA = proj(Point3D(x, 0.0, 0.0))
                val pB = proj(Point3D(x, project.venueWidthMm, 0.0))
                if (pA.visible && pB.visible) {
                    drawLine(
                        color = if (c % 4 == 0) cadColors.gridMajor else cadColors.gridMinor,
                        start = pA.screen,
                        end = pB.screen,
                        strokeWidth = if (c % 4 == 0) 1.3f else 0.8f
                    )
                }
            }
            for (r in 0..rows) {
                val y = (r * gridStepMm).coerceAtMost(project.venueWidthMm)
                val pA = proj(Point3D(0.0, y, 0.0))
                val pB = proj(Point3D(project.venueLengthMm, y, 0.0))
                if (pA.visible && pB.visible) {
                    drawLine(
                        color = if (r % 4 == 0) cadColors.gridMajor else cadColors.gridMinor,
                        start = pA.screen,
                        end = pB.screen,
                        strokeWidth = if (r % 4 == 0) 1.3f else 0.8f
                    )
                }
            }

            // 2. Draw Venue Floor Perimeter & Clear-Height Envelope
            val f0 = proj(Point3D(0.0, 0.0, 0.0))
            val f1 = proj(Point3D(project.venueLengthMm, 0.0, 0.0))
            val f2 = proj(Point3D(project.venueLengthMm, project.venueWidthMm, 0.0))
            val f3 = proj(Point3D(0.0, project.venueWidthMm, 0.0))
            val floorCorners = listOf(f0 to f1, f1 to f2, f2 to f3, f3 to f0)
            for ((a, b) in floorCorners) {
                if (a.visible && b.visible) {
                    drawLine(cadColors.venueBorder, a.screen, b.screen, strokeWidth = 2.4f)
                }
            }

            val c0 = proj(Point3D(0.0, 0.0, project.availableHeightMm))
            val c1 = proj(Point3D(project.venueLengthMm, 0.0, project.availableHeightMm))
            val c2 = proj(Point3D(project.venueLengthMm, project.venueWidthMm, project.availableHeightMm))
            val c3 = proj(Point3D(0.0, project.venueWidthMm, project.availableHeightMm))
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            val ceilEdges = listOf(
                f0 to c0, f1 to c1, f2 to c2, f3 to c3,
                c0 to c1, c1 to c2, c2 to c3, c3 to c0
            )
            for ((a, b) in ceilEdges) {
                if (a.visible && b.visible) {
                    drawLine(
                        color = cadColors.venueBorder.copy(alpha = 0.25f),
                        start = a.screen,
                        end = b.screen,
                        strokeWidth = 1.0f,
                        pathEffect = dash
                    )
                }
            }

            // 3. Sort Component Meshes Back-to-Front (Painter's Algorithm)
            val sortedMeshes = sceneMeshes
                .map { mesh -> mesh to proj(mesh.center3D) }
                .sortedByDescending { (_, centerProj) -> centerProj.depth }

            for ((mesh, centerProj) in sortedMeshes) {
                val isSelected = mesh.component.id in selectedIds
                val strokeBase = if (isSelected) cadColors.selectionGlow else cadColors.trussStroke

                // Shaded faces
                for (q in mesh.quads) {
                    val qp0 = proj(q.p0)
                    val qp1 = proj(q.p1)
                    val qp2 = proj(q.p2)
                    val qp3 = proj(q.p3)
                    if (qp0.visible && qp1.visible && qp2.visible && qp3.visible) {
                        val path = Path().apply {
                            moveTo(qp0.screen.x, qp0.screen.y)
                            lineTo(qp1.screen.x, qp1.screen.y)
                            lineTo(qp2.screen.x, qp2.screen.y)
                            lineTo(qp3.screen.x, qp3.screen.y)
                            close()
                        }
                        drawPath(
                            path = path,
                            color = strokeBase.copy(alpha = if (isSelected) (q.fillAlpha + 0.12f).coerceAtMost(0.45f) else q.fillAlpha)
                        )
                        drawPath(
                            path = path,
                            color = strokeBase.copy(alpha = q.borderAlpha),
                            style = Stroke(width = if (isSelected) 2.2f else 1.3f)
                        )
                    }
                }

                // Architectural wireframe chords & diagonal lacing
                for (edge in mesh.edges) {
                    val ea = proj(edge.a)
                    val eb = proj(edge.b)
                    if (ea.visible && eb.visible) {
                        drawLine(
                            color = strokeBase.copy(alpha = edge.alpha),
                            start = ea.screen,
                            end = eb.screen,
                            strokeWidth = if (isSelected) edge.strokeWidth + 0.8f else edge.strokeWidth
                        )
                    }
                }

                if (isSelected && centerProj.visible) {
                    val label = "${mesh.component.name} (${displayUnit.formatMm(mesh.component.lengthMm)} $unitSymbol)"
                    val measured = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cadColors.selectionBadgeText
                        )
                    )
                    val bx = (centerProj.screen.x - measured.size.width / 2f - 6f)
                        .coerceIn(6f, (cw - measured.size.width - 18f).coerceAtLeast(6f))
                    val by = (centerProj.screen.y - 28f).coerceIn(6f, (ch - 30f).coerceAtLeast(6f))
                    drawRoundRect(
                        color = cadColors.selectionBadgeBg,
                        topLeft = Offset(bx, by),
                        size = Size(measured.size.width + 12f, measured.size.height + 6f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                    )
                    drawText(measured, topLeft = Offset(bx + 6f, by + 3f))
                }
            }
        }

        // Top Camera Preset Bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Camera3DPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = activePreset == preset,
                            onClick = {
                                activePreset = preset
                                targetYaw = preset.yawDeg
                                targetPitch = preset.pitchDeg
                                perspectiveMode = preset.perspective
                                panOffsetPx = Offset.Zero
                            },
                            label = { Text(stringResource(preset.labelRes)) },
                            modifier = Modifier.testTag("cam_3d_${preset.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.hint_3d_orbit),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Bottom-Right 3D Zoom & Reset Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = { zoomFactor = (zoomFactor * 1.22f).coerceIn(0.35f, 4.5f) },
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_3d_zoom_in")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cad_zoom_in))
            }
            FilledTonalIconButton(
                onClick = { zoomFactor = (zoomFactor * 0.82f).coerceIn(0.35f, 4.5f) },
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_3d_zoom_out")
            ) {
                Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.cad_zoom_out))
            }
            FilledTonalIconButton(
                onClick = {
                    activePreset = Camera3DPreset.ISOMETRIC
                    targetYaw = Camera3DPreset.ISOMETRIC.yawDeg
                    targetPitch = Camera3DPreset.ISOMETRIC.pitchDeg
                    perspectiveMode = false
                    zoomFactor = 1.0f
                    panOffsetPx = Offset.Zero
                },
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_3d_reset")
            ) {
                Icon(
                    Icons.Default.CenterFocusStrong,
                    contentDescription = stringResource(R.string.cad_fit_venue)
                )
            }
        }
    }
}
