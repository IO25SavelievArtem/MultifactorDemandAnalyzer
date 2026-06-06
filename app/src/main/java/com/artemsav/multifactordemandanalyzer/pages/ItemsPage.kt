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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.data.CsvImportExport
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.Item
import com.artemsav.multifactordemandanalyzer.ui.BottomNavBar

enum class SortOption(val label: String) {
    AZ("Alphabetical (A-Z)"),
    ZA("Alphabetical (Z-A)"),
    NEWEST("Newest"),
    OLDEST("Oldest")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemsPage(navController: NavController) {
    val context = LocalContext.current
    var items        by remember { mutableStateOf<List<Item>>(emptyList()) }
    var selectedItem by remember { mutableStateOf<Item?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    var isSearching      by remember { mutableStateOf(false) }
    var searchQuery      by remember { mutableStateOf("") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortOption       by remember { mutableStateOf(SortOption.AZ) }

    val displayedItems = remember(items, searchQuery, sortOption) {
        var result = items.toList()

        if (searchQuery.isNotBlank()) {
            result = result.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }

        result = when (sortOption) {
            SortOption.AZ -> result.sortedBy { it.name.lowercase() }
            SortOption.ZA -> result.sortedByDescending { it.name.lowercase() }
            SortOption.NEWEST -> result.reversed()
            SortOption.OLDEST -> result
        }
        result
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.writeToUri(context, uri, CsvImportExport.exportItemsCsv(context))
            }
        }
    }

    var importAppend by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                CsvImportExport.importItemsCsv(context, uri, append = importAppend)
                items = CsvStorage.loadItems(context)
            }
        }
    }

    LaunchedEffect(navController.currentBackStackEntry) {
        items = CsvStorage.loadItems(context)
    }

    if (selectedItem != null) {
        EditItemSheet(
            item = selectedItem!!,
            onDismiss = { selectedItem = null },
            onEdit = { item ->
                selectedItem = null
                navController.currentBackStackEntry?.savedStateHandle?.set("edit_item", item)
                navController.navigate("edit_item")
            },
            onDelete = { item ->
                CsvStorage.deleteItem(context, item.itemId)
                items = CsvStorage.loadItems(context)
                selectedItem = null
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
                            placeholder = { Text("Search for item...") },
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
                            Text("Items")
                            Box {
                                IconButton(onClick = { sortMenuExpanded = true }) {
                                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort items")
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false }
                                ) {
                                    SortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = {
                                                sortOption = option
                                                sortMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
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
                            Icon(Icons.Default.Search, contentDescription = "Search items")
                        }
                        IconButton(onClick = { navController.navigate("add_item") }) {
                            Icon(Icons.Default.Add, contentDescription = "Add item")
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
                                            putExtra(Intent.EXTRA_TITLE, "items.csv")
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(displayedItems) { item ->
                ItemCard(
                    item = item,
                    onClick = { selectedItem = item },
                    onAnalyticsClick = {
                        navController.currentBackStackEntry?.savedStateHandle?.set("analytics_item", item)
                        navController.navigate("item_analytics")
                    }
                )
            }
        }
    }
}

@Composable
fun ItemCard(item: Item, onClick: () -> Unit, onAnalyticsClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Text("Selling: ${item.sellingPrice}  |  Purchase: ${item.purchasePrice}")
                if (item.itemTags.isNotBlank()) Text("Tags: ${item.itemTags}")
            }
            IconButton(onClick = onAnalyticsClick) {
                Icon(Icons.Filled.Analytics, contentDescription = "Analytics", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun EditItemSheet(item: Item, onDismiss: () -> Unit, onEdit: (Item) -> Unit, onDelete: (Item) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Selling: ${item.sellingPrice}")
                Text("Purchase: ${item.purchasePrice}")
                if (item.itemTags.isNotBlank()) Text("Tags: ${item.itemTags}")
            }
        },
        confirmButton = { TextButton(onClick = { onEdit(item) }) { Text("Edit") } },
        dismissButton = { TextButton(onClick = { onDelete(item) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }
    )
}