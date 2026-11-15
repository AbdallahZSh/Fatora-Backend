//   AddDebtUseCase، وهي المسؤولة عن تسجيل دين جديد على أحد العملاء.

package com.abdellahshabat.fatora.domain.usecase

import com.abdellahshabat.fatora.data.database.entity.Transaction
import com.abdellahshabat.fatora.data.database.entity.TransactionType
import com.abdellahshabat.fatora.data.repository.TransactionRepository
import com.abdellahshabat.fatora.domain.util.ShekelConverter
import java.util.UUID

// Handles the business logic for adding a debt.
// مسؤول عن تنفيذ منطق إضافة دين جديد.

class AddDebtUseCase(
    private val transactionRepository: TransactionRepository /*علشان يقوم بحفظ العملية*/
) {

    suspend operator fun invoke(
        customerId: String,
        amountInShekels: String,
        product: String? = null
    ): Transaction {

        // Validate customer ID.
        // التحقق من رقم العميل.
        require(customerId.isNotBlank()) {
            "Customer ID cannot be empty"
        }

        // Convert Shekels into Agorot.
        // تحويل المبلغ من شيكل إلى أغورات.
        val amountInAgorot =
            ShekelConverter.toAgorot(amountInShekels)

        // Create a new debt transaction.
        // إنشاء عملية دين جديدة.
        val transaction = Transaction(
            id = UUID.randomUUID().toString(),
            customerId = customerId,
            product = product?.trim()?.takeIf { it.isNotEmpty() },
            amount = amountInAgorot,
            type = TransactionType.DEBT
        )

        // Save the transaction through the repository.
        // حفظ العملية من خلال Repository.
        transactionRepository.addTransaction(transaction)

        return transaction
    }
}
