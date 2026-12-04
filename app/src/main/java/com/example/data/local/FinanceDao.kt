package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.model.BudgetDoc
import com.example.data.model.GoalDoc
import com.example.data.model.GoalEntryDoc
import com.example.data.model.TransactionDoc
import com.example.data.model.UserSettingsDoc
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("SELECT * FROM user_settings WHERE id = 'preferences' LIMIT 1")
    fun observeSettings(): Flow<UserSettingsDoc?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsDoc)

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAtMillis DESC")
    fun observeTransactions(): Flow<List<TransactionDoc>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionDoc)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionDoc>)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransactionById(transactionId: String)

    @Query("SELECT * FROM budgets")
    fun observeBudgets(): Flow<List<BudgetDoc>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetDoc)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudgets(budgets: List<BudgetDoc>)

    @Query("SELECT * FROM goals ORDER BY createdAtMillis ASC")
    fun observeGoals(): Flow<List<GoalDoc>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalDoc)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(goals: List<GoalDoc>)

    @Query("DELETE FROM goals WHERE id = :goalId")
    suspend fun deleteGoalById(goalId: String)

    @Query("SELECT * FROM goal_entries ORDER BY date DESC, createdAtMillis DESC")
    fun observeGoalEntries(): Flow<List<GoalEntryDoc>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoalEntry(entry: GoalEntryDoc)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoalEntries(entries: List<GoalEntryDoc>)

    @Transaction
    suspend fun importBackup(
        settings: UserSettingsDoc,
        budgets: List<BudgetDoc>,
        transactions: List<TransactionDoc>,
        goals: List<GoalDoc>,
        goalEntries: List<GoalEntryDoc>,
    ) {
        upsertSettings(settings)
        if (budgets.isNotEmpty()) upsertBudgets(budgets)
        if (transactions.isNotEmpty()) insertTransactions(transactions)
        if (goals.isNotEmpty()) insertGoals(goals)
        if (goalEntries.isNotEmpty()) insertGoalEntries(goalEntries)
    }
}
