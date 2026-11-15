package com.abdellahshabat.fatora.domain.usecase

//هذا الملف مهم جداً في Fatora؛ لأنه المسؤول عن حساب الوضع المالي لكل عميل: كم عليه ديون؟ كم دفع؟ وكم بقي عليه؟


import com.abdellahshabat.fatora.data.repository.TransactionRepository

// Handles the business logic for calculating customer balances.
// مسؤول عن حساب الأرصدة المالية للعملاء.

class CalculateBalanceUseCase(
    private val transactionRepository: TransactionRepository
) {

    // Returns the total debt in Agorot.
    // إرجاع إجمالي الديون بالأغورات.
    suspend fun getTotalDebt(customerId: String): Long {
        require(customerId.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        return transactionRepository.getTotalDebt(customerId)
    }

    // Returns the total payments in Agorot.
    // إرجاع إجمالي الدفعات بالأغورات.
    suspend fun getTotalPayments(customerId: String): Long {
        require(customerId.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        return transactionRepository.getTotalPayments(customerId)
    }

    // Calculates the final customer balance in Agorot.
    // حساب الرصيد النهائي للعميل بالأغورات.
    suspend operator fun invoke(customerId: String): Long {
        require(customerId.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        return transactionRepository.getCustomerBalance(customerId)
    }
}
