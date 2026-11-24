package com.abdellahshabat.fatora.domain.usecase
/*وظيفته ببساطة: عندما تطلب واجهة Flutter قائمة العملاء، نستطيع استدعاء هذا الـ Use Case للحصول على قائمة العملاء النشطين.*/

import com.abdellahshabat.fatora.data.database.entity.Customer
import com.abdellahshabat.fatora.data.repository.CustomerRepository

// Get active customers | جلب العملاء النشطين
class GetActiveCustomersUseCase(
    private val customerRepository: CustomerRepository
) {

    suspend operator fun invoke(): List<Customer> {

        // Get customers from repository | جلب العملاء من Repository
        return customerRepository.getActiveCustomers()
    }
}
