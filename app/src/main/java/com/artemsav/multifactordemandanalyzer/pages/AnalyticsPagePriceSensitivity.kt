package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.artemsav.multifactordemandanalyzer.data.*
import com.artemsav.multifactordemandanalyzer.ui.DonutChart
import com.artemsav.multifactordemandanalyzer.ui.PieLegend
import com.artemsav.multifactordemandanalyzer.ui.PieSlice

@Composable
fun PriceSensitivityContent() {
    var selectedTab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 },
                text = { Text("Customers") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                text = { Text("Items") })
        }
        when (selectedTab) {
            0    -> CustomerPriceSensitivityTab()
            else -> ItemPriceSensitivityTab()
        }
    }
}


@Composable
private fun CustomerPriceSensitivityTab() {
    val context = LocalContext.current
    var labelFilter    by remember { mutableStateOf<PriceSensitivityLabel?>(null) }
    var filterExpanded by remember { mutableStateOf(false) }

    val entriesState = produceState<List<CustomerPriceSensitivityEntry>?>(initialValue = null) {
        val customers   = CsvStorage.loadCustomers(context)
        val customerMap = customers.associate { it.customerId to it.name }
        val cached      = AnalyticsCache.loadCustomerPriceSensitivity(context, customerMap)
        value = cached ?: run {
            val tx       = CsvStorage.loadTransactions(context)
            val computed = AnalyticsEngine.computeCustomerPriceSensitivity(tx, customers)
            AnalyticsCache.saveCustomerPriceSensitivity(context, computed)
            computed
        }
    }

    val entries = entriesState.value

    if (entries == null) {
        LoadingBox("Profiling customers…"); return
    }

    val errorColor   = MaterialTheme.colorScheme.error
    val secondColor  = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary

    val donutSlices = sensitivityDonut(entries.map { it.label }, errorColor, secondColor, primaryColor)
    val filtered    = if (labelFilter == null) entries else entries.filter { it.label == labelFilter }

    Column(Modifier.fillMaxSize()) {

        SensitivityFilterRow(labelFilter, filterExpanded,
            onExpand = { filterExpanded = true },
            onDismiss = { filterExpanded = false },
            onSelect  = { labelFilter = it; filterExpanded = false })
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (labelFilter == null) {
                item { SensitivityDonutCard(donutSlices)}
            }
            items(filtered) { CustomerSensitivityCard(it) }
        }
    }
}


@Composable
private fun ItemPriceSensitivityTab() {
    val context = LocalContext.current
    var labelFilter   by remember { mutableStateOf<PriceSensitivityLabel?>(null) }
    var filterExpanded by remember { mutableStateOf(false) }

    val entriesState = produceState<List<ItemPriceSensitivityEntry>?>(initialValue = null) {
        val items  = CsvStorage.loadItems(context)
        val cached = AnalyticsCache.loadPriceSensitivity(context, items)
        value = cached ?: run {
            val tx       = CsvStorage.loadTransactions(context)
            val computed = AnalyticsEngine.computeItemPriceSensitivity(items, tx)
            AnalyticsCache.savePriceSensitivity(context, computed)
            computed
        }
    }

    val entries = entriesState.value

    if (entries == null) {
        LoadingBox("Analysing item prices…"); return
    }

    val errorColor   = MaterialTheme.colorScheme.error
    val secondColor  = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary

    val donutSlices = sensitivityDonut(entries.map { it.label }, errorColor, secondColor, primaryColor)
    val filtered    = if (labelFilter == null) entries else entries.filter { it.label == labelFilter }

    Column(Modifier.fillMaxSize()) {

        SensitivityFilterRow(labelFilter, filterExpanded,
            onExpand = { filterExpanded = true },
            onDismiss = { filterExpanded = false },
            onSelect  = { labelFilter = it; filterExpanded = false })
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (labelFilter == null) {
                item {SensitivityDonutCard(donutSlices)}
            }
            items(filtered) { ItemSensitivityCard(it) }
        }
    }
}


@Composable
private fun sensitivityDonut(
    labels: List<PriceSensitivityLabel>,
    errorColor: androidx.compose.ui.graphics.Color,
    secondColor: androidx.compose.ui.graphics.Color,
    primaryColor: androidx.compose.ui.graphics.Color
): List<PieSlice> {
    val dealN  = labels.count { it == PriceSensitivityLabel.DEAL_HUNTER }.toDouble()
    val mixN   = labels.count { it == PriceSensitivityLabel.MIXED }.toDouble()
    val stabN  = labels.count { it == PriceSensitivityLabel.STABLE }.toDouble()
    return listOfNotNull(
        if (dealN > 0) PieSlice("Deal Hunter: ${dealN.toInt()}", dealN, errorColor)  else null,
        if (mixN  > 0) PieSlice("Mixed: ${mixN.toInt()}", mixN, secondColor) else null,
        if (stabN > 0) PieSlice("Stable: ${stabN.toInt()}", stabN, primaryColor) else null
    )
}

@Composable
private fun SensitivityDonutCard(slices: List<PieSlice>) {
    if (slices.isEmpty()) return
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DonutChart(slices = slices, modifier = Modifier.size(100.dp))
            Spacer(Modifier.width(16.dp))
            PieLegend(slices = slices)
        }
    }
}

@Composable
private fun SensitivityFilterRow(
    current: PriceSensitivityLabel?,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (PriceSensitivityLabel?) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Type:", style = MaterialTheme.typography.titleMedium)
        Box {
            OutlinedButton(onClick = onExpand) {
                Text(current?.name?.replace("_", " ") ?: "All")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
                DropdownMenuItem(text = { Text("All") }, onClick = { onSelect(null) })
                PriceSensitivityLabel.entries.forEach { lbl ->
                    DropdownMenuItem(
                        text    = { Text(lbl.name.replace("_", " ")) },
                        onClick = { onSelect(lbl) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingBox(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator()
            Text(text, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


@Composable
private fun CustomerSensitivityCard(entry: CustomerPriceSensitivityEntry) {
    val (labelText, color) = sensitivityStyle(entry.label)
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.customerName, style = MaterialTheme.typography.bodyMedium)
                Text("Promo: %.0f%%  ·  Spent: %.0f".format(
                    entry.promoShareOfSpend * 100, entry.totalSpend),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(labelText, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

@Composable
fun ItemSensitivityCard(entry: ItemPriceSensitivityEntry) {
    val (labelText, color) = sensitivityStyle(entry.label)
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.item.name, style = MaterialTheme.typography.bodyMedium)
                Text("Promo sales: %.0f%%".format(entry.promoShareOfSales * 100),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(labelText, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

@Composable
private fun sensitivityStyle(label: PriceSensitivityLabel) = when (label) {
    PriceSensitivityLabel.DEAL_HUNTER -> "Deal Hunter" to MaterialTheme.colorScheme.error
    PriceSensitivityLabel.MIXED       -> "Mixed"        to MaterialTheme.colorScheme.secondary
    PriceSensitivityLabel.STABLE      -> "Stable Buyer" to MaterialTheme.colorScheme.primary
}