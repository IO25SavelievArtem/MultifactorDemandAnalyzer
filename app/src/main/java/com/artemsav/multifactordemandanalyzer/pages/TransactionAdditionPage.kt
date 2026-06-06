package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.Transaction
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionAdditionPage(navController: NavController, editTransaction: Transaction? = null) {
    val context = LocalContext.current
    val allItems = remember { CsvStorage.loadItems(context) }
    val allBranches  = remember { CsvStorage.loadBranches(context) }
    val allCustomers = remember { CsvStorage.loadCustomers(context) }

    val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    var date          by remember { mutableStateOf(editTransaction?.date ?: LocalDateTime.now().format(dateFormatter)) }
    var selectedItem  by remember {
        mutableStateOf(allItems.find { it.itemId == editTransaction?.itemId })
    }
    var priceDetailsExpanded by remember { mutableStateOf(editTransaction != null) }
    var sellingPrice  by remember { mutableStateOf(editTransaction?.sellingPrice ?: "") }
    var purchasePrice by remember { mutableStateOf(editTransaction?.purchasePrice ?: "") }
    var amount        by remember { mutableStateOf(editTransaction?.amount ?: "") }
    var itemTags      by remember { mutableStateOf(editTransaction?.itemTags ?: "") }
    var branchId      by remember { mutableStateOf(editTransaction?.branchId ?: "") }
    var customerId    by remember { mutableStateOf(editTransaction?.customerId ?: "") }

    var itemDropdownExpanded by remember { mutableStateOf(false) }
    var itemSearchQuery by remember { mutableStateOf(selectedItem?.name ?: "") }
    var branchSearchQuery by remember { mutableStateOf(
        allBranches.find { it.branchId == editTransaction?.branchId }?.name ?: "") }
    var customerSearchQuery by remember { mutableStateOf(
        allCustomers.find { it.customerId == editTransaction?.customerId }?.name ?: "") }
    var selectedBranch by remember { mutableStateOf(
        allBranches.find { it.branchId == editTransaction?.branchId }) }
    var selectedCustomer by remember { mutableStateOf(
        allCustomers.find { it.customerId == editTransaction?.customerId }) }
    var branchDropdownExpanded by remember { mutableStateOf(false) }
    var customerDropdownExpanded by remember { mutableStateOf(false) }

    val filteredItems = remember(itemSearchQuery, allItems) {
        if (itemSearchQuery.isEmpty()) {
            allItems
        } else {
            allItems.filter { it.name.contains(itemSearchQuery, ignoreCase = true) }
        }
    }
    val filteredBranches  = allBranches.filter {
        it.name.contains(branchSearchQuery, ignoreCase = true) ||
                it.address.contains(branchSearchQuery, ignoreCase = true)
    }
    val filteredCustomers = allCustomers.filter {
        it.name.contains(customerSearchQuery, ignoreCase = true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editTransaction == null) "Add Transaction" else "Edit Transaction") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = date,
                onValueChange = { date = it },
                label = { Text("Date & Time") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = androidx.compose.ui.Alignment.Bottom
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = itemSearchQuery,
                        onValueChange = {
                            itemSearchQuery = it
                            itemDropdownExpanded = true
                            selectedItem = null
                        },
                        label = { Text("Select item") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            if (selectedItem == null) {
                                Text(
                                    text = "✗",
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(end = 8.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Text(
                                    text = "✓",
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    )
                    DropdownMenu(
                        expanded = itemDropdownExpanded && filteredItems.isNotEmpty(),
                        onDismissRequest = { itemDropdownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f),
                        properties = PopupProperties(focusable = false)
                    ) {
                        filteredItems.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.name} (${item.sellingPrice} UAH)") },
                                onClick = {
                                    selectedItem       = item
                                    itemSearchQuery    = item.name
                                    sellingPrice       = item.sellingPrice
                                    purchasePrice      = item.purchasePrice
                                    itemTags           = item.itemTags
                                    itemDropdownExpanded   = false
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { priceDetailsExpanded = !priceDetailsExpanded },
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.width(36.dp).height(56.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(if (priceDetailsExpanded) "v" else ">")
                }
            }
            AnimatedVisibility(visible = priceDetailsExpanded) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Item details",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = sellingPrice,
                            onValueChange = { sellingPrice = it },
                            label = { Text("Selling Price") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = purchasePrice,
                            onValueChange = { purchasePrice = it },
                            label = { Text("Purchase Price") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = itemTags,
                            onValueChange = { itemTags = it },
                            label = { Text("Tags (comma separated)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            OutlinedTextField(
                    value = amount,
            onValueChange = { amount = it },
            label = { Text("Item Amount") },
            modifier = Modifier.fillMaxWidth()
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = branchSearchQuery,
                    onValueChange = {
                        branchSearchQuery = it
                        branchDropdownExpanded = true
                        if (it.isEmpty()) selectedBranch = null
                    },
                    label = { Text("Branch") },
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        if (selectedBranch != null) {
                            Text("✓", color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                )
                DropdownMenu(
                    expanded = branchDropdownExpanded && filteredBranches.isNotEmpty(),
                    onDismissRequest = { branchDropdownExpanded = false },
                    properties = PopupProperties(focusable = false)
                ) {
                    filteredBranches.forEach { branch ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(branch.name, style = MaterialTheme.typography.bodyMedium)
                                    if (branch.address.isNotBlank())
                                        Text(branch.address, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            onClick = {
                                selectedBranch = branch
                                branchSearchQuery = branch.name
                                branchDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = customerSearchQuery,
                    onValueChange = {
                        customerSearchQuery = it
                        customerDropdownExpanded = true
                        if (it.isEmpty()) selectedCustomer = null
                    },
                    label = { Text("Customer") },
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        if (selectedCustomer != null) {
                            Text("✓", color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                )
                DropdownMenu(
                    expanded = customerDropdownExpanded,
                    onDismissRequest = { customerDropdownExpanded = false },
                    properties = PopupProperties(focusable = false)
                ) {
                    filteredCustomers.forEach { customer ->
                        DropdownMenuItem(
                            text    = { Text(customer.name) },
                            onClick = {
                                selectedCustomer = customer
                                customerSearchQuery = customer.name
                                customerDropdownExpanded = false
                            }
                        )
                    }
                    if (customerSearchQuery.isNotBlank()) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text("+ Add \"$customerSearchQuery\" as new customer",
                                    color = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                val newId   = CsvStorage.generateCustomerId(context)
                                val newCust = com.artemsav.multifactordemandanalyzer.data.Customer(
                                    newId, customerSearchQuery)
                                CsvStorage.saveCustomer(context, newCust)
                                selectedCustomer = newCust
                                customerDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val t = Transaction(
                        orderId       = editTransaction?.orderId ?: CsvStorage.generateTransactionId(context),
                        date          = date,
                        itemId        = selectedItem?.itemId ?: editTransaction?.itemId ?: "",
                        sellingPrice  = sellingPrice,
                        purchasePrice = purchasePrice,
                        amount        = amount,
                        itemTags      = itemTags,
                        branchId       = branchId,
                        customerId        = customerId
                    )
                    if (editTransaction == null) CsvStorage.saveTransaction(context, t)
                    else CsvStorage.updateTransaction(context, t)
                    navController.popBackStack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (editTransaction == null) "Save Transaction" else "Update Transaction")
            }
        }
    }
}