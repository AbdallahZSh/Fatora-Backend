
package com.abdellahshabat.fatora.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction

import com.abdellahshabat.fatora.data.database.FatoraDatabase
import com.abdellahshabat.fatora.data.database.entity.Customer
import com.abdellahshabat.fatora.data.database.entity.Transaction
import com.abdellahshabat.fatora.data.database.entity.TransactionType

import org.json.JSONArray
import org.json.JSONObject

import java.io.InputStreamReader
import java.io.OutputStreamWriter

class BackupManager(
    private val database: FatoraDatabase
) {

    companion object {
        private const val BACKUP_VERSION = 1
    }

    // Export database data to a JSON file
    // تصدير بيانات قاعدة البيانات إلى ملف JSON
    suspend fun exportBackup(
        context: Context,
        uri: Uri
    ) {
        val customers = database.customerDao().getAllCustomers()
        val transactions = database.transactionDao().getAllTransactions()

        val root = JSONObject()
        root.put("version", BACKUP_VERSION)

        // Export customers
        val customersArray = JSONArray()

        customers.forEach { customer ->
            val item = JSONObject()

            item.put("id", customer.id)
            item.put("name", customer.name)
            item.put("phone", customer.phone ?: JSONObject.NULL)
            item.put("createdAt", customer.createdAt)
            item.put("isArchived", customer.isArchived)

            customersArray.put(item)
        }

        // Export transactions
        val transactionsArray = JSONArray()

        transactions.forEach { transaction ->
            val item = JSONObject()

            item.put("id", transaction.id)
            item.put("customerId", transaction.customerId)
            item.put("product", transaction.product ?: JSONObject.NULL)
            item.put("amount", transaction.amount)
            item.put("currency", transaction.currency)
            item.put("type", transaction.type.name)
            item.put("createdAt", transaction.createdAt)

            transactionsArray.put(item)
        }

        root.put("customers", customersArray)
        root.put("transactions", transactionsArray)

        // Save JSON file using UTF-8
        val outputStream = context.contentResolver
            .openOutputStream(uri)
            ?: throw IllegalStateException("Cannot open backup file")

        OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
            writer.write(root.toString(2))
        }
    }

    // Import data from a JSON backup file
    // استعادة البيانات من ملف JSON
    suspend fun importBackup(
        context: Context,
        uri: Uri
    ) {
        val inputStream = context.contentResolver
            .openInputStream(uri)
            ?: throw IllegalStateException("Cannot open backup file")

        val jsonText = InputStreamReader(
            inputStream,
            Charsets.UTF_8
        ).use { reader ->
            reader.readText()
        }

        // Parse and validate before changing the database
        // قراءة الملف والتحقق منه قبل تعديل قاعدة البيانات
        val root = JSONObject(jsonText)

        require(root.getInt("version") == BACKUP_VERSION) {
            "Unsupported backup version"
        }

        val customersArray = root.getJSONArray("customers")
        val transactionsArray = root.getJSONArray("transactions")

        val customers = mutableListOf<Customer>()
        val transactions = mutableListOf<Transaction>()

        val customerIds = mutableSetOf<String>()
        val transactionIds = mutableSetOf<String>()

        // Read customers
        for (i in 0 until customersArray.length()) {
            val item = customersArray.getJSONObject(i)

            val id = item.getString("id")
            val name = item.getString("name")

            require(id.isNotBlank()) {
                "Customer ID cannot be empty"
            }

            require(name.isNotBlank()) {
                "Customer name cannot be empty"
            }

            require(customerIds.add(id)) {
                "Duplicate customer ID"
            }

            val phone = if (item.isNull("phone")) {
                null
            } else {
                item.getString("phone")
            }

            customers.add(
                Customer(
                    id = id,
                    name = name,
                    phone = phone,
                    createdAt = item.getLong("createdAt"),
                    isArchived = item.getBoolean("isArchived")
                )
            )
        }

        // Read transactions
        for (i in 0 until transactionsArray.length()) {
            val item = transactionsArray.getJSONObject(i)

            val id = item.getString("id")
            val customerId = item.getString("customerId")
            val amount = item.getLong("amount")

            require(id.isNotBlank()) {
                "Transaction ID cannot be empty"
            }

            require(customerId.isNotBlank()) {
                "Customer ID cannot be empty"
            }

            require(transactionIds.add(id)) {
                "Duplicate transaction ID"
            }

            require(amount > 0) {
                "Transaction amount must be positive"
            }

            require(customerId in customerIds) {
                "Transaction references an unknown customer"
            }

            val type = TransactionType.valueOf(
                item.getString("type")
            )

            val product = if (item.isNull("product")) {
                null
            } else {
                item.getString("product")
            }

            transactions.add(
                Transaction(
                    id = id,
                    customerId = customerId,
                    product = product,
                    amount = amount,
                    currency = item.getString("currency"),
                    type = type,
                    createdAt = item.getLong("createdAt")
                )
            )
        }

        // Replace existing data safely in one database transaction
        // استبدال البيانات الحالية بأمان داخل معاملة واحدة
        database.withTransaction {

            // Delete transactions before customers because of foreign keys
            database.transactionDao().deleteAllTransactions()
            database.customerDao().deleteAllCustomers()

            // Insert customers before transactions
            database.customerDao().insertCustomers(customers)
            database.transactionDao().insertTransactions(transactions)
        }
    }
}
