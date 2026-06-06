package com.artemsav.multifactordemandanalyzer.pages

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.data.AnalyticsEngine
import com.artemsav.multifactordemandanalyzer.data.Branch
import com.artemsav.multifactordemandanalyzer.data.CsvImportExport
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.ui.BottomNavBar
import java.time.YearMonth

data class BranchFinancials(
    val labor: Double,
    val profit: Double,
    val profitShare: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchesPage(navController: NavController) {
    val context  = LocalContext.current
    var branches by remember { mutableStateOf<List<Branch>>(emptyList()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var isSearching      by remember { mutableStateOf(false) }
    var search   by remember { mutableStateOf("") }
    var searchByAddress by remember { mutableStateOf(false) }
    var showAddDialog   by remember { mutableStateOf(false) }
    var newName         by remember { mutableStateOf("") }
    var newAddress      by remember { mutableStateOf("") }

    val financials = produceState<Map<String, BranchFinancials>>(emptyMap(), branches) {
        if (branches.isEmpty()) { value = emptyMap(); return@produceState }

        val tx = CsvStorage.loadTransactions(context)
        val currentMonth = YearMonth.now()
        val monthTx = tx.filter { AnalyticsEngine.parseMonth(it.date) == currentMonth }

        val profits = mutableMapOf<String, Double>()
        branches.forEach { b ->
            val bTx = monthTx.filter { it.branchId == b.branchId }
            var sale = 0.0; var cost = 0.0
            bTx.forEach { t ->
                val qty  = t.amount.toDoubleOrNull() ?: return@forEach
                val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
                val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
                sale += sell * qty; cost += buy * qty
            }
            val labor = CsvStorage.loadEmployeesByBranch(context, b.branchId)
                .sumOf { it.salary.toDoubleOrNull() ?: 0.0 }
            profits[b.branchId] = sale - cost - labor
        }

        val totalPositive = profits.values.filter { it > 0.0 }.sum().let { if (it == 0.0) 1.0 else it }

        val result = mutableMapOf<String, BranchFinancials>()
        branches.forEach { b ->
            val bTx = monthTx.filter { it.branchId == b.branchId }
            var sale = 0.0; var cost = 0.0
            bTx.forEach { t ->
                val qty  = t.amount.toDoubleOrNull() ?: return@forEach
                val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
                val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
                sale += sell * qty; cost += buy * qty
            }
            val labor = CsvStorage.loadEmployeesByBranch(context, b.branchId)
                .sumOf { it.salary.toDoubleOrNull() ?: 0.0 }
            val profit = sale - cost - labor
            val share = if (profit > 0.0) profit / totalPositive else 0.0
            result[b.branchId] = BranchFinancials(labor, profit, share)
        }
        value = result
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.writeToUri(context, uri, CsvImportExport.exportBranchesCsv(context))
            }
        }
    }

    var importAppend by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.importBranchesCsv(context, uri, append = importAppend)
                branches = CsvStorage.loadBranches(context)
            }
        }
    }

    LaunchedEffect(navController.currentBackStackEntry) {
        branches = CsvStorage.loadBranches(context)
    }

    val filtered = branches
        .filter { b ->
            if (search.isBlank()) true
            else if (searchByAddress) b.address.contains(search, ignoreCase = true)
            else b.name.contains(search, ignoreCase = true)
        }
        .sortedByDescending { financials.value[it.branchId]?.profitShare ?: 0.0 }

    if (showAddDialog) {
        newName = ""; newAddress = ""
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Branch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newName,    onValueChange = { newName = it },
                        label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newAddress, onValueChange = { newAddress = it },
                        label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = CsvStorage.generateBranchId(context)
                    val name = newName.ifBlank { "Branch #$id" }
                    CsvStorage.saveBranch(context, Branch(id, name, newAddress))
                    branches = CsvStorage.loadBranches(context)
                    showAddDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Branches") },
                actions = {
                    IconButton(onClick = { isSearching = !isSearching }) {
                        Icon(Icons.Default.Search, contentDescription = "Search items")
                    }
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add branch")
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Export CSV") },
                                onClick = {
                                    menuExpanded = false
                                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_TITLE, "branches.csv")
                                    }
                                    exportLauncher.launch(intent)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import CSV (replace)") },
                                onClick = {
                                    menuExpanded = false
                                    importAppend = false
                                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        type = "*/*"
                                        putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain"))
                                    }
                                    importLauncher.launch(intent)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import CSV (append)") },
                                onClick = {
                                    menuExpanded = false
                                    importAppend = true
                                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        type = "*/*"
                                        putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain"))
                                    }
                                    importLauncher.launch(intent)
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = { BottomNavBar(navController) }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (isSearching) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(IntrinsicSize.Min).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        label = { Text(if (searchByAddress) "Search by address" else "Search by name") },
                        modifier = Modifier.fillMaxHeight().weight(1f),
                        singleLine = true
                    )
                    FilterChip(
                        selected = searchByAddress,
                        onClick  = { searchByAddress = !searchByAddress },
                        modifier = Modifier.fillMaxHeight(),
                        label    = { Text(if (searchByAddress) "Search by\naddress" else "Search\nby name") }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered) { b ->
                    val fin = financials.value[b.branchId]
                    Card(modifier = Modifier.fillMaxWidth().clickable {
                        navController.currentBackStackEntry?.savedStateHandle?.set("branch", b)
                        navController.navigate("branch_detail")
                    }) {
                        Column(modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(b.name, style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f))
                                if (fin != null && fin.profitShare > 0.0) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            "%.1f%% of total profit".format(fin.profitShare * 100),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            if (b.address.isNotBlank())
                                Text(b.address, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (fin != null) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    thickness = DividerDefaults.Thickness,
                                    color = DividerDefaults.color
                                )
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Salary costs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("%.2f".format(fin.labor),
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Profit this month",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (fin.profit >= 0.0)
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.error)
                                    Text("%.2f".format(fin.profit),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (fin.profit >= 0.0)
                                            MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
