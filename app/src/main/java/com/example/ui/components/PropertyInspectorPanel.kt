package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.StructuralComponentEntity
import com.example.model.ComponentCategory
import com.example.model.MaterialGrade
import com.example.model.MeasurementUnit
import com.example.model.StructuralLayer
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertyInspectorPanel(
    selectedComponent: StructuralComponentEntity?,
    displayUnit: MeasurementUnit,
    isLayerLocked: Boolean,
    onApplyProperties: (
        name: String,
        xMm: Double,
        yMm: Double,
        zElevationMm: Double,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        rotationDeg: Double,
        material: MaterialGrade,
        layer: StructuralLayer
    ) -> Unit,
    onRotateBy: (Double) -> Unit,
    onDuplicate: () -> Unit,
    onSaveToLibrary: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unitShort = stringResource(displayUnit.shortRes)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.prop_panel_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        if (selectedComponent == null) {
            Text(
                text = stringResource(R.string.prop_no_selection),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        var nameText by remember(selectedComponent.id) { mutableStateOf(selectedComponent.name) }
        var lengthText by remember(selectedComponent.id, selectedComponent.lengthMm, displayUnit) {
            mutableStateOf(displayUnit.formatMm(selectedComponent.lengthMm))
        }
        var widthText by remember(selectedComponent.id, selectedComponent.widthMm, displayUnit) {
            mutableStateOf(displayUnit.formatMm(selectedComponent.widthMm))
        }
        var heightText by remember(selectedComponent.id, selectedComponent.heightMm, displayUnit) {
            mutableStateOf(displayUnit.formatMm(selectedComponent.heightMm))
        }
        var xText by remember(selectedComponent.id, selectedComponent.xMm, displayUnit) {
            mutableStateOf(displayUnit.formatMm(selectedComponent.xMm))
        }
        var yText by remember(selectedComponent.id, selectedComponent.yMm, displayUnit) {
            mutableStateOf(displayUnit.formatMm(selectedComponent.yMm))
        }
        var zText by remember(selectedComponent.id, selectedComponent.zElevationMm, displayUnit) {
            mutableStateOf(displayUnit.formatMm(selectedComponent.zElevationMm))
        }
        var rotText by remember(selectedComponent.id, selectedComponent.rotationDeg) {
            mutableStateOf(String.format(Locale.US, "%.1f", selectedComponent.rotationDeg).trimEnd('0').trimEnd('.'))
        }
        var selectedMaterial by remember(selectedComponent.id, selectedComponent.materialGrade) {
            mutableStateOf(MaterialGrade.fromKey(selectedComponent.materialGrade))
        }
        var selectedLayer by remember(selectedComponent.id, selectedComponent.layer) {
            mutableStateOf(StructuralLayer.fromKey(selectedComponent.layer))
        }
        var hasDimensionError by remember(selectedComponent.id) { mutableStateOf(false) }

        LaunchedEffect(selectedComponent.name) {
            nameText = selectedComponent.name
        }

        if (isLayerLocked) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.prop_locked_layer_msg),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (hasDimensionError) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.error_invalid_dimension),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onRotateBy(90.0) },
                enabled = !isLayerLocked,
                modifier = Modifier.testTag("prop_btn_rotate_90")
            ) {
                Icon(Icons.Default.RotateRight, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.prop_rotate_90))
            }
            OutlinedButton(
                onClick = { onRotateBy(45.0) },
                enabled = !isLayerLocked,
                modifier = Modifier.testTag("prop_btn_rotate_45")
            ) {
                Text(stringResource(R.string.prop_rotate_45))
            }
            OutlinedButton(
                onClick = onDuplicate,
                modifier = Modifier.testTag("prop_btn_duplicate")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.prop_duplicate))
            }
            OutlinedButton(
                onClick = onSaveToLibrary,
                modifier = Modifier.testTag("prop_btn_save_profile")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.prop_save_profile))
            }
        }

        OutlinedTextField(
            value = nameText,
            onValueChange = { nameText = it },
            enabled = !isLayerLocked,
            singleLine = true,
            label = { Text(stringResource(R.string.prop_component_name)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("prop_input_name")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = lengthText,
                onValueChange = {
                    lengthText = it
                    hasDimensionError = false
                },
                enabled = !isLayerLocked,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.field_comp_length, unitShort)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("prop_input_length")
            )
            OutlinedTextField(
                value = widthText,
                onValueChange = {
                    widthText = it
                    hasDimensionError = false
                },
                enabled = !isLayerLocked,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.field_comp_width, unitShort)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("prop_input_width")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = xText,
                onValueChange = { xText = it },
                enabled = !isLayerLocked,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.field_x_coord, unitShort)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("prop_input_x")
            )
            OutlinedTextField(
                value = yText,
                onValueChange = { yText = it },
                enabled = !isLayerLocked,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.field_y_coord, unitShort)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("prop_input_y")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it },
                enabled = !isLayerLocked,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.field_comp_height, unitShort)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("prop_input_height")
            )
            OutlinedTextField(
                value = rotText,
                onValueChange = { rotText = it },
                enabled = !isLayerLocked,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.field_rotation_deg)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("prop_input_rotation")
            )
        }

        OutlinedTextField(
            value = zText,
            onValueChange = { zText = it },
            enabled = !isLayerLocked,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            label = { Text(stringResource(R.string.field_z_coord, unitShort)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("prop_input_z")
        )

        Text(
            text = stringResource(R.string.prop_material),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MaterialGrade.entries.forEach { mat ->
                FilterChip(
                    selected = selectedMaterial == mat,
                    onClick = { if (!isLayerLocked) selectedMaterial = mat },
                    label = { Text(stringResource(mat.labelRes)) }
                )
            }
        }

        Text(
            text = stringResource(R.string.prop_layer),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StructuralLayer.entries.forEach { lyr ->
                FilterChip(
                    selected = selectedLayer == lyr,
                    onClick = { selectedLayer = lyr },
                    label = { Text(stringResource(lyr.labelRes)) }
                )
            }
        }

        Button(
            onClick = {
                val parsedL = displayUnit.parseInputToMm(lengthText)
                val parsedW = displayUnit.parseInputToMm(widthText)
                val parsedH = displayUnit.parseInputToMm(heightText)
                val parsedX = displayUnit.parseInputToMm(xText)
                val parsedY = displayUnit.parseInputToMm(yText)
                val parsedZ = displayUnit.parseInputToMm(zText) ?: 0.0
                val parsedRot = rotText.trim().toDoubleOrNull() ?: selectedComponent.rotationDeg

                if (parsedL == null || parsedL <= 0.0 ||
                    parsedW == null || parsedW <= 0.0 ||
                    parsedH == null || parsedH <= 0.0 ||
                    parsedX == null || parsedY == null
                ) {
                    hasDimensionError = true
                } else {
                    onApplyProperties(
                        nameText,
                        parsedX,
                        parsedY,
                        parsedZ,
                        parsedL,
                        parsedW,
                        parsedH,
                        parsedRot,
                        selectedMaterial,
                        selectedLayer
                    )
                }
            },
            enabled = !isLayerLocked,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("prop_btn_apply")
        ) {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.prop_apply_changes))
        }

        HorizontalDivider()

        OutlinedButton(
            onClick = onDelete,
            enabled = !isLayerLocked,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("prop_btn_delete")
        ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.prop_delete))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExactPlacementDialog(
    venueLengthMm: Double,
    venueWidthMm: Double,
    availableHeightMm: Double,
    displayUnit: MeasurementUnit,
    onDismiss: () -> Unit,
    onPlaceSingleComponent: (
        name: String,
        category: ComponentCategory,
        xMm: Double,
        yMm: Double,
        zMm: Double,
        lengthMm: Double,
        widthMm: Double,
        heightMm: Double,
        rotationDeg: Double,
        material: MaterialGrade,
        layer: StructuralLayer
    ) -> Unit,
    onPlaceRectFrame: (
        centerXMm: Double,
        centerYMm: Double,
        frameLengthMm: Double,
        frameWidthMm: Double,
        crossSectionMm: Double,
        layer: StructuralLayer,
        material: MaterialGrade
    ) -> Unit,
    onPlaceGazeboAssembly: (
        centerXMm: Double,
        centerYMm: Double,
        outerLengthMm: Double,
        outerWidthMm: Double,
        innerLengthMm: Double,
        innerWidthMm: Double,
        pillarHeightMm: Double,
        crossSectionMm: Double,
        material: MaterialGrade
    ) -> Unit
) {
    val unitShort = stringResource(displayUnit.shortRes)
    var tabIndex by remember { mutableIntStateOf(0) }

    var nameText by remember { mutableStateOf("Square Box Truss") }
    var category by remember { mutableStateOf(ComponentCategory.SQUARE_BOX_TRUSS) }
    var xText by remember { mutableStateOf(displayUnit.formatMm(venueLengthMm / 2.0)) }
    var yText by remember { mutableStateOf(displayUnit.formatMm(venueWidthMm / 2.0)) }
    var zText by remember { mutableStateOf(displayUnit.formatMm((availableHeightMm * 0.75).coerceAtLeast(3048.0))) }
    var lenText by remember { mutableStateOf(displayUnit.formatMm(3048.0)) } // 10 ft
    var widText by remember { mutableStateOf(displayUnit.formatMm(304.8)) }  // 1 ft cross-section
    var heiText by remember { mutableStateOf(displayUnit.formatMm(304.8)) }
    var rotText by remember { mutableStateOf("0") }

    // Frame & Gazebo Outer + Inner Mandap Dimensions
    var outerSpanXText by remember { mutableStateOf(displayUnit.formatMm((venueLengthMm * 0.65).coerceIn(6096.0, 12192.0))) }
    var outerSpanYText by remember { mutableStateOf(displayUnit.formatMm((venueWidthMm * 0.65).coerceIn(6096.0, 12192.0))) }
    var innerSpanXText by remember { mutableStateOf(displayUnit.formatMm(3657.6)) } // 12 ft inner mandap
    var innerSpanYText by remember { mutableStateOf(displayUnit.formatMm(3657.6)) } // 12 ft inner mandap
    var pillarHeightText by remember { mutableStateOf(displayUnit.formatMm((availableHeightMm * 0.75).coerceIn(3048.0, 4876.8))) }

    var layer by remember { mutableStateOf(StructuralLayer.MAIN_STRUCTURE) }
    var material by remember { mutableStateOf(MaterialGrade.ALUMINIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.exact_input_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TabRow(selectedTabIndex = tabIndex) {
                    Tab(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        text = { Text(stringResource(R.string.tab_single_object)) }
                    )
                    Tab(
                        selected = tabIndex == 1,
                        onClick = {
                            tabIndex = 1
                            layer = StructuralLayer.OUTER_STRUCTURE
                        },
                        text = { Text(stringResource(R.string.tab_rect_frame)) }
                    )
                    Tab(
                        selected = tabIndex == 2,
                        onClick = { tabIndex = 2 },
                        text = { Text(stringResource(R.string.tab_gazebo_builder)) },
                        modifier = Modifier.testTag("tab_gazebo_builder")
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = xText,
                        onValueChange = { xText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = { Text(stringResource(R.string.field_x_coord, unitShort)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("exact_input_x")
                    )
                    OutlinedTextField(
                        value = yText,
                        onValueChange = { yText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = { Text(stringResource(R.string.field_y_coord, unitShort)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("exact_input_y")
                    )
                }

                when (tabIndex) {
                    0 -> {
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.prop_component_name)) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                ComponentCategory.SQUARE_BOX_TRUSS,
                                ComponentCategory.CIRCULAR_TRUSS,
                                ComponentCategory.PILLAR,
                                ComponentCategory.BEAM,
                                ComponentCategory.STAGE_PLATFORM,
                                ComponentCategory.ENTRY_GATE
                            ).forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = {
                                        category = cat
                                        nameText = cat.key.replace('_', ' ')
                                    },
                                    label = { Text(stringResource(cat.labelRes)) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = lenText,
                                onValueChange = { lenText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_comp_length, unitShort)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exact_input_length")
                            )
                            OutlinedTextField(
                                value = widText,
                                onValueChange = { widText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_comp_width, unitShort)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exact_input_width")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = heiText,
                                onValueChange = { heiText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_comp_height, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rotText,
                                onValueChange = { rotText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_rotation_deg)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exact_input_rotation")
                            )
                        }
                    }

                    1 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = outerSpanXText,
                                onValueChange = { outerSpanXText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_outer_length, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = outerSpanYText,
                                onValueChange = { outerSpanYText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_outer_width, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = widText,
                            onValueChange = { widText = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text(stringResource(R.string.field_comp_width, unitShort)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        // Tab 2: Complete Outer + Inner Gazebo / Mandap Builder (Section 10)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = outerSpanXText,
                                onValueChange = { outerSpanXText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_outer_length, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = outerSpanYText,
                                onValueChange = { outerSpanYText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_outer_width, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = innerSpanXText,
                                onValueChange = { innerSpanXText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_inner_length, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = innerSpanYText,
                                onValueChange = { innerSpanYText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_inner_width, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = pillarHeightText,
                                onValueChange = { pillarHeightText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_pillar_height, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = widText,
                                onValueChange = { widText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text(stringResource(R.string.field_comp_width, unitShort)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (tabIndex != 2) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            StructuralLayer.OUTER_STRUCTURE,
                            StructuralLayer.MAIN_STRUCTURE,
                            StructuralLayer.INNER_STRUCTURE,
                            StructuralLayer.ROOF,
                            StructuralLayer.PILLARS
                        ).forEach { lyr ->
                            FilterChip(
                                selected = layer == lyr,
                                onClick = { layer = lyr },
                                label = { Text(stringResource(lyr.labelRes)) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cx = displayUnit.parseInputToMm(xText) ?: return@Button
                    val cy = displayUnit.parseInputToMm(yText) ?: return@Button
                    val crossW = displayUnit.parseInputToMm(widText) ?: 304.8

                    when (tabIndex) {
                        0 -> {
                            val len = displayUnit.parseInputToMm(lenText) ?: return@Button
                            val hei = displayUnit.parseInputToMm(heiText) ?: 304.8
                            val cz = displayUnit.parseInputToMm(zText) ?: 0.0
                            val rot = rotText.trim().toDoubleOrNull() ?: 0.0
                            onPlaceSingleComponent(
                                nameText,
                                category,
                                cx,
                                cy,
                                cz,
                                len,
                                crossW,
                                hei,
                                rot,
                                material,
                                layer
                            )
                        }

                        1 -> {
                            val spanX = displayUnit.parseInputToMm(outerSpanXText) ?: return@Button
                            val spanY = displayUnit.parseInputToMm(outerSpanYText) ?: return@Button
                            onPlaceRectFrame(cx, cy, spanX, spanY, crossW, layer, material)
                        }

                        else -> {
                            val outX = displayUnit.parseInputToMm(outerSpanXText) ?: return@Button
                            val outY = displayUnit.parseInputToMm(outerSpanYText) ?: return@Button
                            val inX = displayUnit.parseInputToMm(innerSpanXText) ?: 0.0
                            val inY = displayUnit.parseInputToMm(innerSpanYText) ?: 0.0
                            val pH = displayUnit.parseInputToMm(pillarHeightText) ?: 3657.6
                            onPlaceGazeboAssembly(cx, cy, outX, outY, inX, inY, pH, crossW, material)
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_exact_place_button")
            ) {
                Text(
                    stringResource(
                        when (tabIndex) {
                            0 -> R.string.btn_place_exact
                            1 -> R.string.btn_place_outer_frame
                            else -> R.string.btn_generate_gazebo
                        }
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
