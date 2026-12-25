package com.abdellahshabat.fatora.voice.util

import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.SuggestedCustomer
import kotlin.math.max
import kotlin.math.min

/**
 * Result of matching a spoken customer name against the shop's active Room customers.
 */
data class CustomerMatchResult(
    val matchedCustomerId: String?,
    val matchedCustomerName: String?,
    val confidence: Double?,
    val isNewCustomer: Boolean,
    val suggestedCustomers: List<SuggestedCustomer>
)

/**
 * Matches Arabic spoken customer names (e.g., "ابو احمد", "أم محمد", "الشيخ خالد")
 * to existing active customers sent from Flutter's Room database.
 */
object CustomerMatcher {

    private const val AUTO_MATCH_THRESHOLD = 0.82
    private const val SUGGESTION_THRESHOLD = 0.50
    private const val MAX_SUGGESTIONS = 3

    fun match(spokenName: String?, customers: List<CustomerRef>): CustomerMatchResult {
        val cleanedSpoken = spokenName?.trim()?.takeIf { it.isNotEmpty() }
            ?: return CustomerMatchResult(
                matchedCustomerId = null,
                matchedCustomerName = null,
                confidence = null,
                isNewCustomer = false,
                suggestedCustomers = emptyList()
            )

        if (customers.isEmpty()) {
            return CustomerMatchResult(
                matchedCustomerId = null,
                matchedCustomerName = null,
                confidence = null,
                isNewCustomer = true,
                suggestedCustomers = emptyList()
            )
        }

        val normalizedSpoken = ArabicTextNormalizer.normalizeForMatching(cleanedSpoken)
        val spokenTokens = tokenize(normalizedSpoken)

        val scored = customers.mapNotNull { customer ->
            val score = calculateSimilarity(
                rawSpoken = cleanedSpoken,
                normalizedSpoken = normalizedSpoken,
                spokenTokens = spokenTokens,
                customerName = customer.name
            )
            if (score >= SUGGESTION_THRESHOLD) {
                SuggestedCustomer(
                    id = customer.id,
                    name = customer.name,
                    confidence = round2(score)
                )
            } else {
                null
            }
        }.sortedByDescending { it.confidence }

        val best = scored.firstOrNull()
        val second = scored.getOrNull(1)

        // Require clear winner when auto-matching (avoid confusing two customers with very similar scores)
        val isAmbiguous = best != null && second != null && (best.confidence - second.confidence) < 0.08

        return if (best != null && best.confidence >= AUTO_MATCH_THRESHOLD && !isAmbiguous) {
            CustomerMatchResult(
                matchedCustomerId = best.id,
                matchedCustomerName = best.name,
                confidence = best.confidence,
                isNewCustomer = false,
                suggestedCustomers = scored.drop(1).take(MAX_SUGGESTIONS - 1)
            )
        } else {
            CustomerMatchResult(
                matchedCustomerId = null,
                matchedCustomerName = null,
                confidence = best?.confidence,
                isNewCustomer = best == null || best.confidence < SUGGESTION_THRESHOLD,
                suggestedCustomers = scored.take(MAX_SUGGESTIONS)
            )
        }
    }

    private fun calculateSimilarity(
        rawSpoken: String,
        normalizedSpoken: String,
        spokenTokens: List<String>,
        customerName: String
    ): Double {
        if (rawSpoken.equals(customerName.trim(), ignoreCase = true)) {
            return 1.0
        }

        val normalizedCustomer = ArabicTextNormalizer.normalizeForMatching(customerName)
        if (normalizedSpoken == normalizedCustomer) {
            return 0.98
        }

        val customerTokens = tokenize(normalizedCustomer)
        val spokenNoAl = spokenTokens.joinToString(" ")
        val customerNoAl = customerTokens.joinToString(" ")
        if (spokenNoAl == customerNoAl) {
            return 0.96
        }

        // Handle partial containment e.g., spoken "ابو احمد" vs customer "ابو احمد الخليل"
        val containmentScore = when {
            normalizedCustomer.contains(normalizedSpoken) && spokenTokens.size >= 2 -> 0.85
            normalizedSpoken.contains(normalizedCustomer) && customerTokens.size >= 2 -> 0.85
            spokenTokens.isNotEmpty() && customerTokens.isNotEmpty() -> {
                val overlap = spokenTokens.count { s -> customerTokens.any { c -> tokenSimilarity(s, c) >= 0.85 } }
                val ratio = overlap.toDouble() / max(spokenTokens.size, customerTokens.size).toDouble()
                ratio * 0.90
            }
            else -> 0.0
        }

        val editScore = stringSimilarity(spokenNoAl, customerNoAl)
        return max(containmentScore, editScore)
    }

    private fun tokenize(normalized: String): List<String> {
        return normalized
            .split(" ")
            .filter { it.isNotBlank() }
            .map { ArabicTextNormalizer.stripDefiniteArticle(it) }
    }

    private fun tokenSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        return stringSimilarity(a, b)
    }

    internal fun stringSimilarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val distance = levenshteinDistance(a, b)
        return 1.0 - distance.toDouble() / max(a.length, b.length).toDouble()
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)

        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    private fun round2(value: Double): Double {
        return kotlin.math.round(value * 100.0) / 100.0
    }
}
