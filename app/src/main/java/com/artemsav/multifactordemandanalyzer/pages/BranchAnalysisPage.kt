package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.data.AnalyticsEngine
import com.artemsav.multifactordemandanalyzer.data.Branch
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private data class ItemContribution(
    val itemId: String,
    val itemName: String,
    val profit: Double,
    val share: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchAnalysisPage(navController: NavController) {
    val context = LocalContext.current
    val branch  = navController.previousBackStackEntry
        ?.savedStateHandle?.get<Branch>("branch") ?: return

    var windowMonths    by remember { mutableIntStateOf(12) }
    var windowExpanded  by remember { mutableStateOf(false) }

    val windowOptions = listOf("All time" to Int.MAX_VALUE, "Year" to 12, "Quarter" to 3)

    val trendData = produceState<List<Pair<YearMonth, Double>>>(emptyList(), windowMonths) {
        val tx = CsvStorage.loadTransactions(context)
            .filter { it.branchId == branch.branchId }

        val profitByMonth = mutableMapOf<YearMonth, Double>()
        tx.forEach { t ->
            val ym  = AnalyticsEngine.parseMonth(t.date) ?: return@forEach
            val qty  = t.amount.toDoubleOrNull() ?: return@forEach
            val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
            profitByMonth[ym] = (profitByMonth[ym] ?: 0.0) + (sell - buy) * qty
        }

        val sortedMonths = profitByMonth.keys.sorted()
        val window = if (windowMonths == Int.MAX_VALUE) sortedMonths
                     else sortedMonths.takeLast(windowMonths)
        value = window.map { it to (profitByMonth[it] ?: 0.0) }
    }

    val itemContributions = produceState<List<ItemContribution>>(emptyList(), windowMonths) {
        val cutoff = if (windowMonths == Int.MAX_VALUE) null
                     else YearMonth.now().minusMonths(windowMonths.toLong() - 1)
        val tx = CsvStorage.loadTransactions(context)
            .filter { it.branchId == branch.branchId }
            .filter { t ->
                if (cutoff == null) true
                else (AnalyticsEngine.parseMonth(t.date) ?: return@filter false) >= cutoff
            }
        val items = CsvStorage.loadItems(context).associateBy { it.itemId }

        val profitByItem = mutableMapOf<String, Double>()
        tx.forEach { t ->
            val qty  = t.amount.toDoubleOrNull() ?: return@forEach
            val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
            profitByItem[t.itemId] = (profitByItem[t.itemId] ?: 0.0) + (sell - buy) * qty
        }

        val totalPositive = profitByItem.values.filter { it > 0.0 }.sum()
            .let { if (it == 0.0) 1.0 else it }

        value = profitByItem.entries
            .sortedByDescending { it.value }
            .map { (id, profit) ->
                ItemContribution(
                    itemId   = id,
                    itemName = items[id]?.name ?: id,
                    profit   = profit,
                    share    = if (profit > 0.0) profit / totalPositive else 0.0
                )
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${branch.name} - Analysis") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        OutlinedButton(
                            onClick = { windowExpanded = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(windowOptions.first { it.second == windowMonths }.first,
                                style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(
                            expanded = windowExpanded,
                            onDismissRequest = { windowExpanded = false }
                        ) {
                            windowOptions.forEach { (label, months) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = { windowMonths = months; windowExpanded = false }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Sales Trend", style = MaterialTheme.typography.titleMedium)
                        if (trendData.value.isEmpty()) {
                            Box(Modifier.fillMaxWidth().height(100.dp),
                                contentAlignment = Alignment.Center) {
                                Text("No data", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            BranchTrendChart(trendData.value)
                        }
                    }
                }
            }

            item {
                Text("Items by Profit Contribution",
                    style = MaterialTheme.typography.titleMedium)
            }

            if (itemContributions.value.isEmpty()) {
                item {
                    Text("No transactions for this branch.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            } else {
                items(itemContributions.value) { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.itemName,
                                    style = MaterialTheme.typography.bodyMedium)
                                Text("Profit: %.2f".format(entry.profit),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (entry.profit >= 0.0)
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.error)
                            }
                            if (entry.share > 0.0) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        "%.1f%%".format(entry.share * 100),
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(
                                            horizontal = 6.dp, vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BranchTrendChart(data: List<Pair<YearMonth, Double>>) {
    val barColor  = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    val trendLineColor = MaterialTheme.colorScheme.secondary
    val labelFmt  = DateTimeFormatter.ofPattern("MMM yy")
    val maxVal    = data.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
    val minVal    = data.minOfOrNull { it.second } ?: 0.0
    val range     = (maxVal - minVal.coerceAtMost(0.0)).coerceAtLeast(1.0)

    Column {
        Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
            val n        = data.size
            if (n == 0) return@Canvas

            val barWidth = size.width / (n * 1.5f + 0.5f)
            val gap      = barWidth * 0.5f
            val chartH   = size.height
            val zeroY    = (chartH * (maxVal / range)).toFloat()

            data.forEachIndexed { i, (_, v) ->
                val left = gap + i * (barWidth + gap)
                val barH = (v / range * chartH).toFloat().coerceAtLeast(2f)
                drawRect(
                    color  = barColor,
                    topLeft = Offset(left, zeroY - barH),
                    size    = Size(barWidth, barH)
                )
            }

            val trend = AnalyticsEngine.computeTrend(data)
            val trendPoints = trend.mapIndexed { i, (_, v) ->
                val left = gap + i * (barWidth + gap) + barWidth / 2f
                val top  = zeroY - (v / range * chartH).toFloat()
                Offset(left, top)
            }
            if (trendPoints.size > 1) {
                for (i in 0 until trendPoints.size - 1) {
                    drawLine(trendLineColor, trendPoints[i], trendPoints[i + 1], strokeWidth = 4f)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().height(32.dp)) {
            data.forEach { (month, _) ->
                Text(
                    month.format(labelFmt),
                    modifier    = Modifier.weight(1f),
                    textAlign   = TextAlign.Center,
                    fontSize    = 9.sp,
                    maxLines    = 2
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Canvas(Modifier.size(8.dp)) { drawRect(barColor) }
                Text("Sales amount", fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Canvas(Modifier.size(width = 16.dp, height = 2.dp)) { drawRect(trendLineColor) }
                Text("Sales trend", fontSize = 11.sp)
            }
        }
    }
}
