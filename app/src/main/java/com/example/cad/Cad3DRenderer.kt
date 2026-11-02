package com.example.cad

import androidx.compose.ui.geometry.Offset
import com.example.data.local.ProjectEntity
import com.example.data.local.StructuralComponentEntity
import com.example.model.ComponentCategory
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class Point3D(
    val x: Double,
    val y: Double,
    val z: Double
)

data class ProjectedPoint(
    val screen: Offset,
    val depth: Double,
    val visible: Boolean = true
)

data class WireEdge3D(
    val a: Point3D,
    val b: Point3D,
    val strokeWidth: Float = 1.6f,
    val alpha: Float = 1f
)

data class ShadedQuad3D(
    val p0: Point3D,
    val p1: Point3D,
    val p2: Point3D,
    val p3: Point3D,
    val fillAlpha: Float,
    val borderAlpha: Float = 0.85f
)

data class Component3DMesh(
    val component: StructuralComponentEntity,
    val center3D: Point3D,
    val quads: List<ShadedQuad3D>,
    val edges: List<WireEdge3D>
)

object Cad3DRenderer {

    /**
     * Projects a 3D world point (in millimetres) onto the 2D screen canvas.
     * World axes: X = Venue Length (left-to-right), Y = Venue Width (front-to-back), Z = Elevation (upwards).
     */
    fun projectPoint(
        point: Point3D,
        targetCenter: Point3D,
        yawDeg: Float,
        pitchDeg: Float,
        zoomFactor: Float,
        panOffsetPx: Offset,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        venueMaxSpanMm: Double,
        perspective: Boolean
    ): ProjectedPoint {
        val dx = point.x - targetCenter.x
        val dy = point.y - targetCenter.y
        val dz = point.z - targetCenter.z

        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.coerceIn(4f, 89f).toDouble())

        // Rotate around vertical Z axis (yaw)
        val rx = dx * cos(yawRad) - dy * sin(yawRad)
        val ry = dx * sin(yawRad) + dy * cos(yawRad)
        val rz = dz

        // Tilt camera by pitch
        val camX = rx
        val camY = rz * cos(pitchRad) - ry * sin(pitchRad)
        val camDepth = rz * sin(pitchRad) + ry * cos(pitchRad)

        val baseScale = (min(canvasWidthPx, canvasHeightPx) * 0.68f / venueMaxSpanMm.coerceAtLeast(2000.0)) * zoomFactor

