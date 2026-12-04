package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

enum class CurrencyCode(val code: String, val label: String) {
    MXN("MXN", "MXN — Peso mexicano"),
    USD("USD", "USD — Dólar estadounidense"),
    EUR("EUR", "EUR — Euro");

    companion object {
        fun fromCode(raw: String?): CurrencyCode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: MXN
    }
}

enum class TransactionType(val code: String, val label: String) {
    EXPENSE("g", "Gasto"),
    INCOME("i", "Ingreso");

    companion object {
        fun fromCode(raw: String?): TransactionType =
            entries.firstOrNull { it.code == raw } ?: EXPENSE
    }
}

enum class ExpenseCategory(val label: String, val docId: String, val colorIndex: Int) {
    COMIDA("Comida", "comida", 0),
    TRANSPORTE("Transporte", "transporte", 1),
    CASA("Casa", "casa", 2),
    SERVICIOS("Servicios", "servicios", 3),
    SALUD("Salud", "salud", 4),
    OCIO("Ocio", "ocio", 5),
    ROPA("Ropa", "ropa", 6),
    EDUCACION("Educación", "educacion", 7),
    OTROS("Otros", "otros", 8);

    companion object {
        fun fromLabel(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: OTROS
    }
}

enum class IncomeCategory(val label: String) {
    SUELDO("Sueldo"),
    VENTAS("Ventas"),
    OTROS_INGRESOS("Otros ingresos");

    companion object {
        fun fromLabel(raw: String?): IncomeCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: OTROS_INGRESOS
    }
}

enum class PeriodGranularity(
    val label: String,
    val contextLabel: String,
    val adjective: String,
) {
    DAY("Día", "del día", "diario"),
    WEEK("Semana", "de la semana", "semanal"),
    MONTH("Mes", "del mes", "mensual");

    companion object {
        fun fromName(raw: String?): PeriodGranularity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MONTH
    }
}

data class FinancePeriod(
    val granularity: PeriodGranularity,
    val anchorIsoDate: String,
) {
    fun dateRange(): Pair<String, String> {
        val cal = DateUtils.calendarFromIso(anchorIsoDate)
        return when (granularity) {
            PeriodGranularity.DAY -> anchorIsoDate to anchorIsoDate
            PeriodGranularity.WEEK -> {
                val startCal = (cal.clone() as Calendar).apply {
                    firstDayOfWeek = Calendar.MONDAY
                    val dayOfWeek = get(Calendar.DAY_OF_WEEK)
                    val diff = (dayOfWeek - Calendar.MONDAY + 7) % 7
                    add(Calendar.DAY_OF_MONTH, -diff)
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, 6)
                }
                DateUtils.isoFromCalendar(startCal) to DateUtils.isoFromCalendar(endCal)
            }
            PeriodGranularity.MONTH -> {
                val startCal = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val endCal = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                DateUtils.isoFromCalendar(startCal) to DateUtils.isoFromCalendar(endCal)
            }
        }
    }

    fun includesDate(isoDate: String): Boolean {
        val (start, end) = dateRange()
        return isoDate in start..end
    }

    fun shift(delta: Int): FinancePeriod {
        val cal = DateUtils.calendarFromIso(anchorIsoDate)
        when (granularity) {
            PeriodGranularity.DAY -> cal.add(Calendar.DAY_OF_MONTH, delta)
            PeriodGranularity.WEEK -> cal.add(Calendar.WEEK_OF_YEAR, delta)
            PeriodGranularity.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, delta)
            }
        }
        return copy(anchorIsoDate = DateUtils.isoFromCalendar(cal))
    }

    fun formattedTitle(): String {
        val esLocale = Locale("es", "MX")
        return when (granularity) {
            PeriodGranularity.DAY -> {
                val cal = DateUtils.calendarFromIso(anchorIsoDate)
                val fmt = SimpleDateFormat("EEE d MMM yyyy", esLocale)
                val formatted = fmt.format(cal.time).replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(esLocale) else it.toString()
                }
                if (anchorIsoDate == DateUtils.todayIso()) "Hoy · $formatted" else formatted
            }
            PeriodGranularity.WEEK -> {
                val (startIso, endIso) = dateRange()
                val startCal = DateUtils.calendarFromIso(startIso)
                val endCal = DateUtils.calendarFromIso(endIso)
                val sameMonth = startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH) &&
                    startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)
                if (sameMonth) {
                    val dayFmt = SimpleDateFormat("d", esLocale)
                    val endFmt = SimpleDateFormat("d MMM yyyy", esLocale)
                    "${dayFmt.format(startCal.time)} – ${endFmt.format(endCal.time)}"
                } else {
                    val startFmt = SimpleDateFormat("d MMM", esLocale)
                    val endFmt = SimpleDateFormat("d MMM yyyy", esLocale)
                    "${startFmt.format(startCal.time)} – ${endFmt.format(endCal.time)}"
                }
            }
            PeriodGranularity.MONTH -> {
                val cal = DateUtils.calendarFromIso(anchorIsoDate)
                val fmt = SimpleDateFormat("MMMM yyyy", esLocale)
                fmt.format(cal.time).replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(esLocale) else it.toString()
                }
            }
        }
    }

    companion object {
        fun current(granularity: PeriodGranularity = PeriodGranularity.MONTH): FinancePeriod =
            FinancePeriod(granularity = granularity, anchorIsoDate = DateUtils.todayIso())
    }
}

