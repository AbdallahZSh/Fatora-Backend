package com.abdellahshabat.fatora.data.repository

import com.abdellahshabat.fatora.data.database.dao.CustomerDao
import com.abdellahshabat.fatora.data.database.entity.Customer

class CustomerRepository(
    private val customerDao: CustomerDao
) {

    // Add customer | إضافة عميل جديد
    suspend fun addCustomer(customer: Customer) {

        require(customer.name.isNotBlank()) { /*هذا يمنع إضافة عميل بدون اسم.*/
            "Customer name cannot be empty"
        }

        // Remove unnecessary spaces from the name
        // إزالة المسافات الزائدة من الاسم
        val cleanCustomer =
            customer.copy( /*حتى لا نخزن اسم العميل مع مسافات زائدة في بدايته أو نهايته.*/
                name = customer.name.trim()
            )

        customerDao.insertCustomer(cleanCustomer)
    }

    // Get customer by ID | جلب عميل باستخدام المعرف
    suspend fun getCustomerById(id: String): Customer? {
        return customerDao.getCustomerById(id)
    }

    // Get active customers | جلب العملاء النشطين
    suspend fun getActiveCustomers(): List<Customer> {
        return customerDao.getActiveCustomers()
    }

    // Search customers | البحث عن العملاء
    suspend fun searchCustomers(query: String): List<Customer> {
        if (query.isBlank()) {
            return customerDao.getActiveCustomers()
        }

        return customerDao.searchCustomers(query.trim())
    }

    // Update customer | تعديل بيانات العميل
    suspend fun updateCustomer(
        customerId: String,
        name: String,
        phone: String?
    ) {

        // Validate customer ID | التحقق من رقم العميل
        require(customerId.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        // Validate customer name | التحقق من اسم العميل
        require(name.isNotBlank()) {
            "Customer name cannot be empty"
        }

        // Check that customer exists | التأكد من وجود العميل
        val customer = customerDao.getCustomerById(customerId)
            ?: throw IllegalArgumentException("Customer not found")

        // Prevent updating archived customers
        // منع تعديل بيانات العميل المؤرشف
        check(!customer.isArchived) {
            "Cannot update an archived customer"
        }

        // Clean customer information | تنظيف بيانات العميل
        val cleanName = name.trim()
        val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }

        // Update customer information | تحديث بيانات العميل
        val updatedRows = customerDao.updateCustomer(
            customerId = customerId,
            name = cleanName,
            phone = cleanPhone
        )

        // Check update result | التأكد من نجاح التعديل
        check(updatedRows == 1) {
            "Failed to update customer"
        }
    }

    suspend fun archiveCustomer(id: String) {
        // Check that customer ID is not empty
        // التأكد من أن رقم العميل غير فارغ
        require(id.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        // Check that customer exists
        // التأكد من وجود العميل
        val customer = customerDao.getCustomerById(id)
            ?: throw IllegalArgumentException("Customer not found")

        // Do nothing if customer is already archived
        // عدم تنفيذ شيء إذا كان العميل مؤرشفاً مسبقاً
        if (customer.isArchived) return

        // Try to archive the customer
        // محاولة أرشفة العميل
        val updatedRows = customerDao.archiveCustomer(id)

        // Ensure that exactly one customer was archived
        // التأكد من نجاح عملية الأرشفة
        check(updatedRows == 1) {
            "Cannot archive customer with outstanding balance"
        }

        /*
* ما الذي تغير؟
- نتأكد أن العميل موجود.
- إذا كان مؤرشفًا مسبقًا، لا نكرر العملية.
- نحاول الأرشفة من خلال DAO.
- إذا أعاد DAO القيمة 1، فهذا يعني نجاح الأرشفة.
- إذا أعاد 0، فهذا يعني أن الأرشفة لم تتم، مثلًا بسبب وجود دين أو رصيد دائن.
مهم: حتى لو حاول جزء آخر من التطبيق استدعاء DAO مباشرةً، سيظل شرط الرصيد الصفري مطبقًا.  */

    }

    // Restore customer | استرجاع عميل من الأرشيف
    suspend fun restoreCustomer(id: String) {

        // Check customer ID | التأكد من أن رقم العميل غير فارغ
        require(id.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        // Check that customer exists | التأكد من وجود العميل
        val customer = customerDao.getCustomerById(id)
            ?: throw IllegalArgumentException("Customer not found")

        // Do nothing if customer is already active
        // عدم تنفيذ شيء إذا كان العميل نشطاً بالفعل
        if (!customer.isArchived) return

        // Restore customer | استرجاع العميل
        val updatedRows = customerDao.restoreCustomer(id)

        // Check restoration result | التأكد من نجاح الاسترجاع
        check(updatedRows == 1) {
            "Failed to restore customer"
        }
    }

    // Get archived customers | جلب العملاء المؤرشفين
    suspend fun getArchivedCustomers(): List<Customer> {
        return customerDao.getArchivedCustomers()
    }
}