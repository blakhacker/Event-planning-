package com.example.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {

    // 1. Billing Rate Catalog
    @Query("SELECT * FROM billing_catalog_items ORDER BY name ASC")
    fun observeCatalogItems(): Flow<List<BillingCatalogItemEntity>>

    @Query("SELECT * FROM billing_catalog_items ORDER BY name ASC")
    suspend fun getCatalogItems(): List<BillingCatalogItemEntity>

    @Upsert
    suspend fun upsertCatalogItem(item: BillingCatalogItemEntity)

    @Upsert
    suspend fun upsertCatalogItems(items: List<BillingCatalogItemEntity>)

    @Query("DELETE FROM billing_catalog_items WHERE id = :itemId")
    suspend fun deleteCatalogItem(itemId: String)

    // 2. Client Orders & Itemized Lines
    @Transaction
    @Query("SELECT * FROM billing_orders ORDER BY updatedAtMillis DESC")
    fun observeOrdersWithLines(): Flow<List<BillingOrderWithLines>>

    @Transaction
    @Query("SELECT * FROM billing_orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderWithLines(orderId: String): BillingOrderWithLines?

    @Query("SELECT COUNT(*) FROM billing_orders")
    suspend fun getOrderCount(): Int

    @Upsert
    suspend fun upsertOrder(order: BillingOrderEntity)

    @Query("DELETE FROM billing_order_lines WHERE orderId = :orderId")
    suspend fun deleteOrderLines(orderId: String)

    @Upsert
    suspend fun upsertOrderLines(lines: List<BillingOrderLineEntity>)

    @Transaction
    suspend fun saveOrderAndReplaceLines(
        order: BillingOrderEntity,
        lines: List<BillingOrderLineEntity>
    ) {
        upsertOrder(order)
        deleteOrderLines(order.id)
        if (lines.isNotEmpty()) {
            upsertOrderLines(lines)
        }
    }

    @Query("UPDATE billing_orders SET discountPercent = :discountPercent, updatedAtMillis = :updatedAt WHERE id = :orderId")
    suspend fun updateOrderDiscount(orderId: String, discountPercent: Double, updatedAt: Long)

    @Query("DELETE FROM billing_orders WHERE id = :orderId")
    suspend fun deleteOrder(orderId: String)

    // 3. Payments & Expenses Detailed Ledger
    @Query("SELECT * FROM ledger_entries ORDER BY entryDate ASC, createdAtMillis ASC")
    fun observeLedgerChronological(): Flow<List<LedgerEntryEntity>>

    @Upsert
    suspend fun upsertLedgerEntry(entry: LedgerEntryEntity)

    @Query("DELETE FROM ledger_entries WHERE id = :entryId")
    suspend fun deleteLedgerEntry(entryId: String)

    // 4. Labour Workers & Day/Night Shift Attendance
    @Transaction
    @Query("SELECT * FROM labour_workers ORDER BY name ASC")
    fun observeWorkersWithAttendance(): Flow<List<WorkerWithAttendance>>

    @Upsert
    suspend fun upsertWorker(worker: LabourWorkerEntity)

    @Query("DELETE FROM labour_workers WHERE id = :workerId")
    suspend fun deleteWorker(workerId: String)

    @Upsert
    suspend fun upsertAttendance(attendance: LabourAttendanceEntity)

    @Query("DELETE FROM labour_attendance WHERE id = :attendanceId")
    suspend fun deleteAttendance(attendanceId: String)
}
