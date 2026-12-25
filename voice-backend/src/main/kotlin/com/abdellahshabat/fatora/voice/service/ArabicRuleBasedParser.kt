package com.abdellahshabat.fatora.voice.service

import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.RawParsedTransaction
import com.abdellahshabat.fatora.voice.model.TransactionType
import com.abdellahshabat.fatora.voice.util.ArabicNumberParser
import com.abdellahshabat.fatora.voice.util.ArabicTextNormalizer

/**
 * 100% free, zero-latency Kotlin rule-based parser for Palestinian/Levantine & MSA text.
 * Useful for:
 * - Testing the API immediately without any API key or billing
 * - Fallback when Gemini Free Tier quota is temporarily reached
 * - Parsing transcripts generated on-device in Flutter
 */
class ArabicRuleBasedParser : VoiceTransactionParser {

    override val providerName: String = "rule-based"

    private val paymentKeywords = listOf(
        "تسديد دين", "تسديد", "سددت", "سدد", "سداد", "دفعت", "دفع من الدين",
        "دفعة", "دفعه", "رجعت", "رجع", "سلمت", "سلم", "وفى", "وفا",
        "قبضت من", "اعطتني", "اعطاني", "عطتني", "عطاني", "دفع"
    )

    private val paidKeywords = listOf(
        "بيع نقدي", "شراء نقدي", "نقدي", "نقدا", "كاش", "مدفوعة", "مدفوع",
        "مبيعات", "بعت", "مبيع", "دفع كامل", "مدفوع كامل"
    )

    private val debtKeywords = listOf(
        "دين", "بالدين", "عالدفتر", "على الدفتر", "عالحساب", "على الحساب",
        "آجل", "اجل", "سلفة", "سلف", "سجل على", "سجل دين", "حط على",
        "قيد على", "اكتب على", "عليها", "عليه", "شكة", "شكه", "اخذ بالدين",
        "اخدت بالدين", "اخذ", "اخدت", "اشترى بالدين"
    )

    private val stopWords = setOf(
        "سجل", "سجلي", "حط", "حطلي", "اكتب", "اكتبلي", "قيد", "اضف", "ضيف",
        "دين", "بالدين", "مديونية", "تسديد", "سدد", "سددت", "سداد", "دفعة", "دفعه",
        "دفع", "دفعت", "بيع", "شراء", "نقدي", "نقدا", "كاش", "مدفوع", "مدفوعة",
        "مبيعات", "بعت", "على", "علي", "ل", "لـ", "من", "عند", "ب", "بـ", "حق", "ثمن", "مقابل",
        "شيكل", "شواكل", "اغورة", "اغوره", "اغورات", "قرش", "قروش", "ونص", "وربع",
        "ونصف", "الا", "ربع", "نص", "حساب", "الحساب", "الدفتر", "دفتر", "العملية", "عملية",
        "معاملة", "معامله", "جديدة", "جديده", "من", "ال", "في", "و", "بقيمة", "بقيمه", "بمبلغ", "مبلغ",
        "ع", "عالدفتر", "عالحساب", "للدفتر", "فورا", "الان", "اليوم", "اعطاني", "اعطتني", "عطاني", "عطتني"
    )

    private val productMarkers = listOf("مقابل", "حق", "ثمن", "علشان", "عشان", "اغراض", "بضاعة", "بضاعه", "منتج", "شراء", "من اجل")

    override suspend fun parseAudio(
        audioBytes: ByteArray,
        mimeType: String,
        customers: List<CustomerRef>,
        dialect: String
    ): RawParsedTransaction {
        throw VoiceParsingException(
            code = "AUDIO_REQUIRES_GEMINI",
            httpStatus = 503,
            message = "GEMINI_API_KEY is not configured; audio parsing requires Gemini API.",
            messageAr = "تحليل الصوت يحتاج ضبط GEMINI_API_KEY المجاني من Google AI Studio. يمكنك تجربة /api/v1/voice/parse-text مجاناً بدون مفتاح."
        )
    }

