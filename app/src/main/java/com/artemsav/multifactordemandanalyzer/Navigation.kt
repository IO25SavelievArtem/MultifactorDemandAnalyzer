package com.artemsav.multifactordemandanalyzer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.artemsav.multifactordemandanalyzer.data.Employee
import com.artemsav.multifactordemandanalyzer.data.Transaction
import com.artemsav.multifactordemandanalyzer.data.Item
import com.artemsav.multifactordemandanalyzer.pages.EmployeeAdditionPage
import com.artemsav.multifactordemandanalyzer.pages.ItemAdditionPage
import com.artemsav.multifactordemandanalyzer.pages.TransactionAdditionPage
import com.artemsav.multifactordemandanalyzer.pages.AnalyticsPage
import com.artemsav.multifactordemandanalyzer.pages.BranchAnalysisPage
import com.artemsav.multifactordemandanalyzer.pages.BranchDetailPage
import com.artemsav.multifactordemandanalyzer.pages.BranchesPage
import com.artemsav.multifactordemandanalyzer.pages.CustomersPage
import com.artemsav.multifactordemandanalyzer.pages.HomePage
import com.artemsav.multifactordemandanalyzer.pages.ItemAnalyticsPage
import com.artemsav.multifactordemandanalyzer.pages.ItemsPage
import com.artemsav.multifactordemandanalyzer.pages.LoginRegisterPage
import com.artemsav.multifactordemandanalyzer.pages.TransactionsPage

@Composable
fun Navigation(modifier: Modifier = Modifier, authViewModel: AuthViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "login", builder = {
        composable("login"){
            LoginRegisterPage(modifier, navController, authViewModel)
        }
        composable("home"){
            HomePage(navController, authViewModel)
        }
        composable("transactions"){
            TransactionsPage(navController)
        }
        composable("add_transaction"){
            TransactionAdditionPage(navController)
        }
        composable("edit_transaction"){
            val t = navController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<Transaction>("edit_transaction")
            TransactionAdditionPage(navController, editTransaction = t)
        }
        composable("items"){
            ItemsPage(navController)
        }
        composable("add_item"){
            ItemAdditionPage(navController)
        }
        composable("edit_item"){
            val item = navController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<Item>("edit_item")
            ItemAdditionPage(navController, editItem = item)
        }
        composable("analytics"){
            AnalyticsPage(navController)
        }
        composable("item_analytics"){
            ItemAnalyticsPage(navController)
        }
        composable("customers"){
            CustomersPage(navController)
        }
        composable("branches"){
            BranchesPage(navController)
        }
        composable("branch_detail"){
            BranchDetailPage(navController)
        }
        composable("branch_analysis"){
            BranchAnalysisPage(navController)
        }
        composable("add_employee"){
            EmployeeAdditionPage(navController)
        }
        composable("edit_employee"){
            val e = navController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<Employee>("edit_employee")
            EmployeeAdditionPage(navController, editEmployee = e)
        }
    })
}