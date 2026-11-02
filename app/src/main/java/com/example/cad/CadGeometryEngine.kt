package com.example.cad

import androidx.compose.ui.geometry.Offset
import com.example.data.local.StructuralComponentEntity
import com.example.model.AlignmentMode
import com.example.model.ComponentCategory
import com.example.model.MaterialGrade
import com.example.model.MeasurementReadout
import com.example.model.SnapResult
import com.example.model.SnapType
import com.example.model.StructuralLayer
import com.example.model.WorldPoint
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin

data class ViewportState(
    val scalePxPerMm: Float = 0.06f,
    val panOffsetPx: Offset = Offset(80f, 80f)
) {
    fun worldToScreen(xMm: Double, yMm: Double): Offset {
        return Offset(
            x = (xMm * scalePxPerMm + panOffsetPx.x).toFloat(),
            y = (yMm * scalePxPerMm + panOffsetPx.y).toFloat()
        )
    }

    fun screenToWorld(screenOffset: Offset): WorldPoint {
        val safeScale = scalePxPerMm.coerceAtLeast(0.001f)
        return WorldPoint(
            xMm = ((screenOffset.x - panOffsetPx.x) / safeScale).toDouble(),
            yMm = ((screenOffset.y - panOffsetPx.y) / safeScale).toDouble()
        )
    }

    companion object {
        const val MIN_SCALE = 0.003f
        const val MAX_SCALE = 2.0f

        fun fitVenue(
            canvasWidthPx: Float,
            canvasHeightPx: Float,
            venueLengthMm: Double,
            venueWidthMm: Double,
            paddingPx: Float = 72f
        ): ViewportState {
            if (canvasWidthPx <= 0f || canvasHeightPx <= 0f || venueLengthMm <= 0.0 || venueWidthMm <= 0.0) {
                return ViewportState()
            }
            val availW = (canvasWidthPx - paddingPx * 2f).coerceAtLeast(120f)
            val availH = (canvasHeightPx - paddingPx * 2f).coerceAtLeast(120f)
            val scaleX = (availW / venueLengthMm).toFloat()
            val scaleY = (availH / venueWidthMm).toFloat()
            val scale = min(scaleX, scaleY).coerceIn(MIN_SCALE, MAX_SCALE)
            val drawnW = (venueLengthMm * scale).toFloat()
            val drawnH = (venueWidthMm * scale).toFloat()
            val offsetX = (canvasWidthPx - drawnW) / 2f
            val offsetY = (canvasHeightPx - drawnH) / 2f
            return ViewportState(
                scalePxPerMm = scale,
                panOffsetPx = Offset(offsetX, offsetY)
            )
        }
    }
}

object CadGeometryEngine {

    fun normalizeAngleDeg(angle: Double): Double {
        val mod = angle % 360.0
        return if (mod < 0.0) mod + 360.0 else mod
    }

    fun getComponentCornersMm(component: StructuralComponentEntity): List<WorldPoint> {
        val hl = component.lengthMm / 2.0
        val hw = component.widthMm / 2.0
        val rad = Math.toRadians(component.rotationDeg)
        val cosA = cos(rad)
        val sinA = sin(rad)

        val localCorners = listOf(
            Pair(-hl, -hw),
            Pair(hl, -hw),
            Pair(hl, hw),
            Pair(-hl, hw)
        )
        return localCorners.map { (lx, ly) ->
            WorldPoint(
                xMm = component.xMm + lx * cosA - ly * sinA,
                yMm = component.yMm + lx * sinA + ly * cosA
            )
        }
    }

    fun getComponentAxisSegment(component: StructuralComponentEntity): Pair<WorldPoint, WorldPoint> {
        val hl = component.lengthMm / 2.0
        val rad = Math.toRadians(component.rotationDeg)
        val cosA = cos(rad)
        val sinA = sin(rad)
        return Pair(
            WorldPoint(component.xMm - hl * cosA, component.yMm - hl * sinA),
            WorldPoint(component.xMm + hl * cosA, component.yMm + hl * sinA)
        )
    }

    fun getConnectionNodesMm(component: StructuralComponentEntity): List<Pair<WorldPoint, SnapType>> {
        val hl = component.lengthMm / 2.0
        val hw = component.widthMm / 2.0
        val rad = Math.toRadians(component.rotationDeg)
        val cosA = cos(rad)
        val sinA = sin(rad)

        val startEndplate = WorldPoint(component.xMm - hl * cosA, component.yMm - hl * sinA)
        val endEndplate = WorldPoint(component.xMm + hl * cosA, component.yMm + hl * sinA)
        val center = WorldPoint(component.xMm, component.yMm)
        val topMid = WorldPoint(component.xMm + hw * sinA, component.yMm - hw * cosA)
        val bottomMid = WorldPoint(component.xMm - hw * sinA, component.yMm + hw * cosA)

        return listOf(
            startEndplate to SnapType.ENDPOINT,
            endEndplate to SnapType.ENDPOINT,
            center to SnapType.MIDPOINT,
            topMid to SnapType.MIDPOINT,
            bottomMid to SnapType.MIDPOINT
        )
    }

