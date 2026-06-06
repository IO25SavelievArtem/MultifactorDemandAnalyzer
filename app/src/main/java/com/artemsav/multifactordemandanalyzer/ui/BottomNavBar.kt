package com.artemsav.multifactordemandanalyzer.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState

@Composable
fun BottomNavBar(navController: NavController) {
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    NavigationBar {
        NavigationBarItem(
            selected = currentRoute == "home",
            onClick = { if (currentRoute != "home") navController.navigate("home") },
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
            label = { Text("Home") }
        )
        NavigationBarItem(
            selected = currentRoute == "transactions",
            onClick = { if (currentRoute != "transactions") navController.navigate("transactions") },
            icon = { Icon(Icons.Default.ShoppingCart, contentDescription = "Transactions") },
            label = { Text("Transactions") }
        )
        NavigationBarItem(
            selected = currentRoute == "items",
            onClick = { if (currentRoute != "items") navController.navigate("items") },
            icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Items") },
            label = { Text("Items") }
        )
        NavigationBarItem(
            selected = currentRoute == "customers",
            onClick  = { if (currentRoute != "customers") navController.navigate("customers") },
            icon     = { Icon(Icons.Default.People, contentDescription = "Customers") },
            label    = { Text("Customers") }
        )
        NavigationBarItem(
            selected = currentRoute == "branches",
            onClick  = { if (currentRoute != "branches") navController.navigate("branches") },
            icon     = { Icon(Icons.Default.Store, contentDescription = "Branches") },
            label    = { Text("Branches") }
        )
        NavigationBarItem(
            selected = currentRoute == "analytics",
            onClick = { if (currentRoute != "analytics") navController.navigate("analytics") },
            icon = { Icon(Icons.Default.Analytics, contentDescription = "Analytics") },
            label = { Text("Analytics") }
        )
    }
}