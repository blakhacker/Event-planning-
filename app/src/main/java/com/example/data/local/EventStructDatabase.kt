package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProjectEntity::class,
        StructuralComponentEntity::class,
        DimensionAnnotationEntity::class,
        ProjectVersionEntity::class,
        ChecklistItemEntity::class,
        CustomProfileEntity::class,
        InventoryItemEntity::class,
        ManualQtyOverrideEntity::class,
        BillingCatalogItemEntity::class,
        BillingOrderEntity::class,
        BillingOrderLineEntity::class,
        LedgerEntryEntity::class,
        LabourWorkerEntity::class,
        LabourAttendanceEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class EventStructDatabase : RoomDatabase() {

    abstract fun eventStructDao(): EventStructDao
    abstract fun financeDao(): FinanceDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `billing_catalog_items` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `unitKey` TEXT NOT NULL,
                        `unitPrice` REAL NOT NULL,
                        `categoryNote` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `billing_orders` (
                        `id` TEXT NOT NULL,
                        `invoiceNumber` TEXT NOT NULL,
                        `orderTitle` TEXT NOT NULL,
                        `clientName` TEXT NOT NULL,
                        `clientPhone` TEXT NOT NULL,
                        `projectId` TEXT,
                        `orderDate` TEXT NOT NULL,
                        `discountPercent` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `billing_order_lines` (
                        `id` TEXT NOT NULL,
                        `orderId` TEXT NOT NULL,
                        `catalogItemId` TEXT,
                        `itemName` TEXT NOT NULL,
                        `unitKey` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unitPrice` REAL NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`orderId`) REFERENCES `billing_orders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_billing_order_lines_orderId` ON `billing_order_lines` (`orderId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ledger_entries` (
                        `id` TEXT NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `categoryKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `partyName` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `paymentModeKey` TEXT NOT NULL,
                        `entryDate` TEXT NOT NULL,
                        `relatedOrderId` TEXT,
                        `relatedProjectId` TEXT,
                        `relatedWorkerId` TEXT,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ledger_entries_relatedOrderId` ON `ledger_entries` (`relatedOrderId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ledger_entries_relatedWorkerId` ON `ledger_entries` (`relatedWorkerId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `labour_workers` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `dayRate` REAL NOT NULL,
                        `nightRate` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `labour_attendance` (
                        `id` TEXT NOT NULL,
                        `workerId` TEXT NOT NULL,
                        `attendanceDate` TEXT NOT NULL,
                        `projectId` TEXT,
                        `dayShifts` REAL NOT NULL,
                        `nightShifts` REAL NOT NULL,
                        `dayRateSnapshot` REAL NOT NULL,
                        `nightRateSnapshot` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`workerId`) REFERENCES `labour_workers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_labour_attendance_workerId` ON `labour_attendance` (`workerId`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: EventStructDatabase? = null

        fun getInstance(context: Context): EventStructDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    EventStructDatabase::class.java,
                    "eventstruct_cad_studio.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
