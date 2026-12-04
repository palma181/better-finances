package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceRepository
import com.example.data.model.BudgetDoc
import com.example.data.model.BudgetStatus
import com.example.data.model.CategorySpending
import com.example.data.model.CurrencyCode
import com.example.data.model.DateUtils
import com.example.data.model.ExpenseCategory
import com.example.data.model.FinanceDashboardData
import com.example.data.model.FinancePeriod
import com.example.data.model.GoalDoc
import com.example.data.model.GoalEntryDoc
import com.example.data.model.GoalWithProgress
import com.example.data.model.PeriodGranularity
import com.example.data.model.TransactionDoc
import com.example.data.model.TransactionType
import com.example.data.model.UserSettingsDoc
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(FinancePeriod.current(PeriodGranularity.MONTH))
    val selectedPeriod: StateFlow<FinancePeriod> = _selectedPeriod.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<UiState<FinanceDashboardData>> = combine(
        repository.observeSettings(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeBudgets(currentUserId),
        repository.observeGoals(currentUserId),
        repository.observeGoalEntries(currentUserId),
        _selectedPeriod,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settings = values[0] as UserSettingsDoc
        @Suppress("UNCHECKED_CAST")
        val transactions = values[1] as List<TransactionDoc>
        @Suppress("UNCHECKED_CAST")
        val budgets = values[2] as List<BudgetDoc>
        @Suppress("UNCHECKED_CAST")
        val goals = values[3] as List<GoalDoc>
        @Suppress("UNCHECKED_CAST")
        val entries = values[4] as List<GoalEntryDoc>
        val period = values[5] as FinancePeriod

        UiState.Success(
            buildDashboardData(
                settings = settings,
                transactions = transactions,
                budgets = budgets,
                goals = goals,
                entries = entries,
                period = period,
            )
        ) as UiState<FinanceDashboardData>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing finance state", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar tus datos."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    fun shiftPeriod(delta: Int) {
        _selectedPeriod.value = _selectedPeriod.value.shift(delta)
    }

    fun setGranularity(granularity: PeriodGranularity) {
        if (_selectedPeriod.value.granularity != granularity) {
            _selectedPeriod.value = _selectedPeriod.value.copy(granularity = granularity)
        }
    }

    fun resetToToday() {
        _selectedPeriod.value = _selectedPeriod.value.copy(anchorIsoDate = DateUtils.todayIso())
    }

    fun addTransaction(
        type: TransactionType,
        category: String,
        amount: Double,
        date: String,
        note: String?,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addTransaction(currentUserId, type, category, amount, date, note)
            _isBusy.value = false
            result.onSuccess {
                _selectedPeriod.value = _selectedPeriod.value.copy(anchorIsoDate = date)
                _messages.tryEmit("Movimiento guardado")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo guardar el movimiento.")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val result = repository.deleteTransaction(currentUserId, transactionId)
            result.onSuccess {
                _messages.tryEmit("Movimiento eliminado")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo eliminar el movimiento.")
            }
        }
    }

    fun setBudget(category: ExpenseCategory, limit: Double) {
        val granularity = _selectedPeriod.value.granularity
        viewModelScope.launch {
            val result = repository.setCategoryBudget(currentUserId, category, granularity, limit)
            result.onSuccess {
                _messages.tryEmit("Presupuesto ${granularity.adjective} de ${category.label} actualizado")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo actualizar el presupuesto.")
            }
        }
    }

    fun addGoal(
        name: String,
        target: Double,
        dueDate: String?,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addGoal(currentUserId, name, target, dueDate)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Objetivo creado")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo crear el objetivo.")
            }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            val result = repository.deleteGoal(currentUserId, goalId)
            result.onSuccess {
                _messages.tryEmit("Objetivo eliminado")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo eliminar el objetivo.")
            }
        }
    }

    fun recordGoalEntry(goalId: String, amount: Double) {
        viewModelScope.launch {
            val result = repository.addGoalEntry(
                userId = currentUserId,
                goalId = goalId,
                amount = amount,
                date = DateUtils.todayIso(),
            )
            result.onSuccess {
                _messages.tryEmit(if (amount > 0) "Aporte registrado" else "Retiro registrado")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo registrar la operación.")
            }
        }
    }

    fun setCurrency(currency: CurrencyCode) {
        viewModelScope.launch {
            val result = repository.setCurrency(currentUserId, currency)
            result.onSuccess {
                _messages.tryEmit("Moneda actualizada a ${currency.code}")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo actualizar la moneda.")
            }
        }
    }

    fun buildExportJson(): String? {
        val state = uiState.value as? UiState.Success ?: return null
        return repository.exportBackupJson(state.data)
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.importBackupJson(currentUserId, rawJson)
            _isBusy.value = false
            result.onSuccess { count ->
                _messages.tryEmit("Respaldo importado ($count elementos)")
            }.onFailure { err ->
                _messages.tryEmit("Archivo no válido: ${err.localizedMessage ?: "error de formato"}")
            }
        }
    }

    private fun buildDashboardData(
        settings: UserSettingsDoc,
        transactions: List<TransactionDoc>,
        budgets: List<BudgetDoc>,
        goals: List<GoalDoc>,
        entries: List<GoalEntryDoc>,
        period: FinancePeriod,
    ): FinanceDashboardData {
        val currency = CurrencyCode.fromCode(settings.currency)

        val sortedAllTx = transactions.sortedWith(
            compareByDescending<TransactionDoc> { it.date }
                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
        )
        val periodTx = sortedAllTx.filter { period.includesDate(it.date) }

        val periodIncome = periodTx
            .filter { it.type == TransactionType.INCOME.code }
            .sumOf { it.amount }
        val periodExpenses = periodTx
            .filter { it.type == TransactionType.EXPENSE.code }
            .sumOf { it.amount }

        val spentByCategory = ExpenseCategory.entries.associateWith { cat ->
            periodTx
                .filter { it.type == TransactionType.EXPENSE.code && it.category == cat.label }
                .sumOf { it.amount }
        }

        val expensesByCategory = ExpenseCategory.entries
            .mapNotNull { cat ->
                val spent = spentByCategory[cat] ?: 0.0
                if (spent > 0.0) {
                    val share = if (periodExpenses > 0.0) (spent / periodExpenses).toFloat() else 0f
                    CategorySpending(category = cat, spent = spent, shareOfExpenses = share)
                } else {
                    null
                }
            }
            .sortedByDescending { it.spent }

        val budgetLimitsByGranularity = PeriodGranularity.entries.associateWith { granularity ->
            budgets
                .filter { PeriodGranularity.fromName(it.granularity) == granularity }
                .associate { it.category to it.limit }
        }
        val activeLimits = budgetLimitsByGranularity[period.granularity].orEmpty()
        val budgetStatuses = ExpenseCategory.entries.map { cat ->
            BudgetStatus(
                category = cat,
                spent = spentByCategory[cat] ?: 0.0,
                limit = activeLimits[cat.label] ?: 0.0,
            )
        }

        val entriesByGoal = entries
            .sortedByDescending { it.date }
            .groupBy { it.goalId }

        val goalsWithProgress = goals
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            .map { goal ->
                val goalEntries = entriesByGoal[goal.id].orEmpty()
                GoalWithProgress(
                    goal = goal,
                    entries = goalEntries,
                    savedAmount = goalEntries.sumOf { it.amount },
                )
            }

        return FinanceDashboardData(
            currency = currency,
            selectedPeriod = period,
            allTransactions = sortedAllTx,
            periodTransactions = periodTx,
            periodIncome = periodIncome,
            periodExpenses = periodExpenses,
            periodBalance = periodIncome - periodExpenses,
            expensesByCategory = expensesByCategory,
            budgets = budgetStatuses,
            rawBudgetLimitsByGranularity = budgetLimitsByGranularity,
            goals = goalsWithProgress,
        )
    }

    private companion object {
        const val TAG = "FinanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
