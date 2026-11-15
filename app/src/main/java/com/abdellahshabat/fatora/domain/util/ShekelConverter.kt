package com.abdellahshabat.fatora.domain.util

import java.math.BigDecimal

// Converts between Shekels and Agorot.
// التحويل بين الشيكل والأغورة.

object ShekelConverter {

    // Convert a Shekel amount entered by the user into Agorot.
    // تحويل المبلغ المدخل بالشيكل إلى أغورات.
    fun toAgorot(amountInShekels: String): Long {

        val normalizedAmount = amountInShekels.trim()

        require(normalizedAmount.isNotEmpty()) {
            "Amount cannot be empty"
        }

        val amount = BigDecimal(normalizedAmount)

        require(amount > BigDecimal.ZERO) {
            "Amount must be greater than zero"
        }

        require(amount.scale().coerceAtLeast(0) <= 2) {
            "Amount cannot have more than 2 decimal places"
        }

        return amount.movePointRight(2).longValueExact()
    }

    // Convert Agorot back into Shekels.
    // تحويل الأغورات إلى شيكل.
    fun toShekels(amountInAgorot: Long): String {
        return BigDecimal.valueOf(amountInAgorot, 2).toPlainString()
    }
}