    /**
     * Computes geometric intersection point between two finite 2D line segments, if any.
     */
    fun segmentIntersection(
        a1: WorldPoint,
        a2: WorldPoint,
        b1: WorldPoint,
        b2: WorldPoint
    ): WorldPoint? {
        val d1x = a2.xMm - a1.xMm
        val d1y = a2.yMm - a1.yMm
        val d2x = b2.xMm - b1.xMm
        val d2y = b2.yMm - b1.yMm
        val denom = d1x * d2y - d1y * d2x
        if (abs(denom) < 1e-6) return null

        val dx = b1.xMm - a1.xMm
        val dy = b1.yMm - a1.yMm
        val t = (dx * d2y - dy * d2x) / denom
        val u = (dx * d1y - dy * d1x) / denom

        return if (t in 0.0..1.0 && u in 0.0..1.0) {
            WorldPoint(a1.xMm + t * d1x, a1.yMm + t * d1y)
        } else {
            null
        }
    }

    private fun computeIntersections(components: List<StructuralComponentEntity>): List<WorldPoint> {
        if (components.size < 2 || components.size > 60) return emptyList()
        val results = mutableListOf<WorldPoint>()
        val segments = components.map { getComponentAxisSegment(it) }
        for (i in segments.indices) {
            for (j in i + 1 until segments.size) {
                val pt = segmentIntersection(
                    segments[i].first,
                    segments[i].second,
                    segments[j].first,
                    segments[j].second
                )
                if (pt != null) results.add(pt)
            }
        }
        return results
    }

    fun hitTestComponent(
        worldPoint: WorldPoint,
        component: StructuralComponentEntity,
        extraToleranceMm: Double
    ): Boolean {
        val cat = ComponentCategory.fromKey(component.category)
        if (cat == ComponentCategory.CIRCULAR_TRUSS || cat == ComponentCategory.CHANDELIER) {
            val radius = component.lengthMm / 2.0
            val dist = hypot(worldPoint.xMm - component.xMm, worldPoint.yMm - component.yMm)
            return dist <= radius + extraToleranceMm
        }
        val dx = worldPoint.xMm - component.xMm
        val dy = worldPoint.yMm - component.yMm
        val rad = Math.toRadians(-component.rotationDeg)
        val localX = dx * cos(rad) - dy * sin(rad)
        val localY = dx * sin(rad) + dy * cos(rad)

        val halfL = (component.lengthMm / 2.0) + extraToleranceMm
        val halfW = (component.widthMm / 2.0) + extraToleranceMm
        return abs(localX) <= halfL && abs(localY) <= halfW
    }

    fun isComponentInsideWorldRect(
        component: StructuralComponentEntity,
        p1: WorldPoint,
        p2: WorldPoint
    ): Boolean {
        val minX = minOf(p1.xMm, p2.xMm)
        val maxX = maxOf(p1.xMm, p2.xMm)
        val minY = minOf(p1.yMm, p2.yMm)
        val maxY = maxOf(p1.yMm, p2.yMm)
        return component.xMm in minX..maxX && component.yMm in minY..maxY
    }

