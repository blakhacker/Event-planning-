package com.example.data.repository

import com.example.data.local.ChecklistItemEntity
import com.example.data.local.CustomProfileEntity
import com.example.data.local.DimensionAnnotationEntity
import com.example.data.local.EventStructDao
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ManualQtyOverrideEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.ProjectWithComponents
import com.example.data.local.StructuralComponentEntity
import com.example.model.ComponentCategory
import com.example.model.ComponentPreset
import com.example.model.MaterialGrade
import com.example.model.MaterialSummaryRow
import com.example.model.StockOptimizationSummary
import com.example.model.StructuralLayer
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.Flow

class EventStructRepository(
    private val dao: EventStructDao
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val componentListType = Types.newParameterizedType(
        List::class.java,
        StructuralComponentEntity::class.java
    )
    private val componentListAdapter = moshi.adapter<List<StructuralComponentEntity>>(componentListType)

    val projectsWithComponents: Flow<List<ProjectWithComponents>> = dao.observeProjectsWithComponents()
    val customProfiles: Flow<List<CustomProfileEntity>> = dao.observeCustomProfiles()
    val inventoryItems: Flow<List<InventoryItemEntity>> = dao.observeInventoryItems()

    fun observeProject(projectId: String): Flow<ProjectEntity?> = dao.observeProjectById(projectId)

    fun observeComponents(projectId: String): Flow<List<StructuralComponentEntity>> =
        dao.observeComponentsForProject(projectId)

    fun observeDimensions(projectId: String): Flow<List<DimensionAnnotationEntity>> =
        dao.observeDimensionsForProject(projectId)

    fun observeVersions(projectId: String): Flow<List<ProjectVersionEntity>> =
        dao.observeVersionsForProject(projectId)

    fun observeChecklist(projectId: String): Flow<List<ChecklistItemEntity>> =
        dao.observeChecklistForProject(projectId)

    fun observeManualOverrides(projectId: String): Flow<List<ManualQtyOverrideEntity>> =
        dao.observeManualOverrides(projectId)

    suspend fun getProject(projectId: String): ProjectEntity? = dao.getProjectById(projectId)

    suspend fun getComponents(projectId: String): List<StructuralComponentEntity> =
        dao.getComponentsForProject(projectId)

    suspend fun getDimensions(projectId: String): List<DimensionAnnotationEntity> =
        dao.getDimensionsForProject(projectId)

    suspend fun getChecklist(projectId: String): List<ChecklistItemEntity> =
        dao.getChecklistForProject(projectId)

    suspend fun saveProject(project: ProjectEntity) {
        dao.upsertProject(project.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun ensureDefaultChecklistForProject(projectId: String) {
        val existing = dao.getChecklistForProject(projectId)
        if (existing.isEmpty()) {
            val defaults = listOf(
                "Verify venue floor dimensions, clear height & ground levelness",
                "Confirm professional structural engineer sign-off for load & rigging",
                "Stage and count Square Box Trusses, junction cubes, base plates & pins",
                "Assemble outer perimeter frame & corner vertical support pillars",
                "Assemble inner mandap / stage structural frame & cross roof spans",
                "Install stage platform decks, steps & safety skirting",
                "Rig lighting bars, LED screens & chandeliers within certified load limits",
                "Install flame-retardant fabric draping, floral valances & final safety audit"
            ).mapIndexed { idx, title ->
                ChecklistItemEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    title = title,
                    isCompleted = false,
                    sortOrder = idx
                )
            }
            dao.upsertChecklistItems(defaults)
        }
    }

    suspend fun toggleChecklistItem(item: ChecklistItemEntity) {
        dao.upsertChecklistItem(item.copy(isCompleted = !item.isCompleted))
    }

    suspend fun addChecklistItem(projectId: String, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val existing = dao.getChecklistForProject(projectId)
        val nextSort = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        dao.upsertChecklistItem(
            ChecklistItemEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                title = trimmed,
                isCompleted = false,
                sortOrder = nextSort
            )
        )
    }

    suspend fun deleteChecklistItem(itemId: String) {
        dao.deleteChecklistItem(itemId)
    }

    suspend fun renameProject(projectId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renameProject(projectId, trimmed, System.currentTimeMillis())
        }
    }

    suspend fun duplicateProject(sourceProjectId: String, copySuffix: String): String? {
        val existing = dao.getProjectById(sourceProjectId) ?: return null
        val sourceComponents = dao.getComponentsForProject(sourceProjectId)
        val sourceDims = dao.getDimensionsForProject(sourceProjectId)
        val now = System.currentTimeMillis()
        val newProjectId = UUID.randomUUID().toString()
        val duplicatedProject = existing.copy(
            id = newProjectId,
            eventName = "${existing.eventName} ($copySuffix)",
            isStockAllocated = false,
            createdAtMillis = now,
            updatedAtMillis = now,
            version = 1
        )
        dao.upsertProject(duplicatedProject)
        if (sourceComponents.isNotEmpty()) {
            val groupIdMap = mutableMapOf<String, String>()
            val copiedComponents = sourceComponents.map { comp ->
                val mappedGroup = comp.groupId?.let { oldGid ->
                    groupIdMap.getOrPut(oldGid) { UUID.randomUUID().toString() }
                }
                comp.copy(
                    id = UUID.randomUUID().toString(),
                    projectId = newProjectId,
                    groupId = mappedGroup
                )
            }
            dao.upsertComponents(copiedComponents)
        }
        for (dim in sourceDims) {
            dao.insertDimensionAnnotation(
                dim.copy(id = UUID.randomUUID().toString(), projectId = newProjectId)
            )
        }
        ensureDefaultChecklistForProject(newProjectId)
        return newProjectId
    }

    suspend fun deleteProject(projectId: String) {
        dao.deleteProjectById(projectId)
    }

    suspend fun saveProjectSnapshot(
        projectId: String,
        components: List<StructuralComponentEntity>
    ) {
        dao.replaceProjectComponentsSnapshot(
            projectId = projectId,
            components = components,
            updatedAt = System.currentTimeMillis()
        )
    }

    // --- Pinned Dimension Annotations ---
    suspend fun addDimensionAnnotation(
        projectId: String,
        startXMm: Double,
        startYMm: Double,
        endXMm: Double,
        endYMm: Double
    ) {
        dao.insertDimensionAnnotation(
            DimensionAnnotationEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                startXMm = startXMm,
                startYMm = startYMm,
                endXMm = endXMm,
                endYMm = endYMm
            )
        )
    }

    suspend fun clearDimensionAnnotations(projectId: String) {
        dao.clearDimensionsForProject(projectId)
    }

    // --- Project Version History ---
    suspend fun saveVersionHistorySnapshot(
        projectId: String,
        label: String,
        components: List<StructuralComponentEntity>
    ) {
        val project = dao.getProjectById(projectId) ?: return
        val json = componentListAdapter.toJson(components)
        val nextVer = project.version + 1
        dao.insertProjectVersion(
            ProjectVersionEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                versionNumber = nextVer,
                label = label.trim().ifEmpty { "Version v$nextVer" },
                serializedComponents = json,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        dao.upsertProject(project.copy(version = nextVer, updatedAtMillis = System.currentTimeMillis()))
    }

    fun parseVersionSnapshotComponents(
        projectId: String,
        versionEntity: ProjectVersionEntity
    ): List<StructuralComponentEntity> {
        val parsed = runCatching {
            componentListAdapter.fromJson(versionEntity.serializedComponents)
        }.getOrNull().orEmpty()
        return parsed.map { it.copy(projectId = projectId) }
    }

    // --- Custom Profiles ---
    suspend fun saveCustomProfile(profile: CustomProfileEntity) {
        dao.upsertCustomProfile(profile)
    }

    suspend fun deleteCustomProfile(profileId: String) {
        dao.deleteCustomProfileById(profileId)
    }

    // --- Inventory & Explicit Stock Allocation ---
    suspend fun saveInventoryItem(item: InventoryItemEntity) {
        dao.upsertInventoryItem(item.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deleteInventoryItem(itemId: String) {
        dao.deleteInventoryItemById(itemId)
    }

    /**
     * Explicitly allocates or releases warehouse inventory stock for a project ONLY when the user
     * clicks Confirm/Release Allocation (never auto-deducts on design save).
     */
    suspend fun toggleProjectStockAllocation(
        project: ProjectEntity,
        summaryRows: List<MaterialSummaryRow>
    ) {
        val allInv = dao.getInventoryItemsOnce().toMutableList()
        val allocating = !project.isStockAllocated
        val now = System.currentTimeMillis()

        for (row in summaryRows) {
            val req = row.effectiveRequiredQty
            if (req <= 0) continue
            val matchIndex = allInv.indexOfFirst { inv ->
                inv.categoryKey == row.category.key &&
                    abs(inv.lengthMm - row.lengthMm) <= 15.0 &&
                    abs(inv.widthMm - row.widthMm) <= 15.0
            }
            if (matchIndex >= 0) {
                val item = allInv[matchIndex]
                val updatedQty = if (allocating) {
                    (item.availableQty - req).coerceAtLeast(0)
                } else {
                    item.availableQty + req
                }
                val updatedItem = item.copy(availableQty = updatedQty, updatedAtMillis = now)
                allInv[matchIndex] = updatedItem
                dao.upsertInventoryItem(updatedItem)
            }
        }
        dao.upsertProject(project.copy(isStockAllocated = allocating, updatedAtMillis = now))
    }

    suspend fun setManualQuantityOverride(projectId: String, groupKey: String, overrideQty: Int?) {
        if (overrideQty == null) {
            dao.clearManualOverride(projectId, groupKey)
        } else {
            dao.upsertManualOverride(
                ManualQtyOverrideEntity(
                    projectId = projectId,
                    groupKey = groupKey,
                    overrideQty = overrideQty.coerceAtLeast(0)
                )
            )
        }
    }

    companion object {
        /**
         * Complete EventStruct Component Library (Sections 8 & 9):
         * Strictly separated into Structural Components vs Decorative/AV/Furniture Components.
         * All dimensions stored in canonical millimetres (1 ft = 304.8 mm).
         */
        val standardPresets: List<ComponentPreset> = listOf(
            // ================= STRUCTURAL COMPONENTS =================
            ComponentPreset(
                id = "preset_truss_10ft",
                name = "10 ft Square Box Truss",
                category = ComponentCategory.SQUARE_BOX_TRUSS,
                lengthMm = 3048.0,
                widthMm = 304.8,
                heightMm = 304.8,
                defaultElevationZMm = 3657.6,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.MAIN_STRUCTURE
            ),
            ComponentPreset(
                id = "preset_truss_8ft",
                name = "8 ft Square Box Truss",
                category = ComponentCategory.SQUARE_BOX_TRUSS,
                lengthMm = 2438.4,
                widthMm = 304.8,
                heightMm = 304.8,
                defaultElevationZMm = 3657.6,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.MAIN_STRUCTURE
            ),
            ComponentPreset(
                id = "preset_truss_5ft",
                name = "5 ft Square Box Truss",
                category = ComponentCategory.SQUARE_BOX_TRUSS,
                lengthMm = 1524.0,
                widthMm = 304.8,
                heightMm = 304.8,
                defaultElevationZMm = 3657.6,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.MAIN_STRUCTURE
            ),
            ComponentPreset(
                id = "preset_truss_2_5ft",
                name = "2.5 ft Square Box Truss",
                category = ComponentCategory.SQUARE_BOX_TRUSS,
                lengthMm = 762.0,
                widthMm = 304.8,
                heightMm = 304.8,
                defaultElevationZMm = 3048.0,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.INNER_STRUCTURE
            ),
            ComponentPreset(
                id = "preset_circular_truss_12ft",
                name = "12 ft Circular Truss Ring",
                category = ComponentCategory.CIRCULAR_TRUSS,
                lengthMm = 3657.6,
                widthMm = 304.8,
                heightMm = 304.8,
                defaultElevationZMm = 3962.4,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.ROOF
            ),
            ComponentPreset(
                id = "preset_truss_cube_1ft",
                name = "1 ft 6-Way Truss Junction Cube",
                category = ComponentCategory.CORNER_JUNCTION,
                lengthMm = 304.8,
                widthMm = 304.8,
                heightMm = 304.8,
                defaultElevationZMm = 3657.6,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.MAIN_STRUCTURE
            ),
            ComponentPreset(
                id = "preset_pillar_12ft",
                name = "12 ft Vertical Truss Pillar",
                category = ComponentCategory.PILLAR,
                lengthMm = 381.0,
                widthMm = 381.0,
                heightMm = 3657.6,
                defaultElevationZMm = 0.0,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.PILLARS
            ),
            ComponentPreset(
                id = "preset_pillar_16ft",
                name = "16 ft Heavy Ground-Support Tower",
                category = ComponentCategory.PILLAR,
                lengthMm = 457.2,
                widthMm = 457.2,
                heightMm = 4876.8,
                defaultElevationZMm = 0.0,
                defaultMaterial = MaterialGrade.GALVANIZED_STEEL,
                defaultLayer = StructuralLayer.PILLARS
            ),
            ComponentPreset(
                id = "preset_beam_8ft",
                name = "8 ft Horizontal Cross Beam",
                category = ComponentCategory.BEAM,
                lengthMm = 2438.4,
                widthMm = 203.2,
                heightMm = 254.0,
                defaultElevationZMm = 3657.6,
                defaultMaterial = MaterialGrade.GALVANIZED_STEEL,
                defaultLayer = StructuralLayer.ROOF
            ),
            ComponentPreset(
                id = "preset_roof_rafter_20ft",
                name = "20 ft Gazebo Roof Truss Span",
                category = ComponentCategory.ROOF_FRAME,
                lengthMm = 6096.0,
                widthMm = 304.8,
                heightMm = 304.8,
                defaultElevationZMm = 4267.2,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.ROOF
            ),
            ComponentPreset(
                id = "preset_stage_8x4",
                name = "8 × 4 ft Modular Stage Platform",
                category = ComponentCategory.STAGE_PLATFORM,
                lengthMm = 2438.4,
                widthMm = 1219.2,
                heightMm = 914.4,
                defaultElevationZMm = 0.0,
                defaultMaterial = MaterialGrade.PLY_STAGE,
                defaultLayer = StructuralLayer.STAGE
            ),
            ComponentPreset(
                id = "preset_stage_12x8",
                name = "12 × 8 ft Main Stage Deck",
                category = ComponentCategory.STAGE_PLATFORM,
                lengthMm = 3657.6,
                widthMm = 2438.4,
                heightMm = 914.4,
                defaultElevationZMm = 0.0,
                defaultMaterial = MaterialGrade.PLY_STAGE,
                defaultLayer = StructuralLayer.STAGE
            ),
            ComponentPreset(
                id = "preset_stage_riser_6x4",
                name = "6 × 4 ft Stage Riser & Steps",
                category = ComponentCategory.STAGE_PLATFORM,
                lengthMm = 1828.8,
                widthMm = 1219.2,
                heightMm = 609.6,
                defaultElevationZMm = 0.0,
                defaultMaterial = MaterialGrade.PLY_STAGE,
                defaultLayer = StructuralLayer.STAGE
            ),
            ComponentPreset(
                id = "preset_entry_gate_16ft",
                name = "16 ft Grand Entry Gate Portal",
                category = ComponentCategory.ENTRY_GATE,
                lengthMm = 4876.8,
                widthMm = 609.6,
                heightMm = 4267.2,
                defaultElevationZMm = 0.0,
                defaultMaterial = MaterialGrade.ALUMINIUM,
                defaultLayer = StructuralLayer.OUTER_STRUCTURE
            ),

            // ================= DECORATIVE, LIGHTING & FURNITURE =================
            ComponentPreset(
                id = "preset_decor_drape_10ft",
                name = "10 ft Mandap Fabric Drape",
                category = ComponentCategory.DECORATION,
                lengthMm = 3048.0,
                widthMm = 180.0,
                heightMm = 3048.0,
                defaultElevationZMm = 609.6,
                defaultMaterial = MaterialGrade.DECOR_FABRIC,
                defaultLayer = StructuralLayer.DECORATION
            ),
            ComponentPreset(
                id = "preset_floral_arch_8ft",
                name = "8 ft Floral Valance / Garland",
                category = ComponentCategory.FLORAL_DECOR,
                lengthMm = 2438.4,
                widthMm = 304.8,
                heightMm = 609.6,
                defaultElevationZMm = 3048.0,
                defaultMaterial = MaterialGrade.DECOR_FABRIC,
                defaultLayer = StructuralLayer.DECORATION
            ),
            ComponentPreset(
                id = "preset_decor_panel_8x4",
                name = "8 × 4 ft Carved Jali Backdrop Panel",
                category = ComponentCategory.DECOR_PANEL,
                lengthMm = 1219.2,
                widthMm = 152.4,
                heightMm = 2438.4,
                defaultElevationZMm = 914.4,
                defaultMaterial = MaterialGrade.PLY_STAGE,
                defaultLayer = StructuralLayer.DECORATION
            ),
            ComponentPreset(
                id = "preset_led_par_bar",
                name = "4 ft Warm LED Rigging Bar",
                category = ComponentCategory.LIGHTING,
                lengthMm = 1219.2,
                widthMm = 254.0,
                heightMm = 254.0,
                defaultElevationZMm = 3505.2,
                defaultMaterial = MaterialGrade.ELECTRONICS_AV,
                defaultLayer = StructuralLayer.LIGHTING
            ),
            ComponentPreset(
                id = "preset_led_screen_12x8",
                name = "12 × 8 ft P3 LED Video Wall",
                category = ComponentCategory.LED_SCREEN,
                lengthMm = 3657.6,
                widthMm = 254.0,
                heightMm = 2438.4,
                defaultElevationZMm = 914.4,
                defaultMaterial = MaterialGrade.ELECTRONICS_AV,
                defaultLayer = StructuralLayer.LIGHTING
            ),
            ComponentPreset(
                id = "preset_chandelier_4ft",
                name = "4 ft Suspended Crystal Chandelier",
                category = ComponentCategory.CHANDELIER,
                lengthMm = 1219.2,
                widthMm = 1219.2,
                heightMm = 1066.8,
                defaultElevationZMm = 2743.2,
                defaultMaterial = MaterialGrade.ELECTRONICS_AV,
                defaultLayer = StructuralLayer.LIGHTING
            ),
            ComponentPreset(
                id = "preset_round_table_5ft",
                name = "5 ft Banquet Round Table & Chairs",
                category = ComponentCategory.FURNITURE,
                lengthMm = 1524.0,
                widthMm = 1524.0,
                heightMm = 762.0,
                defaultElevationZMm = 0.0,
                defaultMaterial = MaterialGrade.PLY_STAGE,
                defaultLayer = StructuralLayer.FURNITURE
            )
        )

        fun buildMaterialGroupKey(
            category: ComponentCategory,
            lengthMm: Double,
            widthMm: Double,
            heightMm: Double,
            material: MaterialGrade
        ): String {
            val rLen = lengthMm.roundToLong()
            val rWid = widthMm.roundToLong()
            val rHei = heightMm.roundToLong()
            return "${category.key}_${rLen}_${rWid}_${rHei}_${material.key}"
        }

        fun calculateMaterialSummary(
            components: List<StructuralComponentEntity>,
            overrides: List<ManualQtyOverrideEntity>,
            inventory: List<InventoryItemEntity>
        ): List<MaterialSummaryRow> {
            val distinctComponents = components.distinctBy { it.id }
            val overrideMap = overrides.associate { it.groupKey to it.overrideQty }

            return distinctComponents
                .groupBy { comp ->
                    val cat = ComponentCategory.fromKey(comp.category)
                    val mat = MaterialGrade.fromKey(comp.materialGrade)
                    buildMaterialGroupKey(cat, comp.lengthMm, comp.widthMm, comp.heightMm, mat)
                }
                .map { (groupKey, groupList) ->
                    val sample = groupList.first()
                    val cat = ComponentCategory.fromKey(sample.category)
                    val mat = MaterialGrade.fromKey(sample.materialGrade)

                    val matchingStock = inventory.filter { inv ->
                        inv.categoryKey == cat.key &&
                            abs(inv.lengthMm - sample.lengthMm) <= 15.0 &&
                            abs(inv.widthMm - sample.widthMm) <= 15.0
                    }.sumOf { it.availableQty }
                    val hasMatchingInventory = inventory.any { inv ->
                        inv.categoryKey == cat.key &&
                            abs(inv.lengthMm - sample.lengthMm) <= 15.0 &&
                            abs(inv.widthMm - sample.widthMm) <= 15.0
                    }

                    MaterialSummaryRow(
                        groupKey = groupKey,
                        componentName = sample.name,
                        category = cat,
                        materialGrade = mat,
                        lengthMm = sample.lengthMm,
                        widthMm = sample.widthMm,
                        heightMm = sample.heightMm,
                        drawnCount = groupList.size,
                        manualOverrideCount = overrideMap[groupKey],
                        availableInventoryQty = if (hasMatchingInventory) matchingStock else null
                    )
                }
                .sortedWith(
                    compareByDescending<MaterialSummaryRow> { it.category.isStructural }
                        .thenBy { it.category.ordinal }
                        .thenByDescending { it.lengthMm }
                )
        }

        fun optimizeLinearTrussStock(
            summaryRows: List<MaterialSummaryRow>,
            stockLengthMm: Double
        ): StockOptimizationSummary {
            val safeStock = stockLengthMm.coerceAtLeast(304.8)
            val trussPiecesMm = mutableListOf<Double>()
            for (row in summaryRows) {
                if (row.category == ComponentCategory.SQUARE_BOX_TRUSS ||
                    row.category == ComponentCategory.BEAM ||
                    row.category == ComponentCategory.ROOF_FRAME
                ) {
                    repeat(row.effectiveRequiredQty) {
                        trussPiecesMm.add(row.lengthMm)
                    }
                }
            }
            if (trussPiecesMm.isEmpty()) {
                return StockOptimizationSummary(
                    stockLengthMm = safeStock,
                    totalTrussLinearMm = 0.0,
                    stockPiecesNeeded = 0,
                    leftoverMm = 0.0,
                    wastagePercent = 0.0
                )
            }

            val totalLinearMm = trussPiecesMm.sum()
            val sortedDescending = trussPiecesMm.sortedDescending()
            var totalBars = 0
            val binCapacities = mutableListOf<Double>()

            for (piece in sortedDescending) {
                if (piece > safeStock) {
                    val needed = ceil(piece / safeStock).toInt()
                    totalBars += needed
                    val leftover = needed * safeStock - piece
                    if (leftover > 1.0) {
                        binCapacities.add(leftover)
                    }
                } else {
                    val idx = binCapacities.indexOfFirst { it >= piece - 0.5 }
                    if (idx >= 0) {
                        binCapacities[idx] -= piece
                    } else {
                        totalBars += 1
                        binCapacities.add(safeStock - piece)
                    }
                }
            }
            val totalSuppliedMm = totalBars * safeStock
            val leftoverTotalMm = (totalSuppliedMm - totalLinearMm).coerceAtLeast(0.0)
            val wastagePct = if (totalSuppliedMm > 0.0) {
                (leftoverTotalMm / totalSuppliedMm) * 100.0
            } else {
                0.0
            }
            return StockOptimizationSummary(
                stockLengthMm = safeStock,
                totalTrussLinearMm = totalLinearMm,
                stockPiecesNeeded = totalBars,
                leftoverMm = leftoverTotalMm,
                wastagePercent = String.format(Locale.US, "%.1f", wastagePct).toDouble()
            )
        }
    }
}
