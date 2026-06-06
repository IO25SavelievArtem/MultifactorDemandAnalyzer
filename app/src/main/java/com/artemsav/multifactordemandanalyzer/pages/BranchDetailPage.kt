package com.artemsav.multifactordemandanalyzer.pages

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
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
import com.artemsav.multifactordemandanalyzer.data.Employee
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchDetailPage(navController: NavController) {
    val context = LocalContext.current
    val branch  = navController.previousBackStackEntry?.savedStateHandle?.get<Branch>("branch")
        ?: return

    var currentBranch by remember { mutableStateOf(branch) }
    var isEditing     by remember { mutableStateOf(false) }
    var editName      by remember { mutableStateOf(branch.name) }
    var editAddress   by remember { mutableStateOf(branch.address) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val branchStats = produceState<Triple<Double,Double,Double>?>(null, currentBranch.branchId) {
        val tx = CsvStorage.loadTransactions(context)
            .filter { it.branchId == currentBranch.branchId }
        val currentMonth = YearMonth.now()
        val monthTx = tx.filter { AnalyticsEngine.parseMonth(it.date) == currentMonth }
        var sale = 0.0; var cost = 0.0
        monthTx.forEach { t ->
            val qty  = t.amount.toDoubleOrNull() ?: return@forEach
            val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
            sale += sell * qty; cost += buy * qty
        }
        val labor = CsvStorage.loadEmployeesByBranch(context, currentBranch.branchId)
            .sumOf { it.salary.toDoubleOrNull() ?: 0.0 }
        value = Triple(sale, cost, labor)
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title   = { Text("Remove ${currentBranch.name}") },
            confirmButton = { TextButton(onClick = {
                showDeleteDialog = false
                CsvStorage.deleteBranch(context, currentBranch.branchId)
                navController.popBackStack()
            }) {
                Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentBranch.name) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            navController.currentBackStackEntry
                                ?.savedStateHandle?.set("branch", currentBranch)
                            navController.navigate("branch_analysis")
                        }
                    ) {
                        Icon(
                            Icons.Default.Analytics,
                            contentDescription = "Branch Analysis",
                            tint = MaterialTheme.colorScheme.primary
                        )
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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isEditing) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(currentBranch.name, style = MaterialTheme.typography.titleMedium)
                                    if (currentBranch.address.isNotBlank())
                                        Text(currentBranch.address, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    editName = currentBranch.name
                                    editAddress = currentBranch.address
                                    isEditing = true
                                }) { Text("Edit") }
                                TextButton(onClick = {
                                    showDeleteDialog = true
                                }) { Text("×", color = MaterialTheme.colorScheme.error) }
                            }
                        } else {
                            OutlinedTextField(value = editName, onValueChange = { editName = it },
                                label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = editAddress, onValueChange = { editAddress = it },
                                label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { isEditing = false }) { Text("Cancel") }
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = {
                                    val updated = currentBranch.copy(name = editName, address = editAddress)
                                    CsvStorage.updateBranch(context, updated)
                                    currentBranch = updated
                                    isEditing = false
                                }) { Text("Save") }
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("This Month", style = MaterialTheme.typography.titleMedium)
                        val stats = branchStats.value
                        if (stats == null) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            val (sale, cost, labor) = stats
                            BranchStatRow("Total sales amount",   sale)
                            BranchStatRow("Total purchase cost",  cost)
                            BranchStatRow("Total labor costs",    labor)
                            BranchStatRow("Total profit amount",  sale - cost - labor)
                        }
                    }
                }
            }

            item {
                EmployeesCard(context, navController, currentBranch)
            }
        }
    }
}

@Composable
private fun BranchStatRow(label: String, value: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label); Text("%.2f".format(value))
    }
}

@Composable
private fun EmployeesCard(context : Context, navController: NavController, currentBranch: Branch){
    var employees     by remember { mutableStateOf<List<Employee>>(emptyList()) }
    var moreExpanded  by remember { mutableStateOf(false) }

    LaunchedEffect(navController.currentBackStackEntry) {
        employees = CsvStorage.loadEmployeesByBranch(context, currentBranch.branchId)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.writeToUri(context, uri, CsvImportExport.exportEmployeesByBranchCsv(context, currentBranch.branchId))
            }
        }
    }

    var importAppend by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.importEmployeesToBranchCsv(context, uri, currentBranch.branchId, append = importAppend)
                employees = CsvStorage.loadEmployeesByBranch(context, currentBranch.branchId)
            }
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Employees", style = MaterialTheme.typography.titleMedium)
                Row {
                    IconButton(onClick = {
                        navController.currentBackStackEntry
                            ?.savedStateHandle?.set("branch", currentBranch)
                        navController.navigate("add_employee")
                    }) { Icon(Icons.Default.Add, contentDescription = "Add employee") }

                    Box {
                        IconButton(onClick = { moreExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                            DropdownMenuItem(text = { Text("Export CSV") }, onClick = {
                                moreExpanded = false
                                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_TITLE, "employees_${currentBranch.branchId}.csv")
                                }
                                exportLauncher.launch(intent)
                            })
                            DropdownMenuItem(text = { Text("Import CSV (replace)") }, onClick = {
                                moreExpanded = false; importAppend = false
                                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    type = "*/*"
                                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/csv", "text/comma-separated-values", "application/csv","text/plain"))
                                }
                                importLauncher.launch(intent)
                            })
                            DropdownMenuItem(text = { Text("Import CSV (append)") }, onClick = {
                                moreExpanded = false; importAppend = true
                                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    type = "*/*"
                                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/csv", "text/comma-separated-values", "application/csv","text/plain"))
                                }
                                importLauncher.launch(intent)
                            })
                        }
                    }
                }
            }

            if (employees.isEmpty()) {
                Text("No employees", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            } else {
                employees.forEach { e ->
                    EmployeeRow(e, navController, onDelete = {
                        CsvStorage.deleteEmployee(context, e.employeeId)
                        employees = CsvStorage.loadEmployeesByBranch(context, currentBranch.branchId)
                    })
                }
            }
        }
    }
}

@Composable
private fun EmployeeRow(e: Employee, navController: NavController, onDelete: () -> Unit) {
    var showDelete by remember { mutableStateOf(false) }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Remove ${e.name}?") },
            confirmButton = { TextButton(onClick = { onDelete(); showDelete = false }) {
                Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } }
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.name, style = MaterialTheme.typography.bodyMedium)
            Text("${e.profession}  ·  ${e.salary}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = {
            navController.currentBackStackEntry?.savedStateHandle?.set("edit_employee", e)
            navController.navigate("edit_employee")
        }) {
            Text("Edit")
        }
        TextButton(onClick = { showDelete = true }) {
            Text("×", color = MaterialTheme.colorScheme.error)
        }
    }
}