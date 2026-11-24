package com.abdellahshabat.fatora.domain.usecase
/*وظيفته: استقبال رقم العميل وتمريره إلى CustomerRepository لتنفيذ عملية الاسترجاع، مع ترك التحقق من وجود العميل وحالة أرشفته داخل Repository.*/

import com.abdellahshabat.fatora.data.repository.CustomerRepository

// Restore customer | استرجاع العميل من الأرشيف
class RestoreCustomerUseCase(
    private val customerRepository: CustomerRepository
) {

    suspend operator fun invoke(customerId: String) {

        // Restore customer through repository
        // استرجاع العميل من خلال Repository
        customerRepository.restoreCustomer(customerId)
    }
}