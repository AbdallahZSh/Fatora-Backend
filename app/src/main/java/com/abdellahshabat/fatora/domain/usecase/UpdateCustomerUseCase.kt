package com.abdellahshabat.fatora.domain.usecase

import com.abdellahshabat.fatora.data.repository.CustomerRepository

// Handles customer information updates
// مسؤول عن تعديل بيانات العميل

class UpdateCustomerUseCase(
    private val customerRepository: CustomerRepository
) {

    suspend operator fun invoke(
        customerId: String,
        name: String,
        phone: String? = null
    ) {

        // Update customer information
        // إرسال بيانات العميل للتعديل
        customerRepository.updateCustomer(
            customerId = customerId,
            name = name,
            phone = phone
        )
    }
}