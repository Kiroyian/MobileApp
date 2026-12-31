package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetHealth
import com.example.data.BudgetNotificationHelper
import com.example.data.BudgetStatus
import com.example.data.FinanceCategory
import com.example.data.MonthlyBudget
import com.example.data.OVERALL_BUDGET_KEY
import com.example.data.formatCurrency
import com.example.data.monthDisplayLabel
import com.example.ui.MonthlyDashboardData
import com.example.ui.components.BudgetStatusBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.icon
import com.example.ui.theme.MoneyLargeStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.WarningAmber
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    data: MonthlyDashboardData,
    isSaving: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveBudget: (
        monthKey: String,
        category: String,
        limitAmount: Double,
        alertPercent: Int,
        alertsEnabled: Boolean
    ) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onNotifyPermissionChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(BudgetNotificationHelper.hasNotificationPermission(context))
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        onNotifyPermissionChanged(granted)
    }

    var editingTarget by remember { mutableStateOf<BudgetEditorRequest?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                MonthSelectorBar(
                    monthKey = data.selectedMonth,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Notification Permission Status Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (hasNotifPermission) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    if (hasNotifPermission) MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                    else WarningAmber.copy(alpha = 0.2f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasNotifPermission) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = if (hasNotifPermission) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasNotifPermission) "Overspend notifications active" else "Enable overspend alerts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (hasNotifPermission) {
                                    "You'll be notified when spending reaches your alert threshold."
                                } else {
                                    "Allow notifications so ClearSpend can alert you if a limit is exceeded."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("enable_notifications_button")
                            ) {
                                Text("Allow")
                            }
                        }
                    }
                }
            }

            // Overall Monthly Target Card
            item {
                val overall = data.overallBudgetStatus
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            editingTarget = BudgetEditorRequest(
                                existing = overall?.budget,
                                categoryKey = OVERALL_BUDGET_KEY
                            )
                        }
                        .testTag("overall_budget_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Overall monthly target",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = monthDisplayLabel(data.selectedMonth),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (overall != null) {
                                BudgetStatusBadge(overall.health, overall.percentUsed)
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        if (overall == null) {
                            Text(
                                text = "Set your total monthly spending limit to track overall pace and receive alerts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    editingTarget = BudgetEditorRequest(
                                        existing = null,
                                        categoryKey = OVERALL_BUDGET_KEY
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("set_overall_budget_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Set monthly target")
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = formatCurrency(overall.spent, data.currencyCode),
                                    style = MoneyLargeStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "of ${formatCurrency(overall.budget.limitAmount, data.currencyCode)}",
                                    style = MoneyMediumStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            val barColor = when (overall.health) {
                                BudgetHealth.EXCEEDED -> MaterialTheme.colorScheme.error
                                BudgetHealth.NEAR_LIMIT -> WarningAmber
                                BudgetHealth.ON_TRACK -> MaterialTheme.colorScheme.secondary
                            }
                            LinearProgressIndicator(
                                progress = { overall.progress },
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (overall.remaining >= 0) {
                                        "${formatCurrency(overall.remaining, data.currencyCode)} remaining"
                                    } else {
                                        "${formatCurrency(-overall.remaining, data.currencyCode)} over budget"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = barColor
                                )
                                Text(
                                    text = "Alert at ${overall.budget.alertPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Per-Category Targets
            item {
                SectionHeader(
                    title = "Category targets",
                    trailingText = "+ Add target",
                    onTrailingClick = {
                        editingTarget = BudgetEditorRequest(existing = null, categoryKey = null)
                    }
                )
            }

            if (data.categoryBudgetStatuses.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.TrackChanges,
                        title = stringResource(R.string.empty_budgets_title),
                        subtitle = stringResource(R.string.empty_budgets_hint),
                        action = {
                            OutlinedButton(
                                onClick = {
                                    editingTarget = BudgetEditorRequest(existing = null, categoryKey = null)
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add category limit")
                            }
                        }
                    )
                }
            } else {
                items(
                    items = data.categoryBudgetStatuses,
                    key = { it.budget.id }
                ) { status ->
                    CategoryBudgetCard(
                        status = status,
                        currencyCode = data.currencyCode,
                        onClick = {
                            editingTarget = BudgetEditorRequest(
                                existing = status.budget,
                                categoryKey = status.budget.category
                            )
                        }
                    )
                }
            }
        }
    }

    editingTarget?.let { req ->
        BudgetEditorSheet(
            monthKey = data.selectedMonth,
            currencyCode = data.currencyCode,
            initialBudget = req.existing,
            fixedCategoryKey = req.categoryKey,
            existingCategories = data.categoryBudgetStatuses.map { it.budget.category }.toSet(),
            isSaving = isSaving,
            onSave = { categoryKey, limit, threshold, alertsOn ->
                onSaveBudget(data.selectedMonth, categoryKey, limit, threshold, alertsOn)
                editingTarget = null
            },
            onDelete = { id ->
                onDeleteBudget(id)
                editingTarget = null
            },
            onDismiss = { editingTarget = null }
        )
    }
}

private data class BudgetEditorRequest(
    val existing: MonthlyBudget?,
    val categoryKey: String?
)

@Composable
private fun CategoryBudgetCard(
    status: BudgetStatus,
    currencyCode: String,
    onClick: () -> Unit
) {
    val category = FinanceCategory.fromRaw(status.budget.category)
    val barColor = when (status.health) {
        BudgetHealth.EXCEEDED -> MaterialTheme.colorScheme.error
        BudgetHealth.NEAR_LIMIT -> WarningAmber
        BudgetHealth.ON_TRACK -> category.color
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("budget_card_${category.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(category.color.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = category.icon(),
                        contentDescription = null,
                        tint = category.color,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.displayName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${formatCurrency(status.spent, currencyCode)} of ${
                            formatCurrency(status.budget.limitAmount, currencyCode)
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BudgetStatusBadge(status.health, status.percentUsed)
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { status.progress },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (status.remaining >= 0) {
                        "${formatCurrency(status.remaining, currencyCode)} left"
                    } else {
                        "Exceeded by ${formatCurrency(-status.remaining, currencyCode)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = barColor
                )
                Text(
                    text = if (status.budget.alertsEnabled) "Alert @ ${status.budget.alertPercent}%" else "Alerts paused",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetEditorSheet(
    monthKey: String,
    currencyCode: String,
    initialBudget: MonthlyBudget?,
    fixedCategoryKey: String?,
    existingCategories: Set<String>,
    isSaving: Boolean,
    onSave: (categoryKey: String, limit: Double, threshold: Int, alertsOn: Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableCategories = FinanceCategory.expenseCategories.filter {
        it.id == fixedCategoryKey || it.id !in existingCategories
    }.ifEmpty { FinanceCategory.expenseCategories }

    var selectedCategoryKey by remember {
        mutableStateOf(
            fixedCategoryKey ?: initialBudget?.category ?: availableCategories.first().id
        )
    }
    var limitText by remember {
        mutableStateOf(
            initialBudget?.let { String.format(Locale.US, "%.0f", it.limitAmount) } ?: ""
        )
    }
    var alertPercent by remember {
        mutableFloatStateOf((initialBudget?.alertPercent ?: 80).toFloat())
    }
    var alertsEnabled by remember {
        mutableStateOf(initialBudget?.alertsEnabled ?: true)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedCategoryKey == OVERALL_BUDGET_KEY) {
                        "Monthly spend target"
                    } else {
                        "Category budget target"
                    },
                    style = MaterialTheme.typography.headlineMedium
                )
                if (initialBudget != null) {
                    IconButton(onClick = { onDelete(initialBudget.id) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Text(
                text = monthDisplayLabel(monthKey),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (fixedCategoryKey == null && initialBudget == null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryKey == cat.id,
                            onClick = { selectedCategoryKey = cat.id },
                            label = { Text(cat.displayName) },
                            leadingIcon = {
                                Icon(cat.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = limitText,
                onValueChange = { raw ->
                    if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        limitText = raw
                        errorMsg = null
                    }
                },
                label = { Text("Target limit ($currencyCode)") },
                placeholder = { Text("e.g., 2500") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input")
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Alert notifications",
                    style = MaterialTheme.typography.titleMedium
                )
                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = { alertsEnabled = it }
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Warn threshold",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${alertPercent.roundToInt()}%",
                    style = MoneyMediumStyle,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Slider(
                value = alertPercent,
                onValueChange = { alertPercent = it },
                valueRange = 50f..100f,
                steps = 9,
                enabled = alertsEnabled
            )

            errorMsg?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(6.dp))
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    val limit = limitText.toDoubleOrNull()
                    if (limit == null || limit <= 0.0) {
                        errorMsg = "Enter a valid monthly target greater than 0."
                    } else {
                        onSave(selectedCategoryKey, limit, alertPercent.roundToInt(), alertsEnabled)
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_budget_button")
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
