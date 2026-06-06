package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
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
import com.artemsav.multifactordemandanalyzer.data.RFMEntry
import com.artemsav.multifactordemandanalyzer.data.RfmSegment
import com.artemsav.multifactordemandanalyzer.ui.DonutChart
import com.artemsav.multifactordemandanalyzer.ui.PieLegend
import com.artemsav.multifactordemandanalyzer.ui.PieSlice

private fun rfmColor(segment: RfmSegment): Color = when (segment) {
    RfmSegment.CHAMPIONS          -> Color(0xFF4CAF50)
    RfmSegment.LOYAL              -> Color(0xFF2196F3)
    RfmSegment.POTENTIAL_LOYALIST -> Color(0xFF00BCD4)
    RfmSegment.PROMISING          -> Color(0xFF8BC34A)
    RfmSegment.NEW_CUSTOMER       -> Color(0xFF03A9F4)
    RfmSegment.NEED_ATTENTION     -> Color(0xFFFF9800)
    RfmSegment.AT_RISK            -> Color(0xFFF44336)
    RfmSegment.ABOUT_TO_SLEEP     -> Color(0xFFFF5722)
    RfmSegment.CANT_LOSE          -> Color(0xFFE91E63)
    RfmSegment.HIBERNATING        -> Color(0xFF9E9E9E)
}

@Composable
fun RfmContent() {
    val context = LocalContext.current

    var segmentFilter  by remember { mutableStateOf<RfmSegment?>(null) }
    var filterExpanded by remember { mutableStateOf(false) }

    val entriesState = produceState<List<RFMEntry>?>(initialValue = null) {
        val customers   = CsvStorage.loadCustomers(context)
        val customerMap = customers.associate { it.customerId to it.name }
        val cached      = AnalyticsCache.loadRfm(context, customerMap)
        value = cached ?: run {
            val tx       = CsvStorage.loadTransactions(context)
            val computed = AnalyticsEngine.computeRFM(tx, customers)
            AnalyticsCache.saveRfm(context, computed)
            computed
        }
    }

    val entries = entriesState.value

    if (entries == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator()
                Text("Computing RFM segments…", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val donutSlices = entries
        .groupBy { it.segment }
        .entries
        .sortedByDescending { it.value.size }
        .map { (seg, list) ->
            PieSlice("${seg.label}: ${list.size}", list.size.toDouble(), rfmColor(seg))
        }

    val filtered = if (segmentFilter == null) entries else entries.filter { it.segment == segmentFilter }
    var showSegmentInfoDialog by remember { mutableStateOf(false) }

    if (showSegmentInfoDialog) {
        AlertDialog(
            onDismissRequest = { showSegmentInfoDialog = false },
            title   = { Text("RFM Segments") },
            text    = { Text("""
                • Champions: buy often and a lot, last active - recently
                • Loyal: buy regularly and spend well, but not the very top
                • Potential Loyalist: recent customers with growing frequency
                • Promising: bought very recently but only once or twice
                • New Customers: fairly recent, moderate frequency; worth nurturing
                • Need Attention: below-average recency and frequency
                • At Risk: decent history but starting to slow down; at risk of leaving
                • About to Sleep: used to buy often but haven't returned in a long time
                • Can't Lose: were among the most frequent buyers, now gone quiet
                • Hibernating: low recency, low frequency; mostly inactive
            """.trimIndent()) },
            confirmButton = {
                TextButton(onClick = { showSegmentInfoDialog = false }) { Text("OK") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Segment:", style = MaterialTheme.typography.titleMedium)
            Box {
                OutlinedButton(onClick = { filterExpanded = true }) {
                    Text(segmentFilter?.label ?: "All")
                }
                DropdownMenu(expanded = filterExpanded, onDismissRequest = { filterExpanded = false }) {
                    DropdownMenuItem(text = { Text("All") },
                        onClick = { segmentFilter = null; filterExpanded = false })
                    RfmSegment.entries.forEach { seg ->
                        DropdownMenuItem(
                            text    = { Text(seg.label) },
                            onClick = { segmentFilter = seg; filterExpanded = false }
                        )
                    }
                }
            }
            IconButton(onClick = { showSegmentInfoDialog = true }) {
                Icon(Icons.Default.Info,
                    contentDescription = "Info",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (segmentFilter == null) {
                item {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            DonutChart(slices = donutSlices, modifier = Modifier.size(110.dp))
                            Spacer(Modifier.width(16.dp))
                            PieLegend(slices = donutSlices, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            items(filtered) { entry -> RfmCard(entry) }
        }
    }
}

@Composable
fun RfmCard(entry: RFMEntry) {
    val segColor = rfmColor(entry.segment)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(entry.customerName, style = MaterialTheme.typography.bodyMedium)
                Text(entry.segment.label, style = MaterialTheme.typography.bodySmall, color = segColor)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val recencyLabel = if (entry.recencyDays == 0) "today"
                else "${entry.recencyDays} days ago"
                Text("Total spent: %.2f\nTotal transactions: %d\nLast transaction: $recencyLabel".format(
                    entry.monetary, entry.frequency, recencyLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}