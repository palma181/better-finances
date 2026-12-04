package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BudgetStatus
import com.example.data.model.ExpenseCategory
import com.example.data.model.FinanceDashboardData
import com.example.data.model.PeriodGranularity
import com.example.data.model.TransactionType
import com.example.data.model.formatCurrency
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.FinanceProgressBar
import com.example.ui.components.PeriodNavigator
import com.example.ui.theme.LocalFinanceColors

@Composable
fun BudgetsScreen(
    data: FinanceDashboardData,
    onSelectGranularity: (PeriodGranularity) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onResetToToday: () -> Unit,
    onSaveBudget: (ExpenseCategory, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    var editingBudget by remember { mutableStateOf<BudgetStatus?>(null) }

    val granularity = data.selectedPeriod.granularity

    editingBudget?.let { target ->
        BudgetEditDialog(
            status = target,
            granularity = granularity,
            onDismiss = { editingBudget = null },
            onConfirm = { newLimit ->
                onSaveBudget(target.category, newLimit)
                editingBudget = null
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.budgets_title, granularity.adjective),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.budgets_subtitle,
                                granularity.adjective,
                                granularity.contextLabel,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(items = data.budgets, key = { it.category.docId }) { status ->
                val barColor = when {
                    status.limit <= 0.0 -> MaterialTheme.colorScheme.primary
                    status.spent > status.limit -> financeColors.expense
                    status.progress > 0.8f -> financeColors.warning
                    else -> financeColors.income
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryIconBadge(
                                type = TransactionType.EXPENSE,
                                categoryLabel = status.category.label,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = status.category.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val rightText = if (status.limit > 0.0) {
                                    "${formatCurrency(status.spent, data.currency)} / ${formatCurrency(status.limit, data.currency)}"
                                } else {
                                    "${formatCurrency(status.spent, data.currency)} · ${stringResource(R.string.budgets_no_limit)}"
                                }
                                Text(
                                    text = rightText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (status.limit > 0.0 && status.spent > status.limit) {
                                        financeColors.expense
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            IconButton(
                                onClick = { editingBudget = status },
                                modifier = Modifier.testTag("budget_edit_${status.category.docId}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.budgets_edit_action),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        FinanceProgressBar(
                            progress = if (status.limit > 0.0) status.progress else 0f,
                            color = barColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetEditDialog(
    status: BudgetStatus,
    granularity: PeriodGranularity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    var limitInput by remember(status, granularity) {
        mutableStateOf(if (status.limit > 0.0) status.limit.toString().removeSuffix(".0") else "")
    }
    var errorText by remember(status, granularity) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Presupuesto ${granularity.adjective}: ${status.category.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Define el límite ${granularity.adjective} (deja vacío o en 0 para quitar el límite). Se guarda independiente para esta vista.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = {
                        limitInput = it
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.budgets_limit_label, granularity.adjective)) },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_dialog_input"),
                    shape = RoundedCornerShape(12.dp),
                )
                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = limitInput.trim()
                    val parsed = if (trimmed.isEmpty()) 0.0 else trimmed.replace(",", ".").toDoubleOrNull()
                    if (parsed == null || parsed < 0.0) {
                        errorText = "Ingresa un monto válido (0 o mayor)."
                        return@Button
                    }
                    onConfirm(parsed)
                },
                modifier = Modifier.testTag("budget_dialog_save"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
