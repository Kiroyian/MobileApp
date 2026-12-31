package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportHelper {

    fun buildCsvContent(
        transactions: List<FinanceTransaction>,
        currencyCode: String
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Category,Merchant,Amount,Currency,Source,Notes")
        transactions.sortedByDescending { it.dateMillis }.forEach { tx ->
            val dateStr = dateFmt.format(Date(tx.dateMillis))
            sb.append(escapeCsv(dateStr)).append(',')
            sb.append(escapeCsv(tx.type)).append(',')
            sb.append(escapeCsv(tx.category)).append(',')
            sb.append(escapeCsv(tx.title)).append(',')
            sb.append(String.format(Locale.US, "%.2f", tx.amount)).append(',')
            sb.append(escapeCsv(currencyCode)).append(',')
            sb.append(escapeCsv(tx.source)).append(',')
            sb.appendLine(escapeCsv(tx.notes))
        }
        return sb.toString()
    }

    fun buildMonthlySummaryText(
        monthKey: String,
        transactions: List<FinanceTransaction>,
        budgets: List<MonthlyBudget>,
        currencyCode: String
    ): String {
        val monthLabel = monthDisplayLabel(monthKey)
        val expenses = transactions.filter { it.parsedType == TransactionType.EXPENSE }
        val incomes = transactions.filter { it.parsedType == TransactionType.INCOME }
        val totalExpense = expenses.sumOf { it.amount }
        val totalIncome = incomes.sumOf { it.amount }
        val net = totalIncome - totalExpense

        val sb = StringBuilder()
        sb.appendLine("ClearSpend Monthly Summary — $monthLabel")
        sb.appendLine("=========================================")
        sb.appendLine("Total Income:   ${formatCurrency(totalIncome, currencyCode)}")
        sb.appendLine("Total Spending: ${formatCurrency(totalExpense, currencyCode)}")
        sb.appendLine("Net Balance:    ${formatCurrency(net, currencyCode)}")
        sb.appendLine("Transactions:   ${transactions.size}")
        sb.appendLine()

        val overallBudget = budgets.firstOrNull { it.category == OVERALL_BUDGET_KEY }
        if (overallBudget != null) {
            val status = evaluateBudgetStatus(overallBudget, totalExpense)
            sb.appendLine(
                "Overall Target: ${formatCurrency(overallBudget.limitAmount, currencyCode)} " +
                    "(${status.percentUsed}% used)"
            )
            sb.appendLine()
        }

        val byCategory = expenses.groupBy { it.parsedCategory }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries.sortedByDescending { it.value }

        if (byCategory.isNotEmpty()) {
            sb.appendLine("Spending by Category:")
            byCategory.forEach { (cat, sum) ->
                val pct = if (totalExpense > 0) (sum / totalExpense * 100).toInt() else 0
                sb.appendLine("  - ${cat.displayName}: ${formatCurrency(sum, currencyCode)} ($pct%)")
            }
        }
        return sb.toString()
    }

    fun shareCsvFile(
        context: Context,
        monthKey: String,
        csvContent: String
    ): Result<Unit> {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "clearspend_${monthKey}.csv")
            file.writeText(csvContent, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "ClearSpend Export ($monthKey)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export CSV Report"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareSummaryText(context: Context, monthKey: String, summary: String): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "ClearSpend Summary (${monthDisplayLabel(monthKey)})")
                putExtra(Intent.EXTRA_TEXT, summary)
            }
            context.startActivity(Intent.createChooser(intent, "Share Monthly Summary"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun writeCsvToUri(context: Context, uri: Uri, csvContent: String): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csvContent.toByteArray(Charsets.UTF_8))
            } ?: return Result.failure(IllegalStateException("Could not open destination file."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun createReceiptCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun escapeCsv(value: String): String {
        val sanitized = value.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ")
        return if (sanitized.contains(',') || sanitized.contains('"') || sanitized.contains(' ')) {
            "\"$sanitized\""
        } else {
            sanitized
        }
    }
}
