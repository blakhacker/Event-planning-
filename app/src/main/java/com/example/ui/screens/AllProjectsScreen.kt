package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectWithComponents
import com.example.model.EventStructureType
import com.example.model.MeasurementUnit
import com.example.ui.components.ProjectBlueprintCard
import com.example.viewmodel.ProjectFilterState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllProjectsScreen(
    projects: List<ProjectWithComponents>,
    filterState: ProjectFilterState,
    displayUnit: MeasurementUnit,
    onBack: () -> Unit,
    onCreateProject: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onEventTypeFilterChange: (String?) -> Unit,
    onOutdoorFilterChange: (Boolean?) -> Unit,
    onOpenPlanner: (String) -> Unit,
    onOpen3D: (String) -> Unit,
    onOpenReports: (String) -> Unit,
    onEditProject: (ProjectEntity) -> Unit,
    onDuplicateProject: (String, String) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val copySuffix = stringResource(R.string.copy_suffix)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_all_projects),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("all_projects_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateProject,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.btn_new_project)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("all_projects_fab_create")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp)
            ) {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_projects_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filterState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_close))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("search_projects_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterState.outdoorFilter == null && filterState.eventTypeFilter == null,
                        onClick = {
                            onOutdoorFilterChange(null)
                            onEventTypeFilterChange(null)
                        },
                        label = { Text(stringResource(R.string.filter_all)) }
                    )
                    FilterChip(
                        selected = filterState.outdoorFilter == true,
                        onClick = {
                            onOutdoorFilterChange(if (filterState.outdoorFilter == true) null else true)
                        },
                        label = { Text(stringResource(R.string.env_outdoor)) }
                    )
                    FilterChip(
                        selected = filterState.outdoorFilter == false,
                        onClick = {
                            onOutdoorFilterChange(if (filterState.outdoorFilter == false) null else false)
                        },
                        label = { Text(stringResource(R.string.env_indoor)) }
                    )
                    EventStructureType.entries.forEach { type ->
                        FilterChip(
                            selected = filterState.eventTypeFilter == type.key,
                            onClick = {
                                onEventTypeFilterChange(
                                    if (filterState.eventTypeFilter == type.key) null else type.key
                                )
                            },
                            label = { Text(stringResource(type.labelRes)) }
                        )
                    }
                }

                if (projects.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.empty_projects_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(projects, key = { it.project.id }) { item ->
                            ProjectBlueprintCard(
                                item = item,
                                displayUnit = displayUnit,
                                onOpenPlanner = { onOpenPlanner(item.project.id) },
                                onOpen3D = { onOpen3D(item.project.id) },
                                onOpenReports = { onOpenReports(item.project.id) },
                                onEditDetails = { onEditProject(item.project) },
                                onDuplicate = { onDuplicateProject(item.project.id, copySuffix) },
                                onRename = { newName -> onRenameProject(item.project.id, newName) },
                                onDelete = { onDeleteProject(item.project.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}
