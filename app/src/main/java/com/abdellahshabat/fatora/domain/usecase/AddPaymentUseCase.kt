//هذا الملف مسؤول عن تسجيل دفعة مالية قام العميل بتسديدها لصاحب المحل.

package com.abdellahshabat.fatora.domain.usecase

import com.abdellahshabat.fatora.data.database.entity.Transaction
import com.abdellahshabat.fatora.data.database.entity.TransactionType
import com.abdellahshabat.fatora.data.repository.TransactionRepository
import com.abdellahshabat.fatora.domain.util.ShekelConverter
import java.util.UUID

// Handles the business logic for adding a payment.
// مسؤول عن تنفيذ منطق تسجيل دفعة مالية.

class AddPaymentUseCase(
    private val transactionRepository: TransactionRepository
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

        // Create a new payment transaction.
        // إنشاء معاملة دفعة مالية جديدة.
        val payment = Transaction(
            id = UUID.randomUUID().toString(),
            customerId = customerId,
            product = product?.trim()?.takeIf { it.isNotEmpty() },
            amount = amountInAgorot,
            type = TransactionType.PAYMENT
        )

        // Send the payment to the repository.
        // إرسال الدفعة إلى Repository.
        transactionRepository.addTransaction(payment)

        return payment
    }
}
