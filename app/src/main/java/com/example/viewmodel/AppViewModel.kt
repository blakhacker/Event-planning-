package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.CustomProfileEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ManualQtyOverrideEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectWithComponents
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.EventStructRepository
import com.example.model.AppLanguage
import com.example.model.ComponentCategory
import com.example.model.ComponentPreset
import com.example.model.MaterialGrade
import com.example.model.MaterialSummaryRow
import com.example.model.MeasurementUnit
import com.example.model.StructuralLayer
import com.example.model.StructuralReviewStatus
import com.example.model.WorkspaceMode
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AppRoute {
    data object Dashboard : AppRoute
    data object AllProjects : AppRoute
    data class Planner(
        val projectId: String? = null,
        val initialMode: WorkspaceMode = WorkspaceMode.CAD
    ) : AppRoute
    data object MaterialInventory : AppRoute
    data class MaterialCalculator(val projectId: String? = null) : AppRoute
    data class Reports(val projectId: String? = null) : AppRoute
    data class BillingOrders(val initialProjectId: String? = null) : AppRoute
    data class LedgerAndLabour(val initialTab: Int = 0) : AppRoute
    data object SavedComponents : AppRoute
    data object Settings : AppRoute
}

data class ProjectFilterState(
    val searchQuery: String = "",
    val eventTypeFilter: String? = null,
    val outdoorFilter: Boolean? = null
)

