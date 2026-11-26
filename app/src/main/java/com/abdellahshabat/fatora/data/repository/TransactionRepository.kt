
package com.abdellahshabat.fatora.data.repository

import com.abdellahshabat.fatora.data.database.dao.CustomerDao
import com.abdellahshabat.fatora.data.database.dao.TransactionDao
import com.abdellahshabat.fatora.data.database.entity.Transaction

/*هذا الملف مسؤول عن تنظيم العمليات المالية والتحقق من العميل والمبلغ قبل إرسال العملية إلى DAO.*/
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

        val updatedRows = transactionDao.updateTransaction(transaction)

        check(updatedRows == 1) {
            "Transaction not found or update failed"
        }
    }
}