package com.example.data

import android.content.Context
import com.example.R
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
        check(uid == expectedUserId) { "La sesión cambió; operación cancelada." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeSettings(userId: String): Flow<UserSettingsDoc> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/settings/preferences"
        emitAll(
            userDoc(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserSettingsDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserSettingsDoc(userId = uid, currency = CurrencyCode.MXN.code)
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, OperationType.GET, path) }
        )
    }

    fun observeTransactions(userId: String): Flow<List<TransactionDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            userDoc(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransactionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, OperationType.LIST, path) }
        )
    }

    fun observeBudgets(userId: String): Flow<List<BudgetDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/budgets"
        emitAll(
            userDoc(uid).collection("budgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BudgetDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, OperationType.LIST, path) }
        )
    }

    fun observeGoals(userId: String): Flow<List<GoalDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/goals"
        emitAll(
            userDoc(uid).collection("goals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GoalDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, OperationType.LIST, path) }
        )
    }

    fun observeGoalEntries(userId: String): Flow<List<GoalEntryDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/goalEntries"
        emitAll(
            userDoc(uid).collection("goalEntries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GoalEntryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, OperationType.LIST, path) }
        )
    }

    private fun logFlowErrorAndRethrow(
        error: Throwable,
        uid: String,
        op: OperationType,
        path: String,
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    suspend fun setCurrency(userId: String, currency: CurrencyCode): Result<Unit> {
        var docPath = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid).collection("settings").document("preferences")
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "currency" to currency.code,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "currency" to currency.code,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        userId: String,
        type: TransactionType,
        category: String,
        amount: Double,
        date: String,
        note: String?,
    ): Result<Unit> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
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

            val docRef = userDoc(uid).collection("transactions").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "type" to type.code,
                "category" to cleanCategory,
                "amount" to amount,
                "date" to date,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        var docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "ID de movimiento inválido." }
            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setCategoryBudget(
        userId: String,
        category: ExpenseCategory,
        granularity: PeriodGranularity,
        limit: Double,
    ): Result<Unit> {
        val docId = "${granularity.name.lowercase()}_${category.docId}"
        var docPath = "users/$userId/budgets/$docId"
        return try {
            val uid = requireUserId(userId)
            require(limit >= 0.0 && limit <= 1_000_000_000.0) {
                "El límite debe ser mayor o igual a 0."
            }
            val docRef = userDoc(uid).collection("budgets").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "category" to category.label,
                        "granularity" to granularity.name,
                        "limit" to limit,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "category" to category.label,
                        "granularity" to granularity.name,
                        "limit" to limit,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGoal(
        userId: String,
        name: String,
        target: Double,
        dueDate: String?,
    ): Result<Unit> {
        var docPath = "users/$userId/goals"
        return try {
            val uid = requireUserId(userId)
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
            val docRef = userDoc(uid).collection("goals").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "target" to target,
                "dueDate" to cleanDue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        var docPath = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            require(goalId.isNotBlank()) { "ID de objetivo inválido." }
            val goalRef = userDoc(uid).collection("goals").document(goalId)
            docPath = goalRef.path
            val entriesSnapshot = userDoc(uid).collection("goalEntries")
                .whereEqualTo("goalId", goalId)
                .get()
                .await()
            val batch = db.batch()
            entriesSnapshot.documents.forEach { batch.delete(it.reference) }
            batch.delete(goalRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGoalEntry(
        userId: String,
        goalId: String,
        amount: Double,
        date: String,
    ): Result<Unit> {
        var docPath = "users/$userId/goalEntries"
        return try {
            val uid = requireUserId(userId)
            require(goalId.isNotBlank()) { "ID de objetivo inválido." }
            require(amount != 0.0 && amount >= -1_000_000_000.0 && amount <= 1_000_000_000.0) {
                "El monto debe ser distinto de 0."
            }
            require(DateUtils.isValidIsoDate(date)) { "Fecha inválida." }

            val docRef = userDoc(uid).collection("goalEntries").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "goalId" to goalId,
                "date" to date,
                "amount" to amount,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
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

    suspend fun importBackupJson(userId: String, rawJson: String): Result<Int> {
        val basePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val root = JSONObject(rawJson)
            val currency = CurrencyCode.fromCode(root.optString("cur", "MXN"))

            var importedCount = 0
            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            val settingsRef = userDoc(uid).collection("settings").document("preferences")
            val settingsExists = settingsRef.get().await().exists()
            operations.add { batch ->
                if (settingsExists) {
                    batch.update(
                        settingsRef,
                        mapOf("currency" to currency.code, "updatedAt" to FieldValue.serverTimestamp())
                    )
                } else {
                    batch.set(
                        settingsRef,
                        mapOf(
                            "userId" to uid,
                            "currency" to currency.code,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            suspend fun enqueueBudgetMap(budMap: JSONObject, granularity: PeriodGranularity) {
                val keys = budMap.keys()
                while (keys.hasNext()) {
                    val catLabel = keys.next()
                    val limit = budMap.optDouble(catLabel, 0.0)
                    if (limit >= 0.0 && limit <= 1_000_000_000.0) {
                        val matchedCat = ExpenseCategory.fromLabel(catLabel)
                        val budRef = userDoc(uid).collection("budgets")
                            .document("${granularity.name.lowercase()}_${matchedCat.docId}")
                        val budExists = budRef.get().await().exists()
                        operations.add { batch ->
                            if (budExists) {
                                batch.update(
                                    budRef,
                                    mapOf(
                                        "category" to matchedCat.label,
                                        "granularity" to granularity.name,
                                        "limit" to limit,
                                        "updatedAt" to FieldValue.serverTimestamp(),
                                    )
                                )
                            } else {
                                batch.set(
                                    budRef,
                                    mapOf(
                                        "userId" to uid,
                                        "category" to matchedCat.label,
                                        "granularity" to granularity.name,
                                        "limit" to limit,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp(),
                                    )
                                )
                            }
                        }
                        importedCount++
                    }
                }
            }

            val budByGranularityObj = root.optJSONObject("budByGranularity")
            if (budByGranularityObj != null) {
                PeriodGranularity.entries.forEach { granularity ->
                    budByGranularityObj.optJSONObject(granularity.name)?.let {
                        enqueueBudgetMap(it, granularity)
                    }
                }
            } else {
                root.optJSONObject("bud")?.let { enqueueBudgetMap(it, PeriodGranularity.MONTH) }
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
                        val ref = userDoc(uid).collection("transactions").document()
                        val payload = mapOf(
                            "userId" to uid,
                            "type" to type.code,
                            "category" to cat,
                            "amount" to amt,
                            "date" to date,
                            "note" to note,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                        operations.add { batch -> batch.set(ref, payload) }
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
                        val goalRef = userDoc(uid).collection("goals").document()
                        val goalPayload = mapOf(
                            "userId" to uid,
                            "name" to name,
                            "target" to target,
                            "dueDate" to due,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                        operations.add { batch -> batch.set(goalRef, goalPayload) }
                        importedCount++

                        val savedArr = gObj.optJSONArray("saved")
                        if (savedArr != null) {
                            for (j in 0 until savedArr.length()) {
                                val entryObj = savedArr.optJSONObject(j) ?: continue
                                val eDate = entryObj.optString("date", DateUtils.todayIso())
                                val eAmt = entryObj.optDouble("amt", 0.0)
                                if (eAmt != 0.0 && eAmt >= -1_000_000_000.0 && eAmt <= 1_000_000_000.0 && DateUtils.isValidIsoDate(eDate)) {
                                    val entryRef = userDoc(uid).collection("goalEntries").document()
                                    val entryPayload = mapOf(
                                        "userId" to uid,
                                        "goalId" to goalRef.id,
                                        "date" to eDate,
                                        "amount" to eAmt,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp(),
                                    )
                                    operations.add { batch -> batch.set(entryRef, entryPayload) }
                                }
                            }
                        }
                    }
                }
            }

            // Commit in chunks of <= 400 writes (keeping goals + their entries grouped when possible;
            // since Firestore batch limit is 500, chunking at 350 and keeping goal creation before entries works)
            for (chunk in operations.chunked(350)) {
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }
}
