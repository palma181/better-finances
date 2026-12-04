package com.example.data

import android.content.Context
import com.example.data.local.FinanceDao
import com.example.data.local.FinanceDatabase
import com.example.data.model.BudgetDoc
import com.example.data.model.CurrencyCode
import com.example.data.model.DateUtils
import com.example.data.model.ExpenseCategory
import com.example.data.model.FinanceDashboardData
import com.example.data.model.GoalDoc
import com.example.data.model.GoalEntryDoc
import com.example.data.model.PeriodGranularity
import com.example.data.model.TransactionDoc
import com.example.data.model.TransactionType
import com.example.data.model.UserSettingsDoc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class FinanceRepository(
    private val dao: FinanceDao,
) {
    constructor(context: Context) : this(
        FinanceDatabase.getInstance(context).financeDao()
    )

    fun observeSettings(): Flow<UserSettingsDoc> =
        dao.observeSettings().map { it ?: UserSettingsDoc(currency = CurrencyCode.MXN.code) }

    fun observeTransactions(): Flow<List<TransactionDoc>> = dao.observeTransactions()

    fun observeBudgets(): Flow<List<BudgetDoc>> = dao.observeBudgets()

    fun observeGoals(): Flow<List<GoalDoc>> = dao.observeGoals()

    fun observeGoalEntries(): Flow<List<GoalEntryDoc>> = dao.observeGoalEntries()

    suspend fun setCurrency(currency: CurrencyCode): Result<Unit> = runCatching {
        dao.upsertSettings(UserSettingsDoc(currency = currency.code))
    }

    suspend fun addTransaction(
        type: TransactionType,
        category: String,
        amount: Double,
        date: String,
        note: String?,
    ): Result<Unit> = try {
        val cleanCategory = category.trim()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        require(cleanCategory.isNotEmpty() && cleanCategory.length <= 40) {
            "La categoría debe tener entre 1 y 40 caracteres."
        }
        require(amount > 0.0 && amount <= 1_000_000_000.0) {
            "El monto debe ser mayor a 0."
        }
        require(DateUtils.isValidIsoDate(date)) {
            "Fecha inválida."
        }
        if (cleanNote != null) {
            require(cleanNote.length <= 160) {
                "La nota no puede superar los 160 caracteres."
            }
        }
        dao.insertTransaction(
            TransactionDoc(
                id = UUID.randomUUID().toString(),
                type = type.code,
                category = cleanCategory,
                amount = amount,
                date = date,
                note = cleanNote,
                createdAtMillis = System.currentTimeMillis(),
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = try {
        require(transactionId.isNotBlank()) { "ID de movimiento inválido." }
        dao.deleteTransactionById(transactionId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setCategoryBudget(
        category: ExpenseCategory,
        granularity: PeriodGranularity,
        limit: Double,
    ): Result<Unit> = try {
        require(limit >= 0.0 && limit <= 1_000_000_000.0) {
            "El límite debe ser mayor o igual a 0."
        }
        val docId = "${granularity.name.lowercase()}_${category.docId}"
        dao.upsertBudget(
            BudgetDoc(
                id = docId,
                category = category.label,
                granularity = granularity.name,
                limit = limit,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun addGoal(
        name: String,
        target: Double,
        dueDate: String?,
    ): Result<Unit> = try {
        val cleanName = name.trim()
        val cleanDue = dueDate?.trim()?.takeIf { it.isNotEmpty() }
        require(cleanName.isNotEmpty() && cleanName.length <= 80) {
            "El nombre debe tener entre 1 y 80 caracteres."
        }
        require(target > 0.0 && target <= 1_000_000_000.0) {
            "La meta debe ser mayor a 0."
        }
        if (cleanDue != null) {
            require(DateUtils.isValidIsoDate(cleanDue)) {
                "Fecha límite inválida."
            }
        }
        dao.insertGoal(
            GoalDoc(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                target = target,
                dueDate = cleanDue,
                createdAtMillis = System.currentTimeMillis(),
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteGoal(goalId: String): Result<Unit> = try {
        require(goalId.isNotBlank()) { "ID de objetivo inválido." }
        dao.deleteGoalById(goalId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun addGoalEntry(
        goalId: String,
        amount: Double,
        date: String,
    ): Result<Unit> = try {
        require(goalId.isNotBlank()) { "ID de objetivo inválido." }
        require(amount != 0.0 && amount >= -1_000_000_000.0 && amount <= 1_000_000_000.0) {
            "El monto debe ser distinto de 0."
        }
        require(DateUtils.isValidIsoDate(date)) { "Fecha inválida." }
        dao.insertGoalEntry(
            GoalEntryDoc(
                id = UUID.randomUUID().toString(),
                goalId = goalId,
                date = date,
                amount = amount,
                createdAtMillis = System.currentTimeMillis(),
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun exportBackupJson(data: FinanceDashboardData): String {
        val root = JSONObject()
        root.put("cur", data.currency.code)

        val txArray = JSONArray()
        data.allTransactions.forEach { t ->
            txArray.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type)
                    put("cat", t.category)
                    put("amt", t.amount)
                    put("date", t.date)
                    if (!t.note.isNullOrBlank()) put("note", t.note)
                }
            )
        }
        root.put("tx", txArray)

        val budObj = JSONObject()
        data.rawBudgetLimitsByGranularity[PeriodGranularity.MONTH].orEmpty().forEach { (cat, limit) ->
            if (limit > 0.0) budObj.put(cat, limit)
        }
        root.put("bud", budObj)

        val budByGranularityObj = JSONObject()
        data.rawBudgetLimitsByGranularity.forEach { (granularity, limits) ->
            val gObj = JSONObject()
            limits.forEach { (cat, limit) ->
                if (limit > 0.0) gObj.put(cat, limit)
            }
            if (gObj.length() > 0) {
                budByGranularityObj.put(granularity.name, gObj)
            }
        }
        root.put("budByGranularity", budByGranularityObj)

        val goalsArray = JSONArray()
        data.goals.forEach { g ->
            val savedArr = JSONArray()
            g.entries.forEach { e ->
                savedArr.put(
                    JSONObject().apply {
                        put("date", e.date)
                        put("amt", e.amount)
                    }
                )
            }
            goalsArray.put(
                JSONObject().apply {
                    put("id", g.goal.id)
                    put("name", g.goal.name)
                    put("target", g.goal.target)
                    if (!g.goal.dueDate.isNullOrBlank()) put("due", g.goal.dueDate)
                    put("saved", savedArr)
                }
            )
        }
        root.put("goals", goalsArray)
        return root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = try {
        val root = JSONObject(rawJson)
        val currency = CurrencyCode.fromCode(root.optString("cur", "MXN"))
        val settings = UserSettingsDoc(currency = currency.code)

        var importedCount = 0
        val now = System.currentTimeMillis()
        val budgets = mutableListOf<BudgetDoc>()
        val transactions = mutableListOf<TransactionDoc>()
        val goals = mutableListOf<GoalDoc>()
        val goalEntries = mutableListOf<GoalEntryDoc>()

        fun collectBudgetMap(budMap: JSONObject, granularity: PeriodGranularity) {
            val keys = budMap.keys()
            while (keys.hasNext()) {
                val catLabel = keys.next()
                val limit = budMap.optDouble(catLabel, 0.0)
                if (limit >= 0.0 && limit <= 1_000_000_000.0) {
                    val matchedCat = ExpenseCategory.fromLabel(catLabel)
                    budgets.add(
                        BudgetDoc(
                            id = "${granularity.name.lowercase()}_${matchedCat.docId}",
                            category = matchedCat.label,
                            granularity = granularity.name,
                            limit = limit,
                            updatedAtMillis = now,
                        )
                    )
                    importedCount++
                }
            }
        }

        val budByGranularityObj = root.optJSONObject("budByGranularity")
        if (budByGranularityObj != null) {
            PeriodGranularity.entries.forEach { granularity ->
                budByGranularityObj.optJSONObject(granularity.name)?.let {
                    collectBudgetMap(it, granularity)
                }
            }
        } else {
            root.optJSONObject("bud")?.let { collectBudgetMap(it, PeriodGranularity.MONTH) }
        }

        val txArr = root.optJSONArray("tx")
        if (txArr != null) {
            for (i in 0 until txArr.length()) {
                val item = txArr.optJSONObject(i) ?: continue
                val type = TransactionType.fromCode(item.optString("type", "g"))
                val cat = item.optString("cat", "Otros").trim().take(40)
                val amt = item.optDouble("amt", 0.0)
                val date = item.optString("date", DateUtils.todayIso())
                val note = item.optString("note", "").trim().take(160).takeIf { it.isNotEmpty() }
                if (cat.isNotEmpty() && amt > 0.0 && amt <= 1_000_000_000.0 && DateUtils.isValidIsoDate(date)) {
                    transactions.add(
                        TransactionDoc(
                            id = item.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                            type = type.code,
                            category = cat,
                            amount = amt,
                            date = date,
                            note = note,
                            createdAtMillis = now + i,
                        )
                    )
                    importedCount++
                }
            }
        }

        val goalsArr = root.optJSONArray("goals")
        if (goalsArr != null) {
            for (i in 0 until goalsArr.length()) {
                val gObj = goalsArr.optJSONObject(i) ?: continue
                val name = gObj.optString("name", "").trim().take(80)
                val target = gObj.optDouble("target", 0.0)
                val due = gObj.optString("due", "").trim().takeIf { DateUtils.isValidIsoDate(it) }
                if (name.isNotEmpty() && target > 0.0 && target <= 1_000_000_000.0) {
                    val goalId = gObj.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                    goals.add(
                        GoalDoc(
                            id = goalId,
                            name = name,
                            target = target,
                            dueDate = due,
                            createdAtMillis = now + i,
                        )
                    )
                    importedCount++

                    val savedArr = gObj.optJSONArray("saved")
                    if (savedArr != null) {
                        for (j in 0 until savedArr.length()) {
                            val entryObj = savedArr.optJSONObject(j) ?: continue
                            val eDate = entryObj.optString("date", DateUtils.todayIso())
                            val eAmt = entryObj.optDouble("amt", 0.0)
                            if (eAmt != 0.0 && eAmt >= -1_000_000_000.0 && eAmt <= 1_000_000_000.0 && DateUtils.isValidIsoDate(eDate)) {
                                goalEntries.add(
                                    GoalEntryDoc(
                                        id = UUID.randomUUID().toString(),
                                        goalId = goalId,
                                        date = eDate,
                                        amount = eAmt,
                                        createdAtMillis = now + j,
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        dao.importBackup(
            settings = settings,
            budgets = budgets,
            transactions = transactions,
            goals = goals,
            goalEntries = goalEntries,
        )
        Result.success(importedCount)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
