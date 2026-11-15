
package com.abdellahshabat.fatora.domain.usecase

import com.abdellahshabat.fatora.data.repository.CustomerRepository

class ArchiveCustomerUseCase(
    private val customerRepository: CustomerRepository,
    private val calculateBalanceUseCase: CalculateBalanceUseCase
) {

    suspend operator fun invoke(customerId: String) {

        // Validate customer ID | التحقق من معرف العميل
        require(customerId.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        // Check whether customer exists | التأكد من وجود العميل
        val customer = customerRepository.getCustomerById(customerId)
            ?: throw IllegalArgumentException("Customer not found")

        // Calculate customer's balance | حساب رصيد العميل
        val balance = calculateBalanceUseCase(customerId)

        // Only customers with zero balance can be archived
        // لا نسمح بالأرشفة إلا إذا كان الرصيد صفراً
        check(balance == 0L) { /*معناها أن البرنامج يسمح بإكمال العملية فقط إذا كان الرصيد صفراً.*/
            "Cannot archive customer with outstanding balance"
        }

        // Archive customer | أرشفة العميل
        customerRepository.archiveCustomer(customerId)
    }
}
