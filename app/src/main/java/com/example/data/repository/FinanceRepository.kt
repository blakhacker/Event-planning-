package com.example.data.repository

import com.example.data.local.BillingCatalogItemEntity
import com.example.data.local.BillingOrderEntity
import com.example.data.local.BillingOrderLineEntity
import com.example.data.local.BillingOrderWithLines
import com.example.data.local.FinanceDao
import com.example.data.local.InventoryItemEntity
import com.example.data.local.LabourAttendanceEntity
import com.example.data.local.LabourWorkerEntity
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.LedgerEntryWithRunningBalance
import com.example.data.local.ProjectWithComponents
import com.example.data.local.WorkerAccountSummary
import com.example.data.local.WorkerWithAttendance
import com.example.model.BillingUnit
import com.example.model.ComponentCategory
import com.example.model.LedgerCategory
import com.example.model.LedgerEntryType
import com.example.model.OrderDraftLine
import com.example.model.OverallFinanceOverview
import com.example.model.PaymentMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FinanceRepository(
    private val financeDao: FinanceDao
) {

    val catalogItems: Flow<List<BillingCatalogItemEntity>> =
        financeDao.observeCatalogItems()

    val ordersWithLines: Flow<List<BillingOrderWithLines>> =
        financeDao.observeOrdersWithLines()

    val ledgerChronological: Flow<List<LedgerEntryEntity>> =
        financeDao.observeLedgerChronological()

    val workersWithAttendance: Flow<List<WorkerWithAttendance>> =
        financeDao.observeWorkersWithAttendance()

    /**
     * Chronological running balance computed from earliest entry to latest,
     * returned newest-first for ledger inspection while preserving exact post-entry balance.
     */
    val ledgerWithRunningBalanceNewestFirst: Flow<List<LedgerEntryWithRunningBalance>> =
        ledgerChronological.map { entries ->
            computeRunningBalances(entries).asReversed()
        }

    /**
     * Sum of PAYMENT_IN amounts grouped by relatedOrderId.
     */
    val paidAmountsByOrderId: Flow<Map<String, Double>> =
        ledgerChronological.map { entries ->
            entries
                .asSequence()
                .filter {
                    it.entryType == LedgerEntryType.PAYMENT_IN.name && !it.relatedOrderId.isNullOrBlank()
                }
                .groupBy { it.relatedOrderId!! }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
        }

    /**
     * Worker summaries enriched with total payouts recorded in the ledger.
     */
    val workerAccountSummaries: Flow<List<WorkerAccountSummary>> = combine(
        workersWithAttendance,
        ledgerChronological
    ) { workers, ledger ->
        val paidByWorker = ledger
            .asSequence()
            .filter {
                it.entryType == LedgerEntryType.EXPENSE_OUT.name && !it.relatedWorkerId.isNullOrBlank()
            }
            .groupBy { it.relatedWorkerId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        workers.map { w ->
            WorkerAccountSummary(
                workerWithAttendance = w,
                totalPaid = paidByWorker[w.worker.id] ?: 0.0
            )
        }
    }

    /**
     * High-level financial overview across all orders, payments, expenses, and labour.
     */
    val overallOverview: Flow<OverallFinanceOverview> = combine(
        ordersWithLines,
        ledgerChronological,
        workersWithAttendance
    ) { orders, ledger, workers ->
        val paidByOrder = ledger
            .filter { it.entryType == LedgerEntryType.PAYMENT_IN.name && !it.relatedOrderId.isNullOrBlank() }
            .groupBy { it.relatedOrderId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        var totalBilled = 0.0
        var totalReceivableDue = 0.0
        for (ord in orders) {
            val calc = ord.calculateBill(paidByOrder[ord.order.id] ?: 0.0)
            totalBilled += calc.netTotal
            totalReceivableDue += calc.balanceDue
        }

        val totalIn = ledger
            .filter { it.entryType == LedgerEntryType.PAYMENT_IN.name }
            .sumOf { it.amount }
        val totalOut = ledger
            .filter { it.entryType == LedgerEntryType.EXPENSE_OUT.name }
            .sumOf { it.amount }

        val paidByWorker = ledger
            .filter { it.entryType == LedgerEntryType.EXPENSE_OUT.name && !it.relatedWorkerId.isNullOrBlank() }
            .groupBy { it.relatedWorkerId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val totalLabourEarned = workers.sumOf { it.totalEarned }
        val totalLabourPaid = paidByWorker.values.sum()
        val totalLabourPayable = workers.sumOf { w ->
            (w.totalEarned - (paidByWorker[w.worker.id] ?: 0.0)).coerceAtLeast(0.0)
        }

        OverallFinanceOverview(
            totalBilled = totalBilled,
            totalPaymentsIn = totalIn,
            totalExpensesOut = totalOut,
            netLedgerBalance = totalIn - totalOut,
            totalReceivableDue = totalReceivableDue,
            totalLabourEarned = totalLabourEarned,
            totalLabourPaid = totalLabourPaid,
            totalLabourPayable = totalLabourPayable
        )
    }

    // --- 1. Rate Card / Catalog Operations ---

    suspend fun saveCatalogItem(
        existingId: String?,
        name: String,
        unit: BillingUnit,
        unitPrice: Double,
        categoryNote: String
    ): BillingCatalogItemEntity {
        val item = BillingCatalogItemEntity(
            id = existingId ?: "bcat_${UUID.randomUUID()}",
            name = name.trim(),
            unitKey = unit.name,
            unitPrice = unitPrice.coerceAtLeast(0.0),
            categoryNote = categoryNote.trim(),
            updatedAtMillis = System.currentTimeMillis()
        )
        financeDao.upsertCatalogItem(item)
        return item
    }

    suspend fun deleteCatalogItem(itemId: String) {
        financeDao.deleteCatalogItem(itemId)
    }

    /**
     * Imports EventStruct's standard structural/stage/decor presets and any existing warehouse
     * inventory items into the Billing Rate Card (without overwriting already-added item names).
     */
    suspend fun importStudioItemsIntoCatalog(inventoryItems: List<InventoryItemEntity>): Int {
        val existingNames = financeDao.getCatalogItems()
            .map { it.name.trim().lowercase(Locale.ROOT) }
            .toMutableSet()

        val toInsert = mutableListOf<BillingCatalogItemEntity>()
        val now = System.currentTimeMillis()

        for (inv in inventoryItems) {
            val key = inv.materialName.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && existingNames.add(key)) {
                toInsert += BillingCatalogItemEntity(
                    id = "bcat_inv_${inv.id}",
                    name = inv.materialName.trim(),
                    unitKey = BillingUnit.PIECE.name,
                    unitPrice = (inv.unitPrice ?: defaultSuggestedRateForCategory(inv.categoryKey)).coerceAtLeast(0.0),
                    categoryNote = inv.categoryKey.replace('_', ' '),
                    updatedAtMillis = now
                )
            }
        }

        for (preset in EventStructRepository.standardPresets) {
            val key = preset.name.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && existingNames.add(key)) {
                val unit = when (preset.category) {
                    ComponentCategory.STAGE_PLATFORM -> BillingUnit.PIECE
                    ComponentCategory.DECORATION -> BillingUnit.PIECE
                    else -> BillingUnit.PIECE
                }
                toInsert += BillingCatalogItemEntity(
                    id = "bcat_${preset.id}",
                    name = preset.name,
                    unitKey = unit.name,
                    unitPrice = defaultSuggestedRateForCategory(preset.category.name),
                    categoryNote = if (preset.category.isStructural) "Structural" else "Stage & Decor",
                    updatedAtMillis = now
                )
            }
        }

        if (toInsert.isNotEmpty()) {
            financeDao.upsertCatalogItems(toInsert)
        }
        return toInsert.size
    }

    // --- 2. Order & Percentage-Discount Bill Operations ---

    suspend fun saveOrderWithItems(
        existingOrder: BillingOrderEntity?,
        orderTitle: String,
        clientName: String,
        clientPhone: String,
        projectId: String?,
        orderDate: String,
        discountPercent: Double,
        notes: String,
        draftLines: List<OrderDraftLine>
    ): String {
        val now = System.currentTimeMillis()
        val orderId = existingOrder?.id ?: "ord_${UUID.randomUUID()}"
        val invoiceNo = existingOrder?.invoiceNumber ?: run {
            val nextSeq = financeDao.getOrderCount() + 1001
            "INV-$nextSeq"
        }

        val orderEntity = BillingOrderEntity(
            id = orderId,
            invoiceNumber = invoiceNo,
            orderTitle = orderTitle.trim(),
            clientName = clientName.trim(),
            clientPhone = clientPhone.trim(),
            projectId = projectId?.takeIf { it.isNotBlank() },
            orderDate = orderDate.ifBlank { todayIsoDate() },
            discountPercent = discountPercent.coerceIn(0.0, 100.0),
            notes = notes.trim(),
            createdAtMillis = existingOrder?.createdAtMillis ?: now,
            updatedAtMillis = now
        )

        val lineEntities = draftLines
            .filter { it.itemName.isNotBlank() && it.quantity > 0.0 }
            .mapIndexed { idx, draft ->
                BillingOrderLineEntity(
                    id = if (draft.localId.startsWith("line_")) draft.localId else "line_${UUID.randomUUID()}",
                    orderId = orderId,
                    catalogItemId = draft.catalogItemId,
                    itemName = draft.itemName.trim(),
                    unitKey = draft.unit.name,
                    quantity = draft.quantity.coerceAtLeast(0.01),
                    unitPrice = draft.unitPrice.coerceAtLeast(0.0),
                    sortOrder = idx
                )
            }

        financeDao.saveOrderAndReplaceLines(orderEntity, lineEntities)
        return orderId
    }

    suspend fun updateOrderDiscountPercent(orderId: String, discountPercent: Double) {
        financeDao.updateOrderDiscount(
            orderId = orderId,
            discountPercent = discountPercent.coerceIn(0.0, 100.0),
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteOrder(orderId: String) {
        financeDao.deleteOrder(orderId)
    }

    // --- 3. Detailed Ledger (Payments IN & Expenses OUT) Operations ---

    suspend fun recordLedgerEntry(
        existingId: String? = null,
        entryType: LedgerEntryType,
        category: LedgerCategory,
        title: String,
        partyName: String,
        amount: Double,
        paymentMode: PaymentMode,
        entryDate: String,
        relatedOrderId: String? = null,
        relatedProjectId: String? = null,
        relatedWorkerId: String? = null,
        notes: String = ""
    ): LedgerEntryEntity {
        val entry = LedgerEntryEntity(
            id = existingId ?: "led_${UUID.randomUUID()}",
            entryType = entryType.name,
            categoryKey = category.name,
            title = title.trim(),
            partyName = partyName.trim(),
            amount = amount.coerceAtLeast(0.0),
            paymentModeKey = paymentMode.name,
            entryDate = entryDate.ifBlank { todayIsoDate() },
            relatedOrderId = relatedOrderId?.takeIf { it.isNotBlank() },
            relatedProjectId = relatedProjectId?.takeIf { it.isNotBlank() },
            relatedWorkerId = relatedWorkerId?.takeIf { it.isNotBlank() },
            notes = notes.trim(),
            createdAtMillis = System.currentTimeMillis()
        )
        financeDao.upsertLedgerEntry(entry)
        return entry
    }

    suspend fun deleteLedgerEntry(entryId: String) {
        financeDao.deleteLedgerEntry(entryId)
    }

    // --- 4. Labour Directory, Day/Night Charge & Attendance Operations ---

    suspend fun saveWorker(
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        dayRate: Double,
        nightRate: Double,
        notes: String = "",
        existingCreatedAt: Long? = null
    ): LabourWorkerEntity {
        val worker = LabourWorkerEntity(
            id = existingId ?: "wrk_${UUID.randomUUID()}",
            name = name.trim(),
            role = role.trim(),
            phone = phone.trim(),
            dayRate = dayRate.coerceAtLeast(0.0),
            nightRate = nightRate.coerceAtLeast(0.0),
            notes = notes.trim(),
            createdAtMillis = existingCreatedAt ?: System.currentTimeMillis()
        )
        financeDao.upsertWorker(worker)
        return worker
    }

    suspend fun deleteWorker(workerId: String) {
        financeDao.deleteWorker(workerId)
    }

    suspend fun logWorkerAttendance(
        worker: LabourWorkerEntity,
        attendanceDate: String,
        dayShifts: Double,
        nightShifts: Double,
        projectId: String? = null,
        notes: String = ""
    ): LabourAttendanceEntity {
        val record = LabourAttendanceEntity(
            id = "att_${UUID.randomUUID()}",
            workerId = worker.id,
            attendanceDate = attendanceDate.ifBlank { todayIsoDate() },
            projectId = projectId?.takeIf { it.isNotBlank() },
            dayShifts = dayShifts.coerceAtLeast(0.0),
            nightShifts = nightShifts.coerceAtLeast(0.0),
            dayRateSnapshot = worker.dayRate.coerceAtLeast(0.0),
            nightRateSnapshot = worker.nightRate.coerceAtLeast(0.0),
            notes = notes.trim(),
            createdAtMillis = System.currentTimeMillis()
        )
        financeDao.upsertAttendance(record)
        return record
    }

    suspend fun deleteAttendance(attendanceId: String) {
        financeDao.deleteAttendance(attendanceId)
    }

    suspend fun payWorkerAndRecordExpense(
        worker: LabourWorkerEntity,
        amount: Double,
        paymentMode: PaymentMode,
        entryDate: String,
        notes: String = ""
    ): LedgerEntryEntity {
        return recordLedgerEntry(
            entryType = LedgerEntryType.EXPENSE_OUT,
            category = LedgerCategory.LABOUR,
            title = "Labour Payout — ${worker.name}",
            partyName = worker.name,
            amount = amount.coerceAtLeast(0.0),
            paymentMode = paymentMode,
            entryDate = entryDate.ifBlank { todayIsoDate() },
            relatedWorkerId = worker.id,
            notes = notes
        )
    }

    companion object {
        fun todayIsoDate(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun computeRunningBalances(
            chronologicalEntries: List<LedgerEntryEntity>
        ): List<LedgerEntryWithRunningBalance> {
            var running = 0.0
            return chronologicalEntries.map { entry ->
                if (entry.entryType == LedgerEntryType.PAYMENT_IN.name) {
                    running += entry.amount
                } else {
                    running -= entry.amount
                }
                LedgerEntryWithRunningBalance(
                    entry = entry,
                    runningBalanceAfter = running
                )
            }
        }

        fun buildDraftLinesFromProject(
            projectWithComponents: ProjectWithComponents,
            catalogItems: List<BillingCatalogItemEntity>
        ): List<OrderDraftLine> {
            val catalogByName = catalogItems.associateBy { it.name.trim().lowercase(Locale.ROOT) }
            val grouped = projectWithComponents.components.groupBy { it.name.trim() }
            return grouped.entries.map { (compName, comps) ->
                val matched = catalogByName[compName.lowercase(Locale.ROOT)]
                val sampleCat = comps.first().category
                OrderDraftLine(
                    localId = "draft_${UUID.randomUUID()}",
                    catalogItemId = matched?.id,
                    itemName = compName,
                    unit = matched?.let { BillingUnit.fromKey(it.unitKey) } ?: BillingUnit.PIECE,
                    quantity = comps.size.toDouble(),
                    unitPrice = matched?.unitPrice ?: defaultSuggestedRateForCategory(sampleCat)
                )
            }
        }

        fun defaultSuggestedRateForCategory(categoryKey: String): Double = when (categoryKey) {
            "SQUARE_BOX_TRUSS" -> 850.0
            "CIRCULAR_TRUSS" -> 2200.0
            "CORNER_JUNCTION" -> 350.0
            "PILLAR" -> 900.0
            "BEAM" -> 750.0
            "ROOF_FRAME" -> 4500.0
            "STAGE_PLATFORM" -> 1600.0
            "ENTRY_GATE" -> 6500.0
            "DECORATION" -> 600.0
            "FLORAL_DECOR" -> 1800.0
            "DECOR_PANEL" -> 1200.0
            "LIGHTING" -> 500.0
            "LED_SCREEN" -> 3500.0
            "CHANDELIER" -> 2500.0
            "FURNITURE" -> 1200.0
            else -> 1000.0
        }
    }
}
