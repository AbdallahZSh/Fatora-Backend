
package com.abdellahshabat.fatora.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// This table stores every financial transaction for a customer.
// هذا الجدول يخزن كل العمليات المالية الخاصة بالعملاء.

@Entity(
    tableName = "transactions",
    foreignKeys = [
        /*لماذا أضفنا ForeignKey؟
هذه العلاقة:
تعني أن كل عملية مالية يجب أن ترتبط بعميل موجود.
واخترنا RESTRICT حتى لا يستطيع التطبيق حذف عميل لديه عمليات مالية، وبالتالي نحمي سجله المالي.
وأضفنا Index لتسريع البحث عن عمليات عميل معين.
        */
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["customerId"])
    ]
)
data class Transaction(

    @PrimaryKey
    val id: String,

    val customerId: String,

    val product: String? = null,

    // Amount is stored in agorot, not shekels.
    // المبلغ يُخزّن بالأغورات وليس بالشيكل.
    val amount: Long,

    val currency: String = "ILS",

    val type: TransactionType,

    val createdAt: Long = System.currentTimeMillis()
)

// DEBT = Customer owes the shop.
// PAYMENT = Customer paid the shop.
enum class TransactionType {
    DEBT,
    PAYMENT,
    PAID
}
