package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.model.OrderBillCalculation

@Entity(tableName = "billing_catalog_items")
data class BillingCatalogItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val unitKey: String,
    val unitPrice: Double,
    val categoryNote: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "billing_orders")
data class BillingOrderEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val orderTitle: String,
    val clientName: String,
    val clientPhone: String = "",
    val projectId: String? = null,
    val orderDate: String,
    val discountPercent: Double = 0.0,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "billing_order_lines",
    foreignKeys = [
        ForeignKey(
            entity = BillingOrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["orderId"], name = "index_billing_order_lines_orderId")
    ]
)
data class BillingOrderLineEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val catalogItemId: String? = null,
    val itemName: String,
    val unitKey: String = "PIECE",
    val quantity: Double,
    val unitPrice: Double,
    val sortOrder: Int = 0
)

val BillingOrderLineEntity.lineTotal: Double
    get() = quantity * unitPrice

data class BillingOrderWithLines(
    @Embedded val order: BillingOrderEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val lines: List<BillingOrderLineEntity>
) {
    val sortedLines: List<BillingOrderLineEntity>
        get() = lines.sortedBy { it.sortOrder }

    fun calculateBill(paidAmount: Double = 0.0): OrderBillCalculation {
        val rawSubtotal = lines.sumOf { it.quantity * it.unitPrice }
        return OrderBillCalculation.compute(
            subtotal = rawSubtotal,
            discountPercent = order.discountPercent,
            paidAmount = paidAmount
        )
    }
}

@Entity(
    tableName = "ledger_entries",
    indices = [
        Index(value = ["relatedOrderId"], name = "index_ledger_entries_relatedOrderId"),
        Index(value = ["relatedWorkerId"], name = "index_ledger_entries_relatedWorkerId")
    ]
)
data class LedgerEntryEntity(
    @PrimaryKey val id: String,
    val entryType: String,
    val categoryKey: String,
    val title: String,
    val partyName: String,
    val amount: Double,
    val paymentModeKey: String,
    val entryDate: String,
    val relatedOrderId: String? = null,
    val relatedProjectId: String? = null,
    val relatedWorkerId: String? = null,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class LedgerEntryWithRunningBalance(
    val entry: LedgerEntryEntity,
    val runningBalanceAfter: Double
)

@Entity(tableName = "labour_workers")
data class LabourWorkerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String = "",
    val phone: String = "",
    val dayRate: Double,
    val nightRate: Double,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "labour_attendance",
    foreignKeys = [
        ForeignKey(
            entity = LabourWorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["workerId"], name = "index_labour_attendance_workerId")
    ]
)
data class LabourAttendanceEntity(
    @PrimaryKey val id: String,
    val workerId: String,
    val attendanceDate: String,
    val projectId: String? = null,
    val dayShifts: Double,
    val nightShifts: Double,
    val dayRateSnapshot: Double,
    val nightRateSnapshot: Double,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

val LabourAttendanceEntity.totalWage: Double
    get() = (dayShifts * dayRateSnapshot) + (nightShifts * nightRateSnapshot)

data class WorkerWithAttendance(
    @Embedded val worker: LabourWorkerEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "workerId"
    )
    val attendanceRecords: List<LabourAttendanceEntity>
) {
    val sortedAttendance: List<LabourAttendanceEntity>
        get() = attendanceRecords.sortedWith(
            compareByDescending<LabourAttendanceEntity> { it.attendanceDate }
                .thenByDescending { it.createdAtMillis }
        )

    val totalDayShifts: Double
        get() = attendanceRecords.sumOf { it.dayShifts }

    val totalNightShifts: Double
        get() = attendanceRecords.sumOf { it.nightShifts }

    val totalEarned: Double
        get() = attendanceRecords.sumOf { it.totalWage }
}

data class WorkerAccountSummary(
    val workerWithAttendance: WorkerWithAttendance,
    val totalPaid: Double
) {
    val worker: LabourWorkerEntity get() = workerWithAttendance.worker
    val totalDayShifts: Double get() = workerWithAttendance.totalDayShifts
    val totalNightShifts: Double get() = workerWithAttendance.totalNightShifts
    val totalEarned: Double get() = workerWithAttendance.totalEarned
    val balancePayable: Double get() = (totalEarned - totalPaid).coerceAtLeast(0.0)
}
