package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.example.data.preferences.UserPreferences
import com.example.model.AppLanguage
import com.example.model.MeasurementUnit
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onSelectDarkMonochrome: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectUnit: (MeasurementUnit) -> Unit,
    onSelectDefaultGridMm: (Double) -> Unit,
    onSelectPreferredMoveStepMm: (Double) -> Unit,
    onToggleGridSnap: (Boolean) -> Unit,
    onToggleNodeSnap: (Boolean) -> Unit,
    onToggleShowGrid: (Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    val unitSymbol = stringResource(preferences.displayUnit.shortRes)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_settings),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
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
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Monochrome Black & White Studio Theme Selector
                item(key = "theme_card") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_theme_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_theme_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = !preferences.darkMonochrome,
                                    onClick = { onSelectDarkMonochrome(false) },
                                    label = { Text(stringResource(R.string.theme_light_mono)) },
                                    modifier = Modifier.testTag("settings_theme_light")
                                )
                                FilterChip(
                                    selected = preferences.darkMonochrome,
                                    onClick = { onSelectDarkMonochrome(true) },
                                    label = { Text(stringResource(R.string.theme_dark_mono)) },
                                    modifier = Modifier.testTag("settings_theme_dark")
                                )
                            }
                        }
                    }
                }

                // Bilingual Language Switch (English / Gujarati)
                item(key = "language_card") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_language_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_language_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = preferences.language == lang,
                                        onClick = { onSelectLanguage(lang) },
                                        label = { Text(stringResource(lang.labelRes)) },
                                        modifier = Modifier.testTag("settings_lang_${lang.isoCode}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Display Unit Conversion (ft, in, m, cm over canonical mm)
                item(key = "units_card") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_units_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_units_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MeasurementUnit.entries.forEach { unit ->
                                    FilterChip(
                                        selected = preferences.displayUnit == unit,
                                        onClick = { onSelectUnit(unit) },
                                        label = { Text(stringResource(unit.labelRes)) },
                                        modifier = Modifier.testTag("settings_unit_${unit.code}")
                                    )
                                }
                            }
                            Text(
                                text = "10 ft Truss = 3048 mm → ${preferences.displayUnit.formatMm(3048.0)} $unitSymbol",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // CAD Free Movement, Preferred Move Step & Snapping Defaults
                item(key = "cad_defaults_card") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_cad_defaults_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            SettingToggleRow(
                                label = stringResource(R.string.cad_snap_grid),
                                checked = preferences.snapToGrid,
                                onCheckedChange = onToggleGridSnap
                            )
                            SettingToggleRow(
                                label = stringResource(R.string.cad_snap_node),
                                checked = preferences.snapToNodes,
                                onCheckedChange = onToggleNodeSnap
                            )
                            SettingToggleRow(
                                label = stringResource(R.string.cad_grid_visible),
                                checked = preferences.showGrid,
                                onCheckedChange = onToggleShowGrid
                            )

                            Text(
                                text = stringResource(R.string.cad_move_step_label, unitSymbol),
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(76.2, 152.4, 304.8, 762.0, 1524.0).forEach { stepMm ->
                                    FilterChip(
                                        selected = abs(preferences.preferredMoveStepMm - stepMm) < 5.0,
                                        onClick = { onSelectPreferredMoveStepMm(stepMm) },
                                        label = {
                                            Text("${preferences.displayUnit.formatMm(stepMm)} $unitSymbol")
                                        }
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.settings_grid_spacing, unitSymbol),
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(762.0, 1524.0, 3048.0).forEach { mmVal ->
                                    FilterChip(
                                        selected = abs(preferences.defaultGridSpacingMm - mmVal) < 5.0,
                                        onClick = { onSelectDefaultGridMm(mmVal) },
                                        label = {
                                            Text("${preferences.displayUnit.formatMm(mmVal)} $unitSymbol")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Unified 2D CAD, 3D Studio & BOM Engine Info
                item(key = "unified_engine_card") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_3d_ready_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_3d_ready_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
