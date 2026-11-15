package com.abdellahshabat.fatora.domain.usecase

import com.abdellahshabat.fatora.data.database.entity.Customer
import com.abdellahshabat.fatora.data.repository.CustomerRepository
import java.util.UUID

    /*هذا الملف مسؤول عن تنفيذ عملية إضافة عميل جديد، وتجهيز بياناته قبل إرسالها إلى CustomerRepository
                مثلاً، عندما يضيف المستخدم العميل «أحمد»، سيحدث التالي:
                            1. استقبال اسم العميل ورقم هاتفه.
2. التحقق من أن الاسم ليس فارغاً.
                             3. إنشاء رقم ID فريد للعميل.
                             4. إنشاء كائن Customer.
5. إرسال العميل إلى CustomerRepository ليُحفظ في قاعدة البيانات.
      .*/

// Handles the business logic for adding a customer.
// مسؤول عن تنفيذ منطق إضافة عميل جديد.

class AddCustomerUseCase(
    private val customerRepository: CustomerRepository
) {

//ملاحظة: استخدمنا operator fun invoke حتى نستطيع استدعاء UseCase كأنه دالة مباشرة، بدلاً من كتابة اسم دالة إضافية.
    suspend operator fun invoke(
        name: String,
        phone: String? = null
    ): Customer {

        // Validate customer name.
        // التحقق من اسم العميل.
        require(name.isNotBlank()) {
            "Customer name cannot be empty"
        }

        // Create a new customer with a unique ID.
        // إنشاء عميل جديد برقم ID فريد.
        val customer = Customer(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            phone = phone?.trim()?.takeIf { it.isNotEmpty() }
        )

        // Send customer to the repository.
        // إرسال بيانات العميل إلى Repository.
        customerRepository.addCustomer(customer)

        return customer
    }
}
