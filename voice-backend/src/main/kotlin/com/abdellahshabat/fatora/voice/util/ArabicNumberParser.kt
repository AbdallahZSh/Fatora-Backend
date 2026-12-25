package com.abdellahshabat.fatora.voice.util

import java.math.BigDecimal

/**
 * Extracts monetary amounts from Arabic (Palestinian/Levantine & MSA) text,
 * supporting both digits ("35", "35.5", "٣٥") and spoken words
 * ("خمسة وثلاثين", "مية وعشرين", "خمسمية", "عشرين ونص", "ألف وميتين").
 */
object ArabicNumberParser {

    private val NUMERIC_AMOUNT_REGEX = Regex("(?<!\\d)(\\d+(?:[.,]\\d{1,2})?)(?!\\d)")

    private val ONES = mapOf(
        "واحد" to 1, "واحده" to 1, "وحده" to 1,
        "اثنين" to 2, "اتنين" to 2, "ثنتين" to 2, "تنتين" to 2, "اثنان" to 2,
        "ثلاث" to 3, "تلات" to 3, "ثلاثه" to 3, "تلاته" to 3,
        "اربع" to 4, "اربعه" to 4,
        "خمس" to 5, "خمسه" to 5,
        "ست" to 6, "سته" to 6,
        "سبع" to 7, "سبعه" to 7,
        "ثمان" to 8, "ثماني" to 8, "ثمانيه" to 8, "تمن" to 8, "تماني" to 8, "تمانيه" to 8,
        "تسع" to 9, "تسعه" to 9,
        "عشر" to 10, "عشره" to 10,
        "احدعش" to 11, "حدعش" to 11, "احداشر" to 11, "حداشر" to 11,
        "اطنعش" to 12, "اثنعش" to 12, "اتنعش" to 12, "اطناشر" to 12, "اتناشر" to 12,
        "تلطعش" to 13, "ثلطعش" to 13, "تلتعش" to 13, "تلتاعشر" to 13, "تلاتاشر" to 13,
        "اربعطعش" to 14, "اربعتاشر" to 14, "اربعتعش" to 14,
        "خمسطعش" to 15, "خمستعش" to 15, "خمستاشر" to 15,
        "سطعش" to 16, "ستعش" to 16, "ستاشر" to 16,
        "سبعطعش" to 17, "سبعتعش" to 17, "سبعتاشر" to 17,
        "تمنطعش" to 18, "ثمنطعش" to 18, "تمنتاشر" to 18,
        "تسعطعش" to 19, "تسعتعش" to 19, "تسعتاشر" to 19
    )

    private val TENS = mapOf(
        "عشرين" to 20, "عشرون" to 20,
        "ثلاثين" to 30, "تلاتين" to 30, "ثلاثون" to 30,
        "اربعين" to 40, "اربعون" to 40,
        "خمسين" to 50, "خمسون" to 50,
        "ستين" to 60, "ستون" to 60,
        "سبعين" to 70, "سبعون" to 70,
        "ثمانين" to 80, "تمانين" to 80, "ثمانون" to 80,
        "تسعين" to 90, "تسعون" to 90
    )

    private val HUNDREDS = mapOf(
        "ميه" to 100, "مايه" to 100, "ميت" to 100, "مايت" to 100,
        "ميتين" to 200, "مئتين" to 200, "مئتان" to 200, "ميتان" to 200,
        "تلتميه" to 300, "ثلاثميه" to 300, "تلاتميه" to 300, "ثلاثمايه" to 300,
        "اربعميه" to 400, "اربعمايه" to 400,
        "خمسميه" to 500, "خمسمايه" to 500,
        "ستميه" to 600, "ستمايه" to 600,
        "سبعميه" to 700, "سبعمايه" to 700,
        "تمنميه" to 800, "ثمنميه" to 800, "ثمانمايه" to 800, "تمانميه" to 800,
        "تسعميه" to 900, "تسعمايه" to 900
    )

    private val THOUSANDS = mapOf(
        "الف" to 1000,
        "الفين" to 2000, "الفان" to 2000
    )

    private val CURRENCY_WORDS = setOf("شيكل", "شواكل", "شيكلا", "اغوره", "اغورات", "قرش", "قروش")

    data class ExtractedAmount(
        val amountInShekels: String,
        val matchedText: String
    )

