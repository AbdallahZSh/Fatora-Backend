
package com.abdellahshabat.fatora.domain.usecase

import com.abdellahshabat.fatora.data.database.entity.Transaction
import com.abdellahshabat.fatora.data.database.entity.TransactionType
import com.abdellahshabat.fatora.data.repository.TransactionRepository
import com.abdellahshabat.fatora.domain.util.ShekelConverter
import java.util.UUID

// Handles the business logic for adding a fully paid transaction.
// مسؤول عن تسجيل عملية شراء مدفوعة بالكامل.

class AddPaidTransactionUseCase(
    private val transactionRepository: TransactionRepository
) {

    suspend operator fun invoke(
        customerId: String,
        amountInShekels: String,
        product: String? = null
    ): Transaction {

        // Validate customer ID.
        require(customerId.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        // Convert Shekels into Agorot.
        val amountInAgorot =
            ShekelConverter.toAgorot(amountInShekels)

        // Create a fully paid transaction.
        val transaction = Transaction(
            id = UUID.randomUUID().toString(),
            customerId = customerId,
            product = product?.trim()?.takeIf { it.isNotEmpty() },
            amount = amountInAgorot,
            type = TransactionType.PAID
        )

        // Save the transaction.
        transactionRepository.addTransaction(transaction)

        return transaction
    }
}
