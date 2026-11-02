package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EventStructDatabase
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.StructuralComponentEntity
import com.example.data.repository.EventStructRepository
import com.example.data.repository.FinanceRepository
import com.example.export.ReportExportGenerator
import com.example.model.BillingUnit
import com.example.model.LedgerCategory
import com.example.model.LedgerEntryType
import com.example.model.MaterialGrade
import com.example.model.MeasurementUnit
import com.example.model.OrderDraftLine
import com.example.model.PaymentMode
import com.example.model.WorkspaceMode
import com.example.model.WorldPoint
import com.example.ui.components.ProjectCanvas
import com.example.ui.screens.BillingOrdersScreen
import com.example.ui.screens.LedgerAndLabourScreen
import com.example.ui.theme.EventStructTheme
import com.example.viewmodel.FinanceViewModel
import com.example.viewmodel.PlannerViewModel
import java.util.Locale
import java.util.concurrent.Executor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.roundToLong

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: EventStructDatabase
    private lateinit var repository: EventStructRepository
    private lateinit var financeRepository: FinanceRepository
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val directExecutor = Executor { command -> command.run() }
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, EventStructDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
        repository = EventStructRepository(database.eventStructDao())
        financeRepository = FinanceRepository(database.financeDao())
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun appMetadataAndBilingualResources_supportEnglishAndGujarati() {
        assertEquals("EventStruct", context.getString(R.string.app_name))
        assertEquals(
            "Plan It. Design It. Calculate It. Build It.",
            context.getString(R.string.app_tagline)
        )

        val guConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("gu"))
        }
        val guContext = context.createConfigurationContext(guConfig)
        val guStudio = guContext.getString(R.string.nav_dashboard)
        assertTrue(guStudio.isNotBlank())
        assertEquals("સ્ટુડિયો", guStudio)
        assertEquals("3D વ્યૂ", guContext.getString(R.string.mode_3d_view))
    }

    @Test
    fun allFourPhases_freeMoveGazebo3DVersionSnapshotsStockAllocationAndPdfExportsWorkEndToEnd() =
        runTest(testDispatcher) {
            val project = ProjectEntity(
                id = "proj_mandap_all_phases",
                eventName = "Monochrome Grand Gazebo",
                clientName = "Shah Events",
                eventTypeKey = "GAZEBO",
                venueName = "Sabarmati Convention Lawn",
                venueLocation = "Ahmedabad",
                eventDate = "2026-12-20",
                venueLengthMm = 18288.0, // 60 ft
                venueWidthMm = 15240.0,  // 50 ft
                availableHeightMm = 5486.4, // 18 ft
                isOutdoor = true,
                notes = "40x40 outer + 20x20 inner mandap"
            )
            repository.saveProject(project)
            repository.ensureDefaultChecklistForProject(project.id)

            val plannerVm = PlannerViewModel(repository)
            plannerVm.loadProject(project.id)
            assertNotNull(plannerVm.uiState.value.project)

            // 1. Place a 10 ft Truss and move it freely to an exact preferred non-grid distance!
            val tenFtPreset = EventStructRepository.standardPresets.first()
            plannerVm.placePresetComponent(
                preset = tenFtPreset,
                targetWorldPoint = WorldPoint(3000.0, 3000.0),
                snapToGrid = false,
                snapToNodes = false
            )
            assertEquals(1, plannerVm.uiState.value.components.size)

            // Drag freely to arbitrary non-grid distance (e.g., 4123.5 mm, 5289.25 mm)
            plannerVm.moveSelectedComponentTo(
                rawTargetCenterMm = WorldPoint(4123.5, 5289.25),
                snapToGrid = false,
                snapToNodes = false,
                nodeSnapRadiusMm = 150.0
            )
            plannerVm.endComponentTransformGesture()
            assertEquals(4123.5, plannerVm.uiState.value.components.first().xMm, 0.01)
            assertEquals(5289.25, plannerVm.uiState.value.components.first().yMm, 0.01)

            // Nudge by custom preferred distance (+450.0 mm X, -225.0 mm Y)
            plannerVm.nudgeSelectedBy(450.0, -225.0)
            assertEquals(4573.5, plannerVm.uiState.value.components.first().xMm, 0.01)
            assertEquals(5064.25, plannerVm.uiState.value.components.first().yMm, 0.01)

            // 2. Save Version Snapshot v1 (1 component), then generate Complete Inner+Outer Gazebo (18 components)
            plannerVm.saveVersionSnapshot("Initial Single Truss")
            val versionsAfterV1 = repository.observeVersions(project.id).first()
            assertEquals(1, versionsAfterV1.size)

            plannerVm.placeCompleteGazeboStructure(
                centerXMm = 9144.0,
                centerYMm = 7620.0,
                outerLengthMm = 12192.0,
                outerWidthMm = 12192.0,
                innerLengthMm = 6096.0,
                innerWidthMm = 6096.0,
                pillarHeightMm = 3657.6,
                trussCrossSectionMm = 304.8,
                material = MaterialGrade.ALUMINIUM
            )
            assertEquals(19, plannerVm.uiState.value.components.size)

            // Switch seamlessly across 2D CAD -> Drag-and-Drop -> 3D Studio View
            plannerVm.setWorkspaceMode(WorkspaceMode.DRAG_AND_DROP)
            assertEquals(19, plannerVm.uiState.value.components.size)
            plannerVm.setWorkspaceMode(WorkspaceMode.VIEW_3D)
            assertEquals(19, plannerVm.uiState.value.components.size)

            // Restore Version Snapshot v1 -> returns to 1 component, then Undo -> back to 19!
            plannerVm.restoreVersionSnapshot(versionsAfterV1.first())
            assertEquals(1, plannerVm.uiState.value.components.size)
            plannerVm.undo()
            assertEquals(19, plannerVm.uiState.value.components.size)

            // 3. Explicit Warehouse Stock Allocation (never auto-deducts on save, deducts on confirm, restores on release)
            val invItem = InventoryItemEntity(
                id = "inv_10ft_truss",
                materialName = "10 ft Square Box Truss",
                categoryKey = "SQUARE_BOX_TRUSS",
                lengthMm = 3048.0,
                widthMm = 304.8,
                heightMm = 304.8,
                availableQty = 20
            )
            repository.saveInventoryItem(invItem)
            assertEquals(20, repository.inventoryItems.first().first().availableQty)

            val summaryRows = EventStructRepository.calculateMaterialSummary(
                components = plannerVm.uiState.value.components,
                overrides = emptyList(),
                inventory = repository.inventoryItems.first()
            )
            val currentProj = repository.getProject(project.id)!!
            assertFalse(currentProj.isStockAllocated)

            // Confirm allocation -> deducts 1 x 10ft truss -> 19 remaining
            repository.toggleProjectStockAllocation(currentProj, summaryRows)
            val allocatedProj = repository.getProject(project.id)!!
            assertTrue(allocatedProj.isStockAllocated)
            assertEquals(19, repository.inventoryItems.first().first().availableQty)

            // Release allocation -> restores back to 20
            repository.toggleProjectStockAllocation(allocatedProj, summaryRows)
            val releasedProj = repository.getProject(project.id)!!
            assertFalse(releasedProj.isStockAllocated)
            assertEquals(20, repository.inventoryItems.first().first().availableQty)

            // 4. Generate ALL 6 Printable PDF & High-Res PNG Deliverables and verify real non-empty files
            val dims = repository.getDimensions(project.id)
            val checklist = repository.observeChecklist(project.id).first()
            assertTrue(checklist.isNotEmpty())
            val stockOpt = EventStructRepository.optimizeLinearTrussStock(summaryRows, 6096.0)

            val pdf2d = ReportExportGenerator.generate2DStructuralDrawingPdf(
                context, releasedProj, plannerVm.uiState.value.components, dims, MeasurementUnit.FEET, "ft"
            )
            val pdfBom = ReportExportGenerator.generateMaterialQuantityReportPdf(
                context, releasedProj, summaryRows, stockOpt, MeasurementUnit.FEET, "ft"
            )
            val pdfShortage = ReportExportGenerator.generateInventoryShortageReportPdf(
                context, releasedProj, summaryRows, MeasurementUnit.FEET, "ft"
            )
            val pdfInfo = ReportExportGenerator.generateProjectInfoSheetPdf(
                context, releasedProj, plannerVm.uiState.value.components, MeasurementUnit.FEET, "ft"
            )
            val pdfChecklist = ReportExportGenerator.generateChecklistPdf(
                context, releasedProj, checklist
            )
            val pngPlan = ReportExportGenerator.generateHighRes2DImagePng(
                context, releasedProj, plannerVm.uiState.value.components, dims, MeasurementUnit.FEET, "ft"
            )

            listOf(pdf2d, pdfBom, pdfShortage, pdfInfo, pdfChecklist, pngPlan).forEach { exportRes ->
                assertTrue("Expected ${exportRes.displayName} to exist", exportRes.file.exists())
                assertTrue("Expected ${exportRes.displayName} to be non-empty", exportRes.file.length() > 256L)
            }
        }

    @Test
    fun projectCanvas_dragAndDropTrussAndStageOntoGridAndRepositionIn2DCoordinateSystem() {
        var placedComponents = emptyList<StructuralComponentEntity>()

        composeTestRule.setContent {
            EventStructTheme(darkMonochrome = false) {
                ProjectCanvas(
                    modifier = Modifier.size(width = 600.dp, height = 800.dp),
                    initialGridSpacingMm = 762.0,
                    initialSnapToGrid = true,
                    initialSnapToNodes = false,
                    onComponentsChanged = { placedComponents = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("project_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cad_drawing_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("project_canvas_component_tray").assertIsDisplayed()

        // 1. Drag a 10 ft Truss Segment from the tray straight up onto the 2D coordinate grid
        composeTestRule.onNodeWithTag("palette_item_preset_truss_10ft").performTouchInput {
            down(center)
            moveBy(Offset(0f, -25f))
            moveBy(Offset(20f, -300f))
            up()
        }
        composeTestRule.waitForIdle()
        assertEquals(1, placedComponents.size)
        assertEquals("SQUARE_BOX_TRUSS", placedComponents.first().category)

        // Verify grid snap alignment to 762.0 mm grid increments
        val trussXRatio = placedComponents.first().xMm / 762.0
        assertTrue(abs(trussXRatio - trussXRatio.roundToLong()) < 0.001)

        // 2. Filter tray to Stage & Roof and drag an 8x4 ft Modular Stage Platform onto the 2D grid
        composeTestRule.onNodeWithTag("tray_filter_stages").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("palette_item_preset_stage_8x4").performTouchInput {
            down(center)
            moveBy(Offset(0f, -25f))
            moveBy(Offset(-40f, -260f))
            up()
        }
        composeTestRule.waitForIdle()
        assertEquals(2, placedComponents.size)
        val stage = placedComponents.last()
        assertEquals("STAGE_PLATFORM", stage.category)
        val stageYRatio = stage.yMm / 762.0
        assertTrue(abs(stageYRatio - stageYRatio.roundToLong()) < 0.001)
    }

    @Test
    fun billingOrdersPercentageDiscountDetailedLedgerAndDayNightLabourAttendance_workEndToEnd() =
        runTest(testDispatcher) {
            // 1. Add items with prices to Rate Card
            val trussItem = financeRepository.saveCatalogItem(
                existingId = "cat_truss_10",
                name = "10 ft Box Truss",
                unit = BillingUnit.PIECE,
                unitPrice = 1000.0,
                categoryNote = "Structural"
            )
            val stageItem = financeRepository.saveCatalogItem(
                existingId = "cat_stage_8x4",
                name = "8x4 ft Stage Platform",
                unit = BillingUnit.PIECE,
                unitPrice = 2500.0,
                categoryNote = "Stage"
            )
            assertEquals(2, financeRepository.catalogItems.first().size)

            // 2. Create an Order entering items (10 x 1000 + 4 x 2500 = 20,000) with 15% discount
            val orderId = financeRepository.saveOrderWithItems(
                existingOrder = null,
                orderTitle = "Royal Reception Mandap",
                clientName = "Mehta Family",
                clientPhone = "9876543210",
                projectId = null,
                orderDate = "2026-12-10",
                discountPercent = 15.0,
                notes = "Includes rigging",
                draftLines = listOf(
                    OrderDraftLine(
                        localId = "l1",
                        catalogItemId = trussItem.id,
                        itemName = trussItem.name,
                        unit = BillingUnit.PIECE,
                        quantity = 10.0,
                        unitPrice = trussItem.unitPrice
                    ),
                    OrderDraftLine(
                        localId = "l2",
                        catalogItemId = stageItem.id,
                        itemName = stageItem.name,
                        unit = BillingUnit.PIECE,
                        quantity = 4.0,
                        unitPrice = stageItem.unitPrice
                    )
                )
            )

            val savedOrder = financeRepository.ordersWithLines.first().first()
            val bill15 = savedOrder.calculateBill(paidAmount = 0.0)
            assertEquals(20000.0, bill15.subtotal, 0.01)
            assertEquals(3000.0, bill15.discountAmount, 0.01)
            assertEquals(17000.0, bill15.netTotal, 0.01)

            // Adjust discount to 10% -> Net bill updates to 18,000
            financeRepository.updateOrderDiscountPercent(orderId, 10.0)
            val updatedOrder = financeRepository.ordersWithLines.first().first()
            val bill10 = updatedOrder.calculateBill(paidAmount = 0.0)
            assertEquals(18000.0, bill10.netTotal, 0.01)

            // 3. Record Client Payment (IN: +10,000) & Transport Expense (OUT: -2,200) in Detailed Ledger
            financeRepository.recordLedgerEntry(
                entryType = LedgerEntryType.PAYMENT_IN,
                category = LedgerCategory.CLIENT_ADVANCE,
                title = "Advance for Royal Reception",
                partyName = "Mehta Family",
                amount = 10000.0,
                paymentMode = PaymentMode.UPI,
                entryDate = "2026-12-10",
                relatedOrderId = orderId
            )
            financeRepository.recordLedgerEntry(
                entryType = LedgerEntryType.EXPENSE_OUT,
                category = LedgerCategory.TRANSPORT,
                title = "Eicher Tempo Transport",
                partyName = "Patel Logistics",
                amount = 2200.0,
                paymentMode = PaymentMode.CASH,
                entryDate = "2026-12-11"
            )

            val paidMap = financeRepository.paidAmountsByOrderId.first()
            assertEquals(10000.0, paidMap[orderId] ?: 0.0, 0.01)
            assertEquals(8000.0, updatedOrder.calculateBill(paidMap[orderId] ?: 0.0).balanceDue, 0.01)

            // 4. Add Crew Person with Day Charge (800) & Night Charge (1100) and log Attendance
            val ramesh = financeRepository.saveWorker(
                existingId = "wrk_ramesh",
                name = "Ramesh Patel",
                role = "Lead Rigger",
                phone = "9988776655",
                dayRate = 800.0,
                nightRate = 1100.0
            )
            // Day 1: 2 Day shifts + 1 Night shift = 1600 + 1100 = 2700
            financeRepository.logWorkerAttendance(
                worker = ramesh,
                attendanceDate = "2026-12-10",
                dayShifts = 2.0,
                nightShifts = 1.0
            )
            // Day 2: 1 Day shift + 0.5 Night shift = 800 + 550 = 1350 -> Total Earned = 4050
            financeRepository.logWorkerAttendance(
                worker = ramesh,
                attendanceDate = "2026-12-11",
                dayShifts = 1.0,
                nightShifts = 0.5
            )

            // Pay Ramesh 2,000 -> logs EXPENSE_OUT in Detailed Ledger & updates worker balancePayable to 2,050
            financeRepository.payWorkerAndRecordExpense(
                worker = ramesh,
                amount = 2000.0,
                paymentMode = PaymentMode.CASH,
                entryDate = "2026-12-11"
            )

            val workerSummary = financeRepository.workerAccountSummaries.first().first()
            assertEquals(3.0, workerSummary.totalDayShifts, 0.01)
            assertEquals(1.5, workerSummary.totalNightShifts, 0.01)
            assertEquals(4050.0, workerSummary.totalEarned, 0.01)
            assertEquals(2000.0, workerSummary.totalPaid, 0.01)
            assertEquals(2050.0, workerSummary.balancePayable, 0.01)

            // Verify Running Balance in Detailed Ledger: +10,000 - 2,200 - 2,000 = +5,800
            val ledgerNewestFirst = financeRepository.ledgerWithRunningBalanceNewestFirst.first()
            assertEquals(3, ledgerNewestFirst.size)
            assertEquals(5800.0, ledgerNewestFirst.first().runningBalanceAfter, 0.01)

            val overview = financeRepository.overallOverview.first()
            assertEquals(18000.0, overview.totalBilled, 0.01)
            assertEquals(10000.0, overview.totalPaymentsIn, 0.01)
            assertEquals(4200.0, overview.totalExpensesOut, 0.01)
            assertEquals(5800.0, overview.netLedgerBalance, 0.01)
            assertEquals(8000.0, overview.totalReceivableDue, 0.01)
            assertEquals(2050.0, overview.totalLabourPayable, 0.01)

            // 5. Verify both new PDF Exports (Order Bill PDF & Detailed Ledger + Labour PDF)
            val invoicePdf = ReportExportGenerator.generateOrderInvoicePdf(
                context = context,
                orderWithLines = updatedOrder,
                paidAmount = paidMap[orderId] ?: 0.0
            )
            val ledgerPdf = ReportExportGenerator.generateLedgerAndLabourReportPdf(
                context = context,
                overview = overview,
                ledgerEntriesNewestFirst = ledgerNewestFirst,
                workerSummaries = listOf(workerSummary)
            )
            assertTrue(invoicePdf.file.exists() && invoicePdf.file.length() > 256L)
            assertTrue(ledgerPdf.file.exists() && ledgerPdf.file.length() > 256L)
        }

    @Test
    fun billingAndLedgerScreens_renderOrdersDiscountAndQuickLabourAttendanceInCompose() {
        val (orderId, worker) = kotlinx.coroutines.runBlocking {
            financeRepository.saveCatalogItem("c1", "Box Truss 10ft", BillingUnit.PIECE, 1000.0, "Truss")
            val oid = financeRepository.saveOrderWithItems(
                existingOrder = null,
                orderTitle = "Gala Stage Order",
                clientName = "Desai Events",
                clientPhone = "",
                projectId = null,
                orderDate = "2026-12-15",
                discountPercent = 0.0,
                notes = "",
                draftLines = listOf(
                    OrderDraftLine("l1", "c1", "Box Truss 10ft", BillingUnit.PIECE, 5.0, 1000.0)
                )
            )
            val wrk = financeRepository.saveWorker(
                existingId = "w1",
                name = "Kiran Solanki",
                role = "Helper",
                phone = "",
                dayRate = 600.0,
                nightRate = 800.0
            )
            oid to wrk
        }

        val financeVm = FinanceViewModel(financeRepository)
        var showLedgerScreen by mutableStateOf(false)

        composeTestRule.setContent {
            val catItems = financeVm.catalogItems.collectAsState().value
            val orders = financeVm.ordersWithLines.collectAsState().value
            val paidMap = financeVm.paidAmountsByOrderId.collectAsState().value
            val overview = financeVm.overview.collectAsState().value
            val ledgerAll = financeVm.ledgerRowsNewestFirst.collectAsState().value
            val ledgerFiltered = financeVm.filteredLedgerRows.collectAsState().value
            val ledgerFilter = financeVm.ledgerFilter.collectAsState().value
            val workers = financeVm.workerSummaries.collectAsState().value

            EventStructTheme(darkMonochrome = false) {
                if (!showLedgerScreen) {
                    BillingOrdersScreen(
                        financeViewModel = financeVm,
                        catalogItems = catItems,
                        filteredCatalogItems = catItems,
                        catalogSearchQuery = "",
                        ordersWithLines = orders,
                        paidAmountsByOrderId = paidMap,
                        overview = overview,
                        projects = emptyList(),
                        inventoryItems = emptyList(),
                        onBack = {},
                        onOpenLedgerAndLabour = { showLedgerScreen = true }
                    )
                } else {
                    LedgerAndLabourScreen(
                        financeViewModel = financeVm,
                        overview = overview,
                        allLedgerRows = ledgerAll,
                        filteredLedgerRows = ledgerFiltered,
                        ledgerFilter = ledgerFilter,
                        ledgerSearchQuery = "",
                        ordersWithLines = orders,
                        workerSummaries = workers,
                        initialTab = 1,
                        onBack = { showLedgerScreen = false },
                        onOpenBillingOrders = { showLedgerScreen = false }
                    )
                }
            }
        }

        // Wait for initial Room Flow emission to render order card (₹5,000 before discount)
        composeTestRule.waitUntil(timeoutMillis = 3000) {
            financeVm.ordersWithLines.value.isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_card_$orderId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_net_total_$orderId").assertTextEquals("₹5,000")

        // Tap 20% discount chip -> Generated Bill updates live to ₹4,000
        composeTestRule.onNodeWithTag("order_${orderId}_discount_20")
            .performScrollTo()
            .performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000) {
            financeVm.ordersWithLines.value.firstOrNull()?.order?.discountPercent == 20.0
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_net_total_$orderId").assertTextEquals("₹4,000")

        // Navigate to Ledger & Labour screen -> Labour tab -> tap +Day & Night on Kiran Solanki (600 + 800 = 1,400)
        composeTestRule.onNodeWithTag("btn_open_ledger_from_billing").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000) {
            financeVm.workerSummaries.value.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("worker_card_${worker.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_quick_both_${worker.id}")
            .performScrollTo()
            .performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000) {
            (financeVm.workerSummaries.value.firstOrNull()?.totalEarned ?: 0.0) >= 1400.0
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_earned_${worker.id}").assertTextEquals("₹1,400")
    }
}
