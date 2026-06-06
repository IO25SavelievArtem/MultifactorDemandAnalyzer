package com.artemsav.multifactordemandanalyzer.pages

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.MoreVert
import com.artemsav.multifactordemandanalyzer.data.CsvImportExport
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.Transaction
import com.artemsav.multifactordemandanalyzer.ui.BottomNavBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsPage(navController: NavController) {
    val context = LocalContext.current
    var transactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var allItems     = remember { CsvStorage.loadItems(context) }
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(navController.currentBackStackEntry) {
        transactions = CsvStorage.loadTransactions(context)
        allItems = CsvStorage.loadItems(context)
    }

    if (selectedTransaction != null) {
        val t = selectedTransaction!!
        AlertDialog(
            onDismissRequest = { selectedTransaction = null },
            title = { Text("Transaction ${t.orderId}") },
            text = {
                val itemName = allItems.find { it.itemId == t.itemId }?.name ?: t.itemId
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Date: ${t.date}")
                    Text("Branch: ${t.branchId}  |  User: ${t.branchId}")
                    Text("Item: $itemName")
                    Text("Amount: ${t.amount}")
                    Text("Selling: ${t.sellingPrice}  |  Purchase: ${t.purchasePrice}")
                    if (t.itemTags.isNotBlank()) Text("Tags: ${t.itemTags}")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    navController.currentBackStackEntry
                        ?.savedStateHandle
                        ?.set("edit_transaction", selectedTransaction)
                    selectedTransaction = null
                    navController.navigate("edit_transaction")
                }) { Text("Edit") }
            },
            dismissButton = {
                TextButton(onClick = {
                    CsvStorage.deleteTransaction(context, t.orderId)
                    transactions = CsvStorage.loadTransactions(context)
                    selectedTransaction = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        )
    }


    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.writeToUri(context, uri, CsvImportExport.exportTransactionsCsv(context))
            }
        }
    }

    var importAppend by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.importTransactionsCsv(context, uri, append = importAppend)
                transactions = CsvStorage.loadTransactions(context)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transactions") },
                actions = {
                    IconButton(onClick = { navController.navigate("add_transaction") }) {
                        Icon(Icons.Default.Add, contentDescription = "Add transaction")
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
                                        putExtra(Intent.EXTRA_TITLE, "transactions.csv")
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
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(transactions) { t ->
                val itemName = allItems.find { it.itemId == t.itemId }?.name ?: t.itemId
                TransactionCard(t, itemName, onClick = { selectedTransaction = t })
            }
        }
    }
}

@Composable
fun TransactionCard(t: Transaction, itemName: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(t.date, style = MaterialTheme.typography.titleSmall)
            Text("$itemName  (${t.amount}x)")
            Text("Selling: ${t.sellingPrice}  |  Purchase: ${t.purchasePrice}")
            if (t.branchId.isNotBlank()) Text("Branch: ${t.branchId}")
        }
    }
}