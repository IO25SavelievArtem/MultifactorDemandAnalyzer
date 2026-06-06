package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.AuthState
import com.artemsav.multifactordemandanalyzer.AuthViewModel
import com.artemsav.multifactordemandanalyzer.data.AnalyticsEngine
import com.artemsav.multifactordemandanalyzer.data.CloudSyncManager
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.HomeAnalytics
import com.artemsav.multifactordemandanalyzer.ui.BottomNavBar
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter

enum class TrendTimeWindows(val label: String, val months: Int) {
    ALL("All time", Int.MAX_VALUE),
    YEAR("Year", 12),
    QUARTER("Quarter", 3)
}

private sealed class SyncState {
    object Idle : SyncState()
    object Loading : SyncState()
    data class Done(val message: String) : SyncState()
    data class Error(val message: String) : SyncState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomePage(navController: NavController, authViewModel: AuthViewModel) {
    val authState = authViewModel.authState.observeAsState()
    val context   = LocalContext.current
    val scope     = rememberCoroutineScope()

    LaunchedEffect(authState.value) {
        if (authState.value is AuthState.Unauthenticated) navController.navigate("login")
    }

    var trendTimeWindow    by remember { mutableStateOf(TrendTimeWindows.YEAR) }
    var windowMenuExpanded by remember { mutableStateOf(false) }
    var mainMenuExpanded   by remember { mutableStateOf(false) }
    var syncState          by remember { mutableStateOf<SyncState>(SyncState.Idle) }

    val analyticsState = produceState<HomeAnalytics?>(initialValue = null, trendTimeWindow) {
        val transactions = CsvStorage.loadTransactions(context)
        value = AnalyticsEngine.computeHomeAnalytics(context, transactions, trendTimeWindow.months)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(syncState) {
        when (val s = syncState) {
            is SyncState.Done  -> { snackbarHostState.showSnackbar(s.message); syncState = SyncState.Idle }
            is SyncState.Error -> { snackbarHostState.showSnackbar("Error: ${s.message}"); syncState = SyncState.Idle }
            else -> {}
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Home") },
                actions = {
                    Box {
                        IconButton(onClick = { mainMenuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(
                            expanded = mainMenuExpanded,
                            onDismissRequest = { mainMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save to cloud") },
                                onClick = {
                                    mainMenuExpanded = false
                                    syncState = SyncState.Loading
                                    scope.launch {
                                        val sync = CloudSyncManager(context)
                                        val result = sync.uploadUserData()
                                        syncState = if (result.isSuccess)
                                            SyncState.Done("Save successful")
                                        else
                                            SyncState.Error(result.exceptionOrNull()?.message ?: "Unknown error")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Restore from cloud") },
                                onClick = {
                                    mainMenuExpanded = false
                                    syncState = SyncState.Loading
                                    scope.launch {
                                        val sync = CloudSyncManager(context)
                                        val result = sync.downloadUserData()
                                        syncState = if (result.isSuccess)
                                            SyncState.Done("Restore successful")
                                        else
                                            SyncState.Error(result.exceptionOrNull()?.message ?: "Unknown error")
                                    }
                                }
                            )
                            HorizontalDivider(
                                Modifier,
                                DividerDefaults.Thickness,
                                DividerDefaults.color
                            )
                            DropdownMenuItem(
                                text = { Text("Sign out") },
                                onClick = {
                                    mainMenuExpanded = false
                                    authViewModel.logout()
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = { BottomNavBar(navController) }
    ) { innerPadding ->
        val analytics = analyticsState.value

        if (syncState is SyncState.Loading) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Syncing...", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return@Scaffold
        }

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
                    Text("This Month", style = MaterialTheme.typography.titleMedium)
                    SummaryRow("Total sales amount",  analytics.totalSale)
                    SummaryRow("Total purchase cost", analytics.totalCost)
                    SummaryRow("Total labor costs",   analytics.totalLaborCosts)
                    SummaryRow("Total profit amount", analytics.totalProfit)
                }
            }

            if (analytics.trend.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sales Trend", style = MaterialTheme.typography.titleMedium)
                            Box {
                                OutlinedButton(
                                    onClick = { windowMenuExpanded = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text(trendTimeWindow.label, style = MaterialTheme.typography.titleMedium)
                                }
                                DropdownMenu(
                                    expanded = windowMenuExpanded,
                                    onDismissRequest = { windowMenuExpanded = false }
                                ) {
                                    TrendTimeWindows.entries.forEach { w ->
                                        DropdownMenuItem(
                                            text    = { Text(w.label) },
                                            onClick = { trendTimeWindow = w; windowMenuExpanded = false }
                                        )
                                    }
                                }
                            }
                        }
                        TrendChart(analytics.trend)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label); Text("%.2f".format(value))
    }
}

@Composable
private fun TrendChart(data: List<Pair<YearMonth, Double>>) {
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    val trendLineColor = MaterialTheme.colorScheme.secondary
    val labelFmt = DateTimeFormatter.ofPattern("MMM yy")
    val maxVal   = data.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0

    Column {
        Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
            val n        = data.size
            if (n == 0) return@Canvas

            val barWidth = size.width / (n * 1.5f + 0.5f)
            val gap      = barWidth * 0.5f
            val chartH   = size.height

            data.forEachIndexed { i, (_, v) ->
                val left = gap + i * (barWidth + gap)
                val barH = (v / maxVal * chartH).toFloat().coerceAtLeast(2f)
                drawRect(barColor, Offset(left, chartH - barH), Size(barWidth, barH))
            }

            val trend = AnalyticsEngine.computeTrend(data)
            val trendPoints = trend.mapIndexed { i, (_, v) ->
                val left = gap + i * (barWidth + gap) + barWidth / 2f
                val top  = chartH - (v / maxVal * chartH).toFloat().coerceIn(0f, chartH)
                Offset(left, top)
            }
            if (trendPoints.size > 1) {
                for (i in 0 until trendPoints.size - 1) {
                    drawLine(trendLineColor, trendPoints[i], trendPoints[i + 1], strokeWidth = 4f)
                }
            }

            if (trendPoints.size > 1) {
                for (i in 0 until trendPoints.size - 1) {
                    drawLine(
                        color = trendLineColor,
                        start = trendPoints[i],
                        end = trendPoints[i + 1],
                        strokeWidth = 4f
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().height(32.dp)) {
            data.forEach { (month, _) ->
                Text(month.format(labelFmt), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 10.sp)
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
