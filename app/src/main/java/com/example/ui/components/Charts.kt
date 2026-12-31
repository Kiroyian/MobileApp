package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CategorySlice
import com.example.data.DailySpendPoint
import com.example.data.FinanceCategory
import com.example.data.MonthlyComparisonPoint
import com.example.data.formatCurrency
import com.example.ui.theme.EmeraldVibrant
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.MoneyLargeStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive Daily Spending Trend Chart:
 * Tap or horizontally drag anywhere across the chart to inspect exact day expense & income.
 */
@Composable
fun InteractiveDailySpendChart(
    points: List<DailySpendPoint>,
    currencyCode: String,
    dailyTarget: Double? = null,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val fillTop = lineColor.copy(alpha = 0.28f)
    val fillBottom = lineColor.copy(alpha = 0.01f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val targetLineColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
    val dotHalo = MaterialTheme.colorScheme.surface

    var selectedIndex by remember(points) {
        val peak = points.indices.maxByOrNull { points[it].expense }
        mutableStateOf(peak?.takeIf { points[it].expense > 0.0 })
    }

    val activePoint = selectedIndex?.let { points.getOrNull(it) }
    val maxVal = remember(points, dailyTarget) {
        max(
            points.maxOfOrNull { it.expense } ?: 0.0,
            (dailyTarget ?: 0.0) * 1.15
        ).coerceAtLeast(10.0)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = if (activePoint != null) "Day ${activePoint.day} spending" else "Daily spending",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatCurrency(activePoint?.expense ?: 0.0, currencyCode),
                    style = MoneyLargeStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (dailyTarget != null && dailyTarget > 0.0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "Pace ${formatCurrency(dailyTarget, currencyCode, compact = true)}/d",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (points.isEmpty() || points.all { it.expense == 0.0 }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Log expenses to reveal your daily curve",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .testTag("daily_spend_chart")
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                selectedIndex = (fraction * (points.size - 1)).roundToInt()
                            }
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                selectedIndex = (fraction * (points.size - 1)).roundToInt()
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val padH = 8.dp.toPx()
                    val padTop = 14.dp.toPx()
                    val padBottom = 18.dp.toPx()
                    val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                    val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val baselineY = padTop + chartH

                    // Subtle horizontal guides
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = padTop + chartH * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(padH, y),
                            end = Offset(size.width - padH, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Optional daily pace line
                    if (dailyTarget != null && dailyTarget > 0.0) {
                        val targetRatio = (dailyTarget / maxVal).toFloat().coerceIn(0f, 1f)
                        val ty = baselineY - chartH * targetRatio
                        drawLine(
                            color = targetLineColor,
                            start = Offset(padH, ty),
                            end = Offset(size.width - padH, ty),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    }

                    val stepX = if (points.size > 1) chartW / (points.size - 1) else chartW
                    val coords = points.mapIndexed { idx, p ->
                        val x = padH + idx * stepX
                        val y = baselineY - ((p.expense / maxVal).toFloat().coerceIn(0f, 1f) * chartH)
                        Offset(x, y)
                    }

                    // Subtle vertical bars underneath curve
                    val barW = (stepX * 0.45f).coerceIn(2.dp.toPx(), 10.dp.toPx())
                    coords.forEachIndexed { idx, c ->
                        val isSel = idx == selectedIndex
                        val barH = baselineY - c.y
                        if (barH > 1f) {
                            drawRoundRect(
                                color = if (isSel) lineColor.copy(alpha = 0.42f) else lineColor.copy(alpha = 0.12f),
                                topLeft = Offset(c.x - barW / 2f, c.y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }

                    // Smooth cubic curve
                    val linePath = Path()
                    val fillPath = Path()
                    coords.forEachIndexed { idx, pt ->
                        if (idx == 0) {
                            linePath.moveTo(pt.x, pt.y)
                            fillPath.moveTo(pt.x, baselineY)
                            fillPath.lineTo(pt.x, pt.y)
                        } else {
                            val prev = coords[idx - 1]
                            val cx = (prev.x + pt.x) / 2f
                            linePath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                            fillPath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                        }
                    }
                    fillPath.lineTo(coords.last().x, baselineY)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(fillTop, fillBottom),
                            startY = padTop,
                            endY = baselineY
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Active scrubber crosshair & glowing dot
                    selectedIndex?.let { idx ->
                        val sel = coords.getOrNull(idx) ?: return@let
                        drawLine(
                            color = lineColor.copy(alpha = 0.5f),
                            start = Offset(sel.x, padTop),
                            end = Offset(sel.x, baselineY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                        drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = sel)
                        drawCircle(color = dotHalo, radius = 6.dp.toPx(), center = sel)
                        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = sel)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("1", style = MoneySmallStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${points.size / 2}", style = MoneySmallStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${points.size}", style = MoneySmallStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap or drag along the chart to inspect any day",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
            )
        }
    }
}

/**
 * Interactive Category Breakdown Donut Chart:
 * Tap any slice or legend item to highlight and read exact category totals.
 */
@Composable
fun InteractiveCategoryDonutChart(
    slices: List<CategorySlice>,
    totalExpense: Double,
    currencyCode: String,
    selectedCategory: FinanceCategory?,
    onSelectCategory: (FinanceCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSlice = selectedCategory?.let { cat -> slices.firstOrNull { it.category == cat } }
    val ringBg = MaterialTheme.colorScheme.surfaceVariant
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "donut_sweep"
    )

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .testTag("category_donut_chart")
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        if (slices.isEmpty()) return@detectTapGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        if (dist < size.width * 0.22f) {
                            onSelectCategory(null)
                            return@detectTapGestures
                        }
                        var angle = (atan2(dy, dx) * 180.0 / PI) + 90.0
                        if (angle < 0) angle += 360.0
                        var start = 0.0
                        for (slice in slices) {
                            val sweep = slice.percentage * 360.0
                            if (angle >= start && angle <= start + sweep) {
                                onSelectCategory(
                                    if (selectedCategory == slice.category) null else slice.category
                                )
                                break
                            }
                            start += sweep
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseStroke = 26.dp.toPx()
                val selStroke = 33.dp.toPx()
                val inset = selStroke / 2f + 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)

                if (slices.isEmpty()) {
                    drawArc(
                        color = ringBg,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = baseStroke, cap = StrokeCap.Round)
                    )
                } else {
                    var startAngle = -90f
                    slices.forEach { slice ->
                        val rawSweep = slice.percentage * 360f * animProgress
                        val gap = if (slices.size > 1) 2.2f else 0f
                        val sweep = (rawSweep - gap).coerceAtLeast(1f)
                        val isSelected = selectedCategory == slice.category
                        val alpha = if (selectedCategory == null || isSelected) 1f else 0.34f
                        drawArc(
                            color = slice.category.color.copy(alpha = alpha),
                            startAngle = startAngle + gap / 2f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(
                                width = if (isSelected) selStroke else baseStroke,
                                cap = StrokeCap.Butt
                            )
                        )
                        startAngle += rawSweep
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = activeSlice?.category?.displayName ?: "Total spend",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatCurrency(activeSlice?.amount ?: totalExpense, currencyCode, compact = true),
                    style = MoneyLargeStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (activeSlice != null) {
                    Text(
                        text = "${(activeSlice.percentage * 100).roundToInt()}% of month",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeSlice.category.color,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Interactive 6-Month Income vs Expense Grouped Bar Chart:
 * Tap any month column to switch the active month across the entire dashboard!
 */
@Composable
fun InteractiveMonthlyComparisonChart(
    points: List<MonthlyComparisonPoint>,
    selectedMonthKey: String,
    currencyCode: String,
    onSelectMonth: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val incomeColor = EmeraldVibrant
    val expenseColor = ForestDeep
    val expenseColorDark = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val activeBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)

    val maxVal = remember(points) {
        points.maxOfOrNull { max(it.income, it.expense) }?.coerceAtLeast(100.0) ?: 100.0
    }
    val selectedPoint = points.firstOrNull { it.monthKey == selectedMonthKey } ?: points.lastOrNull()

    Column(modifier = modifier.fillMaxWidth()) {
        if (selectedPoint != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(incomeColor, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "In ${formatCurrency(selectedPoint.income, currencyCode, compact = true)}",
                        style = MoneySmallStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(expenseColorDark, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Out ${formatCurrency(selectedPoint.expense, currencyCode, compact = true)}",
                        style = MoneySmallStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .testTag("monthly_comparison_chart")
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty() || size.width <= 0) return@detectTapGestures
                        val idx = ((offset.x / size.width.toFloat()) * points.size)
                            .toInt()
                            .coerceIn(0, points.lastIndex)
                        onSelectMonth(points[idx].monthKey)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padTop = 10.dp.toPx()
                val padBottom = 8.dp.toPx()
                val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val baselineY = padTop + chartH
                val slotW = size.width / points.size.coerceAtLeast(1)

                // Guides
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = padTop + chartH * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                points.forEachIndexed { idx, p ->
                    val left = idx * slotW
                    val centerX = left + slotW / 2f
                    val isSelected = p.monthKey == selectedMonthKey

                    if (isSelected) {
                        drawRoundRect(
                            color = activeBg,
                            topLeft = Offset(left + 4.dp.toPx(), 2.dp.toPx()),
                            size = Size(slotW - 8.dp.toPx(), size.height - 4.dp.toPx()),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        )
                    }

                    val barW = (slotW * 0.24f).coerceIn(8.dp.toPx(), 18.dp.toPx())
                    val gap = 4.dp.toPx()

                    val incH = ((p.income / maxVal).toFloat().coerceIn(0f, 1f) * chartH)
                    if (incH > 1f) {
                        drawRoundRect(
                            color = if (isSelected) incomeColor else incomeColor.copy(alpha = 0.58f),
                            topLeft = Offset(centerX - barW - gap / 2f, baselineY - incH),
                            size = Size(barW, incH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                    }

                    val expH = ((p.expense / maxVal).toFloat().coerceIn(0f, 1f) * chartH)
                    if (expH > 1f) {
                        drawRoundRect(
                            color = if (isSelected) expenseColorDark else expenseColor.copy(alpha = 0.42f),
                            topLeft = Offset(centerX + gap / 2f, baselineY - expH),
                            size = Size(barW, expH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                val isSelected = p.monthKey == selectedMonthKey
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = p.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
