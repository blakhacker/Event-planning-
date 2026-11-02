package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BillingCatalogItemEntity
import com.example.data.local.BillingOrderEntity
import com.example.data.local.BillingOrderWithLines
import com.example.data.local.InventoryItemEntity
import com.example.data.local.LabourWorkerEntity
import com.example.data.local.LedgerEntryWithRunningBalance
import com.example.data.local.WorkerAccountSummary
import com.example.data.repository.FinanceRepository
import com.example.model.BillingUnit
import com.example.model.LedgerCategory
import com.example.model.LedgerEntryType
import com.example.model.LedgerFilter
import com.example.model.OrderDraftLine
import com.example.model.OverallFinanceOverview
import com.example.model.PaymentMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FinanceViewModel(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    val catalogItems: StateFlow<List<BillingCatalogItemEntity>> =
        financeRepository.catalogItems.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _catalogSearchQuery = MutableStateFlow("")
    val catalogSearchQuery: StateFlow<String> = _catalogSearchQuery.asStateFlow()

    val filteredCatalogItems: StateFlow<List<BillingCatalogItemEntity>> = combine(
        catalogItems,
        _catalogSearchQuery
    ) { items, query ->
        if (query.isBlank()) {
            items
        } else {
            items.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.categoryNote.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val ordersWithLines: StateFlow<List<BillingOrderWithLines>> =
        financeRepository.ordersWithLines.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val paidAmountsByOrderId: StateFlow<Map<String, Double>> =
        financeRepository.paidAmountsByOrderId.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val ledgerRowsNewestFirst: StateFlow<List<LedgerEntryWithRunningBalance>> =
        financeRepository.ledgerWithRunningBalanceNewestFirst.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _ledgerFilter = MutableStateFlow(LedgerFilter.ALL)
    val ledgerFilter: StateFlow<LedgerFilter> = _ledgerFilter.asStateFlow()

    private val _ledgerSearchQuery = MutableStateFlow("")
    val ledgerSearchQuery: StateFlow<String> = _ledgerSearchQuery.asStateFlow()

    val filteredLedgerRows: StateFlow<List<LedgerEntryWithRunningBalance>> = combine(
        ledgerRowsNewestFirst,
        _ledgerFilter,
        _ledgerSearchQuery
    ) { rows, filter, query ->
        rows.filter { row ->
            val e = row.entry
            val matchesFilter = when (filter) {
                LedgerFilter.ALL -> true
                LedgerFilter.PAYMENTS_IN -> e.entryType == LedgerEntryType.PAYMENT_IN.name
                LedgerFilter.EXPENSES_OUT -> e.entryType == LedgerEntryType.EXPENSE_OUT.name
                LedgerFilter.LABOUR_ONLY ->
                    e.categoryKey == LedgerCategory.LABOUR.name || !e.relatedWorkerId.isNullOrBlank()
            }
            val matchesQuery = query.isBlank() ||
                e.title.contains(query, ignoreCase = true) ||
                e.partyName.contains(query, ignoreCase = true) ||
                e.paymentModeKey.contains(query, ignoreCase = true) ||
                e.notes.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val workerSummaries: StateFlow<List<WorkerAccountSummary>> =
        financeRepository.workerAccountSummaries.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val overview: StateFlow<OverallFinanceOverview> =
        financeRepository.overallOverview.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = OverallFinanceOverview()
        )

    // --- Catalog Actions ---

    fun setCatalogSearchQuery(query: String) {
        _catalogSearchQuery.value = query
    }

    fun saveCatalogItem(
        existingId: String?,
        name: String,
        unit: BillingUnit,
        unitPrice: Double,
        categoryNote: String
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            financeRepository.saveCatalogItem(
                existingId = existingId,
                name = name,
                unit = unit,
                unitPrice = unitPrice,
                categoryNote = categoryNote
            )
        }
    }

    fun deleteCatalogItem(itemId: String) {
        viewModelScope.launch {
            financeRepository.deleteCatalogItem(itemId)
        }
    }

    fun importStudioItemsIntoCatalog(inventoryItems: List<InventoryItemEntity>) {
        viewModelScope.launch {
            financeRepository.importStudioItemsIntoCatalog(inventoryItems)
        }
    }

    // --- Order & Bill Actions ---

    fun saveOrderWithItems(
        existingOrder: BillingOrderEntity?,
        orderTitle: String,
        clientName: String,
        clientPhone: String,
        projectId: String?,
        orderDate: String,
        discountPercent: Double,
        notes: String,
        draftLines: List<OrderDraftLine>
    ) {
        if (orderTitle.isBlank() || clientName.isBlank() || draftLines.isEmpty()) return
        viewModelScope.launch {
            financeRepository.saveOrderWithItems(
                existingOrder = existingOrder,
                orderTitle = orderTitle,
                clientName = clientName,
                clientPhone = clientPhone,
                projectId = projectId,
                orderDate = orderDate,
                discountPercent = discountPercent,
                notes = notes,
                draftLines = draftLines
            )
        }
    }

    fun updateOrderDiscountPercent(orderId: String, discountPercent: Double) {
        viewModelScope.launch {
            financeRepository.updateOrderDiscountPercent(orderId, discountPercent)
        }
    }

    fun deleteOrder(orderId: String) {
        viewModelScope.launch {
            financeRepository.deleteOrder(orderId)
        }
    }

    // --- Ledger Actions ---

    fun setLedgerFilter(filter: LedgerFilter) {
        _ledgerFilter.value = filter
    }

    fun setLedgerSearchQuery(query: String) {
        _ledgerSearchQuery.value = query
    }

    fun recordLedgerEntry(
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
    ) {
        if (title.isBlank() || partyName.isBlank() || amount <= 0.0) return
        viewModelScope.launch {
            financeRepository.recordLedgerEntry(
                existingId = existingId,
                entryType = entryType,
                category = category,
                title = title,
                partyName = partyName,
                amount = amount,
                paymentMode = paymentMode,
                entryDate = entryDate,
                relatedOrderId = relatedOrderId,
                relatedProjectId = relatedProjectId,
                relatedWorkerId = relatedWorkerId,
                notes = notes
            )
        }
    }

    fun deleteLedgerEntry(entryId: String) {
        viewModelScope.launch {
            financeRepository.deleteLedgerEntry(entryId)
        }
    }

    // --- Labour & Attendance Actions ---

    fun saveWorker(
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        dayRate: Double,
        nightRate: Double,
        notes: String = "",
        existingCreatedAt: Long? = null
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            financeRepository.saveWorker(
                existingId = existingId,
                name = name,
                role = role,
                phone = phone,
                dayRate = dayRate,
                nightRate = nightRate,
                notes = notes,
                existingCreatedAt = existingCreatedAt
            )
        }
    }

    fun deleteWorker(workerId: String) {
        viewModelScope.launch {
            financeRepository.deleteWorker(workerId)
        }
    }

    fun logWorkerAttendance(
        worker: LabourWorkerEntity,
        attendanceDate: String,
        dayShifts: Double,
        nightShifts: Double,
        projectId: String? = null,
        notes: String = ""
    ) {
        if (dayShifts <= 0.0 && nightShifts <= 0.0) return
        viewModelScope.launch {
            financeRepository.logWorkerAttendance(
                worker = worker,
                attendanceDate = attendanceDate,
                dayShifts = dayShifts,
                nightShifts = nightShifts,
                projectId = projectId,
                notes = notes
            )
        }
    }

    fun deleteAttendance(attendanceId: String) {
        viewModelScope.launch {
            financeRepository.deleteAttendance(attendanceId)
        }
    }

    fun payWorker(
        worker: LabourWorkerEntity,
        amount: Double,
        paymentMode: PaymentMode,
        entryDate: String,
        notes: String = ""
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            financeRepository.payWorkerAndRecordExpense(
                worker = worker,
                amount = amount,
                paymentMode = paymentMode,
                entryDate = entryDate,
                notes = notes
            )
        }
    }

    class Factory(
        private val financeRepository: FinanceRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FinanceViewModel(financeRepository) as T
        }
    }
}
