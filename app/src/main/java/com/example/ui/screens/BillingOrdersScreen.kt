package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BillingCatalogItemEntity
import com.example.data.local.BillingOrderWithLines
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ProjectWithComponents
import com.example.data.local.lineTotal
import com.example.export.ReportExportGenerator
import com.example.model.BillingUnit
import com.example.model.CurrencyFormatter
import com.example.model.LedgerCategory
import com.example.model.LedgerEntryType
import com.example.model.OverallFinanceOverview
import com.example.ui.components.BillRowText
import com.example.ui.components.CatalogItemDialog
import com.example.ui.components.LedgerEntryDialog
import com.example.ui.components.OrderComposerDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.FinanceViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingOrdersScreen(
    financeViewModel: FinanceViewModel,
    catalogItems: List<BillingCatalogItemEntity>,
    filteredCatalogItems: List<BillingCatalogItemEntity>,
    catalogSearchQuery: String,
    ordersWithLines: List<BillingOrderWithLines>,
    paidAmountsByOrderId: Map<String, Double>,
    overview: OverallFinanceOverview,
    projects: List<ProjectWithComponents>,
    inventoryItems: List<InventoryItemEntity>,
    initialProjectId: String? = null,
    onBack: () -> Unit,
    onOpenLedgerAndLabour: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showCatalogDialog by remember { mutableStateOf(false) }
    var editingCatalogItem by remember { mutableStateOf<BillingCatalogItemEntity?>(null) }

    var showOrderModal by remember { mutableStateOf(false) }
    var editingOrder by remember { mutableStateOf<BillingOrderWithLines?>(null) }
    var paymentTargetOrder by remember { mutableStateOf<BillingOrderWithLines?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("billing_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.nav_billing_orders),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    OutlinedButton(
                        onClick = onOpenLedgerAndLabour,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .height(40.dp)
                            .testTag("btn_open_ledger_from_billing")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.finance_tab_ledger),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 900.dp)
            ) {
                // Summary Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FinanceMetricTile(
                        label = stringResource(R.string.kpi_total_billed),
                        value = CurrencyFormatter.formatInr(overview.totalBilled),
                        modifier = Modifier.weight(1f)
                    )
                    FinanceMetricTile(
                        label = stringResource(R.string.kpi_payments_in),
                        value = CurrencyFormatter.formatInr(overview.totalPaymentsIn),
                        modifier = Modifier.weight(1f)
                    )
                    FinanceMetricTile(
                        label = stringResource(R.string.kpi_pending_due),
                        value = CurrencyFormatter.formatInr(overview.totalReceivableDue),
                        emphasized = overview.totalReceivableDue > 0.0,
                        modifier = Modifier.weight(1f)
                    )
                }

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                text = "${stringResource(R.string.billing_tab_orders)} (${ordersWithLines.size})",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        icon = { Icon(Icons.Default.Receipt, contentDescription = null) },
                        modifier = Modifier.testTag("tab_billing_orders")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = "${stringResource(R.string.billing_tab_catalog)} (${catalogItems.size})",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        icon = { Icon(Icons.Default.Sell, contentDescription = null) },
                        modifier = Modifier.testTag("tab_billing_catalog")
                    )
                }

                if (selectedTab == 0) {
                    OrdersAndBillsPane(
                        ordersWithLines = ordersWithLines,
                        paidAmountsByOrderId = paidAmountsByOrderId,
                        onCreateOrder = {
                            editingOrder = null
                            showOrderModal = true
                        },
                        onEditOrder = { ord ->
                            editingOrder = ord
                            showOrderModal = true
                        },
                        onUpdateDiscountPct = { orderId, pct ->
                            financeViewModel.updateOrderDiscountPercent(orderId, pct)
                        },
                        onRecordPayment = { ord -> paymentTargetOrder = ord },
                        onExportBillPdf = { ord, paidAmt ->
                            val exported = ReportExportGenerator.generateOrderInvoicePdf(
                                context = context,
                                orderWithLines = ord,
                                paidAmount = paidAmt
                            )
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.export_success_msg, exported.displayName)
                                )
                            }
                            runCatching {
                                ReportExportGenerator.shareGeneratedExport(context, exported)
                            }
                        },
                        onDeleteOrder = { orderId -> financeViewModel.deleteOrder(orderId) },
                        onSwitchToCatalog = { selectedTab = 1 }
                    )
                } else {
                    RateCardCatalogPane(
                        items = filteredCatalogItems,
                        searchQuery = catalogSearchQuery,
                        onSearchQueryChange = { financeViewModel.setCatalogSearchQuery(it) },
                        onAddItem = {
                            editingCatalogItem = null
                            showCatalogDialog = true
                        },
                        onImportPresets = {
                            financeViewModel.importStudioItemsIntoCatalog(inventoryItems)
                        },
                        onEditItem = { item ->
                            editingCatalogItem = item
                            showCatalogDialog = true
                        },
                        onDeleteItem = { id -> financeViewModel.deleteCatalogItem(id) }
                    )
                }
            }
        }
    }

    if (showCatalogDialog) {
        CatalogItemDialog(
            initialItem = editingCatalogItem,
            onDismiss = { showCatalogDialog = false },
            onConfirmSave = { existingId, name, unit, price, categoryNote ->
                financeViewModel.saveCatalogItem(existingId, name, unit, price, categoryNote)
                showCatalogDialog = false
            }
        )
    }

    if (showOrderModal) {
        OrderComposerDialog(
            initialOrder = editingOrder,
            initialProjectId = initialProjectId,
            catalogItems = catalogItems,
            projects = projects,
            onImportStudioCatalog = {
                financeViewModel.importStudioItemsIntoCatalog(inventoryItems)
            },
            onDismiss = { showOrderModal = false },
            onConfirmSave = { title, client, phone, projId, date, discPct, notes, lines ->
                financeViewModel.saveOrderWithItems(
                    existingOrder = editingOrder?.order,
                    orderTitle = title,
                    clientName = client,
                    clientPhone = phone,
                    projectId = projId,
                    orderDate = date,
                    discountPercent = discPct,
                    notes = notes,
                    draftLines = lines
                )
                showOrderModal = false
            }
        )
    }

    paymentTargetOrder?.let { targetOrd ->
        val paidSoFar = paidAmountsByOrderId[targetOrd.order.id] ?: 0.0
        val calc = targetOrd.calculateBill(paidSoFar)
        LedgerEntryDialog(
            entryType = LedgerEntryType.PAYMENT_IN,
            orders = ordersWithLines,
            prefilledOrderId = targetOrd.order.id,
            prefilledTitle = "${targetOrd.order.invoiceNumber} — ${targetOrd.order.orderTitle}",
            prefilledPartyName = targetOrd.order.clientName,
            prefilledAmount = calc.balanceDue.takeIf { it > 0.0 },
            prefilledCategory = LedgerCategory.CLIENT_ADVANCE,
            onDismiss = { paymentTargetOrder = null },
            onConfirmSave = { type, cat, title, party, amt, mode, date, relOrderId, relWorkerId, notes ->
                financeViewModel.recordLedgerEntry(
                    entryType = type,
                    category = cat,
                    title = title,
                    partyName = party,
                    amount = amt,
                    paymentMode = mode,
                    entryDate = date,
                    relatedOrderId = relOrderId,
                    relatedProjectId = targetOrd.order.projectId,
                    relatedWorkerId = relWorkerId,
                    notes = notes
                )
                paymentTargetOrder = null
            }
        )
    }
}

