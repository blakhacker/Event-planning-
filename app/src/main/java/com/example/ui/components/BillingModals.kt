package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.BillingCatalogItemEntity
import com.example.data.local.BillingOrderWithLines
import com.example.data.local.ProjectWithComponents
import com.example.data.repository.FinanceRepository
import com.example.model.BillingUnit
import com.example.model.CurrencyFormatter
import com.example.model.OrderBillCalculation
import com.example.model.OrderDraftLine
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogItemDialog(
    initialItem: BillingCatalogItemEntity?,
    onDismiss: () -> Unit,
    onConfirmSave: (
        existingId: String?,
        name: String,
        unit: BillingUnit,
        unitPrice: Double,
        categoryNote: String
    ) -> Unit
) {
    var name by remember(initialItem) { mutableStateOf(initialItem?.name ?: "") }
    var priceText by remember(initialItem) {
        mutableStateOf(
            initialItem?.unitPrice?.let { CurrencyFormatter.formatQty(it) } ?: ""
        )
    }
    var selectedUnit by remember(initialItem) {
        mutableStateOf(initialItem?.let { BillingUnit.fromKey(it.unitKey) } ?: BillingUnit.PIECE)
    }
    var categoryNote by remember(initialItem) { mutableStateOf(initialItem?.categoryNote ?: "") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialItem == null) R.string.billing_add_item else R.string.billing_edit_item
                ),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.billing_field_item_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_catalog_item_name")
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.billing_field_unit_price)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_catalog_item_price")
                )

                Text(
                    text = stringResource(R.string.billing_field_unit_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BillingUnit.entries.forEach { unit ->
                        FilterChip(
                            selected = selectedUnit == unit,
                            onClick = { selectedUnit = unit },
                            label = { Text(stringResource(unit.labelRes)) },
                            modifier = Modifier.testTag("chip_bunit_${unit.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = categoryNote,
                    onValueChange = { categoryNote = it },
                    label = { Text(stringResource(R.string.billing_field_category)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_catalog_item_category")
                )

                if (showError) {
                    Text(
                        text = stringResource(R.string.error_invalid_dimension),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPrice = priceText.trim().toDoubleOrNull()
                    if (name.isBlank() || parsedPrice == null || parsedPrice < 0.0) {
                        showError = true
                    } else {
                        onConfirmSave(
                            initialItem?.id,
                            name.trim(),
                            selectedUnit,
                            parsedPrice,
                            categoryNote.trim()
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_save_catalog_item")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderComposerDialog(
    initialOrder: BillingOrderWithLines?,
    initialProjectId: String?,
    catalogItems: List<BillingCatalogItemEntity>,
    projects: List<ProjectWithComponents>,
    onImportStudioCatalog: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmSave: (
        orderTitle: String,
        clientName: String,
        clientPhone: String,
        projectId: String?,
        orderDate: String,
        discountPercent: Double,
        notes: String,
        lines: List<OrderDraftLine>
    ) -> Unit
) {
    val initialLinkedProject = remember(initialOrder, initialProjectId, projects) {
        val pid = initialOrder?.order?.projectId ?: initialProjectId
        projects.firstOrNull { it.project.id == pid }
    }

    var orderTitle by remember(initialOrder, initialLinkedProject) {
        mutableStateOf(
            initialOrder?.order?.orderTitle
                ?: initialLinkedProject?.project?.eventName
                ?: ""
        )
    }
    var clientName by remember(initialOrder, initialLinkedProject) {
        mutableStateOf(
            initialOrder?.order?.clientName
                ?: initialLinkedProject?.project?.clientName
                ?: ""
        )
    }
    var clientPhone by remember(initialOrder) {
        mutableStateOf(initialOrder?.order?.clientPhone ?: "")
    }
    var selectedProjectId by remember(initialOrder, initialProjectId) {
        mutableStateOf(initialOrder?.order?.projectId ?: initialProjectId)
    }
    var orderDate by remember(initialOrder) {
        mutableStateOf(initialOrder?.order?.orderDate ?: FinanceRepository.todayIsoDate())
    }
    var discountText by remember(initialOrder) {
        mutableStateOf(
            initialOrder?.order?.discountPercent?.let { CurrencyFormatter.formatQty(it) } ?: "0"
        )
    }
    var notes by remember(initialOrder) {
        mutableStateOf(initialOrder?.order?.notes ?: "")
    }
    var showValidationError by remember { mutableStateOf(false) }

    val draftLines = remember(initialOrder) {
        mutableStateListOf<OrderDraftLine>().apply {
            if (initialOrder != null) {
                initialOrder.sortedLines.forEach { line ->
                    add(
                        OrderDraftLine(
                            localId = line.id,
                            catalogItemId = line.catalogItemId,
                            itemName = line.itemName,
                            unit = BillingUnit.fromKey(line.unitKey),
                            quantity = line.quantity,
                            unitPrice = line.unitPrice
                        )
                    )
                }
            }
        }
    }

    // Track per-line text inputs so typing decimals works smoothly
    var qtyInputs by remember(initialOrder) {
        mutableStateOf(
            draftLines.associate { it.localId to CurrencyFormatter.formatQty(it.quantity) }
        )
    }
    var rateInputs by remember(initialOrder) {
        mutableStateOf(
            draftLines.associate { it.localId to CurrencyFormatter.formatQty(it.unitPrice) }
        )
    }

    val liveDiscountPct = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val liveSubtotal = draftLines.sumOf { it.lineTotal }
    val liveBill = OrderBillCalculation.compute(
        subtotal = liveSubtotal,
        discountPercent = liveDiscountPct,
        paidAmount = 0.0
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(
                            if (initialOrder == null) R.string.order_new_btn else R.string.order_edit_btn
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close)
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = orderTitle,
                            onValueChange = {
                                orderTitle = it
                                showValidationError = false
                            },
                            label = { Text(stringResource(R.string.order_field_title)) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_order_title")
                        )
                        OutlinedTextField(
                            value = clientName,
                            onValueChange = {
                                clientName = it
                                showValidationError = false
                            },
                            label = { Text(stringResource(R.string.order_field_client)) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_order_client")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = clientPhone,
                            onValueChange = { clientPhone = it },
                            label = { Text(stringResource(R.string.order_field_phone)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_order_phone")
                        )
                        OutlinedTextField(
                            value = orderDate,
                            onValueChange = { orderDate = it },
                            label = { Text(stringResource(R.string.order_field_date)) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_order_date")
                        )
                    }

                    // Optional CAD Project Selector + 1-Tap Auto-Fill Items
                    if (projects.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.order_link_project),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedProjectId == null,
                                onClick = { selectedProjectId = null },
                                label = { Text(stringResource(R.string.order_no_project)) }
                            )
                            projects.forEach { projItem ->
                                val pid = projItem.project.id
                                FilterChip(
                                    selected = selectedProjectId == pid,
                                    onClick = {
                                        selectedProjectId = pid
                                        if (orderTitle.isBlank()) orderTitle = projItem.project.eventName
                                        if (clientName.isBlank()) clientName = projItem.project.clientName
                                    },
                                    label = {
                                        Text(
                                            text = projItem.project.eventName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }

                        val activeProj = projects.firstOrNull { it.project.id == selectedProjectId }
                        if (activeProj != null && activeProj.components.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    val autoLines = FinanceRepository.buildDraftLinesFromProject(
                                        projectWithComponents = activeProj,
                                        catalogItems = catalogItems
                                    )
                                    draftLines.clear()
                                    draftLines.addAll(autoLines)
                                    qtyInputs = draftLines.associate {
                                        it.localId to CurrencyFormatter.formatQty(it.quantity)
                                    }
                                    rateInputs = draftLines.associate {
                                        it.localId to CurrencyFormatter.formatQty(it.unitPrice)
                                    }
                                    showValidationError = false
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_autofill_project_items")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.order_import_from_project))
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Quick-Add Items from Rate Card + Custom Line Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.order_select_items_section),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (catalogItems.isEmpty()) {
                                AssistChip(
                                    onClick = onImportStudioCatalog,
                                    leadingIcon = {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(stringResource(R.string.billing_import_presets)) },
                                    modifier = Modifier.testTag("btn_modal_import_catalog")
                                )
                            }
                            AssistChip(
                                onClick = {
                                    val newId = "draft_${UUID.randomUUID()}"
                                    val newLine = OrderDraftLine(
                                        localId = newId,
                                        itemName = "",
                                        unit = BillingUnit.PIECE,
                                        quantity = 1.0,
                                        unitPrice = 0.0
                                    )
                                    draftLines.add(newLine)
                                    qtyInputs = qtyInputs + (newId to "1")
                                    rateInputs = rateInputs + (newId to "0")
                                    showValidationError = false
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(stringResource(R.string.order_add_custom_line)) },
                                modifier = Modifier.testTag("btn_order_add_custom_line")
                            )
                        }
                    }

                    if (catalogItems.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.order_tap_catalog_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            catalogItems.forEach { catItem ->
                                AssistChip(
                                    onClick = {
                                        val existingIdx = draftLines.indexOfFirst {
                                            it.catalogItemId == catItem.id ||
                                                it.itemName.equals(catItem.name, ignoreCase = true)
                                        }
                                        if (existingIdx >= 0) {
                                            val cur = draftLines[existingIdx]
                                            val updatedQty = cur.quantity + 1.0
                                            draftLines[existingIdx] = cur.copy(quantity = updatedQty)
                                            qtyInputs = qtyInputs + (cur.localId to CurrencyFormatter.formatQty(updatedQty))
                                        } else {
                                            val lid = "draft_${UUID.randomUUID()}"
                                            draftLines.add(
                                                OrderDraftLine(
                                                    localId = lid,
                                                    catalogItemId = catItem.id,
                                                    itemName = catItem.name,
                                                    unit = BillingUnit.fromKey(catItem.unitKey),
                                                    quantity = 1.0,
                                                    unitPrice = catItem.unitPrice
                                                )
                                            )
                                            qtyInputs = qtyInputs + (lid to "1")
                                            rateInputs = rateInputs + (lid to CurrencyFormatter.formatQty(catItem.unitPrice))
                                        }
                                        showValidationError = false
                                    },
                                    label = {
                                        Text(
                                            text = "${catItem.name} • ${CurrencyFormatter.formatInr(catItem.unitPrice)}",
                                            maxLines = 1
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    modifier = Modifier.testTag("order_pick_catalog_${catItem.id}")
                                )
                            }
                        }
                    }

                    // Entered Order Lines
                    draftLines.forEachIndexed { idx, line ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = line.itemName,
                                        onValueChange = { newName ->
                                            draftLines[idx] = line.copy(itemName = newName)
                                        },
                                        label = { Text(stringResource(R.string.billing_field_item_name)) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("input_order_line_name_$idx")
                                    )
                                    IconButton(
                                        onClick = {
                                            draftLines.removeAt(idx)
                                        },
                                        modifier = Modifier.testTag("btn_remove_order_line_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.action_delete)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            val nextQ = (line.quantity - 1.0).coerceAtLeast(1.0)
                                            draftLines[idx] = line.copy(quantity = nextQ)
                                            qtyInputs = qtyInputs + (line.localId to CurrencyFormatter.formatQty(nextQ))
                                        }
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = null)
                                    }
                                    OutlinedTextField(
                                        value = qtyInputs[line.localId] ?: CurrencyFormatter.formatQty(line.quantity),
                                        onValueChange = { raw ->
                                            qtyInputs = qtyInputs + (line.localId to raw)
                                            raw.toDoubleOrNull()?.let { parsed ->
                                                if (parsed >= 0.0) {
                                                    draftLines[idx] = line.copy(quantity = parsed)
                                                }
                                            }
                                        },
                                        label = { Text(stringResource(R.string.order_field_qty)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .width(88.dp)
                                            .testTag("input_order_line_qty_$idx")
                                    )
                                    IconButton(
                                        onClick = {
                                            val nextQ = line.quantity + 1.0
                                            draftLines[idx] = line.copy(quantity = nextQ)
                                            qtyInputs = qtyInputs + (line.localId to CurrencyFormatter.formatQty(nextQ))
                                        },
                                        modifier = Modifier.testTag("btn_inc_order_line_qty_$idx")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                    }

                                    OutlinedTextField(
                                        value = rateInputs[line.localId] ?: CurrencyFormatter.formatQty(line.unitPrice),
                                        onValueChange = { raw ->
                                            rateInputs = rateInputs + (line.localId to raw)
                                            raw.toDoubleOrNull()?.let { parsed ->
                                                if (parsed >= 0.0) {
                                                    draftLines[idx] = line.copy(unitPrice = parsed)
                                                }
                                            }
                                        },
                                        label = { Text(stringResource(R.string.order_field_rate)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("input_order_line_rate_$idx")
                                    )

                                    Text(
                                        text = CurrencyFormatter.formatInr(line.lineTotal),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    // Percentage Discount Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = { Text(stringResource(R.string.order_discount_pct_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .width(136.dp)
                                .testTag("input_order_discount_pct")
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 5, 10, 15, 20).forEach { pct ->
                                FilterChip(
                                    selected = liveDiscountPct == pct.toDouble(),
                                    onClick = { discountText = pct.toString() },
                                    label = { Text("$pct%") },
                                    modifier = Modifier.testTag("chip_discount_preset_$pct")
                                )
                            }
                        }
                    }

                    // Live Generated Bill Summary Card
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("order_live_bill_preview")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.order_bill_summary_title),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            BillRowText(
                                label = stringResource(R.string.order_subtotal),
                                value = CurrencyFormatter.formatInr(liveBill.subtotal),
                                bold = false
                            )
                            BillRowText(
                                label = stringResource(
                                    R.string.order_discount_row,
                                    CurrencyFormatter.formatQty(liveBill.discountPercent)
                                ),
                                value = "- ${CurrencyFormatter.formatInr(liveBill.discountAmount)}",
                                bold = false
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            BillRowText(
                                label = stringResource(R.string.order_net_total),
                                value = CurrencyFormatter.formatInr(liveBill.netTotal),
                                bold = true
                            )
                        }
                    }

                    if (showValidationError) {
                        Text(
                            text = stringResource(R.string.order_error_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val validLines = draftLines.filter { it.itemName.isNotBlank() && it.quantity > 0.0 }
                            if (orderTitle.isBlank() || clientName.isBlank() || validLines.isEmpty()) {
                                showValidationError = true
                            } else {
                                onConfirmSave(
                                    orderTitle.trim(),
                                    clientName.trim(),
                                    clientPhone.trim(),
                                    selectedProjectId,
                                    orderDate.trim(),
                                    liveDiscountPct,
                                    notes.trim(),
                                    validLines
                                )
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_save_order_bill")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}

@Composable
internal fun BillRowText(
    label: String,
    value: String,
    bold: Boolean,
    valueTestTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
        )
    }
}
