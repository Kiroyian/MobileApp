package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceCategory
import com.example.data.FinanceTransaction
import com.example.data.TransactionType
import com.example.data.formatCurrency
import com.example.data.monthDisplayLabel
import com.example.ui.MonthlyDashboardData
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionRow
import com.example.ui.theme.MoneyMediumStyle

private enum class TypeFilter(val label: String) {
    ALL("All"),
    EXPENSE("Expenses"),
    INCOME("Income")
}

@Composable
fun ActivityScreen(
    data: MonthlyDashboardData,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportCsvShare: () -> Unit,
    onSaveCsvToDevice: () -> Unit,
    onTransactionClick: (FinanceTransaction) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var categoryFilter by remember { mutableStateOf<FinanceCategory?>(null) }

    val filtered = remember(data.monthTransactions, searchQuery, typeFilter, categoryFilter) {
        val q = searchQuery.trim().lowercase()
        data.monthTransactions.filter { tx ->
            val matchesType = when (typeFilter) {
                TypeFilter.ALL -> true
                TypeFilter.EXPENSE -> tx.parsedType == TransactionType.EXPENSE
                TypeFilter.INCOME -> tx.parsedType == TransactionType.INCOME
            }
            val matchesCategory = categoryFilter == null || tx.parsedCategory == categoryFilter
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q)
            matchesType && matchesCategory && matchesQuery
        }
    }

    val filteredTotal = remember(filtered) {
        filtered.sumOf { tx ->
            if (tx.parsedType == TransactionType.INCOME) tx.amount else -tx.amount
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MonthSelectorBar(
                    monthKey = data.selectedMonth,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search merchant, category, or notes") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activity_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TypeFilter.entries.forEach { tf ->
                        FilterChip(
                            selected = typeFilter == tf,
                            onClick = { typeFilter = tf },
                            label = { Text(tf.label) }
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    val activeCats = data.monthTransactions
                        .map { it.parsedCategory }
                        .distinct()
                        .sortedBy { it.displayName }
                    activeCats.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = {
                                categoryFilter = if (categoryFilter == cat) null else cat
                            },
                            label = { Text(cat.displayName) }
                        )
                    }
                }
            }

            // Summary & Export Row
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${filtered.size} ${if (filtered.size == 1) "entry" else "entries"} · ${monthDisplayLabel(data.selectedMonth, "MMM yyyy")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val netSign = if (filteredTotal < 0) "−" else if (filteredTotal > 0) "+" else ""
                            Text(
                                text = "Net $netSign${formatCurrency(kotlin.math.abs(filteredTotal), data.currencyCode)}",
                                style = MoneyMediumStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExportCsvShare,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("activity_share_csv")
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share CSV")
                            }
                            OutlinedButton(
                                onClick = onSaveCsvToDevice,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("activity_save_csv")
                            ) {
                                Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save file")
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ReceiptLong,
                        title = if (searchQuery.isNotEmpty() || categoryFilter != null || typeFilter != TypeFilter.ALL) {
                            "No matching entries"
                        } else {
                            stringResource(R.string.empty_transactions_title)
                        },
                        subtitle = if (searchQuery.isNotEmpty() || categoryFilter != null || typeFilter != TypeFilter.ALL) {
                            "Try clearing filters or switching to another month."
                        } else {
                            stringResource(R.string.empty_transactions_hint)
                        }
                    )
                }
            } else {
                items(items = filtered, key = { it.id }) { tx ->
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
