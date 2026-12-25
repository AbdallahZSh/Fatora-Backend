package com.abdellahshabat.fatora.voice.service

import com.abdellahshabat.fatora.voice.config.AppConfig
import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.ParsedTransactionDto
import com.abdellahshabat.fatora.voice.model.RawParsedTransaction
import com.abdellahshabat.fatora.voice.model.TransactionType
import com.abdellahshabat.fatora.voice.model.VoiceParseResponse
import com.abdellahshabat.fatora.voice.util.CustomerMatcher
import com.abdellahshabat.fatora.voice.util.ShekelConverter
import org.slf4j.LoggerFactory

/**
 * Core orchestration service for parsing voice/text into a Fatora transaction DTO.
 *
 * Responsibilities:
 * - Extracts transaction data using Gemini or the rule-based parser.
 * - Converts Shekels to Agorot.
 * - Matches customer names against active Room customers.
 * - Validates required transaction fields.
 * - Requires user confirmation before saving.
 */
class VoiceTransactionService(
    private val config: AppConfig,
    private val geminiParser: VoiceTransactionParser,
    private val ruleBasedParser: VoiceTransactionParser = ArabicRuleBasedParser()
) {
    private val logger =
        LoggerFactory.getLogger(VoiceTransactionService::class.java)

    suspend fun parseAudio(
        audioBytes: ByteArray,
        mimeType: String,
        customers: List<CustomerRef>,
        dialect: String = "palestinian"
    ): VoiceParseResponse {

        val raw = if (config.isGeminiConfigured) {
            geminiParser.parseAudio(audioBytes, mimeType, customers, dialect)
        } else {
            ruleBasedParser.parseAudio(audioBytes, mimeType, customers, dialect)
        }

        return enrichAndBuildResponse(raw, customers)
    }

    suspend fun parseText(
        text: String,
        customers: List<CustomerRef>,
        dialect: String = "palestinian"
    ): VoiceParseResponse {

        val raw = if (config.isGeminiConfigured) {
            try {
                geminiParser.parseText(text, customers, dialect)
            } catch (ex: VoiceParsingException) {
                if (
                    config.enableRuleBasedFallback &&
                    (
                        ex.code == "GEMINI_RATE_LIMITED" ||
                        ex.code == "GEMINI_NETWORK_ERROR"
                    )
                ) {
                    logger.warn(
                        "Gemini unavailable ({}), falling back to rule-based parser",
                        ex.code
                    )

                    ruleBasedParser.parseText(text, customers, dialect)
                } else {
                    throw ex
                }
            }
        } else {
            ruleBasedParser.parseText(text, customers, dialect)
        }

        return enrichAndBuildResponse(raw, customers)
    }

    private fun enrichAndBuildResponse(
        raw: RawParsedTransaction,
        customers: List<CustomerRef>
    ): VoiceParseResponse {

        // Convert the extracted amount from Shekels to Agorot.
        // تحويل المبلغ من الشيكل إلى الأغورة.
        val amountInAgorot =
            ShekelConverter.toAgorotOrNull(raw.amountInShekels)

        val formattedShekels =
            amountInAgorot?.let { ShekelConverter.toShekels(it) }

        // Match the extracted customer name against active customers.
        // مطابقة اسم الزبون مع الزبائن الموجودين.
        val match = CustomerMatcher.match(raw.customerName, customers)

        val missingFields = mutableListOf<String>()

        // Transaction type is required.
        // نوع المعاملة مطلوب.
        if (raw.type == null) {
            missingFields.add("type")
        }

        // Amount is required.
        // المبلغ مطلوب.
        if (amountInAgorot == null) {
            missingFields.add("amount")
        }

        // Every transaction requires an existing customer ID.
        // كل معاملة لازم ترتبط بزبون موجود فعلياً.
        if (raw.customerName.isNullOrBlank()) {
            missingFields.add("customerName")
        } else if (match.matchedCustomerId == null) {
            missingFields.add("customerId")
        }

        val dto = ParsedTransactionDto(
            type = raw.type,
            typeLabelAr = raw.type?.labelAr,
            amount = amountInAgorot,
            amountInShekels = formattedShekels,
            currency = "ILS",
            product = raw.product,
            customerName = raw.customerName,
            matchedCustomerId = match.matchedCustomerId,
            matchedCustomerName = match.matchedCustomerName,
            customerMatchConfidence = match.confidence,
            isNewCustomer = if (raw.customerName.isNullOrBlank()) {
                false
            } else {
                match.isNewCustomer
            },
            suggestedCustomers = match.suggestedCustomers
        )

        val messageAr = buildArabicMessage(dto, missingFields)

        return VoiceParseResponse(
            success = missingFields.isEmpty(),
            provider = raw.provider,
            transcript = raw.transcript,
            transaction = dto,
            confidence = round2(raw.confidence),

            // Always require confirmation before saving to Room.
            // لازم المستخدم يؤكد العملية قبل الحفظ.
            needsConfirmation = true,

            missingFields = missingFields,
            messageAr = messageAr
        )
    }

    private fun buildArabicMessage(
        dto: ParsedTransactionDto,
        missingFields: List<String>
    ): String {

        if (missingFields.isNotEmpty()) {
            val missingLabels = missingFields.map {
                when (it) {
                    "type" -> "نوع المعاملة (دين / تسديد دين / بيع نقدي)"
                    "amount" -> "المبلغ"
                    "customerName" -> "اسم الزبون"
                    "customerId" -> "اختيار الزبون الصحيح أو إنشاء زبون جديد"
                    else -> it
                }
            }.joinToString("، ")

            return "تم التعرف على بعض البيانات، يرجى استكمال: $missingLabels."
        }

        val amountStr = "${dto.amountInShekels} شيكل"
        val displayCustomer = dto.matchedCustomerName ?: dto.customerName
        val newCustomerNote =
            if (dto.isNewCustomer) " (زبون جديد)" else ""

        val productNote = dto.product?.let { " - $it" } ?: ""

        return when (dto.type) {
            TransactionType.DEBT ->
                "تم استخراج دين بمبلغ $amountStr على $displayCustomer$newCustomerNote$productNote."

            TransactionType.PAYMENT ->
                "تم استخراج تسديد دين بمبلغ $amountStr من $displayCustomer$newCustomerNote$productNote."

            TransactionType.PAID ->
                "تم استخراج بيع نقدي بمبلغ $amountStr - $displayCustomer$newCustomerNote$productNote."

            null ->
                "تعذر تحديد نوع المعاملة."
        }
    }

    private fun round2(value: Double): Double =
        kotlin.math.round(value * 100.0) / 100.0
}
