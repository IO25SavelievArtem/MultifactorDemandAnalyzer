package com.artemsav.multifactordemandanalyzer.data

import android.content.Context
import java.io.File


data class Transaction(
    val orderId: String,
    val date: String,
    val itemId: String,
    val sellingPrice: String,
    val purchasePrice: String,
    val amount: String,
    val itemTags: String,
    val branchId: String,
    val customerId: String
) : java.io.Serializable

data class Item(
    val itemId: String,
    val name: String,
    val sellingPrice: String,
    val purchasePrice: String,
    val itemTags: String
) : java.io.Serializable

data class Customer(
    val customerId: String,
    val name: String
) : java.io.Serializable

data class Branch(
    val branchId: String,
    val name: String,
    val address: String
) : java.io.Serializable

data class Employee(
    val employeeId: String,
    val name: String,
    val profession: String,
    val salary: String,
    val branchId: String
) : java.io.Serializable


fun csvEscape(value: String): String {
    return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
        "\"${value.replace("\"", "\"\"")}\""
    } else {
        value
    }
}

fun csvParseLine(line: String): List<String> {
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    var i = 0

    while (i < line.length) {
        val c = line[i]
        if (c == '"') {
            if (!inQuotes) {
                inQuotes = true
            } else if (i + 1 < line.length && line[i + 1] == '"') {
                current.append('"')
                i++
            } else {
                inQuotes = false
            }
        } else if (c == ',' && !inQuotes) {
            result.add(current.toString())
            current.clear()
        } else {
            current.append(c)
        }
        i++
    }

    result.add(current.toString())
    return result
}


private fun load(file: File): List<List<String>> {
    if (!file.exists()) return emptyList()
    return file.readLines()
        .drop(1)
        .filter { it.isNotBlank() }
        .map { csvParseLine(it) }
}

private fun append(file: File, header: String, fields: List<String>) {
    if (!file.exists()) file.writeText("$header\n")
    file.appendText(fields.joinToString(",") { csvEscape(it) } + "\n")
}

private fun updateLine(file: File, id: String, newFields: List<String>) {
    val lines = file.readLines()
    val header = lines.first()
    val newLines = lines.drop(1).filter { it.isNotBlank() }.map { line ->
        val cols = csvParseLine(line)
        if (cols.getOrElse(0) { "" } == id)
            newFields.joinToString(",") { csvEscape(it) }
        else
            line
    }
    file.writeText((listOf(header) + newLines).joinToString("\n") + "\n")
}

private fun deleteLine(file: File, id: String) {
    val lines = file.readLines()
    val header = lines.first()
    val newLines = lines.drop(1).filter { line ->
        line.isNotBlank() && csvParseLine(line).getOrElse(0) { "" } != id
    }
    file.writeText((listOf(header) + newLines).joinToString("\n") + "\n")
}

private fun nextId(file: File): String {
    if (!file.exists()) return "1"
    val lastId = file.readLines()
        .drop(1)
        .lastOrNull { it.isNotBlank() }
        ?.let { csvParseLine(it).getOrElse(0) { "" }.toIntOrNull() }
        ?: 0
    return (lastId + 1).toString()
}


object CsvStorage {

    private fun transactionsFile(context: Context) =
        File(UserContext.dataDir(context), "transactions.csv")

    private fun itemsFile(context: Context) =
        File(UserContext.dataDir(context), "items.csv")

    private fun customersFile(context: Context) =
        File(UserContext.dataDir(context), "customers.csv")

    private fun branchesFile(context: Context) =
        File(UserContext.dataDir(context), "branches.csv")

    private fun employeesFile(context: Context) =
        File(UserContext.dataDir(context), "employees.csv")


    fun generateTransactionId(context: Context) = nextId(transactionsFile(context))

    fun saveTransaction(context: Context, t: Transaction) {
        append(
            file = transactionsFile(context),
            header = "ORDER_ID,DATE,ITEM_ID,SELLING_PRICE,PURCHASE_PRICE,AMOUNT,ITEM_TAGS,PLACE_ID,USER_ID",
            fields = listOf(t.orderId, t.date, t.itemId, t.sellingPrice, t.purchasePrice, t.amount, t.itemTags, t.branchId, t.customerId)
        )
        AnalyticsEngine.parseMonth(t.date)?.let { TrendCache.markDirty(context, it) }
        AnalyticsCache.invalidate(context)
    }

    fun loadTransactions(context: Context): List<Transaction> =
        load(transactionsFile(context)).map { c ->
            Transaction(
                orderId       = c.getOrElse(0) { "" },
                date          = c.getOrElse(1) { "" },
                itemId        = c.getOrElse(2) { "" },
                sellingPrice  = c.getOrElse(3) { "" },
                purchasePrice = c.getOrElse(4) { "" },
                amount        = c.getOrElse(5) { "" },
                itemTags      = c.getOrElse(6) { "" },
                branchId      = c.getOrElse(7) { "" },
                customerId    = c.getOrElse(8) { "" }
            )
        }.reversed()