@Composable
private fun OrdersAndBillsPane(
    ordersWithLines: List<BillingOrderWithLines>,
    paidAmountsByOrderId: Map<String, Double>,
    onCreateOrder: () -> Unit,
    onEditOrder: (BillingOrderWithLines) -> Unit,
    onUpdateDiscountPct: (String, Double) -> Unit,
    onRecordPayment: (BillingOrderWithLines) -> Unit,
    onExportBillPdf: (BillingOrderWithLines, Double) -> Unit,
    onDeleteOrder: (String) -> Unit,
    onSwitchToCatalog: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "orders_action_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreateOrder,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("btn_new_order")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.order_new_btn))
                }
                OutlinedButton(
                    onClick = onSwitchToCatalog,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_go_rate_card")
                ) {
                    Icon(Icons.Default.Sell, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.billing_tab_catalog),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (ordersWithLines.isEmpty()) {
            item(key = "empty_orders") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.order_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.order_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(ordersWithLines, key = { it.order.id }) { orderItem ->
                val paid = paidAmountsByOrderId[orderItem.order.id] ?: 0.0
                OrderGeneratedBillCard(
                    orderWithLines = orderItem,
                    paidAmount = paid,
                    onEdit = { onEditOrder(orderItem) },
                    onUpdateDiscountPct = { pct -> onUpdateDiscountPct(orderItem.order.id, pct) },
                    onRecordPayment = { onRecordPayment(orderItem) },
                    onExportPdf = { onExportBillPdf(orderItem, paid) },
                    onDelete = { onDeleteOrder(orderItem.order.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderGeneratedBillCard(
    orderWithLines: BillingOrderWithLines,
    paidAmount: Double,
    onEdit: () -> Unit,
    onUpdateDiscountPct: (Double) -> Unit,
    onRecordPayment: () -> Unit,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val ord = orderWithLines.order
    val calc = orderWithLines.calculateBill(paidAmount)
    val statusLabel = when {
        calc.isPaid -> stringResource(R.string.order_status_paid)
        calc.isPartial -> stringResource(R.string.order_status_partial)
        else -> stringResource(R.string.order_status_unpaid)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("order_card_${ord.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${stringResource(R.string.order_invoice_no, ord.invoiceNumber)}  •  ${ord.orderDate}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ord.orderTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.label_client, ord.clientName) +
                            if (ord.clientPhone.isNotBlank()) " • ${ord.clientPhone}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = if (calc.isPaid) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = MaterialTheme.shapes.extraSmall,
                    border = if (calc.isPaid) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (calc.isPaid) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Itemized Rows
            orderWithLines.sortedLines.forEachIndexed { idx, line ->
                val unitLabel = stringResource(BillingUnit.fromKey(line.unitKey).labelRes)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${idx + 1}. ${line.itemName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${CurrencyFormatter.formatQty(line.quantity)} $unitLabel × ${CurrencyFormatter.formatInr(line.unitPrice)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatInr(line.lineTotal),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Quick Percentage Discount Adjuster
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.order_discount_pct_label) + ":",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                listOf(0, 5, 10, 15, 20).forEach { pct ->
                    FilterChip(
                        selected = calc.discountPercent == pct.toDouble(),
                        onClick = { onUpdateDiscountPct(pct.toDouble()) },
                        label = { Text("$pct%") },
                        modifier = Modifier.testTag("order_${ord.id}_discount_$pct")
                    )
                }
            }

            // Generated Bill Summary Box
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    BillRowText(
                        label = stringResource(R.string.order_subtotal),
                        value = CurrencyFormatter.formatInr(calc.subtotal),
                        bold = false
                    )
                    if (calc.discountPercent > 0.0) {
                        BillRowText(
                            label = stringResource(
                                R.string.order_discount_row,
                                CurrencyFormatter.formatQty(calc.discountPercent)
                            ),
                            value = "- ${CurrencyFormatter.formatInr(calc.discountAmount)}",
                            bold = false
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    BillRowText(
                        label = stringResource(R.string.order_net_total),
                        value = CurrencyFormatter.formatInr(calc.netTotal),
                        bold = true,
                        valueTestTag = "order_net_total_${ord.id}"
                    )
                    BillRowText(
                        label = stringResource(R.string.order_paid_amount),
                        value = CurrencyFormatter.formatInr(calc.paidAmount),
                        bold = false
                    )
                    BillRowText(
                        label = stringResource(R.string.order_balance_due),
                        value = CurrencyFormatter.formatInr(calc.balanceDue),
                        bold = true,
                        valueTestTag = "order_balance_due_${ord.id}"
                    )
                }
            }

            // Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRecordPayment,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_record_order_payment_${ord.id}")
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.order_btn_record_payment),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_export_bill_pdf_${ord.id}")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.order_btn_generate_pdf),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("btn_edit_order_${ord.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.action_edit)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("btn_delete_order_${ord.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete)
                    )
                }
            }
        }
    }
}

@Composable
private fun RateCardCatalogPane(
    items: List<BillingCatalogItemEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAddItem: () -> Unit,
    onImportPresets: () -> Unit,
    onEditItem: (BillingCatalogItemEntity) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "catalog_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAddItem,
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .testTag("btn_add_catalog_item")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.billing_add_item),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onImportPresets,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_import_studio_catalog")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.billing_import_presets),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.billing_search_items_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_search_catalog")
                )
            }
        }

        if (items.isEmpty()) {
            item(key = "empty_catalog") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sell,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.billing_empty_catalog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.billing_empty_catalog_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
                val unitLabel = stringResource(BillingUnit.fromKey(item.unitKey).labelRes)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("catalog_card_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildString {
                                    append(unitLabel)
                                    if (item.categoryNote.isNotBlank()) {
                                        append("  •  ")
                                        append(item.categoryNote)
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = CurrencyFormatter.formatInr(item.unitPrice),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )

                        IconButton(
                            onClick = { onEditItem(item) },
                            modifier = Modifier.testTag("btn_edit_catalog_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.action_edit)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteItem(item.id) },
                            modifier = Modifier.testTag("btn_delete_catalog_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.action_delete)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceMetricTile(
    label: String,
    value: String,
    emphasized: Boolean = false,
    modifier: Modifier = Modifier,
    valueTestTag: String? = null
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (emphasized) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
