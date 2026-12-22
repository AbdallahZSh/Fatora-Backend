package com.abdellahshabat.fatora.data.repository

import com.abdellahshabat.fatora.data.database.dao.CustomerDao
import com.abdellahshabat.fatora.data.database.dao.TransactionDao
import com.abdellahshabat.fatora.data.database.entity.Transaction

/**
 * هذا الملف ينظم العمليات المالية ويتحقق من البيانات
 * قبل تنفيذ عمليات قاعدة البيانات.
 */
class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val customerDao: CustomerDao
) {

    // Add financial transaction | إضافة عملية مالية
    suspend fun addTransaction(transaction: Transaction) {

        // Amount must be greater than zero
        // يجب أن يكون المبلغ أكبر من صفر
        require(transaction.amount > 0L) {
            "Transaction amount must be greater than zero"
        }

        // Check if customer exists
        // التأكد من وجود العميل
        val customer = customerDao.getCustomerById(
            transaction.customerId
        ) ?: throw IllegalArgumentException("Customer not found")

        // Archived customers cannot receive new transactions
        // لا نسمح بإضافة عمليات جديدة لعميل مؤرشف
        check(!customer.isArchived) {
            "Cannot add transactions to an archived customer"
        }

        // Save transaction | حفظ العملية
        transactionDao.insertTransaction(transaction)
    }

    // Get customer transactions | جلب سجل عمليات العميل
    suspend fun getCustomerTransactions(
        customerId: String
    ): List<Transaction> {
        return transactionDao.getCustomerTransactions(customerId)
    }

    // Get all transactions | جلب جميع العمليات
    suspend fun getAllTransactions(): List<Transaction> {
        return transactionDao.getAllTransactions()
    }

    // Get total debt | جلب مجموع الديون
    suspend fun getTotalDebt(customerId: String): Long {
        return transactionDao.getTotalDebt(customerId)
    }

    // Get total payments | جلب مجموع الدفعات
    suspend fun getTotalPayments(customerId: String): Long {
        return transactionDao.getTotalPayments(customerId)
    }

    // Get customer balance | حساب رصيد العميل
    suspend fun getCustomerBalance(customerId: String): Long {
        return transactionDao.getCustomerBalance(customerId)
    }

    // Update transaction | تعديل عملية مالية
    suspend fun updateTransaction(transaction: Transaction) {

        require(transaction.amount > 0L) {
            "Transaction amount must be greater than zero"
        }

        val customer = customerDao.getCustomerById(
            transaction.customerId
        ) ?: throw IllegalArgumentException("Customer not found")

        check(!customer.isArchived) {
            "Cannot update transactions for an archived customer"
        }

        val updatedRows =
            transactionDao.updateTransaction(transaction)

        check(updatedRows == 1) {
            "Transaction not found or update failed"
        }
    }

    // Delete transaction | حذف معاملة مالية
    // Returns the customer ID so the balance can be recalculated.
    suspend fun deleteTransaction(transactionId: String): String {

        // Find the transaction before deleting it
        // البحث عن المعاملة قبل حذفها
        val transaction = transactionDao.getTransactionById(
            transactionId
        ) ?: throw IllegalArgumentException("Transaction not found")

        // Check that the customer still exists
        // التأكد من وجود العميل
        val customer = customerDao.getCustomerById(
            transaction.customerId
        ) ?: throw IllegalArgumentException("Customer not found")

        // Do not change the financial history of archived customers
        // منع حذف معاملات العملاء المؤرشفين
        require(!customer.isArchived) {
            "Cannot delete transactions for an archived customer"
        }

        // Delete the selected transaction
        // حذف المعاملة المحددة
        val deletedRows = transactionDao.deleteTransaction(
            transactionId
        )

        check(deletedRows == 1) {
            "Transaction deletion failed"
        }

        // Return customer ID to calculate the new balance
        // إرجاع رقم العميل لحساب رصيده الجديد
        return transaction.customerId
    }
}