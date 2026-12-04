package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.model.CurrencyCode
import com.example.data.model.DateUtils
import com.example.data.model.ExpenseCategory
import com.example.data.model.FinanceDashboardData
import com.example.data.model.IncomeCategory
import com.example.data.model.PeriodGranularity
import com.example.data.model.TransactionDoc
import com.example.data.model.TransactionType
import com.example.data.model.formatCurrency
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PeriodNavigator
import com.example.ui.theme.LocalFinanceColors

private enum class MovementFilter(val label: String) {
    ALL("Todos"),
    EXPENSES("Gastos"),
    INCOME("Ingresos"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(
    data: FinanceDashboardData,
    isBusy: Boolean,
    onSelectGranularity: (PeriodGranularity) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onResetToToday: () -> Unit,
    onAddTransaction: (
        type: TransactionType,
        category: String,
        amount: Double,
        date: String,
        note: String?,
        onSuccess: () -> Unit,
    ) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current

    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var selectedExpenseCat by remember { mutableStateOf(ExpenseCategory.COMIDA) }
    var selectedIncomeCat by remember { mutableStateOf(IncomeCategory.SUELDO) }
    var selectedDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var noteText by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(MovementFilter.ALL) }
    var formError by remember { mutableStateOf<String?>(null) }

    val filteredTx = remember(data.periodTransactions, filter) {
        when (filter) {
            MovementFilter.ALL -> data.periodTransactions
            MovementFilter.EXPENSES -> data.periodTransactions.filter { it.type == TransactionType.EXPENSE.code }
            MovementFilter.INCOME -> data.periodTransactions.filter { it.type == TransactionType.INCOME.code }
        }
    }

    if (showDatePicker) {
        val initialMillis = DateUtils.isoDateToUtcMillis(selectedDate)
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDate = DateUtils.millisToIsoDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    val formBringIntoView = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(formBringIntoView)
                        .animateContentSize(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tx_new_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            TransactionType.entries.forEachIndexed { index, type ->
                                SegmentedButton(
                                    selected = selectedType == type,
                                    onClick = { selectedType = type },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = TransactionType.entries.size,
                                    ),
                                    modifier = Modifier.testTag("tx_type_${type.code}"),
                                ) {
                                    Text(text = type.label)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = {
                                    amountText = it
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.tx_amount_label)) },
                                placeholder = { Text("0.00") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { focus ->
                                        if (focus.isFocused) {
                                            coroutineScope.launch {
                                                delay(180)
                                                formBringIntoView.bringIntoView()
                                            }
                                        }
                                    }
                                    .testTag("tx_amount_input"),
                                shape = RoundedCornerShape(12.dp),
                            )

                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier
                                    .height(56.dp)
                                    .align(Alignment.CenterVertically)
                                    .testTag("tx_date_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = stringResource(R.string.tx_date_label),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = selectedDate)
                            }
                        }

                        Text(
                            text = stringResource(R.string.tx_category_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (selectedType == TransactionType.EXPENSE) {
                                ExpenseCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = selectedExpenseCat == cat,
                                        onClick = { selectedExpenseCat = cat },
                                        label = { Text(cat.label) },
                                    )
                                }
                            } else {
                                IncomeCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = selectedIncomeCat == cat,
                                        onClick = { selectedIncomeCat = cat },
                                        label = { Text(cat.label) },
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { if (it.length <= 160) noteText = it },
                            label = { Text(stringResource(R.string.tx_note_label)) },
                            placeholder = { Text(stringResource(R.string.tx_note_placeholder)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focus ->
                                    if (focus.isFocused) {
                                        coroutineScope.launch {
                                            delay(180)
                                            formBringIntoView.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("tx_note_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        if (formError != null) {
                            Text(
                                text = formError ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Button(
                            onClick = {
                                val parsed = amountText.replace(",", ".").toDoubleOrNull()
                                if (parsed == null || parsed <= 0.0) {
                                    formError = "Ingresa un monto mayor a 0."
                                    return@Button
                                }
                                val categoryLabel = if (selectedType == TransactionType.EXPENSE) {
                                    selectedExpenseCat.label
                                } else {
                                    selectedIncomeCat.label
                                }
                                onAddTransaction(
                                    selectedType,
                                    categoryLabel,
                                    parsed,
                                    selectedDate,
                                    noteText.trim().takeIf { it.isNotEmpty() },
                                ) {
                                    amountText = ""
                                    noteText = ""
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("tx_save_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(text = stringResource(R.string.tx_save_button))
                        }
                    }
                }
            }

            item {
                PeriodNavigator(
                    selectedPeriod = data.selectedPeriod,
                    onSelectGranularity = onSelectGranularity,
                    onPreviousPeriod = onPreviousPeriod,
                    onNextPeriod = onNextPeriod,
                    onResetToToday = onResetToToday,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MovementFilter.entries.forEach { itemFilter ->
                        FilterChip(
                            selected = filter == itemFilter,
                            onClick = { filter = itemFilter },
                            label = { Text(itemFilter.label) },
                        )
                    }
                }
            }

            if (filteredTx.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Aún no hay movimientos ${data.selectedPeriod.granularity.contextLabel}.",
                        subtitle = "Usa el formulario superior para agregar un ingreso o gasto.",
                    )
                }
            } else {
                item {
                    Text(
                        text = "Movimientos ${data.selectedPeriod.granularity.contextLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                items(items = filteredTx, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        currency = data.currency,
                        incomeColor = financeColors.income,
                        expenseColor = financeColors.expense,
                        onDelete = { onDeleteTransaction(tx.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionRowCard(
    tx: TransactionDoc,
    currency: CurrencyCode,
    incomeColor: androidx.compose.ui.graphics.Color,
    expenseColor: androidx.compose.ui.graphics.Color,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val txType = TransactionType.fromCode(tx.type)
    val signedAmount = (if (txType == TransactionType.EXPENSE) "-" else "+") +
        formatCurrency(tx.amount, currency)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIconBadge(type = txType, categoryLabel = tx.category)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.category,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val subtitle = buildString {
                    append(tx.date)
                    if (!tx.note.isNullOrBlank()) {
                        append(" · ")
                        append(tx.note)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = signedAmount,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (txType == TransactionType.EXPENSE) expenseColor else incomeColor,
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("tx_delete_${tx.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.tx_delete_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