    /**
     * Snaps a world point to Endpoints, Midpoints, Intersections, or Grid (ONLY when snapToGrid is true).
     * When snapToGrid is false, returns the exact continuous rawPoint so trusses can be placed at ANY preferred distance.
     */
    fun snapWorldPoint(
        rawPoint: WorldPoint,
        gridSpacingMm: Double,
        snapToGrid: Boolean,
        snapToNodes: Boolean,
        otherComponents: List<StructuralComponentEntity>,
        nodeSnapRadiusMm: Double
    ): SnapResult {
        if (snapToNodes && otherComponents.isNotEmpty()) {
            var bestNode: WorldPoint? = null
            var bestType = SnapType.NONE
            var bestDist = nodeSnapRadiusMm

            for (comp in otherComponents) {
                for ((node, type) in getConnectionNodesMm(comp)) {
                    val d = hypot(rawPoint.xMm - node.xMm, rawPoint.yMm - node.yMm)
                    if (d <= bestDist) {
                        bestDist = d
                        bestNode = node
                        bestType = type
                    }
                }
            }
            for (inter in computeIntersections(otherComponents)) {
                val d = hypot(rawPoint.xMm - inter.xMm, rawPoint.yMm - inter.yMm)
                if (d <= bestDist) {
                    bestDist = d
                    bestNode = inter
                    bestType = SnapType.INTERSECTION
                }
            }
            if (bestNode != null) {
                return SnapResult(bestNode, bestType)
            }
        }

        if (snapToGrid && gridSpacingMm > 1.0) {
            val snappedX = (rawPoint.xMm / gridSpacingMm).roundToLong() * gridSpacingMm
            val snappedY = (rawPoint.yMm / gridSpacingMm).roundToLong() * gridSpacingMm
            return SnapResult(WorldPoint(snappedX, snappedY), SnapType.GRID)
        }

        // Continuous millimetre-accurate free movement!
        return SnapResult(rawPoint, SnapType.NONE)
    }

    fun snapDraggedComponentCenter(
        proposedCenter: WorldPoint,
        movingComponent: StructuralComponentEntity,
        gridSpacingMm: Double,
        snapToGrid: Boolean,
        snapToNodes: Boolean,
        otherComponents: List<StructuralComponentEntity>,
        nodeSnapRadiusMm: Double
    ): SnapResult {
        if (snapToNodes && otherComponents.isNotEmpty()) {
            val hl = movingComponent.lengthMm / 2.0
            val rad = Math.toRadians(movingComponent.rotationDeg)
            val offsetX = hl * cos(rad)
            val offsetY = hl * sin(rad)

            val anchorOffsets = listOf(
                Pair(-offsetX, -offsetY),
                Pair(offsetX, offsetY),
                Pair(0.0, 0.0)
            )

            var bestCenter: WorldPoint? = null
            var bestType = SnapType.NONE
            var bestDist = nodeSnapRadiusMm

            for ((ax, ay) in anchorOffsets) {
                val anchorWorldX = proposedCenter.xMm + ax
                val anchorWorldY = proposedCenter.yMm + ay
                for (other in otherComponents) {
                    for ((targetNode, type) in getConnectionNodesMm(other)) {
                        val d = hypot(anchorWorldX - targetNode.xMm, anchorWorldY - targetNode.yMm)
                        if (d <= bestDist) {
                            bestDist = d
                            bestCenter = WorldPoint(targetNode.xMm - ax, targetNode.yMm - ay)
                            bestType = type
                        }
                    }
                }
            }
            if (bestCenter != null) {
                return SnapResult(bestCenter, bestType)
            }
        }

        return snapWorldPoint(
            rawPoint = proposedCenter,
            gridSpacingMm = gridSpacingMm,
            snapToGrid = snapToGrid,
            snapToNodes = false,
            otherComponents = emptyList(),
            nodeSnapRadiusMm = nodeSnapRadiusMm
        )
    }

    fun alignComponents(
        allComponents: List<StructuralComponentEntity>,
        selectedIds: Set<String>,
        mode: AlignmentMode
    ): List<StructuralComponentEntity> {
        val targets = allComponents.filter { it.id in selectedIds }
        if (targets.size < 2) return allComponents

        val minX = targets.minOf { c -> getComponentCornersMm(c).minOf { it.xMm } }
        val maxX = targets.maxOf { c -> getComponentCornersMm(c).maxOf { it.xMm } }
        val minY = targets.minOf { c -> getComponentCornersMm(c).minOf { it.yMm } }
        val maxY = targets.maxOf { c -> getComponentCornersMm(c).maxOf { it.yMm } }
        val midX = (minX + maxX) / 2.0
        val midY = (minY + maxY) / 2.0

        return allComponents.map { comp ->
            if (comp.id !in selectedIds) {
                comp
            } else {
                val corners = getComponentCornersMm(comp)
                val cMinX = corners.minOf { it.xMm }
                val cMaxX = corners.maxOf { it.xMm }
                val cMinY = corners.minOf { it.yMm }
                val cMaxY = corners.maxOf { it.yMm }
                when (mode) {
                    AlignmentMode.LEFT -> comp.copy(xMm = comp.xMm + (minX - cMinX))
                    AlignmentMode.CENTER_X -> comp.copy(xMm = midX)
                    AlignmentMode.RIGHT -> comp.copy(xMm = comp.xMm + (maxX - cMaxX))
                    AlignmentMode.TOP -> comp.copy(yMm = comp.yMm + (minY - cMinY))
                    AlignmentMode.MIDDLE_Y -> comp.copy(yMm = midY)
                    AlignmentMode.BOTTOM -> comp.copy(yMm = comp.yMm + (maxY - cMaxY))
                }
            }
        }
    }