    override suspend fun parseText(
        text: String,
        customers: List<CustomerRef>,
        dialect: String
    ): RawParsedTransaction {
        val cleaned = ArabicTextNormalizer.cleanTranscript(text)
        val normalized = ArabicTextNormalizer.normalizeForMatching(cleaned)

        val type = detectType(normalized)
        val extractedAmount = ArabicNumberParser.extractAmount(cleaned)
        val customerName = extractCustomerName(cleaned, normalized, customers, extractedAmount?.matchedText)
        val product = extractProduct(cleaned, normalized, customerName, extractedAmount?.matchedText)

        var confidence = 0.0
        if (type != null) confidence += 0.35
        if (extractedAmount != null) confidence += 0.40
        if (type == TransactionType.PAID || customerName != null) confidence += 0.20
        if (product != null) confidence += 0.05

        return RawParsedTransaction(
            transcript = cleaned,
            type = type,
            amountInShekels = extractedAmount?.amountInShekels,
            customerName = customerName,
            product = product,
            currency = "ILS",
            confidence = confidence.coerceIn(0.0, 0.95),
            provider = providerName
        )
    }

    private fun detectType(normalized: String): TransactionType? {
        // Paid / cash sale keywords checked before generic "دفع"
        val hasCashMarker = paidKeywords.any { normalized.contains(ArabicTextNormalizer.normalizeForMatching(it)) }
        val hasDebtMarker = debtKeywords.any { normalized.contains(ArabicTextNormalizer.normalizeForMatching(it)) }
        val hasPaymentMarker = paymentKeywords.any { normalized.contains(ArabicTextNormalizer.normalizeForMatching(it)) }

        return when {
            normalized.contains("تسديد دين") || normalized.contains("سداد دين") -> TransactionType.PAYMENT
            hasCashMarker && !hasDebtMarker -> TransactionType.PAID
            hasPaymentMarker && !hasDebtMarker -> TransactionType.PAYMENT
            hasDebtMarker -> TransactionType.DEBT
            // Levantine pattern: "سجل على ابو احمد 35" -> DEBT
            Regex("(سجل|حط|اكتب|قيد)\\s+عل[ىي]").containsMatchIn(normalized) -> TransactionType.DEBT
            else -> null
        }
    }

    private fun extractCustomerName(
        cleaned: String,
        normalized: String,
        customers: List<CustomerRef>,
        matchedAmountSpan: String?
    ): String? {
        // 1) Fast path: check if an existing customer name literally appears in the utterance (normalized)
        val directMatch = customers
            .sortedByDescending { it.name.length }
            .firstOrNull { customer ->
                val normCustomer = ArabicTextNormalizer.normalizeForMatching(customer.name)
                normCustomer.isNotBlank() && normalized.contains(normCustomer)
            }
        if (directMatch != null) {
            return directMatch.name
        }

        // 2) Skip customer extraction for anonymous cash sales like "بيع نقدي 20 شيكل"
        val isAnonymousCash = paidKeywords.any { normalized.contains(ArabicTextNormalizer.normalizeForMatching(it)) } &&
            !normalized.contains("من ") && !normalized.contains("ل") && !normalized.contains("على ")
        if (isAnonymousCash) {
            return null
        }

        // 3) Check explicit Arabic preposition patterns: "على X", "من X", "للزبون X", "لـ X"
        val patternCandidates = listOf(
            Regex("(?:عل[ىي]|من|عند|للزبون|للعميل|ل)\\s+([\\p{IsArabic}]{2,}(?:\\s+[\\p{IsArabic}]{2,})?)")
        )
        for (regex in patternCandidates) {
            val match = regex.find(cleaned) ?: continue
            val candidate = cleanupNameCandidate(match.groupValues[1], matchedAmountSpan)
            if (candidate != null) return candidate
        }

        // 4) Leading name pattern: e.g. "ام محمد سددت 50 شيكل" or "أبو أحمد اخذ 35 دين"
        val leadingTokens = cleaned.split(Regex("\\s+"))
            .takeWhile { token ->
                val n = ArabicTextNormalizer.normalizeForMatching(token)
                n.isNotEmpty() && !n.first().isDigit() && n !in stopWords
            }
            .take(3)

        if (leadingTokens.isNotEmpty()) {
            val candidate = cleanupNameCandidate(leadingTokens.joinToString(" "), matchedAmountSpan)
            if (candidate != null) return candidate
        }

        return null
    }

