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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artemsav.multifactordemandanalyzer.data.AbcXyzEntry
import com.artemsav.multifactordemandanalyzer.data.AnalyticsCache
import com.artemsav.multifactordemandanalyzer.data.AnalyticsEngine
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.ui.PieChart
import com.artemsav.multifactordemandanalyzer.ui.PieLegend
import com.artemsav.multifactordemandanalyzer.ui.PieSlice

@Composable
fun AbcAnalysisContent() {
    val context = LocalContext.current

    val entriesState = produceState<List<AbcXyzEntry>?>(initialValue = null) {
        val items  = CsvStorage.loadItems(context)
        val cached = AnalyticsCache.loadAbcXyz(context, items)
        if (cached != null) {
            value = cached
        } else {
            val tx  = CsvStorage.loadTransactions(context)
            val computed = AnalyticsEngine.computeAbcXyz(items, tx)
            AnalyticsCache.saveAbcXyz(context, computed)
            value = computed
        }
    }

    val entries = entriesState.value

    if (entries == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator()
                Text("Computing ABC/XYZ analysis…", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    var abcFilter    by remember { mutableStateOf<Char?>(null) }
    var xyzFilter    by remember { mutableStateOf<Char?>(null) }
    var abcExpanded  by remember { mutableStateOf(false) }
    var xyzExpanded  by remember { mutableStateOf(false) }

    val filtered = entries.filter { e ->
        (abcFilter == null || e.abcClass == abcFilter) &&
                (xyzFilter == null || e.xyzClass == xyzFilter)
    }

    val pieColors = listOf(
        Color(0xFF4CAF50), Color(0xFF2196F3), Color(0xFFFF9800),
        Color(0xFF9C27B0), Color(0xFFE91E63)
    )
    val sortedFiltered = filtered.sortedByDescending { it.profitShare }
    val othersShare    = sortedFiltered.drop(5).sumOf { it.profitShare }
    val abcSlices      = sortedFiltered.take(5).mapIndexed { i, e ->
        PieSlice("${e.item.name} — %.1f%%".format(e.profitShare * 100),
            e.profitShare, pieColors[i])
    } + if (othersShare > 0.0) listOf(PieSlice("Others", othersShare, Color(0xFF9E9E9E))) else emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ABC:", style = MaterialTheme.typography.titleMedium)
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { abcExpanded = true },
                ) {
                    Text(abcFilter?.toString() ?: "All")
                }
                DropdownMenu(expanded = abcExpanded, onDismissRequest = { abcExpanded = false }) {
                    listOf(null, 'A', 'B', 'C').forEach { cls ->
                        DropdownMenuItem(
                            text     = { Text(cls?.toString() ?: "All") },
                            onClick  = { abcFilter = cls; abcExpanded = false }
                        )
                    }
                }
            }

            Text("XYZ:", style = MaterialTheme.typography.titleMedium)
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { xyzExpanded = true },
                ) {
                    Text(xyzFilter?.toString() ?: "All")
                }
                DropdownMenu(expanded = xyzExpanded, onDismissRequest = { xyzExpanded = false }) {
                    listOf(null, 'X', 'Y', 'Z').forEach { cls ->
                        DropdownMenuItem(
                            text    = { Text(cls?.toString() ?: "All") },
                            onClick = { xyzFilter = cls; xyzExpanded = false }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                if (filtered.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            PieChart(slices = abcSlices, modifier = Modifier.size(110.dp))
                            Spacer(Modifier.width(16.dp))
                            PieLegend(slices = abcSlices, modifier = Modifier.weight(1f))
                        }
                    }
                } else {
                    Text("No items found",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
            items(filtered) { entry -> AbcXyzCard(entry) }
        }
    }
}

@Composable
fun AbcXyzCard(entry: AbcXyzEntry) {
    val abcColor = when (entry.abcClass) {
        'A'  -> MaterialTheme.colorScheme.primary
        'B'  -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.item.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Total profit share: %.1f%%".format(entry.profitShare * 100),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text  = "${entry.abcClass}${entry.xyzClass}",
                style = MaterialTheme.typography.titleMedium,
                color = abcColor
            )
        }
    }
}