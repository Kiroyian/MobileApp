package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ChartDining
import com.example.ui.theme.ChartEntertainment
import com.example.ui.theme.ChartFreelance
import com.example.ui.theme.ChartGroceries
import com.example.ui.theme.ChartHealth
import com.example.ui.theme.ChartHousing
import com.example.ui.theme.ChartOther
import com.example.ui.theme.ChartSalary
import com.example.ui.theme.ChartShopping
import com.example.ui.theme.ChartSubscriptions
import com.example.ui.theme.ChartTransport
import com.example.ui.theme.ChartTravel
import com.example.ui.theme.ChartUtilities
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class TransactionSource(val label: String) {
    MANUAL("Manual entry"),
    RECEIPT_SCAN("Scanned receipt");

    companion object {
        fun fromRaw(raw: String?): TransactionSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class FinanceCategory(
    val id: String,
    val displayName: String,
    val color: Color,
    val defaultType: TransactionType
) {
    GROCERIES("Groceries", "Groceries", ChartGroceries, TransactionType.EXPENSE),
    DINING("Dining", "Dining", ChartDining, TransactionType.EXPENSE),
    TRANSPORT("Transport", "Transport", ChartTransport, TransactionType.EXPENSE),
    HOUSING("Housing", "Housing", ChartHousing, TransactionType.EXPENSE),
    UTILITIES("Utilities", "Utilities", ChartUtilities, TransactionType.EXPENSE),
    SHOPPING("Shopping", "Shopping", ChartShopping, TransactionType.EXPENSE),
    HEALTH("Health", "Health", ChartHealth, TransactionType.EXPENSE),
    ENTERTAINMENT("Entertainment", "Entertainment", ChartEntertainment, TransactionType.EXPENSE),
    TRAVEL("Travel", "Travel", ChartTravel, TransactionType.EXPENSE),
    SUBSCRIPTIONS("Subscriptions", "Subscriptions", ChartSubscriptions, TransactionType.EXPENSE),
    SALARY("Salary", "Salary", ChartSalary, TransactionType.INCOME),
    FREELANCE("Freelance", "Freelance", ChartFreelance, TransactionType.INCOME),
    OTHER("Other", "Other", ChartOther, TransactionType.EXPENSE);

    companion object {
        val expenseCategories: List<FinanceCategory>
            get() = entries.filter { it.defaultType == TransactionType.EXPENSE || it == OTHER }

        val incomeCategories: List<FinanceCategory>
            get() = listOf(SALARY, FREELANCE, OTHER)

        fun fromRaw(raw: String?): FinanceCategory =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: OTHER
    }
}

enum class CurrencyOption(val code: String, val label: String) {
    USD("USD", "US Dollar ($)"),
    EUR("EUR", "Euro (€)"),
    GBP("GBP", "British Pound (£)"),
    CAD("CAD", "Canadian Dollar (CA$)"),
    AUD("AUD", "Australian Dollar (A$)"),
    JPY("JPY", "Japanese Yen (¥)"),
    KES("KES", "Kenyan Shilling (KSh)"),
    INR("INR", "Indian Rupee (₹)");

    companion object {
        fun fromCode(code: String?): CurrencyOption =
            entries.firstOrNull { it.code == code } ?: USD
    }
}

const val OVERALL_BUDGET_KEY = "OVERALL"

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = TransactionType.EXPENSE.name,
    val category: String = FinanceCategory.OTHER.id,
    val monthKey: String = currentMonthKey(),
    val dayOfMonth: Int = 1,
    val dateMillis: Long = 0L,
    val notes: String = "",
    val source: String = TransactionSource.MANUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: TransactionType get() = TransactionType.fromRaw(type)
    val parsedCategory: FinanceCategory get() = FinanceCategory.fromRaw(category)
    val parsedSource: TransactionSource get() = TransactionSource.fromRaw(source)
}

@Keep
@IgnoreExtraProperties
data class MonthlyBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = currentMonthKey(),
    val category: String = OVERALL_BUDGET_KEY,
    val limitAmount: Double = 0.0,
    val alertPercent: Int = 80,
    val alertsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val currencyCode: String = CurrencyOption.USD.code,
    val overallAlertsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ScannedReceipt(
    val merchant: String,
    val amount: Double,
    val dateMillis: Long,
    val monthKey: String,
    val dayOfMonth: Int,
    val category: FinanceCategory,
    val notes: String,
    val confidence: String,
    val type: TransactionType
)

enum class BudgetHealth {
    ON_TRACK,
    NEAR_LIMIT,
    EXCEEDED
}

data class BudgetStatus(
    val budget: MonthlyBudget,
    val spent: Double,
    val progress: Float,
    val remaining: Double,
    val percentUsed: Int,
    val health: BudgetHealth
)

data class CategorySlice(
    val category: FinanceCategory,
    val amount: Double,
    val percentage: Float
)

data class DailySpendPoint(
    val day: Int,
    val expense: Double,
    val income: Double
)

data class MonthlyComparisonPoint(
    val monthKey: String,
    val shortLabel: String,
    val income: Double,
    val expense: Double
)

data class MerchantTotal(
    val merchant: String,
    val category: FinanceCategory,
    val total: Double,
    val count: Int
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ScanState {
    data object Idle : ScanState
    data object Scanning : ScanState
    data class Ready(val receipt: ScannedReceipt) : ScanState
    data class Error(val message: String) : ScanState
}

fun currentMonthKey(millis: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    return sdf.format(Date(millis))
}

fun shiftMonthKey(monthKey: String, offsetMonths: Int): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    val date = sdf.parse(monthKey) ?: Date()
    val cal = Calendar.getInstance().apply {
        time = date
        add(Calendar.MONTH, offsetMonths)
    }
    return sdf.format(cal.time)
}

fun monthDisplayLabel(monthKey: String, pattern: String = "MMMM yyyy"): String {
    val inFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    val outFmt = SimpleDateFormat(pattern, Locale.getDefault())
    val date = inFmt.parse(monthKey) ?: return monthKey
    return outFmt.format(date)
}

fun daysInMonth(monthKey: String): Int {
    val inFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    val date = inFmt.parse(monthKey) ?: Date()
    val cal = Calendar.getInstance().apply { time = date }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun formatShortDate(millis: Long): String {
    val sdf = SimpleDateFormat("MMM d", Locale.getDefault())
    return sdf.format(Date(millis))
}

fun formatDateFull(millis: Long): String {
    val sdf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return sdf.format(Date(millis))
}

fun dateToParts(millis: Long): Pair<String, Int> {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val monthKey = String.format(Locale.US, "%04d-%02d", year, month)
    return monthKey to day
}

fun formatCurrency(amount: Double, currencyCode: String, compact: Boolean = false): String {
    return try {
        val formatter = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
            currency = Currency.getInstance(currencyCode)
            if (compact && kotlin.math.abs(amount) >= 1000.0) {
                maximumFractionDigits = 0
                minimumFractionDigits = 0
            } else if (currencyCode == "JPY") {
                maximumFractionDigits = 0
                minimumFractionDigits = 0
            } else {
                maximumFractionDigits = 2
                minimumFractionDigits = 2
            }
        }
        if (compact && kotlin.math.abs(amount) >= 10000.0) {
            val symbol = Currency.getInstance(currencyCode).symbol
            String.format(Locale.getDefault(), "%s%.1fk", symbol, amount / 1000.0)
        } else {
            formatter.format(amount)
        }
    } catch (_: Exception) {
        String.format(Locale.getDefault(), "%s %.2f", currencyCode, amount)
    }
}

fun buildBudgetDocumentId(monthKey: String, category: String): String {
    val safeCat = category.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return "${monthKey}__${safeCat}"
}

fun evaluateBudgetStatus(budget: MonthlyBudget, spent: Double): BudgetStatus {
    val limit = budget.limitAmount.coerceAtLeast(0.01)
    val ratio = (spent / limit).toFloat()
    val percentUsed = ((spent / limit) * 100.0).toInt()
    val remaining = budget.limitAmount - spent
    val health = when {
        spent > budget.limitAmount -> BudgetHealth.EXCEEDED
        percentUsed >= budget.alertPercent -> BudgetHealth.NEAR_LIMIT
        else -> BudgetHealth.ON_TRACK
    }
    return BudgetStatus(
        budget = budget,
        spent = spent,
        progress = ratio.coerceIn(0f, 1f),
        remaining = remaining,
        percentUsed = percentUsed,
        health = health
    )
}
