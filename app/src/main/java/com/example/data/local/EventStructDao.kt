package com.example.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EventStructDao {

    @Transaction
    @Query("SELECT * FROM projects ORDER BY updatedAtMillis DESC")
    fun observeProjectsWithComponents(): Flow<List<ProjectWithComponents>>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    fun observeProjectById(projectId: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: String): ProjectEntity?

    @Upsert
    suspend fun upsertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET eventName = :newName, updatedAtMillis = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: String, newName: String, updatedAt: Long)

    @Query("UPDATE projects SET updatedAtMillis = :updatedAt, version = version + 1 WHERE id = :projectId")
    suspend fun touchProjectTimestamp(projectId: String, updatedAt: Long)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    // --- Structural Components ---
    @Query("SELECT * FROM structural_components WHERE projectId = :projectId")
    fun observeComponentsForProject(projectId: String): Flow<List<StructuralComponentEntity>>

    @Query("SELECT * FROM structural_components WHERE projectId = :projectId")
    suspend fun getComponentsForProject(projectId: String): List<StructuralComponentEntity>

    @Upsert
    suspend fun upsertComponents(components: List<StructuralComponentEntity>)

    @Query("DELETE FROM structural_components WHERE projectId = :projectId")
    suspend fun clearComponentsForProject(projectId: String)

    @Transaction
    suspend fun replaceProjectComponentsSnapshot(
        projectId: String,
        components: List<StructuralComponentEntity>,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        clearComponentsForProject(projectId)
        if (components.isNotEmpty()) {
            upsertComponents(components)
        }
        touchProjectTimestamp(projectId, updatedAt)
    }

    // --- Pinned Dimension Annotations ---
    @Query("SELECT * FROM dimension_annotations WHERE projectId = :projectId")
    fun observeDimensionsForProject(projectId: String): Flow<List<DimensionAnnotationEntity>>

    @Query("SELECT * FROM dimension_annotations WHERE projectId = :projectId")
    suspend fun getDimensionsForProject(projectId: String): List<DimensionAnnotationEntity>

    @Upsert
    suspend fun insertDimensionAnnotation(annotation: DimensionAnnotationEntity)

    @Query("DELETE FROM dimension_annotations WHERE id = :annotationId")
    suspend fun deleteDimensionById(annotationId: String)

    @Query("DELETE FROM dimension_annotations WHERE projectId = :projectId")
    suspend fun clearDimensionsForProject(projectId: String)

    // --- Project Version History ---
    @Query("SELECT * FROM project_versions WHERE projectId = :projectId ORDER BY createdAtMillis DESC")
    fun observeVersionsForProject(projectId: String): Flow<List<ProjectVersionEntity>>

    @Upsert
    suspend fun insertProjectVersion(version: ProjectVersionEntity)

    // --- Execution Checklists ---
    @Query("SELECT * FROM checklist_items WHERE projectId = :projectId ORDER BY sortOrder ASC")
    fun observeChecklistForProject(projectId: String): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_items WHERE projectId = :projectId ORDER BY sortOrder ASC")
    suspend fun getChecklistForProject(projectId: String): List<ChecklistItemEntity>

    @Upsert
    suspend fun upsertChecklistItems(items: List<ChecklistItemEntity>)

    @Upsert
    suspend fun upsertChecklistItem(item: ChecklistItemEntity)

    @Query("DELETE FROM checklist_items WHERE id = :itemId")
    suspend fun deleteChecklistItem(itemId: String)

    // --- Custom Profiles ---
    @Query("SELECT * FROM custom_profiles ORDER BY createdAtMillis DESC")
    fun observeCustomProfiles(): Flow<List<CustomProfileEntity>>

    @Upsert
    suspend fun upsertCustomProfile(profile: CustomProfileEntity)

    @Query("DELETE FROM custom_profiles WHERE id = :profileId")
    suspend fun deleteCustomProfileById(profileId: String)

    // --- Inventory ---
    @Query("SELECT * FROM inventory_items ORDER BY updatedAtMillis DESC")
    fun observeInventoryItems(): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items ORDER BY updatedAtMillis DESC")
    suspend fun getInventoryItemsOnce(): List<InventoryItemEntity>

    @Upsert
    suspend fun upsertInventoryItem(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items WHERE id = :itemId")
    suspend fun deleteInventoryItemById(itemId: String)

    // --- Manual Quantity Overrides ---
    @Query("SELECT * FROM manual_qty_overrides WHERE projectId = :projectId")
    fun observeManualOverrides(projectId: String): Flow<List<ManualQtyOverrideEntity>>

    @Upsert
    suspend fun upsertManualOverride(overrideEntity: ManualQtyOverrideEntity)

    @Query("DELETE FROM manual_qty_overrides WHERE projectId = :projectId AND groupKey = :groupKey")
    suspend fun clearManualOverride(projectId: String, groupKey: String)
}