@Keep
@IgnoreExtraProperties
data class UserSettingsDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val currency: String = CurrencyCode.MXN.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TransactionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.code,
    val category: String = ExpenseCategory.COMIDA.label,
    val amount: Double = 0.0,
    val date: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BudgetDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val granularity: String = PeriodGranularity.MONTH.name,
    val limit: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GoalDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val target: Double = 0.0,
    val dueDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GoalEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val goalId: String = "",
    val date: String = "",
    val amount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

object DateUtils {
    private val isoRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun todayIso(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Calendar.getInstance().time)
    }

    fun isValidIsoDate(date: String): Boolean = isoRegex.matches(date)

    fun calendarFromIso(isoDate: String): Calendar {
        val parts = isoDate.split("-")
        val cal = Calendar.getInstance()
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                cal.set(y, m - 1, d, 12, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
        }
        return cal
    }

    fun isoFromCalendar(cal: Calendar): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

    fun millisToIsoDate(utcMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        return fmt.format(java.util.Date(utcMillis))
    }

    fun isoDateToUtcMillis(isoDate: String): Long? {
        if (!isValidIsoDate(isoDate)) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        return try {
            fmt.parse(isoDate)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun daysBetweenIsoDates(fromIso: String, toIso: String): Long? {
        val start = isoDateToUtcMillis(fromIso) ?: return null
        val end = isoDateToUtcMillis(toIso) ?: return null
        return ceil((end - start).toDouble() / 86_400_000.0).toLong()
    }
}

fun formatCurrency(amount: Double, currencyCode: CurrencyCode): String {
    val format = NumberFormat.getCurrencyInstance(Locale("es", "MX"))
    format.currency = Currency.getInstance(currencyCode.code)
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = 2
    return format.format(amount)
}

data class CategorySpending(
    val category: ExpenseCategory,
    val spent: Double,
    val shareOfExpenses: Float,
)

data class BudgetStatus(
    val category: ExpenseCategory,
    val spent: Double,
    val limit: Double,
) {
    val progress: Float
        get() = if (limit > 0.0) (spent / limit).toFloat().coerceIn(0f, 1f) else 0f
}

data class GoalWithProgress(
    val goal: GoalDoc,
    val entries: List<GoalEntryDoc>,
    val savedAmount: Double,
) {
    val progress: Float
        get() = if (goal.target > 0.0) (savedAmount / goal.target).toFloat().coerceIn(0f, 1f) else 0f

    val percentInt: Int
        get() = kotlin.math.round(progress * 100f).toInt()

    val remainingAmount: Double
        get() = max(0.0, goal.target - savedAmount)

    fun statusDescription(
        currency: CurrencyCode,
        todayIso: String,
        granularity: PeriodGranularity = PeriodGranularity.MONTH,
    ): String {
        val remaining = remainingAmount
        if (remaining <= 0.0) return "¡Meta cumplida!"
        val base = "Faltan ${formatCurrency(remaining, currency)}"
        val due = goal.dueDate
        if (due.isNullOrBlank()) return base
        val daysLeft = DateUtils.daysBetweenIsoDates(todayIso, due) ?: return base
        if (daysLeft <= 0) return "$base · la fecha ya pasó"
        return when (granularity) {
            PeriodGranularity.DAY -> {
                val days = max(1L, daysLeft)
                val daily = formatCurrency(remaining / days, currency)
                val unit = if (days == 1L) "día" else "días"
                "$base · ahorra $daily al día ($days $unit)"
            }
            PeriodGranularity.WEEK -> {
                val weeks = max(1, ceil(daysLeft / 7.0).toInt())
                val weekly = formatCurrency(remaining / weeks, currency)
                val unit = if (weeks == 1) "semana" else "semanas"
                "$base · ahorra $weekly a la semana ($weeks $unit)"
            }
            PeriodGranularity.MONTH -> {
                val months = max(1, ceil(daysLeft / 30.44).toInt())
                val monthly = formatCurrency(remaining / months, currency)
                val unit = if (months == 1) "mes" else "meses"
                "$base · ahorra $monthly al mes ($months $unit)"
            }
        }
    }
}

data class FinanceDashboardData(
    val currency: CurrencyCode,
    val selectedPeriod: FinancePeriod,
    val allTransactions: List<TransactionDoc>,
    val periodTransactions: List<TransactionDoc>,
    val periodIncome: Double,
    val periodExpenses: Double,
    val periodBalance: Double,
    val expensesByCategory: List<CategorySpending>,
    val budgets: List<BudgetStatus>,
    val rawBudgetLimitsByGranularity: Map<PeriodGranularity, Map<String, Double>>,
    val goals: List<GoalWithProgress>,
)
