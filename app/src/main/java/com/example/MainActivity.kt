package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.EventStructDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.EventStructRepository
import com.example.data.repository.FinanceRepository
import com.example.model.AppLanguage
import com.example.model.MeasurementUnit
import com.example.model.WorkspaceMode
import com.example.ui.components.ProjectFormModal
import com.example.ui.screens.AllProjectsScreen
import com.example.ui.screens.BillingOrdersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LedgerAndLabourScreen
import com.example.ui.screens.MaterialCalculatorScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.ReportsExportScreen
import com.example.ui.screens.SavedComponentsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EventStructTheme
import com.example.viewmodel.AppRoute
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.FinanceViewModel
import com.example.viewmodel.PlannerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EventStructApp()
        }
    }
}

@Composable
fun EventStructApp() {
    val appContext = LocalContext.current.applicationContext
    val db = remember(appContext) {
        EventStructDatabase.getInstance(appContext)
    }
    val repository = remember(db) {
        EventStructRepository(db.eventStructDao())
    }
    val financeRepository = remember(db) {
        FinanceRepository(db.financeDao())
    }
    val preferencesRepository = remember(appContext) {
        UserPreferencesRepository(appContext)
    }

    val appViewModel: AppViewModel = viewModel(
        factory = AppViewModel.Factory(repository, preferencesRepository)
    )
    val plannerViewModel: PlannerViewModel = viewModel(
        factory = PlannerViewModel.Factory(repository)
    )
    val financeViewModel: FinanceViewModel = viewModel(
        factory = FinanceViewModel.Factory(financeRepository)
    )

    val preferences by appViewModel.preferences.collectAsStateWithLifecycle()
    val currentRoute by appViewModel.currentRoute.collectAsStateWithLifecycle()
    val allProjects by appViewModel.projectsWithComponents.collectAsStateWithLifecycle()
    val filteredProjects by appViewModel.filteredProjects.collectAsStateWithLifecycle()
    val filterState by appViewModel.filterState.collectAsStateWithLifecycle()
    val customProfiles by appViewModel.customProfiles.collectAsStateWithLifecycle()
    val allPresets by appViewModel.allComponentPresets.collectAsStateWithLifecycle()
    val inventoryItems by appViewModel.inventoryItems.collectAsStateWithLifecycle()
    val showProjectModal by appViewModel.showProjectFormModal.collectAsStateWithLifecycle()
    val editingProject by appViewModel.editingProject.collectAsStateWithLifecycle()

    val calculatorProjectId by appViewModel.calculatorProjectId.collectAsStateWithLifecycle()
    val calculatorOverrides by appViewModel.activeCalculatorOverrides.collectAsStateWithLifecycle()
    val reportsProjectId by appViewModel.reportsProjectId.collectAsStateWithLifecycle()
    val reportsOverrides by appViewModel.activeReportsOverrides.collectAsStateWithLifecycle()
    val activeChecklist by appViewModel.activeChecklist.collectAsStateWithLifecycle()
    val stockBarLengthMm by appViewModel.stockBarLengthMm.collectAsStateWithLifecycle()

    val plannerState by plannerViewModel.uiState.collectAsStateWithLifecycle()

    val catalogItems by financeViewModel.catalogItems.collectAsStateWithLifecycle()
    val filteredCatalogItems by financeViewModel.filteredCatalogItems.collectAsStateWithLifecycle()
    val catalogSearchQuery by financeViewModel.catalogSearchQuery.collectAsStateWithLifecycle()
    val ordersWithLines by financeViewModel.ordersWithLines.collectAsStateWithLifecycle()
    val paidAmountsByOrderId by financeViewModel.paidAmountsByOrderId.collectAsStateWithLifecycle()
    val allLedgerRows by financeViewModel.ledgerRowsNewestFirst.collectAsStateWithLifecycle()
    val filteredLedgerRows by financeViewModel.filteredLedgerRows.collectAsStateWithLifecycle()
    val ledgerFilter by financeViewModel.ledgerFilter.collectAsStateWithLifecycle()
    val ledgerSearchQuery by financeViewModel.ledgerSearchQuery.collectAsStateWithLifecycle()
    val workerSummaries by financeViewModel.workerSummaries.collectAsStateWithLifecycle()
    val financeOverview by financeViewModel.overview.collectAsStateWithLifecycle()

    val cycleNextUnit: () -> Unit = {
        val units = MeasurementUnit.entries
        val nextIdx = (units.indexOf(preferences.displayUnit) + 1) % units.size
        appViewModel.setDisplayUnit(units[nextIdx])
    }

    val toggleLanguage: () -> Unit = {
        val nextLang = if (preferences.language == AppLanguage.ENGLISH) {
            AppLanguage.GUJARATI
        } else {
            AppLanguage.ENGLISH
        }
        appViewModel.setLanguage(nextLang)
    }

    val toggleMonochromeTheme: () -> Unit = {
        appViewModel.setDarkMonochrome(!preferences.darkMonochrome)
    }

    EventStructTheme(
        language = preferences.language,
        darkMonochrome = preferences.darkMonochrome
    ) {
        AnimatedContent(
            targetState = currentRoute,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220)))
                    .togetherWith(fadeOut(tween(160)))
            },
            label = "app_route_transition"
        ) { route ->
            when (route) {
                AppRoute.Dashboard -> {
                    DashboardScreen(
                        preferences = preferences,
                        projects = allProjects,
                        customProfileCount = customProfiles.size,
                        inventoryCount = inventoryItems.size,
                        onCreateNewProject = { appViewModel.openCreateProjectModal() },
                        onNavigate = { appViewModel.navigateTo(it) },
                        onOpenProjectInPlanner = { projectId ->
                            appViewModel.navigateTo(
                                AppRoute.Planner(projectId = projectId, initialMode = WorkspaceMode.CAD)
                            )
                        },
                        onOpenProjectIn3D = { projectId ->
                            appViewModel.navigateTo(
                                AppRoute.Planner(projectId = projectId, initialMode = WorkspaceMode.VIEW_3D)
                            )
                        },
                        onOpenProjectReports = { projectId ->
                            appViewModel.navigateTo(AppRoute.Reports(projectId = projectId))
                        },
                        onEditProject = { proj -> appViewModel.openEditProjectModal(proj) },
                        onDuplicateProject = { pid, suffix -> appViewModel.duplicateProject(pid, suffix) },
                        onRenameProject = { pid, newName -> appViewModel.renameProject(pid, newName) },
                        onDeleteProject = { pid -> appViewModel.deleteProject(pid) },
                        onToggleLanguage = toggleLanguage,
                        onCycleUnit = cycleNextUnit,
                        onToggleMonochromeTheme = toggleMonochromeTheme
                    )
                }

                AppRoute.AllProjects -> {
                    AllProjectsScreen(
                        projects = filteredProjects,
                        filterState = filterState,
                        displayUnit = preferences.displayUnit,
                        onBack = { appViewModel.navigateBack() },
                        onCreateProject = { appViewModel.openCreateProjectModal() },
                        onSearchQueryChange = { appViewModel.updateSearchQuery(it) },
                        onEventTypeFilterChange = { appViewModel.updateEventTypeFilter(it) },
                        onOutdoorFilterChange = { appViewModel.updateOutdoorFilter(it) },
                        onOpenPlanner = { pid ->
                            appViewModel.navigateTo(
                                AppRoute.Planner(projectId = pid, initialMode = WorkspaceMode.CAD)
                            )
                        },
                        onOpen3D = { pid ->
                            appViewModel.navigateTo(
                                AppRoute.Planner(projectId = pid, initialMode = WorkspaceMode.VIEW_3D)
                            )
                        },
                        onOpenReports = { pid ->
                            appViewModel.navigateTo(AppRoute.Reports(projectId = pid))
                        },
                        onEditProject = { proj -> appViewModel.openEditProjectModal(proj) },
                        onDuplicateProject = { pid, suffix -> appViewModel.duplicateProject(pid, suffix) },
                        onRenameProject = { pid, newName -> appViewModel.renameProject(pid, newName) },
                        onDeleteProject = { pid -> appViewModel.deleteProject(pid) }
                    )
                }

                is AppRoute.Planner -> {
                    LaunchedEffect(route.projectId, route.initialMode) {
                        plannerViewModel.loadProject(route.projectId, route.initialMode)
                    }
                    PlannerScreen(
                        state = plannerState,
                        plannerViewModel = plannerViewModel,
                        allProjects = allProjects,
                        allPresets = allPresets,
                        preferences = preferences,
                        onBack = { appViewModel.navigateBack() },
                        onCreateNewProject = { appViewModel.openCreateProjectModal() },
                        onSelectProjectId = { pid ->
                            appViewModel.navigateBack()
                            appViewModel.navigateTo(AppRoute.Planner(projectId = pid))
                        },
                        onOpenMaterialCalculator = { pid ->
                            appViewModel.navigateTo(AppRoute.MaterialCalculator(projectId = pid))
                        },
                        onOpenReports = { pid ->
                            appViewModel.navigateTo(AppRoute.Reports(projectId = pid))
                        },
                        onCycleUnit = cycleNextUnit,
                        onToggleGridSnap = { appViewModel.setSnapToGrid(it) },
                        onToggleNodeSnap = { appViewModel.setSnapToNodes(it) },
                        onToggleShowGrid = { appViewModel.setShowGrid(it) },
                        onSetPreferredMoveStepMm = { appViewModel.setPreferredMoveStepMm(it) }
                    )
                }

                AppRoute.SavedComponents -> {
                    SavedComponentsScreen(
                        standardPresets = EventStructRepository.standardPresets,
                        customProfiles = customProfiles,
                        displayUnit = preferences.displayUnit,
                        onBack = { appViewModel.navigateBack() },
                        onCreateCustomProfile = { name, cat, l, w, h, mat ->
                            appViewModel.createCustomProfile(name, cat, l, w, h, mat)
                        },
                        onDeleteCustomProfile = { appViewModel.deleteCustomProfile(it) }
                    )
                }

                is AppRoute.MaterialCalculator -> {
                    MaterialCalculatorScreen(
                        projects = allProjects,
                        selectedProjectId = calculatorProjectId ?: route.projectId,
                        overrides = calculatorOverrides,
                        inventory = inventoryItems,
                        stockBarLengthMm = stockBarLengthMm,
                        displayUnit = preferences.displayUnit,
                        onBack = { appViewModel.navigateBack() },
                        onSelectProject = { appViewModel.selectCalculatorProject(it) },
                        onOpenPlanner = { pid ->
                            appViewModel.navigateTo(AppRoute.Planner(projectId = pid))
                        },
                        onOpenReports = { pid ->
                            appViewModel.navigateTo(AppRoute.Reports(projectId = pid))
                        },
                        onUpdateStockBarLengthMm = { appViewModel.setStockBarLengthMm(it) },
                        onSetManualOverride = { pid, gKey, qty ->
                            appViewModel.setManualQtyOverride(pid, gKey, qty)
                        },
                        onToggleStockAllocation = { proj, rows ->
                            appViewModel.toggleProjectStockAllocation(proj, rows)
                        },
                        onUpdateReviewStatus = { proj, st ->
                            appViewModel.updateProjectReviewStatus(proj, st)
                        }
                    )
                }

                is AppRoute.Reports -> {
                    ReportsExportScreen(
                        projects = allProjects,
                        selectedProjectId = reportsProjectId ?: route.projectId,
                        overrides = reportsOverrides,
                        inventory = inventoryItems,
                        checklist = activeChecklist,
                        stockBarLengthMm = stockBarLengthMm,
                        displayUnit = preferences.displayUnit,
                        onBack = { appViewModel.navigateBack() },
                        onSelectProject = { appViewModel.selectReportsProject(it) },
                        onOpenPlanner = { pid ->
                            appViewModel.navigateTo(AppRoute.Planner(projectId = pid))
                        },
                        onToggleChecklistItem = { appViewModel.toggleChecklistItem(it) },
                        onAddChecklistItem = { pid, title -> appViewModel.addChecklistItem(pid, title) },
                        onDeleteChecklistItem = { appViewModel.deleteChecklistItem(it) }
                    )
                }

                AppRoute.MaterialInventory -> {
                    InventoryScreen(
                        inventoryItems = inventoryItems,
                        activeProject = allProjects.firstOrNull(),
                        displayUnit = preferences.displayUnit,
                        onBack = { appViewModel.navigateBack() },
                        onSaveInventoryItem = { id, name, cat, l, w, h, qty, price, supplier, notes ->
                            appViewModel.saveInventoryItem(id, name, cat, l, w, h, qty, price, supplier, notes)
                        },
                        onDeleteInventoryItem = { appViewModel.deleteInventoryItem(it) }
                    )
                }

                AppRoute.Settings -> {
                    SettingsScreen(
                        preferences = preferences,
                        onBack = { appViewModel.navigateBack() },
                        onSelectDarkMonochrome = { appViewModel.setDarkMonochrome(it) },
                        onSelectLanguage = { appViewModel.setLanguage(it) },
                        onSelectUnit = { appViewModel.setDisplayUnit(it) },
                        onSelectDefaultGridMm = { appViewModel.setDefaultGridSpacingMm(it) },
                        onSelectPreferredMoveStepMm = { appViewModel.setPreferredMoveStepMm(it) },
                        onToggleGridSnap = { appViewModel.setSnapToGrid(it) },
                        onToggleNodeSnap = { appViewModel.setSnapToNodes(it) },
                        onToggleShowGrid = { appViewModel.setShowGrid(it) }
                    )
                }

                is AppRoute.BillingOrders -> {
                    BillingOrdersScreen(
                        financeViewModel = financeViewModel,
                        catalogItems = catalogItems,
                        filteredCatalogItems = filteredCatalogItems,
                        catalogSearchQuery = catalogSearchQuery,
                        ordersWithLines = ordersWithLines,
                        paidAmountsByOrderId = paidAmountsByOrderId,
                        overview = financeOverview,
                        projects = allProjects,
                        inventoryItems = inventoryItems,
                        initialProjectId = route.initialProjectId,
                        onBack = { appViewModel.navigateBack() },
                        onOpenLedgerAndLabour = {
                            appViewModel.navigateTo(AppRoute.LedgerAndLabour(initialTab = 0))
                        }
                    )
                }

                is AppRoute.LedgerAndLabour -> {
                    LedgerAndLabourScreen(
                        financeViewModel = financeViewModel,
                        overview = financeOverview,
                        allLedgerRows = allLedgerRows,
                        filteredLedgerRows = filteredLedgerRows,
                        ledgerFilter = ledgerFilter,
                        ledgerSearchQuery = ledgerSearchQuery,
                        ordersWithLines = ordersWithLines,
                        workerSummaries = workerSummaries,
                        initialTab = route.initialTab,
                        onBack = { appViewModel.navigateBack() },
                        onOpenBillingOrders = {
                            appViewModel.navigateTo(
                                AppRoute.BillingOrders(initialProjectId = allProjects.firstOrNull()?.project?.id)
                            )
                        }
                    )
                }
            }
        }

        if (showProjectModal) {
            ProjectFormModal(
                initialProject = editingProject,
                initialDisplayUnit = preferences.displayUnit,
                onDismiss = { appViewModel.dismissProjectFormModal() },
                onConfirmSave = { existingId, eventName, clientName, eventTypeKey, venueName, venueLoc, eventDate, lMm, wMm, hMm, isOutdoor, notes ->
                    appViewModel.saveOrCreateProject(
                        existingId = existingId,
                        eventName = eventName,
                        clientName = clientName,
                        eventTypeKey = eventTypeKey,
                        venueName = venueName,
                        venueLocation = venueLoc,
                        eventDate = eventDate,
                        venueLengthMm = lMm,
                        venueWidthMm = wMm,
                        availableHeightMm = hMm,
                        isOutdoor = isOutdoor,
                        notes = notes
                    )
                }
            )
        }
    }
}