        return if (perspective) {
            val cameraDistanceMm = venueMaxSpanMm.coerceAtLeast(4000.0) * 2.1
            val denom = (cameraDistanceMm + camDepth).coerceAtLeast(300.0)
            val perspFactor = cameraDistanceMm / denom
            val sx = (canvasWidthPx / 2f) + panOffsetPx.x + (camX * baseScale * perspFactor).toFloat()
            val sy = (canvasHeightPx * 0.54f) + panOffsetPx.y - (camY * baseScale * perspFactor).toFloat()
            ProjectedPoint(
                screen = Offset(sx, sy),
                depth = camDepth,
                visible = cameraDistanceMm + camDepth > 350.0
            )
        } else {
            val sx = (canvasWidthPx / 2f) + panOffsetPx.x + (camX * baseScale).toFloat()
            val sy = (canvasHeightPx * 0.54f) + panOffsetPx.y - (camY * baseScale).toFloat()
            ProjectedPoint(
                screen = Offset(sx, sy),
                depth = camDepth,
                visible = true
            )
        }
    }

    /**
     * Resolves canonical 3D base elevation Z and top Z for any component placed in 2D or 3D,
     * ensuring 2D-placed trusses automatically sit at realistic rigging height when Z is 0.
     */
    fun resolveElevationRangeMm(
        comp: StructuralComponentEntity,
        project: ProjectEntity,
        defaultRiggingHeightMm: Double
    ): Pair<Double, Double> {
        val cat = ComponentCategory.fromKey(comp.category)
        val explicitZ = comp.zElevationMm
        return when (cat) {
            ComponentCategory.PILLAR,
            ComponentCategory.STAGE_PLATFORM,
            ComponentCategory.ENTRY_GATE,
            ComponentCategory.FURNITURE -> {
                val z0 = explicitZ.coerceAtLeast(0.0)
                Pair(z0, z0 + comp.heightMm.coerceAtLeast(150.0))
            }

            ComponentCategory.SQUARE_BOX_TRUSS,
            ComponentCategory.BEAM,
            ComponentCategory.CORNER_JUNCTION -> {
                val z0 = if (explicitZ > 10.0) explicitZ else defaultRiggingHeightMm
                Pair(z0, z0 + comp.heightMm.coerceAtLeast(200.0))
            }

            ComponentCategory.ROOF_FRAME,
            ComponentCategory.CIRCULAR_TRUSS -> {
                val z0 = if (explicitZ > 10.0) explicitZ else (defaultRiggingHeightMm + 304.8)
                Pair(z0, z0 + comp.heightMm.coerceAtLeast(250.0))
            }

            ComponentCategory.CHANDELIER -> {
                val h = comp.heightMm.coerceAtLeast(600.0)
                val zTop = if (explicitZ > 10.0) explicitZ + h else defaultRiggingHeightMm
                Pair((zTop - h).coerceAtLeast(600.0), zTop)
            }

            ComponentCategory.LIGHTING,
            ComponentCategory.FLORAL_DECOR -> {
                val h = comp.heightMm.coerceAtLeast(250.0)
                val z0 = if (explicitZ > 10.0) explicitZ else (defaultRiggingHeightMm - h).coerceAtLeast(1200.0)
                Pair(z0, z0 + h)
            }

            ComponentCategory.DECORATION,
            ComponentCategory.DECOR_PANEL,
            ComponentCategory.LED_SCREEN -> {
                val z0 = explicitZ.coerceAtLeast(0.0)
                val h = comp.heightMm.coerceAtLeast(1800.0)
                Pair(z0, min(z0 + h, max(project.availableHeightMm, defaultRiggingHeightMm)))
            }
        }
    }

    fun buildSceneMeshes(
        project: ProjectEntity,
        components: List<StructuralComponentEntity>
    ): List<Component3DMesh> {
        val highestPillarMm = components
            .filter { ComponentCategory.fromKey(it.category) == ComponentCategory.PILLAR }
            .maxOfOrNull { it.heightMm }
        val defaultRiggingZ = highestPillarMm
            ?: (project.availableHeightMm * 0.75).coerceIn(2743.2, 4876.8)

        return components.map { comp ->
            val (z0, z1) = resolveElevationRangeMm(comp, project, defaultRiggingZ)
            val cat = ComponentCategory.fromKey(comp.category)
            when (cat) {
                ComponentCategory.CIRCULAR_TRUSS,
                ComponentCategory.CHANDELIER,
                ComponentCategory.FURNITURE -> buildCircularMesh(comp, z0, z1, cat)
                ComponentCategory.ENTRY_GATE -> buildEntryGateMesh(comp, z0, z1)
                else -> buildBoxOrTrussMesh(comp, z0, z1, cat)
            }
        }
    }

    private fun localToWorld(
        cx: Double,
        cy: Double,
        rotRad: Double,
        lx: Double,
        ly: Double,
        z: Double
    ): Point3D {
        val cosA = cos(rotRad)
        val sinA = sin(rotRad)
        return Point3D(
            x = cx + lx * cosA - ly * sinA,
            y = cy + lx * sinA + ly * cosA,
            z = z
        )
    }

    private fun buildBoxOrTrussMesh(
        comp: StructuralComponentEntity,
        z0: Double,
        z1: Double,
        cat: ComponentCategory
    ): Component3DMesh {
        val hl = comp.lengthMm / 2.0
        val hw = comp.widthMm / 2.0
        val rad = Math.toRadians(comp.rotationDeg)

        val b0 = localToWorld(comp.xMm, comp.yMm, rad, -hl, -hw, z0)
        val b1 = localToWorld(comp.xMm, comp.yMm, rad, hl, -hw, z0)
        val b2 = localToWorld(comp.xMm, comp.yMm, rad, hl, hw, z0)
        val b3 = localToWorld(comp.xMm, comp.yMm, rad, -hl, hw, z0)

        val t0 = b0.copy(z = z1)
        val t1 = b1.copy(z = z1)
        val t2 = b2.copy(z = z1)
        val t3 = b3.copy(z = z1)

        val edges = mutableListOf<WireEdge3D>()
        val quads = mutableListOf<ShadedQuad3D>()

        val isTrussLike = cat == ComponentCategory.SQUARE_BOX_TRUSS ||
            cat == ComponentCategory.BEAM ||
            cat == ComponentCategory.ROOF_FRAME ||
            cat == ComponentCategory.CORNER_JUNCTION

        if (isTrussLike) {
            // 4 longitudinal chords + end frames
            val chordW = 2.0f
            edges += WireEdge3D(b0, b1, chordW)
            edges += WireEdge3D(b3, b2, chordW)
            edges += WireEdge3D(t0, t1, chordW)
            edges += WireEdge3D(t3, t2, chordW)

            // End frames
            edges += listOf(
                WireEdge3D(b0, b3, 1.6f), WireEdge3D(b3, t3, 1.6f), WireEdge3D(t3, t0, 1.6f), WireEdge3D(t0, b0, 1.6f),
                WireEdge3D(b1, b2, 1.6f), WireEdge3D(b2, t2, 1.6f), WireEdge3D(t2, t1, 1.6f), WireEdge3D(t1, b1, 1.6f)
            )

            // Subtle translucent top & side web shading
            quads += ShadedQuad3D(t0, t1, t2, t3, fillAlpha = 0.08f, borderAlpha = 0.35f)

            // 3D Diagonal Warren Lacing along front, back & top chords
            val bayTargetMm = (comp.widthMm * 1.4).coerceAtLeast(350.0)
            val bays = (comp.lengthMm / bayTargetMm).toInt().coerceIn(2, 24)
            for (i in 0 until bays) {
                val f0 = i.toDouble() / bays
                val f1 = (i + 1).toDouble() / bays
                val lx0 = -hl + comp.lengthMm * f0
                val lx1 = -hl + comp.lengthMm * f1

                val zStart = if (i % 2 == 0) z0 else z1
                val zEnd = if (i % 2 == 0) z1 else z0
                val frontA = localToWorld(comp.xMm, comp.yMm, rad, lx0, -hw, zStart)
                val frontB = localToWorld(comp.xMm, comp.yMm, rad, lx1, -hw, zEnd)
                val backA = localToWorld(comp.xMm, comp.yMm, rad, lx0, hw, zStart)
                val backB = localToWorld(comp.xMm, comp.yMm, rad, lx1, hw, zEnd)
                edges += WireEdge3D(frontA, frontB, 1.1f, alpha = 0.72f)
                edges += WireEdge3D(backA, backB, 1.1f, alpha = 0.72f)

                val yStart = if (i % 2 == 0) -hw else hw
                val yEnd = if (i % 2 == 0) hw else -hw
                val topA = localToWorld(comp.xMm, comp.yMm, rad, lx0, yStart, z1)
                val topB = localToWorld(comp.xMm, comp.yMm, rad, lx1, yEnd, z1)
                edges += WireEdge3D(topA, topB, 1.0f, alpha = 0.65f)
            }
        } else if (cat == ComponentCategory.PILLAR) {
            // Vertical truss tower with baseplate + X bracing
            val bp = 1.35
            val pb0 = localToWorld(comp.xMm, comp.yMm, rad, -hl * bp, -hw * bp, z0)
            val pb1 = localToWorld(comp.xMm, comp.yMm, rad, hl * bp, -hw * bp, z0)
            val pb2 = localToWorld(comp.xMm, comp.yMm, rad, hl * bp, hw * bp, z0)
            val pb3 = localToWorld(comp.xMm, comp.yMm, rad, -hl * bp, hw * bp, z0)
            quads += ShadedQuad3D(pb0, pb1, pb2, pb3, fillAlpha = 0.22f, borderAlpha = 0.9f)

            edges += listOf(
                WireEdge3D(b0, t0, 2.2f),
                WireEdge3D(b1, t1, 2.2f),
                WireEdge3D(b2, t2, 2.2f),
                WireEdge3D(b3, t3, 2.2f),
                WireEdge3D(t0, t1, 1.8f),
                WireEdge3D(t1, t2, 1.8f),
                WireEdge3D(t2, t3, 1.8f),
                WireEdge3D(t3, t0, 1.8f)
            )
            val levels = ((z1 - z0) / 600.0).toInt().coerceIn(3, 12)
            for (k in 0 until levels) {
                val za = z0 + (z1 - z0) * (k.toDouble() / levels)
                val zb = z0 + (z1 - z0) * ((k + 1).toDouble() / levels)
                val pA = localToWorld(comp.xMm, comp.yMm, rad, -hl, -hw, if (k % 2 == 0) za else zb)
                val pB = localToWorld(comp.xMm, comp.yMm, rad, hl, -hw, if (k % 2 == 0) zb else za)
                edges += WireEdge3D(pA, pB, 1.1f, alpha = 0.7f)
            }
        } else if (cat == ComponentCategory.STAGE_PLATFORM) {
            // Solid shaded stage deck + side skirts
            quads += ShadedQuad3D(t0, t1, t2, t3, fillAlpha = 0.26f, borderAlpha = 1f)
            quads += ShadedQuad3D(b0, b1, t1, t0, fillAlpha = 0.16f, borderAlpha = 0.85f)
            quads += ShadedQuad3D(b1, b2, t2, t1, fillAlpha = 0.14f, borderAlpha = 0.85f)
            quads += ShadedQuad3D(b2, b3, t3, t2, fillAlpha = 0.16f, borderAlpha = 0.85f)
            quads += ShadedQuad3D(b3, b0, t0, t3, fillAlpha = 0.14f, borderAlpha = 0.85f)
        } else {
            // Drapes, Panels, LED Video Screens, Lighting Bars
            quads += ShadedQuad3D(b0, b1, t1, t0, fillAlpha = 0.18f, borderAlpha = 0.9f)
            quads += ShadedQuad3D(t0, t1, t2, t3, fillAlpha = 0.15f, borderAlpha = 0.85f)
            edges += listOf(
                WireEdge3D(b0, b1, 1.6f), WireEdge3D(b1, b2, 1.6f), WireEdge3D(b2, b3, 1.6f), WireEdge3D(b3, b0, 1.6f),
                WireEdge3D(t0, t1, 1.6f), WireEdge3D(t1, t2, 1.6f), WireEdge3D(t2, t3, 1.6f), WireEdge3D(t3, t0, 1.6f),
                WireEdge3D(b0, t0, 1.6f), WireEdge3D(b1, t1, 1.6f), WireEdge3D(b2, t2, 1.6f), WireEdge3D(b3, t3, 1.6f)
            )
        }

        return Component3DMesh(
            component = comp,
            center3D = Point3D(comp.xMm, comp.yMm, (z0 + z1) / 2.0),
            quads = quads,
            edges = edges
        )
    }

    private fun buildCircularMesh(
        comp: StructuralComponentEntity,
        z0: Double,
        z1: Double,
        cat: ComponentCategory
    ): Component3DMesh {
        val outerR = (comp.lengthMm / 2.0).coerceAtLeast(250.0)
        val innerR = if (cat == ComponentCategory.CIRCULAR_TRUSS) {
            (outerR - comp.widthMm.coerceAtLeast(200.0)).coerceAtLeast(outerR * 0.65)
        } else {
            outerR * 0.35
        }
        val segments = 20
        val edges = mutableListOf<WireEdge3D>()
        val quads = mutableListOf<ShadedQuad3D>()

        for (i in 0 until segments) {
            val a0 = 2.0 * Math.PI * i / segments
            val a1 = 2.0 * Math.PI * (i + 1) / segments
            val ox0 = comp.xMm + outerR * cos(a0)
            val oy0 = comp.yMm + outerR * sin(a0)
            val ox1 = comp.xMm + outerR * cos(a1)
            val oy1 = comp.yMm + outerR * sin(a1)

            edges += WireEdge3D(Point3D(ox0, oy0, z1), Point3D(ox1, oy1, z1), 1.9f)
            edges += WireEdge3D(Point3D(ox0, oy0, z0), Point3D(ox1, oy1, z0), 1.5f)

            if (cat == ComponentCategory.CIRCULAR_TRUSS) {
                val ix0 = comp.xMm + innerR * cos(a0)
                val iy0 = comp.yMm + innerR * sin(a0)
                val ix1 = comp.xMm + innerR * cos(a1)
                val iy1 = comp.yMm + innerR * sin(a1)
                edges += WireEdge3D(Point3D(ix0, iy0, z1), Point3D(ix1, iy1, z1), 1.4f, alpha = 0.8f)
                if (i % 2 == 0) {
                    edges += WireEdge3D(Point3D(ox0, oy0, z0), Point3D(ix0, iy0, z1), 1.1f, alpha = 0.7f)
                }
            } else if (cat == ComponentCategory.CHANDELIER && i % 3 == 0) {
                // Crystal tier drop lines to center apex
                edges += WireEdge3D(
                    Point3D(ox0, oy0, z1),
                    Point3D(comp.xMm, comp.yMm, z0),
                    1.2f,
                    alpha = 0.75f
                )
            } else if (cat == ComponentCategory.FURNITURE) {
                // Table top spoke
                quads += ShadedQuad3D(
                    Point3D(comp.xMm, comp.yMm, z1),
                    Point3D(ox0, oy0, z1),
                    Point3D(ox1, oy1, z1),
                    Point3D(comp.xMm, comp.yMm, z1),
                    fillAlpha = 0.18f,
                    borderAlpha = 0.4f
                )
            }
        }
        if (cat == ComponentCategory.FURNITURE) {
            edges += WireEdge3D(
                Point3D(comp.xMm, comp.yMm, z0),
                Point3D(comp.xMm, comp.yMm, z1),
                2.2f
            )
        }

        return Component3DMesh(
            component = comp,
            center3D = Point3D(comp.xMm, comp.yMm, (z0 + z1) / 2.0),
            quads = quads,
            edges = edges
        )
    }

    private fun buildEntryGateMesh(
        comp: StructuralComponentEntity,
        z0: Double,
        z1: Double
    ): Component3DMesh {
        val hl = comp.lengthMm / 2.0
        val hw = comp.widthMm / 2.0
        val colW = (comp.widthMm).coerceIn(300.0, comp.lengthMm * 0.25)
        val beamH = colW
        val rad = Math.toRadians(comp.rotationDeg)
        val edges = mutableListOf<WireEdge3D>()
        val quads = mutableListOf<ShadedQuad3D>()

        fun addBoxPart(lxMin: Double, lxMax: Double, zMin: Double, zMax: Double) {
            val p0 = localToWorld(comp.xMm, comp.yMm, rad, lxMin, -hw, zMin)
            val p1 = localToWorld(comp.xMm, comp.yMm, rad, lxMax, -hw, zMin)
            val p2 = localToWorld(comp.xMm, comp.yMm, rad, lxMax, hw, zMin)
            val p3 = localToWorld(comp.xMm, comp.yMm, rad, lxMin, hw, zMin)
            val q0 = p0.copy(z = zMax)
            val q1 = p1.copy(z = zMax)
            val q2 = p2.copy(z = zMax)
            val q3 = p3.copy(z = zMax)
            quads += ShadedQuad3D(p0, p1, q1, q0, fillAlpha = 0.14f)
            quads += ShadedQuad3D(q0, q1, q2, q3, fillAlpha = 0.16f)
            edges += listOf(
                WireEdge3D(p0, q0, 1.9f), WireEdge3D(p1, q1, 1.9f),
                WireEdge3D(p2, q2, 1.9f), WireEdge3D(p3, q3, 1.9f),
                WireEdge3D(q0, q1, 1.9f), WireEdge3D(q1, q2, 1.9f),
                WireEdge3D(q2, q3, 1.9f), WireEdge3D(q3, q0, 1.9f)
            )
        }

        // Left tower, Right tower, Top header arch
        addBoxPart(-hl, -hl + colW, z0, z1)
        addBoxPart(hl - colW, hl, z0, z1)
        addBoxPart(-hl, hl, (z1 - beamH).coerceAtLeast(z0 + 300.0), z1)

        return Component3DMesh(
            component = comp,
            center3D = Point3D(comp.xMm, comp.yMm, (z0 + z1) / 2.0),
            quads = quads,
            edges = edges
        )
    }
}
