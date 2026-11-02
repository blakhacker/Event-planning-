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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AssistChip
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
import com.example.data.local.BillingOrderWithLines
import com.example.data.local.LabourWorkerEntity
import com.example.data.local.LedgerEntryWithRunningBalance
import com.example.data.local.WorkerAccountSummary
import com.example.data.repository.FinanceRepository
import com.example.export.ReportExportGenerator
import com.example.model.CurrencyFormatter
import com.example.model.LedgerCategory
import com.example.model.LedgerEntryType
import com.example.model.LedgerFilter
import com.example.model.OverallFinanceOverview
import com.example.model.PaymentMode
import com.example.ui.components.BillRowText
import com.example.ui.components.LedgerEntryDialog
import com.example.ui.components.WorkerAttendanceDialog
import com.example.ui.components.WorkerFormDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.FinanceViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerAndLabourScreen(
    financeViewModel: FinanceViewModel,
    overview: OverallFinanceOverview,
    allLedgerRows: List<LedgerEntryWithRunningBalance>,
    filteredLedgerRows: List<LedgerEntryWithRunningBalance>,
    ledgerFilter: LedgerFilter,
    ledgerSearchQuery: String,
    ordersWithLines: List<BillingOrderWithLines>,
    workerSummaries: List<WorkerAccountSummary>,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onOpenBillingOrders: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    var activeLedgerModalType by remember { mutableStateOf<LedgerEntryType?>(null) }
    var payoutWorkerTarget by remember { mutableStateOf<WorkerAccountSummary?>(null) }

    var showWorkerDialog by remember { mutableStateOf(false) }
    var editingWorker by remember { mutableStateOf<LabourWorkerEntity?>(null) }
    var attendanceWorkerId by remember { mutableStateOf<String?>(null) }

    val activeAttendanceSummary = workerSummaries.firstOrNull { it.worker.id == attendanceWorkerId }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ledger_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.nav_ledger_labour),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            val exported = ReportExportGenerator.generateLedgerAndLabourReportPdf(
                                context = context,
                                overview = overview,
                                ledgerEntriesNewestFirst = allLedgerRows,
                                workerSummaries = workerSummaries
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
                        modifier = Modifier.testTag("btn_export_ledger_pdf")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = stringResource(R.string.ledger_export_pdf)
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenBillingOrders,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .height(40.dp)
                            .testTag("btn_open_billing_from_ledger")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.billing_tab_orders),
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
                // Top Financial KPI Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FinanceMetricTile(
                        label = stringResource(R.string.kpi_payments_in),
                        value = CurrencyFormatter.formatInr(overview.totalPaymentsIn),
                        modifier = Modifier.weight(1f),
                        valueTestTag = "kpi_val_payments_in"
                    )
                    FinanceMetricTile(
                        label = stringResource(R.string.kpi_expenses_out),
                        value = CurrencyFormatter.formatInr(overview.totalExpensesOut),
                        modifier = Modifier.weight(1f),
                        valueTestTag = "kpi_val_expenses_out"
                    )
                    FinanceMetricTile(
                        label = stringResource(R.string.kpi_net_balance),
                        value = CurrencyFormatter.formatInr(overview.netLedgerBalance),
                        emphasized = true,
                        modifier = Modifier.weight(1f),
                        valueTestTag = "kpi_val_net_balance"
                    )
                    FinanceMetricTile(
                        label = stringResource(R.string.kpi_labour_unpaid),
                        value = CurrencyFormatter.formatInr(overview.totalLabourPayable),
                        modifier = Modifier.weight(1f),
                        valueTestTag = "kpi_val_labour_payable"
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
                                text = "${stringResource(R.string.finance_tab_ledger)} (${allLedgerRows.size})",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                        modifier = Modifier.testTag("tab_finance_ledger")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = "${stringResource(R.string.finance_tab_labour)} (${workerSummaries.size})",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        icon = { Icon(Icons.Default.Groups, contentDescription = null) },
                        modifier = Modifier.testTag("tab_finance_labour")
                    )
                }

                if (selectedTab == 0) {
                    DetailedLedgerPane(
                        rows = filteredLedgerRows,
                        filter = ledgerFilter,
                        searchQuery = ledgerSearchQuery,
                        onFilterChange = { financeViewModel.setLedgerFilter(it) },
                        onSearchChange = { financeViewModel.setLedgerSearchQuery(it) },
                        onAddPaymentIn = { activeLedgerModalType = LedgerEntryType.PAYMENT_IN },
                        onAddExpenseOut = { activeLedgerModalType = LedgerEntryType.EXPENSE_OUT },
                        onDeleteEntry = { financeViewModel.deleteLedgerEntry(it) }
                    )
                } else {
                    LabourCostAndAttendancePane(
                        workerSummaries = workerSummaries,
                        onAddWorker = {
                            editingWorker = null
                            showWorkerDialog = true
                        },
                        onEditWorker = { w ->
                            editingWorker = w
                            showWorkerDialog = true
                        },
                        onDeleteWorker = { id -> financeViewModel.deleteWorker(id) },
                        onQuickMarkShifts = { worker, dayS, nightS ->
                            financeViewModel.logWorkerAttendance(
                                worker = worker,
                                attendanceDate = FinanceRepository.todayIsoDate(),
                                dayShifts = dayS,
                                nightShifts = nightS
                            )
                        },
                        onOpenAttendanceSheet = { workerId -> attendanceWorkerId = workerId },
                        onPayWorker = { ws -> payoutWorkerTarget = ws }
                    )
                }
            }
        }
    }

    activeLedgerModalType?.let { type ->
        LedgerEntryDialog(
            entryType = type,
            orders = ordersWithLines,
            onDismiss = { activeLedgerModalType = null },
            onConfirmSave = { eType, cat, title, party, amt, mode, date, relOrderId, relWorkerId, notes ->
                financeViewModel.recordLedgerEntry(
                    entryType = eType,
                    category = cat,
                    title = title,
                    partyName = party,
                    amount = amt,
                    paymentMode = mode,
                    entryDate = date,
                    relatedOrderId = relOrderId,
                    relatedWorkerId = relWorkerId,
                    notes = notes
                )
                activeLedgerModalType = null
            }
        )
    }

    payoutWorkerTarget?.let { ws ->
        LedgerEntryDialog(
            entryType = LedgerEntryType.EXPENSE_OUT,
            prefilledTitle = "Labour Payout — ${ws.worker.name}",
            prefilledPartyName = ws.worker.name,
            prefilledAmount = ws.balancePayable.takeIf { it > 0.0 },
            prefilledCategory = LedgerCategory.LABOUR,
            prefilledWorkerId = ws.worker.id,
            onDismiss = { payoutWorkerTarget = null },
            onConfirmSave = { eType, cat, title, party, amt, mode, date, relOrderId, relWorkerId, notes ->
                financeViewModel.recordLedgerEntry(
                    entryType = eType,
                    category = cat,
                    title = title,
                    partyName = party,
                    amount = amt,
                    paymentMode = mode,
                    entryDate = date,
                    relatedOrderId = relOrderId,
                    relatedWorkerId = relWorkerId ?: ws.worker.id,
                    notes = notes
                )
                payoutWorkerTarget = null
            }
        )
    }

    if (showWorkerDialog) {
        WorkerFormDialog(
            initialWorker = editingWorker,
            onDismiss = { showWorkerDialog = false },
            onConfirmSave = { existingId, name, role, phone, dayRate, nightRate, createdAt ->
                financeViewModel.saveWorker(
                    existingId = existingId,
                    name = name,
                    role = role,
                    phone = phone,
                    dayRate = dayRate,
                    nightRate = nightRate,
                    existingCreatedAt = createdAt
                )
                showWorkerDialog = false
            }
        )
    }

    activeAttendanceSummary?.let { summary ->
        WorkerAttendanceDialog(
            summary = summary,
            onDismiss = { attendanceWorkerId = null },
            onAddAttendance = { date, dayShifts, nightShifts ->
                financeViewModel.logWorkerAttendance(
                    worker = summary.worker,
                    attendanceDate = date,
                    dayShifts = dayShifts,
                    nightShifts = nightShifts
                )
            },
            onDeleteAttendance = { attId ->
                financeViewModel.deleteAttendance(attId)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailedLedgerPane(
    rows: List<LedgerEntryWithRunningBalance>,
    filter: LedgerFilter,
    searchQuery: String,
    onFilterChange: (LedgerFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onAddPaymentIn: () -> Unit,
    onAddExpenseOut: () -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ledger_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAddPaymentIn,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_add_payment_in")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.ledger_add_payment),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onAddExpenseOut,
                        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_add_expense_out")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.ledger_add_expense),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filter == LedgerFilter.ALL,
                        onClick = { onFilterChange(LedgerFilter.ALL) },
                        label = { Text(stringResource(R.string.ledger_filter_all)) },
                        modifier = Modifier.testTag("chip_ledger_filter_all")
                    )
                    FilterChip(
                        selected = filter == LedgerFilter.PAYMENTS_IN,
                        onClick = { onFilterChange(LedgerFilter.PAYMENTS_IN) },
                        label = { Text(stringResource(R.string.ledger_filter_in)) },
                        modifier = Modifier.testTag("chip_ledger_filter_in")
                    )
                    FilterChip(
                        selected = filter == LedgerFilter.EXPENSES_OUT,
                        onClick = { onFilterChange(LedgerFilter.EXPENSES_OUT) },
                        label = { Text(stringResource(R.string.ledger_filter_out)) },
                        modifier = Modifier.testTag("chip_ledger_filter_out")
                    )
                    FilterChip(
                        selected = filter == LedgerFilter.LABOUR_ONLY,
                        onClick = { onFilterChange(LedgerFilter.LABOUR_ONLY) },
                        label = { Text(stringResource(R.string.ledger_filter_labour)) },
                        modifier = Modifier.testTag("chip_ledger_filter_labour")
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.ledger_search_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_search_ledger")
                )
            }
        }

        if (rows.isEmpty()) {
            item(key = "empty_ledger") {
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
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.ledger_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.ledger_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(rows, key = { it.entry.id }) { row ->
                val e = row.entry
                val isIn = e.entryType == LedgerEntryType.PAYMENT_IN.name
                val catLabel = stringResource(LedgerCategory.fromKey(e.categoryKey).labelRes)
                val modeLabel = stringResource(PaymentMode.fromKey(e.paymentModeKey).labelRes)

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ledger_row_${e.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = if (isIn) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = MaterialTheme.shapes.extraSmall,
                            border = if (isIn) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = if (isIn) "+ IN" else "− OUT",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isIn) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = e.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${e.partyName}  •  $catLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${e.entryDate}  •  $modeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = (if (isIn) "+" else "-") + CurrencyFormatter.formatInr(e.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(
                                    R.string.ledger_running_bal,
                                    CurrencyFormatter.formatInr(row.runningBalanceAfter)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("ledger_bal_${e.id}")
                            )
                        }

                        IconButton(
                            onClick = { onDeleteEntry(e.id) },
                            modifier = Modifier.testTag("btn_delete_ledger_${e.id}")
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
private fun LabourCostAndAttendancePane(
    workerSummaries: List<WorkerAccountSummary>,
    onAddWorker: () -> Unit,
    onEditWorker: (LabourWorkerEntity) -> Unit,
    onDeleteWorker: (String) -> Unit,
    onQuickMarkShifts: (LabourWorkerEntity, Double, Double) -> Unit,
    onOpenAttendanceSheet: (String) -> Unit,
    onPayWorker: (WorkerAccountSummary) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "labour_header") {
            Button(
                onClick = onAddWorker,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_add_worker")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.labour_add_worker))
            }
        }

        if (workerSummaries.isEmpty()) {
            item(key = "empty_workers") {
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
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.labour_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.labour_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(workerSummaries, key = { it.worker.id }) { ws ->
                WorkerAttendanceCard(
                    summary = ws,
                    onEdit = { onEditWorker(ws.worker) },
                    onDelete = { onDeleteWorker(ws.worker.id) },
                    onQuickDay = { onQuickMarkShifts(ws.worker, 1.0, 0.0) },
                    onQuickNight = { onQuickMarkShifts(ws.worker, 0.0, 1.0) },
                    onQuickBoth = { onQuickMarkShifts(ws.worker, 1.0, 1.0) },
                    onOpenAttendance = { onOpenAttendanceSheet(ws.worker.id) },
                    onPayWorker = { onPayWorker(ws) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkerAttendanceCard(
    summary: WorkerAccountSummary,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onQuickDay: () -> Unit,
    onQuickNight: () -> Unit,
    onQuickBoth: () -> Unit,
    onOpenAttendance: () -> Unit,
    onPayWorker: () -> Unit
) {
    val w = summary.worker
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("worker_card_${w.id}"),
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = w.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (w.role.isNotBlank() || w.phone.isNotBlank()) {
                        Text(
                            text = listOf(w.role, w.phone).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.labour_rate_badge,
                            CurrencyFormatter.formatInr(w.dayRate),
                            CurrencyFormatter.formatInr(w.nightRate)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("btn_edit_worker_${w.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.action_edit)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("btn_delete_worker_${w.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete)
                    )
                }
            }

            // Quick 1-Tap Day & Night Attendance Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = onQuickDay,
                    leadingIcon = {
                        Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(stringResource(R.string.labour_quick_day)) },
                    modifier = Modifier.testTag("btn_quick_day_${w.id}")
                )
                AssistChip(
                    onClick = onQuickNight,
                    leadingIcon = {
                        Icon(Icons.Default.NightsStay, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(stringResource(R.string.labour_quick_night)) },
                    modifier = Modifier.testTag("btn_quick_night_${w.id}")
                )
                AssistChip(
                    onClick = onQuickBoth,
                    leadingIcon = {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(stringResource(R.string.labour_quick_both)) },
                    modifier = Modifier.testTag("btn_quick_both_${w.id}")
                )
            }

            // Shifts & Wage Statement Box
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
                    Text(
                        text = stringResource(
                            R.string.labour_shifts_summary,
                            CurrencyFormatter.formatQty(summary.totalDayShifts),
                            CurrencyFormatter.formatQty(summary.totalNightShifts)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    BillRowText(
                        label = stringResource(R.string.labour_earned_label),
                        value = CurrencyFormatter.formatInr(summary.totalEarned),
                        bold = false,
                        valueTestTag = "worker_earned_${w.id}"
                    )
                    BillRowText(
                        label = stringResource(R.string.labour_paid_label),
                        value = CurrencyFormatter.formatInr(summary.totalPaid),
                        bold = false
                    )
                    BillRowText(
                        label = stringResource(R.string.labour_payable_label),
                        value = CurrencyFormatter.formatInr(summary.balancePayable),
                        bold = true,
                        valueTestTag = "worker_payable_${w.id}"
                    )
                }
            }

            // Action Buttons: Attendance Sheet & Pay Worker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenAttendance,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_worker_attendance_${w.id}")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${stringResource(R.string.labour_btn_log_attendance)} (${summary.workerWithAttendance.attendanceRecords.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onPayWorker,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_pay_worker_${w.id}")
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.labour_btn_pay_worker),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