    fun updateTransaction(context: Context, updated: Transaction) {
        updateLine(
            file = transactionsFile(context),
            id = updated.orderId,
            newFields = listOf(updated.orderId, updated.date, updated.itemId, updated.sellingPrice, updated.purchasePrice, updated.amount, updated.itemTags, updated.branchId, updated.customerId)
        )
        AnalyticsEngine.parseMonth(updated.date)?.let { TrendCache.markDirty(context, it) }
        AnalyticsCache.invalidate(context)
    }

    fun deleteTransaction(context: Context, orderId: String) {
        deleteLine(transactionsFile(context), orderId)
        TrendCache.invalidateAll(context)
        AnalyticsCache.invalidate(context)
    }


    fun generateItemId(context: Context) = nextId(itemsFile(context))

    fun saveItem(context: Context, i: Item) {
        append(
            file = itemsFile(context),
            header = "ITEM_ID,NAME,SELLING_PRICE,PURCHASE_PRICE,ITEM_TAGS",
            fields = listOf(i.itemId, i.name, i.sellingPrice, i.purchasePrice, i.itemTags)
        )
        AnalyticsCache.invalidate(context)
    }

    fun loadItems(context: Context): List<Item> =
        load(itemsFile(context)).map { c ->
            Item(
                itemId        = c.getOrElse(0) { "" },
                name          = c.getOrElse(1) { "" },
                sellingPrice  = c.getOrElse(2) { "" },
                purchasePrice = c.getOrElse(3) { "" },
                itemTags      = c.getOrElse(4) { "" }
            )
        }

    fun updateItem(context: Context, updated: Item) {
        updateLine(
            file = itemsFile(context),
            id = updated.itemId,
            newFields = listOf(updated.itemId, updated.name, updated.sellingPrice, updated.purchasePrice, updated.itemTags)
        )
        AnalyticsCache.invalidate(context)
    }

    fun deleteItem(context: Context, itemId: String) {
        deleteLine(itemsFile(context), itemId)
        AnalyticsCache.invalidate(context)
    }


    fun generateCustomerId(context: Context) = nextId(customersFile(context))

    fun saveCustomer(context: Context, c: Customer) {
        append(
            file = customersFile(context),
            header = "CUSTOMER_ID,CUSTOMER_NAME",
            fields = listOf(c.customerId, c.name)
        )
    }

    fun loadCustomers(context: Context): List<Customer> =
        load(customersFile(context)).map { c ->
            Customer(c.getOrElse(0) { "" }, c.getOrElse(1) { "" })
        }

    fun updateCustomer(context: Context, updated: Customer) {
        updateLine(
            file = customersFile(context),
            id = updated.customerId,
            newFields = listOf(updated.customerId, updated.name)
        )
    }

    fun deleteCustomer(context: Context, customerId: String) =
        deleteLine(customersFile(context), customerId)


    fun generateBranchId(context: Context) = nextId(branchesFile(context))

    fun saveBranch(context: Context, b: Branch) {
        append(
            file = branchesFile(context),
            header = "BRANCH_ID,BRANCH_NAME,BRANCH_ADDRESS",
            fields = listOf(b.branchId, b.name, b.address)
        )
    }

    fun loadBranches(context: Context): List<Branch> =
        load(branchesFile(context)).map { c ->
            Branch(c.getOrElse(0) { "" }, c.getOrElse(1) { "" }, c.getOrElse(2) { "" })
        }

    fun updateBranch(context: Context, updated: Branch) {
        updateLine(
            file = branchesFile(context),
            id = updated.branchId,
            newFields = listOf(updated.branchId, updated.name, updated.address)
        )
    }

    fun deleteBranch(context: Context, branchId: String) =
        deleteLine(branchesFile(context), branchId)


    fun generateEmployeeId(context: Context) = nextId(employeesFile(context))

    fun saveEmployee(context: Context, e: Employee) {
        append(
            file = employeesFile(context),
            header = "EMPLOYEE_ID,EMPLOYEE_NAME,EMPLOYEE_PROF,EMPLOYEE_PRICE,BRANCH_ID",
            fields = listOf(e.employeeId, e.name, e.profession, e.salary, e.branchId)
        )
    }

    fun loadEmployees(context: Context): List<Employee> =
        load(employeesFile(context)).map { c ->
            Employee(c.getOrElse(0) { "" }, c.getOrElse(1) { "" },
                c.getOrElse(2) { "" }, c.getOrElse(3) { "" }, c.getOrElse(4) { "" })
        }

    fun loadEmployeesByBranch(context: Context, branchId: String): List<Employee> =
        loadEmployees(context).filter { it.branchId == branchId }

    fun updateEmployee(context: Context, updated: Employee) {
        updateLine(
            file = employeesFile(context),
            id = updated.employeeId,
            newFields = listOf(updated.employeeId, updated.name, updated.profession, updated.salary, updated.branchId)
        )
    }

    fun deleteEmployee(context: Context, employeeId: String) =
        deleteLine(employeesFile(context), employeeId)
}