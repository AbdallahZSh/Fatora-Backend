
package com.abdellahshabat.fatora.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.abdellahshabat.fatora.data.database.entity.Transaction

/*
 هذا الملف مسؤول عن العمليات المالية.
سنحتاج إلى:
- إضافة دين.
- إضافة دفعة.
- عرض عمليات عميل معين.
- عرض جميع العمليات.
- حساب مجموع الديون.
- حساب مجموع الدفعات.
- حساب الرصيد النهائي.*/

@Dao
interface TransactionDao {

    // Add a transaction | إضافة عملية مالية
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(transaction: Transaction)

    // Get customer transactions | جلب عمليات عميل معين
    @Query("""
        SELECT * FROM transactions
        WHERE customerId = :customerId
        ORDER BY createdAt DESC
    """)
    suspend fun getCustomerTransactions(
        customerId: String
    ): List<Transaction>

    // Get all transactions | جلب جميع العمليات
    @Query("""
        SELECT * FROM transactions
        ORDER BY createdAt DESC
    """)
    suspend fun getAllTransactions(): List<Transaction>

    // Calculate total debts | حساب مجموع الديون
    @Query("""
        SELECT COALESCE(SUM(amount), 0)
        FROM transactions
        WHERE customerId = :customerId
        AND type = 'DEBT'
    """)
    suspend fun getTotalDebt(customerId: String): Long

    // Calculate total payments | حساب مجموع الدفعات
    @Query("""
        SELECT COALESCE(SUM(amount), 0)
        FROM transactions
        WHERE customerId = :customerId
        AND type = 'PAYMENT'
    """)
    suspend fun getTotalPayments(customerId: String): Long

    // Calculate customer balance | حساب الرصيد النهائي للعميل
    @Query("""
        SELECT COALESCE(
            SUM(
                CASE
                    WHEN type = 'DEBT' THEN amount
                    WHEN type = 'PAYMENT' THEN -amount
                    ELSE 0
                END
            ), 0
        )
        FROM transactions
        WHERE customerId = :customerId
    """)
    suspend fun getCustomerBalance(customerId: String): Long

    // Update transaction | تعديل عملية مالية
    @Update
    suspend fun updateTransaction(transaction: Transaction): Int

    // Insert multiple transactions
// إدخال مجموعة من المعاملات
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactions(transactions: List<Transaction>)

    // Delete all transactions
// حذف جميع المعاملات عند الاستعادة فقط
    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}