class AppViewModel(
    private val repository: EventStructRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val backStack = ArrayDeque<AppRoute>().apply { addLast(AppRoute.Dashboard) }
    private val _currentRoute = MutableStateFlow<AppRoute>(AppRoute.Dashboard)
    val currentRoute: StateFlow<AppRoute> = _currentRoute.asStateFlow()

    private val _showProjectFormModal = MutableStateFlow(false)
    val showProjectFormModal: StateFlow<Boolean> = _showProjectFormModal.asStateFlow()

    private val _editingProject = MutableStateFlow<ProjectEntity?>(null)
    val editingProject: StateFlow<ProjectEntity?> = _editingProject.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    val projectsWithComponents: StateFlow<List<ProjectWithComponents>> =
        repository.projectsWithComponents.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _filterState = MutableStateFlow(ProjectFilterState())
    val filterState: StateFlow<ProjectFilterState> = _filterState.asStateFlow()

    val filteredProjects: StateFlow<List<ProjectWithComponents>> = combine(
        projectsWithComponents,
        _filterState
    ) { all, filter ->
        all.filter { item ->
            val p = item.project
            val matchesQuery = filter.searchQuery.isBlank() ||
                p.eventName.contains(filter.searchQuery, ignoreCase = true) ||
                p.clientName.contains(filter.searchQuery, ignoreCase = true) ||
                p.venueName.contains(filter.searchQuery, ignoreCase = true) ||
                p.venueLocation.contains(filter.searchQuery, ignoreCase = true)
            val matchesType = filter.eventTypeFilter == null || p.eventTypeKey == filter.eventTypeFilter
            val matchesEnv = filter.outdoorFilter == null || p.isOutdoor == filter.outdoorFilter
            matchesQuery && matchesType && matchesEnv
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val customProfiles: StateFlow<List<CustomProfileEntity>> = repository.customProfiles
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allComponentPresets: StateFlow<List<ComponentPreset>> = customProfiles
        .combine(flowOf(EventStructRepository.standardPresets)) { customList, standardList ->
            val mappedCustom = customList.map { custom ->
                ComponentPreset(
                    id = custom.id,
                    name = custom.name,
                    category = ComponentCategory.fromKey(custom.categoryKey),
                    lengthMm = custom.lengthMm,
                    widthMm = custom.widthMm,
                    heightMm = custom.heightMm,
                    defaultMaterial = MaterialGrade.fromKey(custom.defaultMaterialKey),
                    defaultLayer = StructuralLayer.fromKey(custom.defaultLayerKey),
                    isCustom = true
                )
            }
            standardList + mappedCustom
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = EventStructRepository.standardPresets
        )

    val inventoryItems: StateFlow<List<InventoryItemEntity>> = repository.inventoryItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- Calculator & Reports Project Selection ---
    private val _calculatorProjectId = MutableStateFlow<String?>(null)
    val calculatorProjectId: StateFlow<String?> = _calculatorProjectId.asStateFlow()

    private val _reportsProjectId = MutableStateFlow<String?>(null)
    val reportsProjectId: StateFlow<String?> = _reportsProjectId.asStateFlow()

    private val _stockBarLengthMm = MutableStateFlow(6096.0) // Default 20 ft master stock length
    val stockBarLengthMm: StateFlow<Double> = _stockBarLengthMm.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeCalculatorOverrides: StateFlow<List<ManualQtyOverrideEntity>> =
        _calculatorProjectId.flatMapLatest { pid ->
            if (pid == null) flowOf(emptyList()) else repository.observeManualOverrides(pid)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeReportsOverrides: StateFlow<List<ManualQtyOverrideEntity>> =
        _reportsProjectId.flatMapLatest { pid ->
            if (pid == null) flowOf(emptyList()) else repository.observeManualOverrides(pid)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeChecklist: StateFlow<List<ChecklistItemEntity>> =
        _reportsProjectId.flatMapLatest { pid ->
            if (pid == null) flowOf(emptyList()) else repository.observeChecklist(pid)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- Navigation ---
    fun navigateTo(route: AppRoute) {
        if (route is AppRoute.MaterialCalculator && route.projectId != null) {
            _calculatorProjectId.value = route.projectId
        }
        if (route is AppRoute.Reports && route.projectId != null) {
            selectReportsProject(route.projectId)
        }
        if (backStack.lastOrNull() != route) {
            if (route == AppRoute.Dashboard) {
                backStack.clear()
                backStack.addLast(AppRoute.Dashboard)
            } else {
                backStack.addLast(route)
            }
            _currentRoute.value = route
        }
    }

    fun navigateBack(): Boolean {
        if (backStack.size > 1) {
            backStack.removeLast()
            _currentRoute.value = backStack.last()
            return true
        }
        return false
    }

    // --- Project Modal ---
    fun openCreateProjectModal() {
        _editingProject.value = null
        _showProjectFormModal.value = true
    }

    fun openEditProjectModal(project: ProjectEntity) {
        _editingProject.value = project
        _showProjectFormModal.value = true
    }

    fun dismissProjectFormModal() {
        _showProjectFormModal.value = false
        _editingProject.value = null
    }

    fun saveOrCreateProject(
        existingId: String?,
        eventName: String,
        clientName: String,
        eventTypeKey: String,
        venueName: String,
        venueLocation: String,
        eventDate: String,
        venueLengthMm: Double,
        venueWidthMm: Double,
        availableHeightMm: Double,
        isOutdoor: Boolean,
        notes: String,
        openInPlannerAfterCreate: Boolean = true
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val targetId = existingId ?: UUID.randomUUID().toString()
            val existing = existingId?.let { repository.getProject(it) }
            val entity = ProjectEntity(
                id = targetId,
                eventName = eventName.trim(),
                clientName = clientName.trim(),
                eventTypeKey = eventTypeKey,
                venueName = venueName.trim(),
                venueLocation = venueLocation.trim(),
                eventDate = eventDate.trim(),
                venueLengthMm = venueLengthMm,
                venueWidthMm = venueWidthMm,
                availableHeightMm = availableHeightMm,
                isOutdoor = isOutdoor,
                notes = notes.trim(),
                reviewStatusKey = existing?.reviewStatusKey ?: StructuralReviewStatus.UNVERIFIED.key,
                gridSpacingMm = existing?.gridSpacingMm ?: preferences.value.defaultGridSpacingMm,
                canvasModeKey = existing?.canvasModeKey ?: "FIXED_VENUE",
                hiddenLayersCsv = existing?.hiddenLayersCsv ?: "",
                lockedLayersCsv = existing?.lockedLayersCsv ?: "",
                isStockAllocated = existing?.isStockAllocated ?: false,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                version = (existing?.version ?: 0) + 1
            )
            repository.saveProject(entity)
            repository.ensureDefaultChecklistForProject(targetId)
            _showProjectFormModal.value = false
            _editingProject.value = null
            if (existingId == null && openInPlannerAfterCreate) {
                navigateTo(AppRoute.Planner(projectId = targetId))
            }
        }
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch {
            repository.renameProject(projectId, newName)
        }
    }

    fun duplicateProject(projectId: String, copySuffix: String) {
        viewModelScope.launch {
            repository.duplicateProject(projectId, copySuffix)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            if (_calculatorProjectId.value == projectId) _calculatorProjectId.value = null
            if (_reportsProjectId.value == projectId) _reportsProjectId.value = null
        }
    }

    fun updateProjectReviewStatus(project: ProjectEntity, status: StructuralReviewStatus) {
        viewModelScope.launch {
            repository.saveProject(project.copy(reviewStatusKey = status.key))
        }
    }

    // --- Filters ---
    fun updateSearchQuery(query: String) {
        _filterState.update { it.copy(searchQuery = query) }
    }

    fun updateEventTypeFilter(typeKey: String?) {
        _filterState.update { it.copy(eventTypeFilter = typeKey) }
    }

    fun updateOutdoorFilter(isOutdoor: Boolean?) {
        _filterState.update { it.copy(outdoorFilter = isOutdoor) }
    }

    // --- Custom Profiles ---
    fun createCustomProfile(
        name: String,
        category: ComponentCategory,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        material: MaterialGrade,
        notes: String = ""
    ) {
        viewModelScope.launch {
            repository.saveCustomProfile(
                CustomProfileEntity(
                    id = UUID.randomUUID().toString(),
                    name = name.trim(),
                    categoryKey = category.key,
                    lengthMm = lengthMm,
                    widthMm = widthMm,
                    heightMm = heightMm,
                    defaultMaterialKey = material.key,
                    defaultLayerKey = if (category.isStructural) {
                        StructuralLayer.MAIN_STRUCTURE.key
                    } else {
                        StructuralLayer.DECORATION.key
                    },
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteCustomProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteCustomProfile(profileId)
        }
    }

    // --- Inventory & Explicit Stock Allocation ---
    fun saveInventoryItem(
        existingId: String?,
        materialName: String,
        category: ComponentCategory,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        availableQty: Int,
        unitPrice: Double?,
        supplier: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveInventoryItem(
                InventoryItemEntity(
                    id = existingId ?: UUID.randomUUID().toString(),
                    materialName = materialName.trim(),
                    categoryKey = category.key,
                    lengthMm = lengthMm,
                    widthMm = widthMm,
                    heightMm = heightMm,
                    availableQty = availableQty.coerceAtLeast(0),
                    unitPrice = unitPrice,
                    supplier = supplier.trim(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteInventoryItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteInventoryItem(itemId)
        }
    }

    fun toggleProjectStockAllocation(project: ProjectEntity, summaryRows: List<MaterialSummaryRow>) {
        viewModelScope.launch {
            repository.toggleProjectStockAllocation(project, summaryRows)
        }
    }

    // --- Calculator & Reports / Checklist ---
    fun selectCalculatorProject(projectId: String?) {
        _calculatorProjectId.value = projectId
    }

    fun selectReportsProject(projectId: String?) {
        _reportsProjectId.value = projectId
        if (projectId != null) {
            viewModelScope.launch {
                repository.ensureDefaultChecklistForProject(projectId)
            }
        }
    }

    fun toggleChecklistItem(item: ChecklistItemEntity) {
        viewModelScope.launch {
            repository.toggleChecklistItem(item)
        }
    }

    fun addChecklistItem(projectId: String, title: String) {
        viewModelScope.launch {
            repository.addChecklistItem(projectId, title)
        }
    }

    fun deleteChecklistItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteChecklistItem(itemId)
        }
    }

    fun setStockBarLengthMm(lengthMm: Double) {
        if (lengthMm >= 300.0) {
            _stockBarLengthMm.value = lengthMm
        }
    }

    fun setManualQtyOverride(projectId: String, groupKey: String, overrideQty: Int?) {
        viewModelScope.launch {
            repository.setManualQuantityOverride(projectId, groupKey, overrideQty)
        }
    }

    // --- Preferences ---
    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
        }
    }

    fun setDisplayUnit(unit: MeasurementUnit) {
        viewModelScope.launch {
            preferencesRepository.setDisplayUnit(unit)
        }
    }

    fun setDarkMonochrome(dark: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDarkMonochrome(dark)
        }
    }

    fun setDefaultGridSpacingMm(spacingMm: Double) {
        viewModelScope.launch {
            preferencesRepository.setDefaultGridSpacingMm(spacingMm)
        }
    }

    fun setPreferredMoveStepMm(stepMm: Double) {
        viewModelScope.launch {
            preferencesRepository.setPreferredMoveStepMm(stepMm)
        }
    }

    fun setSnapToGrid(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSnapToGrid(enabled)
        }
    }

    fun setSnapToNodes(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSnapToNodes(enabled)
        }
    }

    fun setShowGrid(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowGrid(enabled)
        }
    }

    class Factory(
        private val repository: EventStructRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(repository, preferencesRepository) as T
        }
    }
}
