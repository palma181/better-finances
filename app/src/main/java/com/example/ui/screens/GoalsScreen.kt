package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.R
import com.example.data.model.CurrencyCode
import com.example.data.model.DateUtils
import com.example.data.model.FinanceDashboardData
import com.example.data.model.GoalWithProgress
import com.example.data.model.PeriodGranularity
import com.example.data.model.formatCurrency
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinanceProgressBar
import com.example.ui.theme.LocalFinanceColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GoalsScreen(
    data: FinanceDashboardData,
    isBusy: Boolean,
    onSelectGranularity: (PeriodGranularity) -> Unit,
    onAddGoal: (name: String, target: Double, dueDate: String?, onSuccess: () -> Unit) -> Unit,
    onDeleteGoal: (goalId: String) -> Unit,
    onRecordEntry: (goalId: String, amount: Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    var goalName by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var goalPendingDeletion by remember { mutableStateOf<GoalWithProgress?>(null) }

    val todayIso = remember { DateUtils.todayIso() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val createCardRequester = remember { BringIntoViewRequester() }

    if (showDatePicker) {
        val initialMillis = dueDate?.let { DateUtils.isoDateToUtcMillis(it) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dueDate = DateUtils.millisToIsoDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    goalPendingDeletion?.let { pending ->
        AlertDialog(
            onDismissRequest = { goalPendingDeletion = null },
            title = { Text(stringResource(R.string.goals_delete_title)) },
            text = {
                Text("${pending.goal.name}: ${stringResource(R.string.goals_delete_message)}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGoal(pending.goal.id)
                        goalPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("goal_delete_confirm"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { goalPendingDeletion = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(createCardRequester),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.goals_new_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        OutlinedTextField(
                            value = goalName,
                            onValueChange = {
                                if (it.length <= 80) {
                                    goalName = it
                                    formError = null
                                }
                            },
                            label = { Text(stringResource(R.string.goals_name_label)) },
                            placeholder = { Text(stringResource(R.string.goals_name_placeholder)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focus ->
                                    if (focus.isFocused) {
                                        coroutineScope.launch {
                                            delay(180)
                                            createCardRequester.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("goal_name_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = targetText,
                                onValueChange = {
                                    targetText = it
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.goals_target_label)) },
                                placeholder = { Text("0.00") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { focus ->
                                        if (focus.isFocused) {
                                            coroutineScope.launch {
                                                delay(180)
                                                createCardRequester.bringIntoView()
                                            }
                                        }
                                    }
                                    .testTag("goal_target_input"),
                                shape = RoundedCornerShape(12.dp),
                            )

                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier
                                    .height(56.dp)
                                    .testTag("goal_due_date_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = stringResource(R.string.goals_due_date_label),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = dueDate ?: "Sin fecha")
                            }

                            if (dueDate != null) {
                                IconButton(onClick = { dueDate = null }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Quitar fecha límite",
                                    )
                                }
                            }
                        }

                        if (formError != null) {
                            Text(
                                text = formError ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Button(
                            onClick = {
                                val cleanName = goalName.trim()
                                val parsedTarget = targetText.replace(",", ".").toDoubleOrNull()
                                if (cleanName.isEmpty()) {
                                    formError = "Escribe un nombre para tu objetivo."
                                    return@Button
                                }
                                if (parsedTarget == null || parsedTarget <= 0.0) {
                                    formError = "Ingresa una meta mayor a 0."
                                    return@Button
                                }
                                onAddGoal(cleanName, parsedTarget, dueDate) {
                                    goalName = ""
                                    targetText = ""
                                    dueDate = null
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("goal_create_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.goals_create_button))
                        }
                    }
                }
            }

            if (data.goals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Savings,
                        title = stringResource(R.string.overview_no_goals),
                        subtitle = stringResource(R.string.goals_empty),
                    )
                }
            } else {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.goals_pace_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PeriodGranularity.entries.forEach { granularity ->
                                FilterChip(
                                    selected = data.selectedPeriod.granularity == granularity,
                                    onClick = { onSelectGranularity(granularity) },
                                    label = { Text(granularity.label) },
                                    modifier = Modifier.testTag("goals_granularity_${granularity.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                items(items = data.goals, key = { it.goal.id }) { goalItem ->
                    GoalProgressCard(
                        item = goalItem,
                        currency = data.currency,
                        todayIso = todayIso,
                        granularity = data.selectedPeriod.granularity,
                        onRecordEntry = { delta -> onRecordEntry(goalItem.goal.id, delta) },
                        onRequestDelete = { goalPendingDeletion = goalItem },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GoalProgressCard(
    item: GoalWithProgress,
    currency: CurrencyCode,
    todayIso: String,
    granularity: PeriodGranularity,
    onRecordEntry: (Double) -> Unit,
    onRequestDelete: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    var amountInput by remember(item.goal.id) { mutableStateOf("") }
    var inputError by remember(item.goal.id) { mutableStateOf<String?>(null) }
    val cardBringIntoView = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(cardBringIntoView),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.goal.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!item.goal.dueDate.isNullOrBlank()) {
                        Text(
                            text = "Fecha límite: ${item.goal.dueDate}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("goal_delete_${item.goal.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.goals_delete_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${formatCurrency(item.savedAmount, currency)} de ${formatCurrency(item.goal.target, currency)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${item.percentInt}%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = financeColors.income,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            FinanceProgressBar(
                progress = item.progress,
                color = financeColors.income,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.statusDescription(currency, todayIso, granularity),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        inputError = null
                    },
                    placeholder = { Text(stringResource(R.string.tx_amount_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focus ->
                            if (focus.isFocused) {
                                coroutineScope.launch {
                                    delay(180)
                                    cardBringIntoView.bringIntoView()
                                }
                            }
                        }
                        .testTag("goal_amount_input_${item.goal.id}"),
                    shape = RoundedCornerShape(12.dp),
                )

                FilledTonalButton(
                    onClick = {
                        val parsed = amountInput.replace(",", ".").toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            inputError = "Ingresa un monto mayor a 0."
                            return@FilledTonalButton
                        }
                        onRecordEntry(parsed)
                        amountInput = ""
                    },
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("goal_deposit_${item.goal.id}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.goals_deposit))
                }

                OutlinedButton(
                    onClick = {
                        val parsed = amountInput.replace(",", ".").toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            inputError = "Ingresa un monto mayor a 0."
                            return@OutlinedButton
                        }
                        onRecordEntry(-parsed)
                        amountInput = ""
                    },
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("goal_withdraw_${item.goal.id}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.goals_withdraw))
                }
            }

            if (inputError != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = inputError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
