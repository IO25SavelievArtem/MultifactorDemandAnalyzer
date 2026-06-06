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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.data.CsvImportExport
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.Customer
import com.artemsav.multifactordemandanalyzer.ui.BottomNavBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersPage(navController: NavController) {
    val context   = LocalContext.current
    var customers by remember { mutableStateOf<List<Customer>>(emptyList()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selected  by remember { mutableStateOf<Customer?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newName   by remember { mutableStateOf("") }
    var isSearching      by remember { mutableStateOf(false) }
    var searchQuery      by remember { mutableStateOf("") }

    val displayedCustomers = remember(customers, searchQuery) {
        var result = customers.toList()

        if (searchQuery.isNotBlank()) {
            result = result.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }
        result
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.writeToUri(context, uri, CsvImportExport.exportCustomersCsv(context))
            }
        }
    }

    var importAppend by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.importCustomersCsv(context, uri, append = importAppend)
                customers = CsvStorage.loadCustomers(context)
            }
        }
    }

    LaunchedEffect(navController.currentBackStackEntry) {
        customers = CsvStorage.loadCustomers(context)
    }

    if (showAddDialog || selected != null) {
        val isEdit = selected != null
        if (!isEdit) newName = ""
        AlertDialog(
            onDismissRequest = { showAddDialog = false; selected = null },
            title = { Text(if (isEdit) "Edit Customer" else "Add Customer") },
            text = {
                OutlinedTextField(
                    value         = if (isEdit) selected!!.name else newName,
                    onValueChange = { v -> if (isEdit) selected = selected!!.copy(name = v) else newName = v },
                    label         = { Text("Full name") },
                    modifier      = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (isEdit) {
                        CsvStorage.updateCustomer(context, selected!!)
                    } else {
                        CsvStorage.saveCustomer(context, Customer(CsvStorage.generateCustomerId(context), newName))
                    }
                    customers = CsvStorage.loadCustomers(context)
                    showAddDialog = false; selected = null
                }) { Text("Save") }
            },
            dismissButton = {
                if (isEdit) {
                    TextButton(onClick = {
                        CsvStorage.deleteCustomer(context, selected!!.customerId)
                        customers = CsvStorage.loadCustomers(context)
                        selected = null
                    }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                } else {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSearching) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search for customer...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Customers")
                        }
                    }
                },
                actions = {
                    if (isSearching) {
                        IconButton(onClick = {
                            isSearching = false
                            searchQuery = ""
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close search")
                        }
                    } else {
                        IconButton(onClick = { isSearching = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Search customers")
                        }
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Add customer")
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
                                            putExtra(Intent.EXTRA_TITLE, "customers.csv")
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
                }
            )
        },
        bottomBar = { BottomNavBar(navController) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(displayedCustomers) { c ->
                Card(modifier = Modifier.fillMaxWidth().clickable { selected = c }) {
                    Text(
                        text     = c.name,
                        modifier = Modifier.padding(14.dp),
                        style    = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}