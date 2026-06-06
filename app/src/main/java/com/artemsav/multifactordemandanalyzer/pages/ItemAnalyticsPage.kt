package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.data.AnalyticsEngine
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.Item
import com.artemsav.multifactordemandanalyzer.data.ItemAnalytics
import com.artemsav.multifactordemandanalyzer.data.SeasonPoint
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemAnalyticsPage(navController: NavController) {
    val context = LocalContext.current
    val item    = navController.previousBackStackEntry?.savedStateHandle?.get<Item>("analytics_item")

    val analyticsState = produceState<ItemAnalytics?>(initialValue = null, item) {
        if (item == null) return@produceState
        val transactions = CsvStorage.loadTransactions(context)
        val allItems     = CsvStorage.loadItems(context)
        value = AnalyticsEngine.computeItemAnalytics(item.itemId, transactions, allItems)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.name ?: "Analytics") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        val analytics = analyticsState.value
        if (analytics == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Integrated Prices", style = MaterialTheme.typography.titleMedium)
                    PriceRow("Selling price",  analytics.integratedSellingPrice)
                    PriceRow("Purchase price", analytics.integratedPurchasePrice)
                    PriceRow("Margin",         analytics.integratedMargin)
                }
            }

            analytics.bestPrice?.let { bp ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Best Selling Price", style = MaterialTheme.typography.titleMedium)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("%.2f".format(bp.price), style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary)
                            Text(
                                text  = "+%.0f%% more active".format((bp.intensityRatio - 1.0) * 100),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text("vs. average intensity across all prices",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (analytics.frequentCoBuyers.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Frequently bought together", style = MaterialTheme.typography.titleMedium)
                        analytics.frequentCoBuyers.forEach { (name, freq) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name)
                                Text("%.0f%%".format(freq * 100),
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Seasonality", style = MaterialTheme.typography.titleMedium)
                    Text("Average monthly demand: %.1f units sold".format(analytics.avgMonthlyDemand),
                        style = MaterialTheme.typography.bodySmall)
                    if (analytics.seasonality.isNotEmpty()) {
                        SeasonalityChart(analytics.seasonality)
                    } else {
                        Text("Not enough data", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceRow(label: String, value: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label); Text("%.2f".format(value))
    }
}

@Composable
private fun SeasonalityChart(data: List<SeasonPoint>) {
    val primary   = MaterialTheme.colorScheme.primary
    val forecast  = primary.copy(alpha = 0.30f)
    val lineColor = MaterialTheme.colorScheme.outline
    val maxVal    = data.maxOfOrNull { maxOf(it.value, it.forecastValue) }?.coerceAtLeast(0.01) ?: 1.0

    Column {
        Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
            val n        = data.size
            val barWidth = size.width / (n * 1.5f + 0.5f)
            val gap      = barWidth * 0.5f
            val chartH   = size.height - 4f

            val y1 = chartH * (1.0 - 1.0 / maxVal).toFloat().coerceIn(0f, 1f)
            drawLine(lineColor, Offset(0f, y1), Offset(size.width, y1), strokeWidth = 1.5f)

            data.forEachIndexed { i, point ->
                val left = gap + i * (barWidth + gap)

                when {
                    point.isForecast -> {
                        val barH = (point.forecastValue / maxVal * chartH).toFloat().coerceAtLeast(2f)
                        drawRect(forecast, Offset(left, chartH - barH), Size(barWidth, barH))
                    }
                    point.isCurrentMonth -> {
                        val expectH = (point.forecastValue / maxVal * chartH).toFloat().coerceAtLeast(2f)
                        drawRect(forecast, Offset(left, chartH - expectH), Size(barWidth, expectH))
                        val actualH = (point.value / maxVal * chartH).toFloat()
                        if (actualH >= 1f) {
                            drawRect(primary, Offset(left, chartH - actualH), Size(barWidth, actualH))
                        }
                    }
                    else -> {
                        val barH = (point.value / maxVal * chartH).toFloat().coerceAtLeast(2f)
                        drawRect(primary, Offset(left, chartH - barH), Size(barWidth, barH))
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().height(28.dp)) {
            data.forEach { point ->
                val label = point.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                Text(
                    text      = label,
                    modifier  = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize  = 9.sp,
                    color     = if (point.isForecast) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LegendDot(primary, "Actual")
            LegendDot(forecast, "Forecast")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(8.dp)) { drawRect(color) }
        Text(label, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}