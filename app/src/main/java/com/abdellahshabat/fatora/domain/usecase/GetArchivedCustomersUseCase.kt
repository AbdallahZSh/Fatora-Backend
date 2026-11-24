package com.abdellahshabat.fatora.domain.usecase
/*وظيفة هذا الملف: جلب قائمة العملاء المؤرشفين من CustomerRepository حتى نتمكن لاحقًا من عرضهم في واجهة الأرشيف.*/

import com.abdellahshabat.fatora.data.database.entity.Customer
import com.abdellahshabat.fatora.data.repository.CustomerRepository

// Get archived customers | جلب العملاء المؤرشفين
class GetArchivedCustomersUseCase(
    private val customerRepository: CustomerRepository
) {

    suspend operator fun invoke(): List<Customer> {

        // Get archived customers from repository
        // جلب العملاء المؤرشفين من Repository
        return customerRepository.getArchivedCustomers()
    }
}