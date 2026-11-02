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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BillingOrderWithLines
import com.example.data.local.LabourWorkerEntity
import com.example.data.local.WorkerAccountSummary
import com.example.data.local.totalWage
import com.example.data.repository.FinanceRepository
import com.example.model.CurrencyFormatter
import com.example.model.LedgerCategory
import com.example.model.LedgerEntryType
import com.example.model.PaymentMode
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerEntryDialog(
    entryType: LedgerEntryType,
    orders: List<BillingOrderWithLines> = emptyList(),
    prefilledOrderId: String? = null,
    prefilledTitle: String = "",
    prefilledPartyName: String = "",
    prefilledAmount: Double? = null,
    prefilledCategory: LedgerCategory? = null,
    prefilledWorkerId: String? = null,
    onDismiss: () -> Unit,
    onConfirmSave: (
        entryType: LedgerEntryType,
        category: LedgerCategory,
        title: String,
        partyName: String,
        amount: Double,
        paymentMode: PaymentMode,
        entryDate: String,
        relatedOrderId: String?,
        relatedWorkerId: String?,
        notes: String
    ) -> Unit
) {
    val availableCategories = remember(entryType) {
        LedgerCategory.forEntryType(entryType)
    }
    var selectedCategory by remember(entryType, prefilledCategory) {
        mutableStateOf(prefilledCategory ?: availableCategories.first())
    }
    var selectedOrderId by remember(prefilledOrderId) {
        mutableStateOf(prefilledOrderId)
    }
    var title by remember(prefilledTitle) { mutableStateOf(prefilledTitle) }
    var partyName by remember(prefilledPartyName) { mutableStateOf(prefilledPartyName) }
    var amountText by remember(prefilledAmount) {
        mutableStateOf(
            prefilledAmount?.takeIf { it > 0.0 }?.let { CurrencyFormatter.formatQty(it) } ?: ""
        )
    }
    var selectedMode by remember { mutableStateOf(PaymentMode.UPI) }
    var entryDate by remember { mutableStateOf(FinanceRepository.todayIsoDate()) }
    var notes by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (entryType == LedgerEntryType.PAYMENT_IN) {
                        R.string.ledger_add_payment
                    } else {
                        R.string.ledger_add_expense
                    }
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
                if (entryType == LedgerEntryType.PAYMENT_IN && orders.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.ledger_field_link_order),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedOrderId == null,
                            onClick = { selectedOrderId = null },
                            label = { Text(stringResource(R.string.ledger_no_order_link)) }
                        )
                        orders.forEach { ordItem ->
                            val ord = ordItem.order
                            FilterChip(
                                selected = selectedOrderId == ord.id,
                                onClick = {
                                    selectedOrderId = ord.id
                                    if (partyName.isBlank()) partyName = ord.clientName
                                    if (title.isBlank()) {
                                        title = "${ord.invoiceNumber} — ${ord.orderTitle}"
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${ord.invoiceNumber}: ${ord.clientName}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("chip_link_order_${ord.id}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.ledger_field_title)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_ledger_title")
                )

                OutlinedTextField(
                    value = partyName,
                    onValueChange = {
                        partyName = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.ledger_field_party)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_ledger_party")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            showError = false
                        },
                        label = { Text(stringResource(R.string.ledger_field_amount)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_ledger_amount")
                    )
                    OutlinedTextField(
                        value = entryDate,
                        onValueChange = { entryDate = it },
                        label = { Text(stringResource(R.string.ledger_field_date)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_ledger_date")
                    )
                }

                Text(
                    text = stringResource(R.string.ledger_field_mode),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(stringResource(mode.labelRes)) },
                            modifier = Modifier.testTag("chip_pmode_${mode.name}")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.ledger_field_category),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(stringResource(cat.labelRes)) },
                            modifier = Modifier.testTag("chip_lcat_${cat.name}")
                        )
                    }
                }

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
                    val parsedAmt = amountText.trim().toDoubleOrNull()
                    if (title.isBlank() || partyName.isBlank() || parsedAmt == null || parsedAmt <= 0.0) {
                        showError = true
                    } else {
                        onConfirmSave(
                            entryType,
                            selectedCategory,
                            title.trim(),
                            partyName.trim(),
                            parsedAmt,
                            selectedMode,
                            entryDate.trim(),
                            selectedOrderId,
                            prefilledWorkerId,
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_save_ledger_entry")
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

@Composable
fun WorkerFormDialog(
    initialWorker: LabourWorkerEntity?,
    onDismiss: () -> Unit,
    onConfirmSave: (
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        dayRate: Double,
        nightRate: Double,
        existingCreatedAt: Long?
    ) -> Unit
) {
    var name by remember(initialWorker) { mutableStateOf(initialWorker?.name ?: "") }
    var role by remember(initialWorker) { mutableStateOf(initialWorker?.role ?: "") }
    var phone by remember(initialWorker) { mutableStateOf(initialWorker?.phone ?: "") }
    var dayRateText by remember(initialWorker) {
        mutableStateOf(
            initialWorker?.dayRate?.let { CurrencyFormatter.formatQty(it) } ?: ""
        )
    }
    var nightRateText by remember(initialWorker) {
        mutableStateOf(
            initialWorker?.nightRate?.let { CurrencyFormatter.formatQty(it) } ?: ""
        )
    }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialWorker == null) R.string.labour_add_worker else R.string.labour_edit_worker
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
                    label = { Text(stringResource(R.string.labour_field_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_worker_name")
                )

                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text(stringResource(R.string.labour_field_role)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_worker_role")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.labour_field_phone)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_worker_phone")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dayRateText,
                        onValueChange = {
                            dayRateText = it
                            showError = false
                        },
                        label = { Text(stringResource(R.string.labour_field_day_rate)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_worker_day_rate")
                    )
                    OutlinedTextField(
                        value = nightRateText,
                        onValueChange = {
                            nightRateText = it
                            showError = false
                        },
                        label = { Text(stringResource(R.string.labour_field_night_rate)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_worker_night_rate")
                    )
                }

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
                    val dRate = dayRateText.trim().toDoubleOrNull()
                    val nRate = nightRateText.trim().toDoubleOrNull() ?: 0.0
                    if (name.isBlank() || dRate == null || dRate < 0.0 || nRate < 0.0) {
                        showError = true
                    } else {
                        onConfirmSave(
                            initialWorker?.id,
                            name.trim(),
                            role.trim(),
                            phone.trim(),
                            dRate,
                            nRate,
                            initialWorker?.createdAtMillis
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_save_worker")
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

@Composable
fun WorkerAttendanceDialog(
    summary: WorkerAccountSummary,
    onDismiss: () -> Unit,
    onAddAttendance: (date: String, dayShifts: Double, nightShifts: Double) -> Unit,
    onDeleteAttendance: (attendanceId: String) -> Unit
) {
    val worker = summary.worker
    var dateText by remember { mutableStateOf(FinanceRepository.todayIsoDate()) }
    var dayShiftsText by remember { mutableStateOf("1") }
    var nightShiftsText by remember { mutableStateOf("0") }

    val parsedDay = (dayShiftsText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val parsedNight = (nightShiftsText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val previewCost = (parsedDay * worker.dayRate) + (parsedNight * worker.nightRate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.labour_attendance_modal_title, worker.name),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.labour_rate_badge,
                        CurrencyFormatter.formatInr(worker.dayRate),
                        CurrencyFormatter.formatInr(worker.nightRate)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.labour_add_attendance_entry),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = { dateText = it },
                            label = { Text(stringResource(R.string.ledger_field_date)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_attendance_date")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = dayShiftsText,
                                onValueChange = { dayShiftsText = it },
                                label = { Text(stringResource(R.string.labour_day_shifts_input)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_attendance_day_shifts")
                            )
                            OutlinedTextField(
                                value = nightShiftsText,
                                onValueChange = { nightShiftsText = it },
                                label = { Text(stringResource(R.string.labour_night_shifts_input)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_attendance_night_shifts")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.labour_entry_calc_preview,
                                    CurrencyFormatter.formatInr(previewCost)
                                ),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = {
                                    if (parsedDay > 0.0 || parsedNight > 0.0) {
                                        onAddAttendance(dateText.trim(), parsedDay, parsedNight)
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_confirm_add_attendance")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_save))
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                summary.workerWithAttendance.sortedAttendance.forEach { rec ->
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.attendanceDate,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = stringResource(
                                        R.string.labour_shifts_summary,
                                        CurrencyFormatter.formatQty(rec.dayShifts),
                                        CurrencyFormatter.formatQty(rec.nightShifts)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatInr(rec.totalWage),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { onDeleteAttendance(rec.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.action_delete)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
