package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProjectWithComponents
import com.example.data.local.StructuralComponentEntity
import com.example.model.ComponentCategory
import com.example.model.EventStructureType
import com.example.model.MeasurementUnit
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCadColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectBlueprintCard(
    item: ProjectWithComponents,
    displayUnit: MeasurementUnit,
    onOpenPlanner: () -> Unit,
    onOpen3D: (() -> Unit)? = null,
    onOpenReports: (() -> Unit)? = null,
    onEditDetails: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val project = item.project
    val components = item.components
    val unitSymbol = stringResource(displayUnit.shortRes)
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember(project.eventName) { mutableStateOf(project.eventName) }

    val formattedModified = remember(project.updatedAtMillis) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(project.updatedAtMillis))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("project_card_${project.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ProjectMiniBlueprintThumbnail(
                    venueLengthMm = project.venueLengthMm,
                    venueWidthMm = project.venueWidthMm,
                    components = components,
                    modifier = Modifier
                        .size(width = 106.dp, height = 84.dp)
                        .clip(MaterialTheme.shapes.small)
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = project.eventName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("project_menu_${project.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.action_edit)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_open)) },
                                    leadingIcon = { Icon(Icons.Default.Architecture, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenPlanner()
                                    }
                                )
                                if (onOpen3D != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.btn_open_3d)) },
                                        leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpen3D()
                                        }
                                    )
                                }
                                if (onOpenReports != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nav_reports_exports)) },
                                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenReports()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_edit)) },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onEditDetails()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_rename)) },
                                    leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        renameInput = project.eventName
                                        showRenameDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_duplicate)) },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicate()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_delete)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.label_client, project.clientName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.label_venue, project.venueName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val dimString = "${displayUnit.formatMm(project.venueLengthMm)} × " +
                "${displayUnit.formatMm(project.venueWidthMm)} × " +
                "${displayUnit.formatMm(project.availableHeightMm)} $unitSymbol"

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = dimString,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(EventStructureType.fromKey(project.eventTypeKey).labelRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = stringResource(R.string.label_components_count, components.size) + " • v${project.version}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (project.eventDate.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.label_date, project.eventDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = stringResource(R.string.label_modified, formattedModified),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onOpen3D != null) {
                        OutlinedButton(
                            onClick = onOpen3D,
                            modifier = Modifier.testTag("btn_open_3d_${project.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ViewInAr,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.btn_open_3d))
                        }
                    } else {
                        OutlinedButton(
                            onClick = onEditDetails,
                            modifier = Modifier.testTag("btn_edit_project_${project.id}")
                        ) {
                            Text(stringResource(R.string.action_edit))
                        }
                    }
                    Button(
                        onClick = onOpenPlanner,
                        modifier = Modifier.testTag("btn_open_planner_${project.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Architecture,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_open_planner))
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.dialog_delete_project_title)) },
            text = { Text(stringResource(R.string.dialog_delete_project_msg, project.eventName)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("confirm_delete_project_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(stringResource(R.string.dialog_rename_project_title)) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.field_event_name)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_project_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameInput.isNotBlank()) {
                            onRename(renameInput)
                            showRenameDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_rename_project_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
fun ProjectMiniBlueprintThumbnail(
    venueLengthMm: Double,
    venueWidthMm: Double,
    components: List<StructuralComponentEntity>,
    modifier: Modifier = Modifier
) {
    val cadColors = LocalCadColors.current
    Box(
        modifier = modifier.background(cadColors.canvasBackground)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 10f
            val availW = (size.width - pad * 2f).coerceAtLeast(10f)
            val availH = (size.height - pad * 2f).coerceAtLeast(10f)
            val safeLen = venueLengthMm.coerceAtLeast(1000.0)
            val safeWid = venueWidthMm.coerceAtLeast(1000.0)
            val scale = min((availW / safeLen).toFloat(), (availH / safeWid).toFloat())
            val drawnW = (safeLen * scale).toFloat()
            val drawnH = (safeWid * scale).toFloat()
            val originX = (size.width - drawnW) / 2f
            val originY = (size.height - drawnH) / 2f

            val step = drawnW / 4f
            if (step > 4f) {
                var gx = originX + step
                while (gx < originX + drawnW) {
                    drawLine(
                        color = cadColors.gridMinor,
                        start = Offset(gx, originY),
                        end = Offset(gx, originY + drawnH),
                        strokeWidth = 1f
                    )
                    gx += step
                }
            }

            drawRect(
                color = cadColors.venueBorder,
                topLeft = Offset(originX, originY),
                size = Size(drawnW, drawnH),
                style = Stroke(width = 1.5f)
            )

            for (comp in components) {
                val cx = originX + (comp.xMm * scale).toFloat()
                val cy = originY + (comp.yMm * scale).toFloat()
                val w = (comp.lengthMm * scale).toFloat().coerceAtLeast(3f)
                val h = (comp.widthMm * scale).toFloat().coerceAtLeast(2.5f)
                val cat = ComponentCategory.fromKey(comp.category)
                if (cat == ComponentCategory.CIRCULAR_TRUSS || cat == ComponentCategory.CHANDELIER) {
                    drawCircle(
                        color = cadColors.trussStroke,
                        radius = w / 2f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.4f)
                    )
                } else {
                    withTransform({
                        rotate(degrees = comp.rotationDeg.toFloat(), pivot = Offset(cx, cy))
                    }) {
                        drawRect(
                            color = cadColors.trussStroke,
                            topLeft = Offset(cx - w / 2f, cy - h / 2f),
                            size = Size(w, h),
                            style = Stroke(width = 1.4f)
                        )
                    }
                }
            }
        }
    }
}