    fun extractAmount(rawText: String): ExtractedAmount? {
        val normalized = ArabicTextNormalizer.normalizeForMatching(rawText)

        // 1) Try numeric amount first (e.g., "35", "35.5", "20,5")
        val numericMatch = NUMERIC_AMOUNT_REGEX.find(normalized)
        if (numericMatch != null) {
            val rawNum = numericMatch.groupValues[1].replace(",", ".")
            var value = runCatching { BigDecimal(rawNum) }.getOrNull()
            if (value != null && value > BigDecimal.ZERO) {
                val after = normalized.substring(numericMatch.range.last + 1).trim()
                val afterTokens = after.split(" ").filter { it.isNotBlank() }

                // Check for agorot suffix: e.g., "50 اغوره" -> 0.50 ILS
                if (afterTokens.firstOrNull() in setOf("اغوره", "اغورات", "قرش", "قروش")) {
                    value = value.movePointLeft(2)
                } else {
                    // Check for "ونص" / "وربع" / "الا ربع"
                    value = applyFraction(value, afterTokens)
                }

                val formatted = formatShekels(value)
                if (formatted != null) {
                    return ExtractedAmount(formatted, numericMatch.value)
                }
            }
        }

        // 2) Handle "شيكل ونص" / "شيكلين" / "ليرة" style quick words
        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        for (i in tokens.indices) {
            val t = tokens[i]
            if (t == "شيكلين" || t == "شيكلان") {
                val rest = tokens.drop(i + 1)
                val total = applyFraction(BigDecimal.valueOf(2), rest)
                return ExtractedAmount(formatShekels(total) ?: "2", t)
            }
            if (t == "نص" && tokens.getOrNull(i + 1) in CURRENCY_WORDS) {
                return ExtractedAmount("0.5", "نص ${tokens[i + 1]}")
            }
            if (t == "ربع" && tokens.getOrNull(i + 1) in CURRENCY_WORDS) {
                return ExtractedAmount("0.25", "ربع ${tokens[i + 1]}")
            }
        }

        // 3) Parse compound Arabic word numbers (e.g., "خمسة وثلاثين", "مية وعشرين", "الف وخمسمية")
        var bestTotal = BigDecimal.ZERO
        var bestSpan = ""
        var i = 0
        while (i < tokens.size) {
            val parsed = parseWordNumberAt(tokens, i)
            if (parsed != null) {
                val (value, endIndex) = parsed
                val rest = tokens.drop(endIndex)
                val totalWithFraction = applyFraction(value, rest)
                if (totalWithFraction > BigDecimal.ZERO) {
                    bestTotal = totalWithFraction
                    bestSpan = tokens.subList(i, endIndex).joinToString(" ")
                    break
                }
            }
            i++
        }

        // Single "شيكل" with optional "ونص" / "وربع"
        if (bestTotal == BigDecimal.ZERO) {
            val idx = tokens.indexOf("شيكل")
            if (idx >= 0) {
                val rest = tokens.drop(idx + 1)
                val withFraction = applyFraction(BigDecimal.ONE, rest)
                if (withFraction > BigDecimal.ONE || idx == 0) {
                    return ExtractedAmount(formatShekels(withFraction) ?: "1", "شيكل")
                }
            }
            return null
        }

        val formatted = formatShekels(bestTotal) ?: return null
        return ExtractedAmount(formatted, bestSpan)
    }

    private fun parseWordNumberAt(tokens: List<String>, start: Int): Pair<BigDecimal, Int>? {
        var total = 0
        var current = 0
        var idx = start
        var consumedAny = false

        while (idx < tokens.size) {
            val raw = tokens[idx]
            val token = if (consumedAny && raw.startsWith("و") && raw.length > 1) {
                raw.substring(1)
            } else {
                raw
            }

            if (consumedAny && raw == "و") {
                idx++
                continue
            }

            // Skip currency word inside a compound phrase only if followed by fraction (handled later)
            if (token in CURRENCY_WORDS) break

            // Handle "ثلاث الاف" / "خمس ميه"
            val nextRaw = tokens.getOrNull(idx + 1)
            val oneVal = ONES[token]
            val tenVal = TENS[token]
            val hundredVal = HUNDREDS[token]
            val thousandVal = THOUSANDS[token]

            when {
                oneVal != null && nextRaw in setOf("الاف", "آلاف", "الف") -> {
                    total += oneVal * 1000
                    idx += 2
                    consumedAny = true
                }
                oneVal != null && nextRaw in setOf("ميه", "مايه", "ميت", "مايت") -> {
                    current += oneVal * 100
                    idx += 2
                    consumedAny = true
                }
                thousandVal != null -> {
                    total += thousandVal
                    idx++
                    consumedAny = true
                }
                hundredVal != null -> {
                    current += hundredVal
                    idx++
                    consumedAny = true
                }
                tenVal != null -> {
                    current += tenVal
                    idx++
                    consumedAny = true
                }
                oneVal != null -> {
                    // Handle "احد عشر" / "ثلاثة عشر"
                    val isCompoundTeen = oneVal in 1..9 && nextRaw in setOf("عشر", "عشره")
                    if (isCompoundTeen) {
                        current += 10 + oneVal
                        idx += 2
                    } else {
                        current += oneVal
                        idx++
                    }
                    consumedAny = true
                }
                else -> break
            }
        }

        if (!consumedAny) return null
        val combined = total + current
        if (combined <= 0) return null
        return BigDecimal.valueOf(combined.toLong()) to idx
    }

    private fun applyFraction(base: BigDecimal, afterTokens: List<String>): BigDecimal {
        val window = afterTokens.take(3).filter { it !in CURRENCY_WORDS }
        val joined = window.joinToString(" ")
        return when {
            joined.startsWith("الا ربع") -> (base - BigDecimal("0.25")).coerceAtLeast(BigDecimal.ZERO)
            joined.startsWith("ونص") || joined.startsWith("و نص") || joined.startsWith("ونصف") -> base + BigDecimal("0.5")
            joined.startsWith("وربع") || joined.startsWith("و ربع") -> base + BigDecimal("0.25")
            joined.startsWith("وتلت") || joined.startsWith("و ثلث") -> base
            else -> base
        }
    }

    private fun formatShekels(value: BigDecimal): String? {
        if (value <= BigDecimal.ZERO) return null
        val stripped = value.stripTrailingZeros()
        if (stripped.scale().coerceAtLeast(0) > 2) return null
        return value.setScale(2).toPlainString()
    }
}
