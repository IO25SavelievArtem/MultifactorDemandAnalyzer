package com.artemsav.multifactordemandanalyzer.data

import android.content.Context
import android.net.Uri
import kotlin.text.appendLine

object CsvImportExport {

    fun exportTransactionsCsv(context: Context): String {
        val transactions = CsvStorage.loadTransactions(context).reversed()
        val sb = StringBuilder("ORDER_ID,DATE,ITEM_ID,SELLING_PRICE,PURCHASE_PRICE,AMOUNT,ITEM_TAGS,PLACE_ID,USER_ID\n")
        transactions.forEach { t ->
            val row = listOf(t.orderId, t.date, t.itemId, t.sellingPrice,
                t.purchasePrice, t.amount, t.itemTags, t.branchId, t.customerId)
                .joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun exportItemsCsv(context: Context): String {
        val items = CsvStorage.loadItems(context)
        val sb = StringBuilder("ITEM_ID,NAME,SELLING_PRICE,PURCHASE_PRICE,ITEM_TAGS\n")
        items.forEach { i ->
            val row = listOf(i.itemId, i.name, i.sellingPrice, i.purchasePrice, i.itemTags)
                .joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun exportCustomersCsv(context: Context): String {
        val customers = CsvStorage.loadCustomers(context)
        val sb = StringBuilder("CUSTOMER_ID,CUSTOMER_NAME\n")
        customers.forEach { c ->
            val row = listOf(c.customerId, c.name)
                .joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun exportBranchesCsv(context: Context): String {
        val branches = CsvStorage.loadBranches(context)
        val sb = StringBuilder("BRANCH_ID,BRANCH_NAME,BRANCH_ADDRESS\n")
        branches.forEach { b ->
            val row = listOf(b.branchId, b.name, b.address)
                .joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun exportEmployeesCsv(context: Context): String {
        val employees = CsvStorage.loadEmployees(context)
        val sb = StringBuilder("EMPLOYEE_ID,EMPLOYEE_NAME,EMPLOYEE_PROF,EMPLOYEE_PRICE,BRANCH_ID\n")
        employees.forEach { e ->
            val row = listOf(e.employeeId, e.name, e.profession, e.salary,e.branchId)
                .joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun exportEmployeesByBranchCsv(context: Context, branchId: String): String {
        val employees = CsvStorage.loadEmployeesByBranch(context, branchId)
        val sb = StringBuilder("EMPLOYEE_ID,EMPLOYEE_NAME,EMPLOYEE_PROF,EMPLOYEE_PRICE,BRANCH_ID\n")
        employees.forEach { e ->
            val row = listOf(e.employeeId, e.name, e.profession, e.salary,e.branchId)
                .joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun writeToUri(context: Context, uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray())
        }
    }

    fun importTransactionsCsv(context: Context, uri: Uri, append: Boolean = false) {
        val lines = readLines(context, uri)
        if (!append) {
            val file = java.io.File(UserContext.dataDir(context), "transactions.csv")
            file.writeText("ORDER_ID,DATE,ITEM_ID,SELLING_PRICE,PURCHASE_PRICE,AMOUNT,ITEM_TAGS,PLACE_ID,USER_ID\n")
        }
        val newTx = lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val c = csvParseLine(line)
            Transaction(
                orderId       = c.getOrElse(0) { CsvStorage.generateTransactionId(context) },
                date          = c.getOrElse(1) { "" },
                itemId        = c.getOrElse(2) { "" },
                sellingPrice  = c.getOrElse(3) { "" },
                purchasePrice = c.getOrElse(4) { "" },
                amount        = c.getOrElse(5) { "" },
                itemTags      = c.getOrElse(6) { "" },
                branchId      = c.getOrElse(7) { "" },
                customerId    = c.getOrElse(8) { "" }
            )
        }
        newTx.forEach { CsvStorage.saveTransaction(context, it) }
        TrendCache.invalidateAll(context)
        AnalyticsCache.invalidate(context)
    }

    fun importItemsCsv(context: Context, uri: Uri, append: Boolean = false) {
        val lines = readLines(context, uri)
        if (!append) {
            val file = java.io.File(UserContext.dataDir(context), "items.csv")
            file.writeText("ITEM_ID,NAME,SELLING_PRICE,PURCHASE_PRICE,ITEM_TAGS\n")
        }
        val newItems = lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val c = csvParseLine(line)
            Item(
                itemId        = c.getOrElse(0) { CsvStorage.generateItemId(context) },
                name          = c.getOrElse(1) { "" },
                sellingPrice  = c.getOrElse(2) { "" },
                purchasePrice = c.getOrElse(3) { "" },
                itemTags      = c.getOrElse(4) { "" }
            )
        }
        newItems.forEach { CsvStorage.saveItem(context, it) }
        AnalyticsCache.invalidate(context)
    }

    fun importCustomersCsv(context: Context, uri: Uri, append: Boolean = false) {
        val lines = readLines(context, uri)
        val newCustomers = lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val c = csvParseLine(line)
            Customer(
                customerId = c.getOrElse(0) { CsvStorage.generateCustomerId(context) },
                name       = c.getOrElse(1) { "" }
            )
        }
        if (!append) {
            val file = java.io.File(UserContext.dataDir(context), "customers.csv")
            file.writeText("CUSTOMER_ID,CUSTOMER_NAME\n")
            newCustomers.forEach { CsvStorage.saveCustomer(context, it) }
        } else {
            newCustomers.forEach { CsvStorage.saveCustomer(context, it) }
        }
    }

    fun importBranchesCsv(context: Context, uri: Uri, append: Boolean = false) {
        val lines = readLines(context, uri)
        if (!append) {
            val file = java.io.File(UserContext.dataDir(context), "branches.csv")
            file.writeText("BRANCH_ID,BRANCH_NAME,BRANCH_ADDRESS\n")
        }
        val newBranches = lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val b = csvParseLine(line)
            Branch(
                branchId = b.getOrElse(0) { CsvStorage.generateItemId(context) },
                name     = b.getOrElse(1) { "" },
                address  = b.getOrElse(2) { "" }
            )
        }
        newBranches.forEach { CsvStorage.saveBranch(context, it) }
    }

    fun importEmployeesToBranchCsv(context: Context, uri: Uri, branchId: String, append: Boolean = false) {
        val lines = readLines(context, uri)
        if (!append) {
            val employees = CsvStorage.loadEmployeesByBranch(context, branchId)
            employees.forEach { CsvStorage.deleteEmployee(context, it.employeeId) }
        }
        val newEmployees = lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val e = line.split(",")
            Employee(
                employeeId = e.getOrElse(0) { CsvStorage.generateEmployeeId(context) },
                name       = e.getOrElse(1) { "" },
                profession = e.getOrElse(2) { "" },
                salary     = e.getOrElse(3) { "" },
                branchId   = branchId)
        }
        newEmployees.forEach { CsvStorage.saveEmployee(context, it) }
    }

    private fun readLines(context: Context, uri: Uri): List<String> {
        return context.contentResolver.openInputStream(uri)
            ?.bufferedReader()
            ?.readLines() ?: emptyList()
    }
}