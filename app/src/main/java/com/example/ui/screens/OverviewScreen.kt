package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetHealth
import com.example.data.FinanceTransaction
import com.example.data.daysInMonth
import com.example.data.formatCurrency
import com.example.data.monthDisplayLabel
import com.example.ui.MonthlyDashboardData
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.BudgetStatusBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InteractiveDailySpendChart
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionRow
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestMid
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneyMediumStyle

@Composable
fun OverviewScreen(
    data: MonthlyDashboardData,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onScanReceiptClick: () -> Unit,
    onAddManualClick: () -> Unit,
    onExportClick: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenActivity: () -> Unit,
    onTransactionClick: (FinanceTransaction) -> Unit
) {
    val dailyTarget = data.overallBudgetStatus?.let {
        it.budget.limitAmount / daysInMonth(data.selectedMonth).coerceAtLeast(1)
    }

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

            // Editorial Emerald Summary Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = ForestDeep,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ForestDeep, ForestMid, Color(0xFF0A2621))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Net cash flow · ${monthDisplayLabel(data.selectedMonth, "MMM")}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                data.overallBudgetStatus?.let { overall ->
                                    BudgetStatusBadge(overall.health, overall.percentUsed)
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            val prefix = if (data.netBalance < 0) "−" else ""
                            Text(
                                text = "$prefix${formatCurrency(kotlin.math.abs(data.netBalance), data.currencyCode)}",
                                style = MoneyHeroStyle,
                                color = Color.White
                            )

                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HeroStatPill(
                                    icon = Icons.Rounded.ArrowDownward,
                                    iconTint = EmeraldMint,
                                    label = "Income",
                                    amount = formatCurrency(data.totalIncome, data.currencyCode, compact = true),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStatPill(
                                    icon = Icons.Rounded.ArrowUpward,
                                    iconTint = Color(0xFFFCA5A5),
                                    label = "Spending",
                                    amount = formatCurrency(data.totalExpense, data.currencyCode, compact = true),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (data.overallBudgetStatus != null) {
                                val st = data.overallBudgetStatus
                                Spacer(Modifier.height(16.dp))
                                val barColor = when (st.health) {
                                    BudgetHealth.EXCEEDED -> Color(0xFFF87171)
                                    BudgetHealth.NEAR_LIMIT -> Color(0xFFFBBF24)
                                    BudgetHealth.ON_TRACK -> EmeraldMint
                                }
                                LinearProgressIndicator(
                                    progress = { st.progress },
                                    color = barColor,
                                    trackColor = Color.White.copy(alpha = 0.16f),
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
                                        text = if (st.remaining >= 0) {
                                            "${formatCurrency(st.remaining, data.currencyCode, compact = true)} left"
                                        } else {
                                            "${formatCurrency(-st.remaining, data.currencyCode, compact = true)} over limit"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = "Target ${formatCurrency(st.budget.limitAmount, data.currencyCode, compact = true)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.68f)
                                    )
                                }
                            } else {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "No monthly target set yet · Tap Budgets to enable alerts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldMint.copy(alpha = 0.9f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenBudgets)
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Active Overspend / Near-limit Alerts
            if (data.activeAlerts.isNotEmpty()) {
                item {
                    AlertBannerCard(
                        alerts = data.activeAlerts,
                        currencyCode = data.currencyCode,
                        onClick = onOpenBudgets
                    )
                }
            }

            // Quick Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.DocumentScanner,
                        label = "Scan receipt",
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onScanReceiptClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_scan_receipt")
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Add,
                        label = "Log entry",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onAddManualClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_entry")
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.FileDownload,
                        label = "Export",
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onExportClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_export")
                    )
                }
            }

            // Interactive Daily Spend Trend Chart Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        InteractiveDailySpendChart(
                            points = data.dailyPoints,
                            currencyCode = data.currencyCode,
                            dailyTarget = dailyTarget
                        )
                    }
                }
            }

            // Recent Transactions Section
            item {
                SectionHeader(
                    title = "Recent activity",
                    trailingText = if (data.monthTransactions.size > 5) "See all" else null,
                    onTrailingClick = onOpenActivity
                )
            }

            if (data.monthTransactions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ReceiptLong,
                        title = stringResource(R.string.empty_transactions_title),
                        subtitle = stringResource(R.string.empty_transactions_hint),
                        action = {
                            Button(
                                onClick = onScanReceiptClick,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan a receipt")
                            }
                        }
                    )
                }
            } else {
                items(
                    items = data.monthTransactions.take(6),
                    key = { it.id }
                ) { tx ->
                    TransactionRow(
                        transaction = tx,
                        currencyCode = data.currencyCode,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    amount: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(iconTint.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.68f)
                )
                Text(
                    text = amount,
                    style = MoneyMediumStyle,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