    private fun cleanupNameCandidate(raw: String, matchedAmountSpan: String?): String? {
        val amountTokens = matchedAmountSpan
            ?.let { ArabicTextNormalizer.normalizeForMatching(it).split(" ").toSet() }
            ?: emptySet()

        val cleanedTokens = raw
            .replace(Regex("[.,،؛:!?؟]"), " ")
            .split(Regex("\\s+"))
            .takeWhile { token ->
                val n = ArabicTextNormalizer.normalizeForMatching(token)
                n.isNotEmpty() &&
                    !n.first().isDigit() &&
                    n !in stopWords &&
                    n !in amountTokens &&
                    n !in productMarkers &&
                    !isNumberWord(n)
            }
            .take(3)

        if (cleanedTokens.isEmpty()) return null
        val name = cleanedTokens.joinToString(" ").trim()
        return name.takeIf { it.length >= 2 }
    }

    private fun isNumberWord(normalizedToken: String): Boolean {
        val stripped = normalizedToken.removePrefix("و")
        return stripped in setOf(
            "واحد", "اثنين", "اتنين", "ثلاثه", "تلاته", "اربعه", "خمسه", "سته", "سبعه", "ثمانيه", "تمانيه", "تسعه",
            "عشره", "عشرين", "ثلاثين", "تلاتين", "اربعين", "خمسين", "ستين", "سبعين", "ثمانين", "تمانين", "تسعين",
            "ميه", "مايه", "ميتين", "الف", "الفين", "الاف", "نص", "ربع", "ثلث",
            "حداشر", "اتناشر", "تلاتاشر", "اربعتاشر", "خمستاشر", "ستاشر", "سبعتاشر", "تمنتاشر", "تسعتاشر",
            "خمسميه", "اربعميه", "تلتميه", "تلاتميه", "ستميه", "سبعميه", "تمنميه", "تسعميه"
        )
    }

    private fun extractProduct(
        cleaned: String,
        normalized: String,
        customerName: String?,
        matchedAmountSpan: String?
    ): String? {
        for (marker in productMarkers) {
            val regex = Regex("$marker\\s+([^.,،؛!?]+)")
            val match = regex.find(normalized) ?: continue
            val value = match.groupValues[1].trim()
                .split(" ")
                .filter { it.isNotBlank() && it !in stopWords && !it.first().isDigit() }
                .joinToString(" ")
                .trim()
            if (value.length >= 2 && value != ArabicTextNormalizer.normalizeForMatching(customerName ?: "")) {
                return value
            }
        }

        // Trailing words after currency ("... 35 شيكل سكر وشاي")
        val afterCurrency = Regex("(?:شيكل|شواكل|اغوره|اغورات|قرش)\\s+(.+)$").find(cleaned)?.groupValues?.get(1)
        if (!afterCurrency.isNullOrBlank()) {
            val normCustomer = ArabicTextNormalizer.normalizeForMatching(customerName ?: "")
            val candidate = afterCurrency
                .replace(Regex("[.,،؛:!?؟]"), " ")
                .split(Regex("\\s+"))
                .filter {
                    val n = ArabicTextNormalizer.normalizeForMatching(it)
                    n.isNotBlank() && n !in stopWords && n !in normCustomer.split(" ") && n != matchedAmountSpan
                }
                .joinToString(" ")
                .trim()
            if (candidate.length >= 2) return candidate
        }

        return null
    }
}
