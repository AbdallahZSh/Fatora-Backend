package com.abdellahshabat.fatora.voice.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Converts between Shekels (String) and Agorot (Long).
 * Matches com.abdellahshabat.fatora.domain.util.ShekelConverter in the Room project.
 */
object ShekelConverter {

    /**
     * Converts a Shekel amount into Agorot (1 ILS = 100 agorot).
     * Rejects empty, zero, negative, or > 2 decimal-place values.
     */
    fun toAgorot(amountInShekels: String): Long {
        val normalizedAmount = ArabicTextNormalizer.normalizeDigits(amountInShekels)
            .replace(",", ".")
            .trim()

        require(normalizedAmount.isNotEmpty()) {
            "Amount cannot be empty"
        }

        val amount = BigDecimal(normalizedAmount)

        require(amount > BigDecimal.ZERO) {
            "Amount must be greater than zero"
        }

        require(amount.stripTrailingZeros().scale().coerceAtLeast(0) <= 2) {
            "Amount cannot have more than 2 decimal places"
        }

        return amount.setScale(2, RoundingMode.UNNECESSARY)
            .movePointRight(2)
            .longValueExact()
    }

    /**
     * Converts Agorot back into a clean Shekel decimal string (e.g., 3500 -> "35.00").
     */
    fun toShekels(amountInAgorot: Long): String {
        return BigDecimal.valueOf(amountInAgorot, 2).toPlainString()
    }

    /**
     * Safe variant returning null if the amount string cannot be converted.
     */
    fun toAgorotOrNull(amountInShekels: String?): Long? {
        if (amountInShekels.isNullOrBlank()) return null
        return runCatching { toAgorot(amountInShekels) }.getOrNull()
    }
}
