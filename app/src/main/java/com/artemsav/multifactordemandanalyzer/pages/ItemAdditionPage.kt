package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.Item

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemAdditionPage(navController: NavController, editItem: Item? = null) {
    val context = LocalContext.current

    var name          by remember { mutableStateOf(editItem?.name ?: "") }
    var sellingPrice  by remember { mutableStateOf(editItem?.sellingPrice ?: "0.00") }
    var purchasePrice by remember { mutableStateOf(editItem?.purchasePrice ?: "0.00") }
    var itemTags      by remember { mutableStateOf(editItem?.itemTags ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editItem == null) "Add Item" else "Edit Item") },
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
            OutlinedTextField(value = name,          onValueChange = { name = it },          label = { Text("Name") },           modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = sellingPrice,  onValueChange = { sellingPrice = it },  label = { Text("Selling Price") },  modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text("Purchase Price") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = itemTags,
                onValueChange = { itemTags = it },
                label = { Text("Tags (comma separated)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val item = Item(
                        itemId        = editItem?.itemId ?: CsvStorage.generateItemId(context),
                        name          = name,
                        sellingPrice  = sellingPrice,
                        purchasePrice = purchasePrice,
                        itemTags      = itemTags
                    )
                    if (editItem == null) CsvStorage.saveItem(context, item)
                    else CsvStorage.updateItem(context, item)
                    navController.popBackStack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (editItem == null) "Save Item" else "Update Item")
            }
        }
    }
}