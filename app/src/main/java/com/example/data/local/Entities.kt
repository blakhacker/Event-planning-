package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val eventName: String,
    val clientName: String,
    val eventTypeKey: String,
    val venueName: String,
    val venueLocation: String,
    val eventDate: String,
    val venueLengthMm: Double,
    val venueWidthMm: Double,
    val availableHeightMm: Double,
    val isOutdoor: Boolean,
    val notes: String,
    val reviewStatusKey: String = "UNVERIFIED",
    val gridSpacingMm: Double = 762.0, // Default 2.5 ft reference grid
    val canvasModeKey: String = "FIXED_VENUE",
    val hiddenLayersCsv: String = "",
    val lockedLayersCsv: String = "",
    val isStockAllocated: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val version: Int = 1
)

@Entity(
    tableName = "structural_components",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class StructuralComponentEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val profileId: String?,
    val name: String,
    val category: String,
    val xMm: Double,
    val yMm: Double,
    val zElevationMm: Double = 0.0,
    val lengthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val rotationDeg: Double = 0.0,
    val materialGrade: String = "ALUMINIUM",
    val layer: String = "MAIN_STRUCTURE",
    val groupId: String? = null,
    val inventoryRefId: String? = null
)

@Entity(
    tableName = "dimension_annotations",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class DimensionAnnotationEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val startXMm: Double,
    val startYMm: Double,
    val endXMm: Double,
    val endYMm: Double
)

@Entity(
    tableName = "project_versions",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ProjectVersionEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val versionNumber: Int,
    val label: String,
    val serializedComponents: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "checklist_items",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ChecklistItemEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

data class ProjectWithComponents(
    @Embedded val project: ProjectEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val components: List<StructuralComponentEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "projectId"
    )
    val dimensions: List<DimensionAnnotationEntity> = emptyList()
)

@Entity(tableName = "custom_profiles")
data class CustomProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val categoryKey: String,
    val lengthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val defaultMaterialKey: String,
    val defaultLayerKey: String = "MAIN_STRUCTURE",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "inventory_items")
data class InventoryItemEntity(
    @PrimaryKey val id: String,
    val materialName: String,
    val categoryKey: String,
    val lengthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val availableQty: Int,
    val unitPrice: Double? = null,
    val supplier: String = "",
    val notes: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_qty_overrides",
    primaryKeys = ["projectId", "groupKey"],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ManualQtyOverrideEntity(
    val projectId: String,
    val groupKey: String,
    val overrideQty: Int,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