    fun isComponentWithinVenue(
        component: StructuralComponentEntity,
        venueLengthMm: Double,
        venueWidthMm: Double,
        epsilonMm: Double = 2.0
    ): Boolean {
        return getComponentCornersMm(component).all { corner ->
            corner.xMm >= -epsilonMm &&
                corner.yMm >= -epsilonMm &&
                corner.xMm <= venueLengthMm + epsilonMm &&
                corner.yMm <= venueWidthMm + epsilonMm
        }
    }

    fun computeMeasurement(start: WorldPoint, end: WorldPoint): MeasurementReadout {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val dist = hypot(dx, dy)
        val deg = normalizeAngleDeg(Math.toDegrees(atan2(dy, dx)))
        return MeasurementReadout(
            startMm = start,
            endMm = end,
            distanceMm = dist,
            deltaXMm = abs(dx),
            deltaYMm = abs(dy),
            angleDeg = deg
        )
    }

    fun buildRectangularTrussFrame(
        projectId: String,
        startCorner: WorldPoint,
        endCorner: WorldPoint,
        crossSectionMm: Double = 304.8,
        heightMm: Double = 304.8,
        zElevationMm: Double = 3657.6,
        layer: StructuralLayer = StructuralLayer.OUTER_STRUCTURE,
        material: MaterialGrade = MaterialGrade.ALUMINIUM,
        labelPrefix: String = "Square Box Truss"
    ): List<StructuralComponentEntity> {
        val minX = minOf(startCorner.xMm, endCorner.xMm)
        val maxX = maxOf(startCorner.xMm, endCorner.xMm)
        val minY = minOf(startCorner.yMm, endCorner.yMm)
        val maxY = maxOf(startCorner.yMm, endCorner.yMm)

        val spanX = maxX - minX
        val spanY = maxY - minY
        if (spanX < 200.0 || spanY < 200.0) return emptyList()

        val groupId = UUID.randomUUID().toString()
        val topTruss = StructuralComponentEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            profileId = null,
            name = labelPrefix,
            category = ComponentCategory.SQUARE_BOX_TRUSS.key,
            xMm = (minX + maxX) / 2.0,
            yMm = minY,
            zElevationMm = zElevationMm,
            lengthMm = spanX,
            widthMm = crossSectionMm,
            heightMm = heightMm,
            rotationDeg = 0.0,
            materialGrade = material.key,
            layer = layer.key,
            groupId = groupId
        )
        val bottomTruss = topTruss.copy(id = UUID.randomUUID().toString(), yMm = maxY)
        val leftTruss = StructuralComponentEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            profileId = null,
            name = labelPrefix,
            category = ComponentCategory.SQUARE_BOX_TRUSS.key,
            xMm = minX,
            yMm = (minY + maxY) / 2.0,
            zElevationMm = zElevationMm,
            lengthMm = spanY,
            widthMm = crossSectionMm,
            heightMm = heightMm,
            rotationDeg = 90.0,
            materialGrade = material.key,
            layer = layer.key,
            groupId = groupId
        )
        val rightTruss = leftTruss.copy(id = UUID.randomUUID().toString(), xMm = maxX)
        return listOf(topTruss, bottomTruss, leftTruss, rightTruss)
    }

    /**
     * Generates a complete multi-level Inner + Outer Gazebo / Mandap assembly:
     * - Outer Square Box Truss Frame (OUTER_STRUCTURE layer)
     * - Inner Square Box Truss Mandap Frame (INNER_STRUCTURE layer)
     * - 4 Outer Corner Vertical Pillars + 4 Inner Mandap Pillars (PILLARS layer)
     * - 2 Diagonal/Cross Roof Rafter Beams (ROOF layer)
     */
    fun buildCompleteGazeboAssembly(
        projectId: String,
        centerXMm: Double,
        centerYMm: Double,
        outerLengthMm: Double,
        outerWidthMm: Double,
        innerLengthMm: Double,
        innerWidthMm: Double,
        pillarHeightMm: Double,
        trussCrossSectionMm: Double = 304.8,
        material: MaterialGrade = MaterialGrade.ALUMINIUM
    ): List<StructuralComponentEntity> {
        val result = mutableListOf<StructuralComponentEntity>()
        val oHalfL = outerLengthMm / 2.0
        val oHalfW = outerWidthMm / 2.0
        val outerMin = WorldPoint(centerXMm - oHalfL, centerYMm - oHalfW)
        val outerMax = WorldPoint(centerXMm + oHalfL, centerYMm + oHalfW)

        // 1. Outer Frame
        result += buildRectangularTrussFrame(
            projectId = projectId,
            startCorner = outerMin,
            endCorner = outerMax,
            crossSectionMm = trussCrossSectionMm,
            heightMm = trussCrossSectionMm,
            zElevationMm = pillarHeightMm,
            layer = StructuralLayer.OUTER_STRUCTURE,
            material = material,
            labelPrefix = "Outer Box Truss"
        )

        // 2. Outer 4 Pillars
        val outerCorners = listOf(
            WorldPoint(outerMin.xMm, outerMin.yMm),
            WorldPoint(outerMax.xMm, outerMin.yMm),
            WorldPoint(outerMax.xMm, outerMax.yMm),
            WorldPoint(outerMin.xMm, outerMax.yMm)
        )
        for (c in outerCorners) {
            result += StructuralComponentEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                profileId = null,
                name = "Outer Truss Pillar",
                category = ComponentCategory.PILLAR.key,
                xMm = c.xMm,
                yMm = c.yMm,
                zElevationMm = 0.0,
                lengthMm = trussCrossSectionMm * 1.25,
                widthMm = trussCrossSectionMm * 1.25,
                heightMm = pillarHeightMm,
                rotationDeg = 0.0,
                materialGrade = material.key,
                layer = StructuralLayer.PILLARS.key
            )
        }

        // 3. Inner Mandap Frame & Pillars (if inner dimensions are positive and smaller than outer)
        if (innerLengthMm >= 600.0 && innerWidthMm >= 600.0) {
            val iHalfL = innerLengthMm / 2.0
            val iHalfW = innerWidthMm / 2.0
            val innerMin = WorldPoint(centerXMm - iHalfL, centerYMm - iHalfW)
            val innerMax = WorldPoint(centerXMm + iHalfL, centerYMm + iHalfW)
            val innerZ = (pillarHeightMm * 0.85).coerceAtLeast(2438.4)

            result += buildRectangularTrussFrame(
                projectId = projectId,
                startCorner = innerMin,
                endCorner = innerMax,
                crossSectionMm = trussCrossSectionMm,
                heightMm = trussCrossSectionMm,
                zElevationMm = innerZ,
                layer = StructuralLayer.INNER_STRUCTURE,
                material = material,
                labelPrefix = "Inner Mandap Truss"
            )

            val innerCorners = listOf(
                WorldPoint(innerMin.xMm, innerMin.yMm),
                WorldPoint(innerMax.xMm, innerMin.yMm),
                WorldPoint(innerMax.xMm, innerMax.yMm),
                WorldPoint(innerMin.xMm, innerMax.yMm)
            )
            for (ic in innerCorners) {
                result += StructuralComponentEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    profileId = null,
                    name = "Inner Mandap Pillar",
                    category = ComponentCategory.PILLAR.key,
                    xMm = ic.xMm,
                    yMm = ic.yMm,
                    zElevationMm = 0.0,
                    lengthMm = trussCrossSectionMm,
                    widthMm = trussCrossSectionMm,
                    heightMm = innerZ,
                    rotationDeg = 0.0,
                    materialGrade = material.key,
                    layer = StructuralLayer.PILLARS.key
                )
            }
        }

        // 4. Center Cross Roof Beams
        result += StructuralComponentEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            profileId = null,
            name = "Center Roof Truss Span",
            category = ComponentCategory.ROOF_FRAME.key,
            xMm = centerXMm,
            yMm = centerYMm,
            zElevationMm = pillarHeightMm + trussCrossSectionMm,
            lengthMm = outerLengthMm,
            widthMm = trussCrossSectionMm,
            heightMm = trussCrossSectionMm,
            rotationDeg = 0.0,
            materialGrade = material.key,
            layer = StructuralLayer.ROOF.key
        )
        result += StructuralComponentEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            profileId = null,
            name = "Cross Roof Truss Span",
            category = ComponentCategory.ROOF_FRAME.key,
            xMm = centerXMm,
            yMm = centerYMm,
            zElevationMm = pillarHeightMm + trussCrossSectionMm,
            lengthMm = outerWidthMm,
            widthMm = trussCrossSectionMm,
            heightMm = trussCrossSectionMm,
            rotationDeg = 90.0,
            materialGrade = material.key,
            layer = StructuralLayer.ROOF.key
        )

        val assemblyGroupId = UUID.randomUUID().toString()
        return result.map { it.copy(groupId = assemblyGroupId) }
    }
}
