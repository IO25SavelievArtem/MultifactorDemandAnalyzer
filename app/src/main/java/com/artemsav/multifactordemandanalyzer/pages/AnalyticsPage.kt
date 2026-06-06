package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.ui.BottomNavBar

enum class AnalyticsMode(val label: String) {
    FORECAST("Sales Forecast"),
    ABC("ABC-analysis"),
    TAG("Tag analysis"),
    PRICE_SENS("Price Sensitivity"),
    RFM("RFM")
}

private fun infoText(mode: AnalyticsMode) = when (mode) {
    AnalyticsMode.FORECAST -> """
        Sales Forecast shows expected item demand for the next 3 months.
        
        Method: historical average by calendar month across all years.
        Items are sorted by expected profit for the selected month.
        
        • Expected sales - average qty sold in this month in prior years
        • Expected profit - qty × average margin per unit
    """.trimIndent()

    AnalyticsMode.ABC -> """
        ABC analysis ranks items by profit contribution:
        • A - top items that bring 80% of total profit
        • B - next tier, contributing ~15%
        • C - remaining items, ~5%
        
        XYZ analysis measures demand stability:
        • X - stable, predictable demand (low variation)
        • Y - seasonal or variable demand
        • Z - irregular, hard-to-predict demand
        
        Combined label (e.g. "AX") shows both dimensions at once.
    """.trimIndent()

    AnalyticsMode.TAG -> """
        Tag analysis estimates how each product tag influences monthly sales volume.
        
        Method: polynomial regression with OLS (least squares).
        The model accounts for both individual tag effects and pairwise combinations.
        
        • "Direct" = the tag's own contribution (ωᵢ)
        • "Average combination" = average of extra effect when paired with other tags (Σωᵢⱼ)
        
        Items are sorted by total effect magnitude.
    """.trimIndent()

    AnalyticsMode.PRICE_SENS -> """
        Price Sensitivity Profiling reveals how demand reacts to discounts.
        
        Method: compares sales at promotional prices (>5% below median) vs normal prices.
        
        • Deal Hunter: more than 60% of sales happen at discounted prices
        • Stable Buyer: less than 10% of sales are at discounted prices
        • Mixed: in between
    """.trimIndent()

    AnalyticsMode.RFM -> """
        RFM segments customers by purchasing behaviour: Recency, Frequency, Monetary.
        
        • Recency (R) - how recently they purchased
        • Frequency (F) - how many unique purchase days
        • Monetary Value (M) - total amount spent
        
        Each dimension is scored 1–5. The combined RFM score determines the segment
    """.trimIndent()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsPage(navController: NavController) {
    var mode           by remember { mutableStateOf(AnalyticsMode.FORECAST) }
    var modeExpanded   by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title   = { Text(mode.label) },
            text    = { Text(infoText(mode)) },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("OK") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Analytics") },
                actions = {
                    Box {
                        OutlinedButton(onClick = { modeExpanded = true }) {
                            Text(mode.label)
                        }
                        DropdownMenu(
                            expanded = modeExpanded,
                            onDismissRequest = { modeExpanded = false }
                        ) {
                            AnalyticsMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text    = { Text(m.label) },
                                    onClick = { modeExpanded = false; mode = m }
                                )
                            }
                        }
                    }

                    IconButton(onClick = { showInfoDialog = true }) {
                        Icon(Icons.Default.Info,
                            contentDescription = "Info",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        bottomBar = { BottomNavBar(navController) }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (mode) {
                AnalyticsMode.FORECAST -> SalesForecastContent()
                AnalyticsMode.ABC -> AbcAnalysisContent()
                AnalyticsMode.TAG -> TagAnalysisContent()
                AnalyticsMode.PRICE_SENS -> PriceSensitivityContent()
                AnalyticsMode.RFM      -> RfmContent()
            }
        }
    }
}