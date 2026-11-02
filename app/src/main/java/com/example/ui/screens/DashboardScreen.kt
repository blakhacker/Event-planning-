package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectWithComponents
import com.example.data.preferences.UserPreferences
import com.example.data.repository.EventStructRepository
import com.example.model.AppLanguage
import com.example.model.MeasurementUnit
import com.example.model.WorkspaceMode
import com.example.ui.components.ProjectBlueprintCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AppRoute

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    preferences: UserPreferences,
    projects: List<ProjectWithComponents>,
    customProfileCount: Int,
    inventoryCount: Int,
    onCreateNewProject: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onOpenProjectInPlanner: (String) -> Unit,
    onOpenProjectIn3D: (String) -> Unit,
    onOpenProjectReports: (String) -> Unit,
    onEditProject: (ProjectEntity) -> Unit,
    onDuplicateProject: (String, String) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    onCycleUnit: () -> Unit,
    onToggleMonochromeTheme: () -> Unit
) {
    val copySuffix = stringResource(R.string.copy_suffix)
    val recentProjects = projects.take(3)
    val latestProjectId = projects.firstOrNull()?.project?.id

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = MaterialTheme.shapes.extraSmall,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Architecture,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    AssistChip(
                        onClick = onCycleUnit,
                        label = {
                            Text(
                                text = stringResource(preferences.displayUnit.shortRes).uppercase(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Straighten,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("dashboard_unit_chip")
                    )
                    Spacer(Modifier.width(4.dp))
                    AssistChip(
                        onClick = onToggleLanguage,
                        label = {
                            Text(
                                text = if (preferences.language == AppLanguage.ENGLISH) "EN/ગુ" else "ગુ/EN",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("dashboard_language_chip")
                    )
                    IconButton(
                        onClick = onToggleMonochromeTheme,
                        modifier = Modifier.testTag("dashboard_theme_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Contrast,
                            contentDescription = stringResource(R.string.settings_theme_title)
                        )
                    }
                    IconButton(
                        onClick = { onNavigate(AppRoute.Settings) },
                        modifier = Modifier.testTag("dashboard_settings_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 900.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item(key = "hero_banner") {
                    HeroStudioBanner(
                        projectCount = projects.size,
                        activeUnit = preferences.displayUnit,
                        totalLibraryCount = EventStructRepository.standardPresets.size + customProfileCount,
                        inventoryCount = inventoryCount,
                        onCreateNewProject = onCreateNewProject,
                        onOpenLatestPlanner = {
                            onNavigate(AppRoute.Planner(projectId = latestProjectId, initialMode = WorkspaceMode.CAD))
                        }
                    )
                }

                item(key = "studio_modules") {
                    StudioModulesGrid(
                        onOpenPlanner = {
                            onNavigate(AppRoute.Planner(projectId = latestProjectId, initialMode = WorkspaceMode.CAD))
                        },
                        onOpen3DStudio = {
                            onNavigate(AppRoute.Planner(projectId = latestProjectId, initialMode = WorkspaceMode.VIEW_3D))
                        },
                        onOpenBillingOrders = {
                            onNavigate(AppRoute.BillingOrders(initialProjectId = latestProjectId))
                        },
                        onOpenLedgerAndLabour = {
                            onNavigate(AppRoute.LedgerAndLabour(initialTab = 0))
                        },
                        onOpenAllProjects = { onNavigate(AppRoute.AllProjects) },
                        onOpenReports = { onNavigate(AppRoute.Reports(projectId = latestProjectId)) },
                        onOpenSavedComponents = { onNavigate(AppRoute.SavedComponents) },
                        onOpenMaterialCalculator = {
                            onNavigate(AppRoute.MaterialCalculator(projectId = latestProjectId))
                        },
                        onOpenMaterialInventory = { onNavigate(AppRoute.MaterialInventory) },
                        onOpenSettings = { onNavigate(AppRoute.Settings) }
                    )
                }

                item(key = "recent_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.nav_recent_projects),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (projects.isNotEmpty()) {
                            TextButton(
                                onClick = { onNavigate(AppRoute.AllProjects) },
                                modifier = Modifier.testTag("btn_view_all_projects")
                            ) {
                                Text(stringResource(R.string.btn_view_all))
                            }
                        }
                    }
                }

                if (recentProjects.isEmpty()) {
                    item(key = "empty_projects") {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Architecture,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(42.dp)
                                )
                                Text(
                                    text = stringResource(R.string.empty_projects_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.empty_projects_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onCreateNewProject,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("empty_state_create_project_btn")
                                ) {
                                    Icon(Icons.Default.AddCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.nav_create_project))
                                }
                            }
                        }
                    }
                } else {
                    items(recentProjects, key = { it.project.id }) { projItem ->
                        ProjectBlueprintCard(
                            item = projItem,
                            displayUnit = preferences.displayUnit,
                            onOpenPlanner = { onOpenProjectInPlanner(projItem.project.id) },
                            onOpen3D = { onOpenProjectIn3D(projItem.project.id) },
                            onOpenReports = { onOpenProjectReports(projItem.project.id) },
                            onEditDetails = { onEditProject(projItem.project) },
                            onDuplicate = { onDuplicateProject(projItem.project.id, copySuffix) },
                            onRename = { newName -> onRenameProject(projItem.project.id, newName) },
                            onDelete = { onDeleteProject(projItem.project.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStudioBanner(
    projectCount: Int,
    activeUnit: MeasurementUnit,
    totalLibraryCount: Int,
    inventoryCount: Int,
    onCreateNewProject: () -> Unit,
    onOpenLatestPlanner: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_monochrome_studio_banner_1793631617733),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.08f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                                )
                            )
                        )
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.studio_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniPill(
                        label = stringResource(R.string.stat_projects),
                        value = projectCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniPill(
                        label = stringResource(R.string.stat_active_unit),
                        value = stringResource(activeUnit.shortRes).uppercase(),
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniPill(
                        label = stringResource(R.string.stat_custom_profiles),
                        value = totalLibraryCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniPill(
                        label = stringResource(R.string.stat_inventory_skus),
                        value = inventoryCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateNewProject,
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                            .testTag("hero_create_project_button")
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.nav_create_project),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenLatestPlanner,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_open_planner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Architecture,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.nav_structural_planner),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudioModulesGrid(
    onOpenPlanner: () -> Unit,
    onOpen3DStudio: () -> Unit,
    onOpenBillingOrders: () -> Unit,
    onOpenLedgerAndLabour: () -> Unit,
    onOpenAllProjects: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSavedComponents: () -> Unit,
    onOpenMaterialCalculator: () -> Unit,
    onOpenMaterialInventory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleActionTile(
                title = stringResource(R.string.nav_structural_planner),
                subtitle = stringResource(R.string.desc_structural_planner),
                icon = Icons.Default.Architecture,
                emphasized = true,
                onClick = onOpenPlanner,
                testTag = "tile_structural_planner",
                modifier = Modifier.weight(1f)
            )
            ModuleActionTile(
                title = stringResource(R.string.nav_3d_visualizer),
                subtitle = stringResource(R.string.desc_3d_visualizer),
                icon = Icons.Default.ViewInAr,
                emphasized = true,
                onClick = onOpen3DStudio,
                testTag = "tile_3d_visualizer",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleActionTile(
                title = stringResource(R.string.nav_billing_orders),
                subtitle = stringResource(R.string.desc_billing_orders),
                icon = Icons.Default.Receipt,
                emphasized = true,
                onClick = onOpenBillingOrders,
                testTag = "tile_billing_orders",
                modifier = Modifier.weight(1f)
            )
            ModuleActionTile(
                title = stringResource(R.string.nav_ledger_labour),
                subtitle = stringResource(R.string.desc_ledger_labour),
                icon = Icons.Default.AccountBalanceWallet,
                emphasized = true,
                onClick = onOpenLedgerAndLabour,
                testTag = "tile_ledger_labour",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleActionTile(
                title = stringResource(R.string.nav_reports_exports),
                subtitle = stringResource(R.string.desc_reports_exports),
                icon = Icons.Default.Description,
                emphasized = false,
                onClick = onOpenReports,
                testTag = "tile_reports_exports",
                modifier = Modifier.weight(1f)
            )
            ModuleActionTile(
                title = stringResource(R.string.nav_material_calculator),
                subtitle = stringResource(R.string.desc_material_calculator),
                icon = Icons.Default.Calculate,
                emphasized = false,
                onClick = onOpenMaterialCalculator,
                testTag = "tile_material_calculator",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleActionTile(
                title = stringResource(R.string.nav_material_inventory),
                subtitle = stringResource(R.string.desc_material_inventory),
                icon = Icons.Default.Inventory2,
                emphasized = false,
                onClick = onOpenMaterialInventory,
                testTag = "tile_material_inventory",
                modifier = Modifier.weight(1f)
            )
            ModuleActionTile(
                title = stringResource(R.string.nav_saved_components),
                subtitle = stringResource(R.string.desc_saved_components),
                icon = Icons.Default.Category,
                emphasized = false,
                onClick = onOpenSavedComponents,
                testTag = "tile_saved_components",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModuleActionTile(
                title = stringResource(R.string.nav_all_projects),
                subtitle = stringResource(R.string.desc_all_projects),
                icon = Icons.Default.FolderOpen,
                emphasized = false,
                onClick = onOpenAllProjects,
                testTag = "tile_all_projects",
                modifier = Modifier.weight(1f)
            )
            ModuleActionTile(
                title = stringResource(R.string.nav_settings),
                subtitle = stringResource(R.string.desc_settings),
                icon = Icons.Default.Settings,
                emphasized = false,
                onClick = onOpenSettings,
                testTag = "tile_settings",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ModuleActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    emphasized: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (emphasized) 1.5.dp else 1.dp,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = if (emphasized) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (emphasized) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
