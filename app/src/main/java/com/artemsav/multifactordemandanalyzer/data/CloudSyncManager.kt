package com.artemsav.multifactordemandanalyzer.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await
import java.io.File

class CloudSyncManager(private val context: Context) {
    private val database = FirebaseDatabase.getInstance(
        "https://multifactrordemandanalyzer-default-rtdb.europe-west1.firebasedatabase.app"
    )
    private val targetFiles = listOf(
        "transactions.csv",
        "items.csv",
        "branches.csv",
        "employees.csv",
        "customers.csv"
    )

    private val csvHeaders = mapOf(
        "transactions" to listOf("ORDER_ID","DATE","ITEM_ID","SELLING_PRICE","PURCHASE_PRICE","AMOUNT","ITEM_TAGS","PLACE_ID","USER_ID"),
        "items"        to listOf("ITEM_ID","NAME","SELLING_PRICE","PURCHASE_PRICE","ITEM_TAGS"),
        "branches"     to listOf("BRANCH_ID","BRANCH_NAME","BRANCH_ADDRESS"),
        "employees"    to listOf("EMPLOYEE_ID","EMPLOYEE_NAME","EMPLOYEE_PROF","EMPLOYEE_PRICE","BRANCH_ID"),
        "customers"    to listOf("CUSTOMER_ID","CUSTOMER_NAME")
    )


    private fun currentUserId(): String? = FirebaseAuth.getInstance().currentUser?.uid

    suspend fun uploadUserData(): Result<Unit> {
        return try {
            val userId  = currentUserId() ?: return Result.failure(Exception("Not authenticated"))
            val userDir = UserContext.dataDir(context)

            val payload = mutableMapOf<String, List<Map<String, String>>>()

            for (fileName in targetFiles) {
                val localFile = File(userDir, fileName)
                if (localFile.exists()) {
                    val keyName = fileName.removeSuffix(".csv")
                    payload[keyName] = parseCsvToMapList(localFile)
                }
            }

            if (payload.isEmpty()) return Result.failure(Exception("No local data found"))

            database.reference.child("users").child(userId).setValue(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("CloudSync", "upload error", e)
            Result.failure(e)
        }
    }

    private fun parseCsvToMapList(file: File): List<Map<String, String>> {
        val lines = file.readLines()
        if (lines.isEmpty()) return emptyList()
        val headers = csvParseLine(lines.first())
        return lines.drop(1)
            .filter { it.isNotBlank() }
            .map { line ->
                val tokens = csvParseLine(line)
                headers.indices.associate { j ->
                    headers[j] to (tokens.getOrElse(j) { "" })
                }
            }
    }

    suspend fun downloadUserData(): Result<Unit> {
        return try {
            val userId  = currentUserId() ?: return Result.failure(Exception("Not authenticated"))
            val userRef = database.reference.child("users").child(userId)
            val snapshot = userRef.get().await()

            if (!snapshot.exists()) return Result.failure(Exception("No cloud backup found"))

            val userDir = UserContext.dataDir(context)

            for (child in snapshot.children) {
                val keyName = child.key ?: continue
                val headers = csvHeaders[keyName] ?: continue

                @Suppress("UNCHECKED_CAST")
                val rawList = child.value as? List<Map<String, Any>> ?: continue

                val typedList: List<Map<String, String>> = rawList.map { row ->
                    row.mapValues { (_, v) -> v.toString() }
                }

                val csvContent = convertMapListToCsv(typedList, headers)
                File(userDir, "$keyName.csv").writeText(csvContent)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("CloudSync", "download error", e)
            Result.failure(e)
        }
    }

    private fun convertMapListToCsv(list: List<Map<String, String>>, headers: List<String>): String {
        if (list.isEmpty()) return ""
        val sb = StringBuilder()
        sb.append(headers.joinToString(",")).append("\n")
        for (row in list) {
            sb.append(headers.joinToString(",") { key -> csvEscape(row[key] ?: "") }).append("\n")
        }
        return sb.toString()
    }
}
