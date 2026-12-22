package com.abdellahshabat.fatora.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.abdellahshabat.fatora.data.database.entity.Customer

/*
 ما وظيفة DAO؟
DAO اختصار لـ
 " Data Access Object "،
   وهو المسؤول عن تنفيذ عمليات التعامل مع قاعدة البيانات، مثل:
- إضافة عميل.
- البحث عن عميل.
- عرض العملاء.
- أرشفة عميل.
- استرجاع عميل من الأرشيف.*/

@Dao
interface CustomerDao {

    // Add a new customer | إضافة عميل جديد
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomer(customer: Customer)

    // Get customer by ID | البحث عن عميل باستخدام المعرف
    @Query(
        """
        SELECT * FROM customers
        WHERE id = :customerId
        LIMIT 1
    """
    )
    suspend fun getCustomerById(customerId: String): Customer?

    // Search active customers by name | البحث عن العملاء غير المؤرشفين بالاسم
    @Query(
        """
        SELECT * FROM customers
        WHERE name LIKE '%' || :query || '%'
        COLLATE NOCASE
        AND isArchived = 0
        ORDER BY name ASC
    """
    )
    suspend fun searchCustomers(query: String): List<Customer>

    // Get all active customers | جلب جميع العملاء النشطين
    @Query(
        """
        SELECT * FROM customers
        WHERE isArchived = 0
        ORDER BY createdAt DESC
    """
    )
    suspend fun getActiveCustomers(): List<Customer>

    // Get archived customers | جلب العملاء المؤرشفين
    @Query(
        """
        SELECT * FROM customers
        WHERE isArchived = 1
        ORDER BY createdAt DESC
    """
    )
    suspend fun getArchivedCustomers(): List<Customer>

    // Update customer information | تعديل بيانات العميل
    @Query(
        """
    UPDATE customers
    SET name = :name,
        phone = :phone
    WHERE id = :customerId
    AND isArchived = 0
"""
    )
    suspend fun updateCustomer(
        customerId: String,
        name: String,
        phone: String?
    ): Int

    // Archive customer only if the balance is zero
// أرشفة العميل فقط إذا كان رصيده النهائي صفراً
    @Query(
        """
    UPDATE customers
    SET isArchived = 1
    WHERE id = :customerId /*التأكد من استهداف العميل المطلوب*/
    AND isArchived = 0 /*عدم إعادة أرشفة عميل مؤرشف*/
    AND COALESCE(
        (
            SELECT SUM(
                CASE
                    WHEN type = 'DEBT' THEN amount
                    WHEN type = 'PAYMENT' THEN -amount
                    ELSE 0
                END
            )
            FROM transactions
            WHERE customerId = :customerId
        ), 0
    ) = 0
"""
        /*ماذا يفعل؟
- يجمع الديون.
- يطرح منها المدفوعات.
- إذا كان الناتج صفرًا يسمح بالأرشفة.
- إذا كان الناتج موجبًا أو سالبًا يمنع الأرشفة.
وهذا يحمي العميل سواء كان عليه دين أو له رصيد دائن.*/
    )
    suspend fun archiveCustomer(customerId: String): Int
    /*Unit -> Int لماذا؟
لأن Room ستعيد عدد الصفوف التي تم تحديثها:
- 1: تمت الأرشفة بنجاح.
- 0: لم تتم الأرشفة لأن الشروط لم تتحقق.
وهذه هي نقطة الحماية الأساسية: حتى لو استُدعيت دالة DAO مباشرة، فلن تستطيع أرشفة عميل عليه دين أو لديه رصيد دائن.*/


    // Restore customer | استرجاع العميل من الأرشيف
    @Query(
        """
    UPDATE customers
    SET isArchived = 0 /**/
    WHERE id = :customerId
    AND isArchived = 1 /*exsist clint*/
"""
    )
    suspend fun restoreCustomer(customerId: String): Int

    // Get all customers, including archived customers
// جلب جميع العملاء، بما فيهم المؤرشفون
    @Query("SELECT * FROM customers ORDER BY createdAt DESC")
    suspend fun getAllCustomers(): List<Customer>

    // Insert multiple customers
// إدخال مجموعة من العملاء
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomers(customers: List<Customer>)

    // Delete all customers
// حذف جميع العملاء عند الاستعادة فقط
    @Query("DELETE FROM customers")
    suspend fun deleteAllCustomers()
}
//لاحظ أننا لم نضف دالة لحذف العميل نهائيًا. السبب أننا نريد المحافظة على السجل المالي للعملاء، ونستخدم الأرشفة بدل الحذف.

