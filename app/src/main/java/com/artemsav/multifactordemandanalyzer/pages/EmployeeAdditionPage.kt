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
import com.artemsav.multifactordemandanalyzer.data.Branch
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.Employee

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeAdditionPage(navController: NavController, editEmployee: Employee? = null) {
    val context = LocalContext.current
    val branch  = navController.previousBackStackEntry
        ?.savedStateHandle?.get<Branch>("branch")

    var name       by remember { mutableStateOf(editEmployee?.name ?: "") }
    var profession by remember { mutableStateOf(editEmployee?.profession ?: "") }
    var salary     by remember { mutableStateOf(editEmployee?.salary ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editEmployee == null) "Add Employee" else "Edit Employee") },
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
            OutlinedTextField(value = name, onValueChange = { name = it },
                label = { Text("Full name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = profession, onValueChange = { profession = it },
                label = { Text("Profession") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = salary, onValueChange = { salary = it },
                label = { Text("Salary") }, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    val employee = Employee(
                        employeeId = editEmployee?.employeeId ?: CsvStorage.generateEmployeeId(context),
                        name       = name,
                        profession = profession,
                        salary     = salary,
                        branchId   = editEmployee?.branchId ?: branch?.branchId ?: ""
                    )
                    if (editEmployee == null) CsvStorage.saveEmployee(context, employee)
                    else CsvStorage.updateEmployee(context, employee)
                    navController.popBackStack()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (editEmployee == null) "Save Employee" else "Update Employee")}
        }
    }
}