package com.example

import androidx.compose.ui.geometry.Offset
import com.example.cad.Cad3DRenderer
import com.example.cad.CadGeometryEngine
import com.example.cad.Point3D
import com.example.cad.UndoRedoManager
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ManualQtyOverrideEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.StructuralComponentEntity
import com.example.data.repository.EventStructRepository
import com.example.model.AlignmentMode
import com.example.model.MaterialGrade
import com.example.model.MeasurementUnit
import com.example.model.SnapType
import com.example.model.WorldPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun unitConversion_preservesExactMillimetreDimensionsAcrossAllUnits() {
        val tenFeetMm = MeasurementUnit.FEET.toMm(10.0)
        assertEquals(3048.0, tenFeetMm, 0.0001)

        assertEquals("10", MeasurementUnit.FEET.formatMm(tenFeetMm))
        assertEquals("120", MeasurementUnit.INCHES.formatMm(tenFeetMm))
        assertEquals("3.048", MeasurementUnit.METRES.formatMm(tenFeetMm))
        assertEquals("304.8", MeasurementUnit.CENTIMETRES.formatMm(tenFeetMm))

        assertEquals(3048.0, MeasurementUnit.INCHES.parseInputToMm("120")!!, 0.001)
        assertEquals(3048.0, MeasurementUnit.METRES.parseInputToMm("3.048")!!, 0.001)
        assertEquals(3048.0, MeasurementUnit.CENTIMETRES.parseInputToMm("304.8")!!, 0.001)
    }

    @Test
    fun cadFreeMovement_allowsAnyPreferredNonGridDistanceWhenGridSnapDisabled() {
        val movingTruss = StructuralComponentEntity(
            id = "free_truss_1",
            projectId = "p1",
            profileId = null,
            name = "10 ft Square Box Truss",
            category = "SQUARE_BOX_TRUSS",
            xMm = 3048.0,
            yMm = 3048.0,
            lengthMm = 3048.0,
            widthMm = 304.8,
            heightMm = 304.8
        )
        // Arbitrary non-grid coordinate: 1337.45 mm x 2198.80 mm (not divisible by 762 mm grid!)
        val preferredTarget = WorldPoint(1337.45, 2198.80)
        val result = CadGeometryEngine.snapDraggedComponentCenter(
            proposedCenter = preferredTarget,
            movingComponent = movingTruss,
            gridSpacingMm = 762.0,
            snapToGrid = false,
            snapToNodes = true,
            otherComponents = emptyList(),
            nodeSnapRadiusMm = 180.0
        )

        assertEquals(SnapType.NONE, result.snapType)
        assertEquals(1337.45, result.point.xMm, 0.001)
        assertEquals(2198.80, result.point.yMm, 0.001)
    }

    @Test
    fun cadGeometryEngine_snapsEndpointsIntersectionsAlignsAndBuildsInnerOuterGazebo() {
        val horizontalTruss = StructuralComponentEntity(
            id = "h1",
            projectId = "p1",
            profileId = null,
            name = "20 ft Square Box Truss",
            category = "SQUARE_BOX_TRUSS",
            xMm = 5000.0,
            yMm = 5000.0,
            lengthMm = 6096.0,
            widthMm = 304.8,
            heightMm = 304.8,
            rotationDeg = 0.0
        )
        val verticalTruss = horizontalTruss.copy(
            id = "v1",
            rotationDeg = 90.0
        )

        // Crossing center at (5000, 5000) should snap as INTERSECTION or MIDPOINT
        val crossSnap = CadGeometryEngine.snapWorldPoint(
            rawPoint = WorldPoint(5030.0, 4980.0),
            gridSpacingMm = 762.0,
            snapToGrid = false,
            snapToNodes = true,
            otherComponents = listOf(horizontalTruss, verticalTruss),
            nodeSnapRadiusMm = 150.0
        )
        assertEquals(5000.0, crossSnap.point.xMm, 0.05)
        assertEquals(5000.0, crossSnap.point.yMm, 0.05)

        // Multi-component Left Alignment
        val cA = horizontalTruss.copy(id = "a", xMm = 4000.0, lengthMm = 2000.0) // left = 3000
        val cB = horizontalTruss.copy(id = "b", xMm = 7000.0, lengthMm = 1000.0) // left = 6500 -> should move to x = 3500 so left = 3000
        val aligned = CadGeometryEngine.alignComponents(
            allComponents = listOf(cA, cB),
            selectedIds = setOf("a", "b"),
            mode = AlignmentMode.LEFT
        )
        val alignedB = aligned.first { it.id == "b" }
        assertEquals(3500.0, alignedB.xMm, 0.05)

        // Complete Inner + Outer Gazebo Builder
        val gazebo = CadGeometryEngine.buildCompleteGazeboAssembly(
            projectId = "p1",
            centerXMm = 6096.0,
            centerYMm = 6096.0,
            outerLengthMm = 12192.0,
            outerWidthMm = 12192.0,
            innerLengthMm = 6096.0,
            innerWidthMm = 6096.0,
            pillarHeightMm = 3657.6,
            trussCrossSectionMm = 304.8,
            material = MaterialGrade.ALUMINIUM
        )
        // Outer (4 trusses + 4 pillars) + Inner (4 trusses + 4 pillars) + 2 cross roof beams = 18 grouped components
        assertEquals(18, gazebo.size)
        assertNotNull(gazebo.first().groupId)
        assertEquals(1, gazebo.map { it.groupId }.distinct().size)
    }

    @Test
    fun cad3DRenderer_buildsAccurate3DMeshesAndProjectionsFrom2DComponents() {
        val project = ProjectEntity(
            id = "p3d",
            eventName = "3D Mandap",
            clientName = "Client",
            eventTypeKey = "MANDAP",
            venueName = "Hall",
            venueLocation = "Surat",
            eventDate = "2026-12-15",
            venueLengthMm = 12192.0,
            venueWidthMm = 12192.0,
            availableHeightMm = 4876.8,
            isOutdoor = false,
            notes = ""
        )
        val pillar = StructuralComponentEntity(
            id = "pil_1",
            projectId = "p3d",
            profileId = null,
            name = "12 ft Vertical Truss Pillar",
            category = "PILLAR",
            xMm = 3048.0,
            yMm = 3048.0,
            lengthMm = 304.8,
            widthMm = 304.8,
            heightMm = 3657.6
        )
        val overheadTruss = StructuralComponentEntity(
            id = "trs_1",
            projectId = "p3d",
            profileId = null,
            name = "20 ft Square Box Truss",
            category = "SQUARE_BOX_TRUSS",
            xMm = 6096.0,
            yMm = 3048.0,
            lengthMm = 6096.0,
            widthMm = 304.8,
            heightMm = 304.8
        )

        val meshes = Cad3DRenderer.buildSceneMeshes(project, listOf(pillar, overheadTruss))
        assertEquals(2, meshes.size)
        // Overhead truss automatically elevates onto top of the 12 ft (3657.6 mm) pillar!
        val trussMesh = meshes.first { it.component.id == "trs_1" }
        assertTrue(trussMesh.center3D.z > 3657.6)

        val projIso = Cad3DRenderer.projectPoint(
            point = trussMesh.center3D,
            targetCenter = Point3D(6096.0, 6096.0, 1800.0),
            yawDeg = 38f,
            pitchDeg = 28f,
            zoomFactor = 1.0f,
            panOffsetPx = Offset.Zero,
            canvasWidthPx = 1080f,
            canvasHeightPx = 800f,
            venueMaxSpanMm = 12192.0,
            perspective = true
        )
        assertTrue(projIso.visible)
        assertTrue(projIso.screen.x.isFinite() && projIso.screen.y.isFinite())
    }

    @Test
    fun undoRedoAndMaterialCalculator_separateStructuralAndDecorativeAccurately() {
        val manager = UndoRedoManager<List<String>>()
        manager.recordBeforeMutation(emptyList())
        manager.recordBeforeMutation(listOf("a"))
        assertEquals(listOf("a"), manager.undo(listOf("a", "b")))

        val t1 = StructuralComponentEntity(
            id = "id_1",
            projectId = "p1",
            profileId = null,
            name = "10 ft Square Box Truss",
            category = "SQUARE_BOX_TRUSS",
            xMm = 2000.0,
            yMm = 2000.0,
            lengthMm = 3048.0,
            widthMm = 304.8,
            heightMm = 304.8,
            groupId = "gazebo_outer"
        )
        val t2 = t1.copy(id = "id_2", yMm = 5000.0)
        val chandelier = StructuralComponentEntity(
            id = "id_3",
            projectId = "p1",
            profileId = null,
            name = "4 ft Suspended Crystal Chandelier",
            category = "CHANDELIER",
            xMm = 3500.0,
            yMm = 3500.0,
            lengthMm = 1219.2,
            widthMm = 1219.2,
            heightMm = 1524.0
        )

        val inventory = listOf(
            InventoryItemEntity(
                id = "inv_1",
                materialName = "10 ft Square Box Truss",
                categoryKey = "SQUARE_BOX_TRUSS",
                lengthMm = 3048.0,
                widthMm = 304.8,
                heightMm = 304.8,
                availableQty = 5
            )
        )

        val summary = EventStructRepository.calculateMaterialSummary(
            components = listOf(t1, t2, chandelier),
            overrides = emptyList<ManualQtyOverrideEntity>(),
            inventory = inventory
        )
        assertEquals(2, summary.size)
        assertEquals(1, summary.count { it.category.isStructural })
        assertEquals(1, summary.count { !it.category.isStructural })

        val trussRow = summary.first { it.category.isStructural }
        assertEquals(2, trussRow.drawnCount)
        assertEquals(3, trussRow.stockDelta) // 5 in stock - 2 required = +3 surplus

        val opt = EventStructRepository.optimizeLinearTrussStock(summary, stockLengthMm = 6096.0)
        assertEquals(6096.0, opt.totalTrussLinearMm, 0.1)
        assertEquals(1, opt.stockPiecesNeeded)
    }
}
