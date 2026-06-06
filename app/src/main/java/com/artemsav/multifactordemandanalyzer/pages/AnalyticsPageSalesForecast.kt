package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.artemsav.multifactordemandanalyzer.data.AnalyticsCache
import com.artemsav.multifactordemandanalyzer.data.AnalyticsEngine
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.SalesForecastEntry
import com.artemsav.multifactordemandanalyzer.ui.PieChart
import com.artemsav.multifactordemandanalyzer.ui.PieLegend
import com.artemsav.multifactordemandanalyzer.ui.PieSlice
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val itemPalette = listOf(
    Color(0xFF4CAF50), Color(0xFF2196F3), Color(0xFFFF9800),
    Color(0xFF9C27B0), Color(0xFFE91E63)
)
private val othersColor = Color(0xFF9E9E9E)

@Composable
fun SalesForecastContent() {
    val context = LocalContext.current
    val now     = YearMonth.now()

    val tabLabels = (0..2).map { offset ->
        now.plusMonths(offset.toLong() + 1)
            .month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    }

    var selectedTab by remember { mutableStateOf(0) }

    val allMonthsState = produceState<List<List<SalesForecastEntry>>?>(initialValue = null) {
        val items = CsvStorage.loadItems(context)
        val tx    = CsvStorage.loadTransactions(context)
        value = (0..2).map { offset ->
            AnalyticsCache.loadSalesForecasts(context, offset, items)
                ?: AnalyticsEngine.computeSalesForecasts(items, tx, offset).also {
                    AnalyticsCache.saveSalesForecasts(context, offset, it)
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabLabels.forEachIndexed { i, label ->
                Tab(selected = selectedTab == i, onClick = { selectedTab = i },
                    text = { Text(label) })
            }
        }

        val entries = allMonthsState.value?.getOrNull(selectedTab)

        if (entries == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator()
                    Text("Forecasting sales…", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return@Column
        }

        val positive = entries.filter { it.expectedProfit > 0 }

        val top5         = positive.take(5)
        val othersProfit = positive.drop(5).sumOf { it.expectedProfit }
        val slices       = top5.mapIndexed { i, e ->
            PieSlice("${e.item.name}: %.0f".format(e.expectedProfit),
                e.expectedProfit, itemPalette[i])
        }.toMutableList<PieSlice>()
        if (othersProfit > 0) slices += PieSlice("Others: %.0f".format(othersProfit),
            othersProfit, othersColor)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                if (slices.isNotEmpty()) {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            PieChart(slices = slices, modifier = Modifier.size(120.dp))
                            Spacer(Modifier.width(16.dp))
                            PieLegend(slices = slices, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            items(positive) { entry -> SalesForecastCard(entry) }
        }
    }
}

@Composable
fun SalesForecastCard(entry: SalesForecastEntry) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.item.name, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Expected sales: %.0f units".format(entry.expectedQty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Profit: %.2f".format(entry.expectedProfit),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.expectedProfit >= 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error)
            }
        }
    }
}