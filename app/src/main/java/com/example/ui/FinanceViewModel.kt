package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BudgetHealth
import com.example.data.BudgetNotificationHelper
import com.example.data.BudgetStatus
import com.example.data.CategorySlice
import com.example.data.CurrencyOption
import com.example.data.DailySpendPoint
import com.example.data.FinanceCategory
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.MerchantTotal
import com.example.data.MonthlyBudget
import com.example.data.MonthlyComparisonPoint
import com.example.data.OVERALL_BUDGET_KEY
import com.example.data.ReceiptScannerRepository
import com.example.data.ScanState
import com.example.data.TransactionSource
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserSettings
import com.example.data.currentMonthKey
import com.example.data.dateToParts
import com.example.data.daysInMonth
import com.example.data.evaluateBudgetStatus
import com.example.data.formatCurrency
import com.example.data.monthDisplayLabel
import com.example.data.shiftMonthKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MonthlyDashboardData(
    val selectedMonth: String,
    val currencyCode: String,
    val overallAlertsEnabled: Boolean,
    val allTransactions: List<FinanceTransaction>,
    val monthTransactions: List<FinanceTransaction>,
    val monthBudgets: List<MonthlyBudget>,
    val totalIncome: Double,
    val totalExpense: Double,
    val netBalance: Double,
    val savingsRate: Int,
    val avgDailySpend: Double,
    val largestExpense: FinanceTransaction?,
    val overallBudgetStatus: BudgetStatus?,
    val categoryBudgetStatuses: List<BudgetStatus>,
    val activeAlerts: List<BudgetStatus>,
    val dailyPoints: List<DailySpendPoint>,
    val categorySlices: List<CategorySlice>,
    val sixMonthComparison: List<MonthlyComparisonPoint>,
    val topMerchants: List<MerchantTotal>,
    val hasSettingsDoc: Boolean,
    val displayName: String
)

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val receiptScanner: ReceiptScannerRepository = ReceiptScannerRepository(),
    private val fallbackDisplayName: String = ""
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(currentMonthKey())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<FinanceCategory?>(null)
    val selectedCategoryFilter: StateFlow<FinanceCategory?> = _selectedCategoryFilter.asStateFlow()

    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val transactionsState: StateFlow<UiState<List<FinanceTransaction>>> =
        repository.observeTransactions()
            .map<List<FinanceTransaction>, UiState<List<FinanceTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: "Unable to load transactions."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )

    val budgetsState: StateFlow<UiState<List<MonthlyBudget>>> =
        repository.observeBudgets()
            .map<List<MonthlyBudget>, UiState<List<MonthlyBudget>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: "Unable to load budgets."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )

    val settingsState: StateFlow<UserSettings?> =
        repository.observeSettings()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = null
            )

    val dashboardState: StateFlow<UiState<MonthlyDashboardData>> = combine(
        transactionsState,
        budgetsState,
        settingsState,
        _selectedMonth
    ) { txUi, budgetUi, settings, monthKey ->
        when {
            txUi is UiState.Error -> UiState.Error(txUi.message)
            budgetUi is UiState.Error -> UiState.Error(budgetUi.message)
            txUi is UiState.Loading || budgetUi is UiState.Loading -> UiState.Loading
            txUi is UiState.Success && budgetUi is UiState.Success -> {
                UiState.Success(
                    buildDashboardData(
                        monthKey = monthKey,
                        allTransactions = txUi.data,
                        allBudgets = budgetUi.data,
                        settings = settings
                    )
                )
            }
            else -> UiState.Loading
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UiState.Loading
    )

    private fun buildDashboardData(
        monthKey: String,
        allTransactions: List<FinanceTransaction>,
        allBudgets: List<MonthlyBudget>,
        settings: UserSettings?
    ): MonthlyDashboardData {
        val monthTxs = allTransactions.filter { it.monthKey == monthKey }
        val monthBudgets = allBudgets.filter { it.monthKey == monthKey }
        val expenses = monthTxs.filter { it.parsedType == TransactionType.EXPENSE }
        val incomes = monthTxs.filter { it.parsedType == TransactionType.INCOME }

        val totalExpense = expenses.sumOf { it.amount }
        val totalIncome = incomes.sumOf { it.amount }
        val netBalance = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0.0) {
            ((netBalance / totalIncome) * 100.0).toInt().coerceIn(-999, 100)
        } else 0

        val totalDays = daysInMonth(monthKey)
        val activeDayCount = if (monthKey == currentMonthKey()) {
            dateToParts(System.currentTimeMillis()).second.coerceAtLeast(1)
        } else totalDays
        val avgDailySpend = if (activeDayCount > 0) totalExpense / activeDayCount else 0.0
        val largestExpense = expenses.maxByOrNull { it.amount }

        val spentByCategory = expenses.groupBy { it.parsedCategory }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val overallBudget = monthBudgets.firstOrNull { it.category == OVERALL_BUDGET_KEY }
        val overallStatus = overallBudget?.let { evaluateBudgetStatus(it, totalExpense) }

        val categoryStatuses = monthBudgets
            .filter { it.category != OVERALL_BUDGET_KEY }
            .map { budget ->
                val cat = FinanceCategory.fromRaw(budget.category)
                evaluateBudgetStatus(budget, spentByCategory[cat] ?: 0.0)
            }
            .sortedByDescending { it.percentUsed }

        val alerts = buildList {
            if (overallStatus != null && overallStatus.budget.alertsEnabled && overallStatus.health != BudgetHealth.ON_TRACK) {
                add(overallStatus)
            }
            categoryStatuses.filter { it.budget.alertsEnabled && it.health != BudgetHealth.ON_TRACK }
                .forEach { add(it) }
        }

        // Daily series across selected month
        val expenseByDay = expenses.groupBy { it.dayOfMonth }.mapValues { (_, l) -> l.sumOf { it.amount } }
        val incomeByDay = incomes.groupBy { it.dayOfMonth }.mapValues { (_, l) -> l.sumOf { it.amount } }
        val dailyPoints = (1..totalDays).map { day ->
            DailySpendPoint(
                day = day,
                expense = expenseByDay[day] ?: 0.0,
                income = incomeByDay[day] ?: 0.0
            )
        }

        // Category donut breakdown
        val slices = spentByCategory.entries
            .sortedByDescending { it.value }
            .map { (cat, sum) ->
                CategorySlice(
                    category = cat,
                    amount = sum,
                    percentage = if (totalExpense > 0) (sum / totalExpense).toFloat() else 0f
                )
            }

        // 6-month comparison ending on selectedMonth
        val sixMonths = (-5..0).map { offset ->
            val key = shiftMonthKey(monthKey, offset)
            val txs = allTransactions.filter { it.monthKey == key }
            MonthlyComparisonPoint(
                monthKey = key,
                shortLabel = monthDisplayLabel(key, "MMM"),
                income = txs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                expense = txs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }

        // Top merchants
        val topMerchants = expenses
            .groupBy { it.title.trim() }
            .map { (merchant, list) ->
                MerchantTotal(
                    merchant = merchant,
                    category = list.first().parsedCategory,
                    total = list.sumOf { it.amount },
                    count = list.size
                )
            }
            .sortedByDescending { it.total }
            .take(5)

        return MonthlyDashboardData(
            selectedMonth = monthKey,
            currencyCode = settings?.currencyCode ?: CurrencyOption.USD.code,
            overallAlertsEnabled = settings?.overallAlertsEnabled ?: true,
            allTransactions = allTransactions,
            monthTransactions = monthTxs,
            monthBudgets = monthBudgets,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance,
            savingsRate = savingsRate,
            avgDailySpend = avgDailySpend,
            largestExpense = largestExpense,
            overallBudgetStatus = overallStatus,
            categoryBudgetStatuses = categoryStatuses,
            activeAlerts = alerts,
            dailyPoints = dailyPoints,
            categorySlices = slices,
            sixMonthComparison = sixMonths,
            topMerchants = topMerchants,
            hasSettingsDoc = settings != null,
            displayName = settings?.displayName?.ifBlank { fallbackDisplayName } ?: fallbackDisplayName
        )
    }

    fun selectMonth(monthKey: String) {
        _selectedMonth.value = monthKey
    }

    fun shiftMonth(offset: Int) {
        _selectedMonth.value = shiftMonthKey(_selectedMonth.value, offset)
    }

    fun toggleCategoryFilter(category: FinanceCategory?) {
        _selectedCategoryFilter.value = if (_selectedCategoryFilter.value == category) null else category
    }

    fun scanReceipt(context: Context, imageUri: Uri) {
        viewModelScope.launch {
            _scanState.value = ScanState.Scanning
            val result = receiptScanner.scanReceipt(context.applicationContext, imageUri)
            _scanState.value = result.fold(
                onSuccess = { ScanState.Ready(it) },
                onFailure = { ScanState.Error(it.message ?: "Receipt scanning failed.") }
            )
        }
    }

    fun clearScanState() {
        _scanState.value = ScanState.Idle
    }

    fun saveTransaction(
        context: Context,
        editingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: FinanceCategory,
        dateMillis: Long,
        notes: String,
        source: TransactionSource,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val currentDash = (dashboardState.value as? UiState.Success)?.data
        val (targetMonthKey, _) = dateToParts(dateMillis)
        val previousMonthTxs = currentDash?.allTransactions.orEmpty().filter { it.monthKey == targetMonthKey }
        val previousMonthBudgets = currentDash?.monthBudgets.orEmpty().ifEmpty {
            (budgetsState.value as? UiState.Success)?.data.orEmpty().filter { it.monthKey == targetMonthKey }
        }
        val oldTx = editingId?.let { id -> previousMonthTxs.firstOrNull { it.id == id } }
        val currencyCode = currentDash?.currencyCode ?: CurrencyOption.USD.code
        val globalAlertsOn = currentDash?.overallAlertsEnabled ?: true

        viewModelScope.launch {
            _isSaving.value = true
            val result = if (editingId.isNullOrBlank()) {
                repository.addTransaction(title, amount, type, category, dateMillis, notes, source)
                    .map { Unit }
            } else {
                repository.updateTransaction(editingId, title, amount, type, category, dateMillis, notes, source)
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    val savedMsg = if (editingId.isNullOrBlank()) "Entry logged" else "Entry updated"
                    _snackbarEvents.emit(savedMsg)
                    if (type == TransactionType.EXPENSE && globalAlertsOn) {
                        checkAndTriggerBudgetAlerts(
                            context = context.applicationContext,
                            monthKey = targetMonthKey,
                            category = category,
                            newAmount = amount,
                            oldAmount = if (oldTx?.parsedType == TransactionType.EXPENSE) oldTx.amount else 0.0,
                            oldCategory = oldTx?.parsedCategory,
                            monthTransactions = previousMonthTxs,
                            monthBudgets = previousMonthBudgets,
                            currencyCode = currencyCode
                        )
                    }
                    onComplete(true)
                },
                onFailure = { error ->
                    _snackbarEvents.emit(error.message ?: "Could not save transaction.")
                    onComplete(false)
                }
            )
        }
    }

    private suspend fun checkAndTriggerBudgetAlerts(
        context: Context,
        monthKey: String,
        category: FinanceCategory,
        newAmount: Double,
        oldAmount: Double,
        oldCategory: FinanceCategory?,
        monthTransactions: List<FinanceTransaction>,
        monthBudgets: List<MonthlyBudget>,
        currencyCode: String
    ) {
        val currentTotalExpense = monthTransactions
            .filter { it.parsedType == TransactionType.EXPENSE }
            .sumOf { it.amount }
        val updatedTotalExpense = (currentTotalExpense - oldAmount + newAmount).coerceAtLeast(0.0)

        // Overall monthly target check
        val overallBudget = monthBudgets.firstOrNull { it.category == OVERALL_BUDGET_KEY }
        if (overallBudget != null && overallBudget.alertsEnabled) {
            val prevStatus = evaluateBudgetStatus(overallBudget, currentTotalExpense)
            val newStatus = evaluateBudgetStatus(overallBudget, updatedTotalExpense)
            if (newStatus.health == BudgetHealth.EXCEEDED && prevStatus.health != BudgetHealth.EXCEEDED) {
                val overBy = updatedTotalExpense - overallBudget.limitAmount
                val title = "Monthly budget exceeded"
                val body = "You're ${formatCurrency(overBy, currencyCode)} over your ${
                    formatCurrency(overallBudget.limitAmount, currencyCode)
                } target for ${monthDisplayLabel(monthKey)}."
                BudgetNotificationHelper.postBudgetAlert(context, title, body, 1001)
                _snackbarEvents.emit("Alert: $body")
            } else if (newStatus.health == BudgetHealth.NEAR_LIMIT && prevStatus.health == BudgetHealth.ON_TRACK) {
                val title = "Approaching monthly target"
                val body = "You've reached ${newStatus.percentUsed}% of your ${monthDisplayLabel(monthKey)} spending limit."
                BudgetNotificationHelper.postBudgetAlert(context, title, body, 1002)
                _snackbarEvents.emit(body)
            }
        }

        // Category target check
        val catBudget = monthBudgets.firstOrNull { it.category == category.id }
        if (catBudget != null && catBudget.alertsEnabled) {
            val currentCatSpend = monthTransactions
                .filter { it.parsedType == TransactionType.EXPENSE && it.parsedCategory == category }
                .sumOf { it.amount }
            val deduction = if (oldCategory == category) oldAmount else 0.0
            val updatedCatSpend = (currentCatSpend - deduction + newAmount).coerceAtLeast(0.0)
            val prevStatus = evaluateBudgetStatus(catBudget, currentCatSpend)
            val newStatus = evaluateBudgetStatus(catBudget, updatedCatSpend)
            if (newStatus.health == BudgetHealth.EXCEEDED && prevStatus.health != BudgetHealth.EXCEEDED) {
                val overBy = updatedCatSpend - catBudget.limitAmount
                val title = "${category.displayName} budget exceeded"
                val body = "${category.displayName} spending is ${formatCurrency(overBy, currencyCode)} over your ${
                    formatCurrency(catBudget.limitAmount, currencyCode)
                } monthly limit."
                BudgetNotificationHelper.postBudgetAlert(context, title, body, 2000 + category.ordinal)
                _snackbarEvents.emit("Alert: $body")
            } else if (newStatus.health == BudgetHealth.NEAR_LIMIT && prevStatus.health == BudgetHealth.ON_TRACK) {
                val title = "${category.displayName} near limit"
                val body = "${category.displayName} hit ${newStatus.percentUsed}% of your monthly limit."
                BudgetNotificationHelper.postBudgetAlert(context, title, body, 2000 + category.ordinal)
                _snackbarEvents.emit(body)
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId).fold(
                onSuccess = { _snackbarEvents.emit("Entry removed") },
                onFailure = { _snackbarEvents.emit(it.message ?: "Failed to delete entry.") }
            )
        }
    }

    fun saveBudget(
        monthKey: String,
        category: String,
        limitAmount: Double,
        alertPercent: Int,
        alertsEnabled: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val existingBudgets = (budgetsState.value as? UiState.Success)?.data.orEmpty()
        val exists = existingBudgets.any { it.monthKey == monthKey && it.category == category }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.upsertBudget(monthKey, category, limitAmount, alertPercent, alertsEnabled, exists)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    val label = if (category == OVERALL_BUDGET_KEY) "Monthly target" else "$category target"
                    _snackbarEvents.emit("$label saved")
                    onComplete(true)
                },
                onFailure = {
                    _snackbarEvents.emit(it.message ?: "Failed to save budget.")
                    onComplete(false)
                }
            )
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            repository.deleteBudget(budgetId).fold(
                onSuccess = { _snackbarEvents.emit("Budget target removed") },
                onFailure = { _snackbarEvents.emit(it.message ?: "Failed to remove budget.") }
            )
        }
    }

    fun saveSettings(
        displayName: String,
        currencyOption: CurrencyOption,
        overallAlertsEnabled: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val exists = settingsState.value != null
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.upsertSettings(displayName, currencyOption, overallAlertsEnabled, exists)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.emit("Preferences saved")
                    onComplete(true)
                },
                onFailure = {
                    _snackbarEvents.emit(it.message ?: "Failed to save settings.")
                    onComplete(false)
                }
            )
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _snackbarEvents.emit(message) }
    }
}
