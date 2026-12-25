package com.abdellahshabat.fatora.voice.model

import kotlinx.serialization.Serializable

/**
 * Lightweight customer reference sent by Flutter from the local Room database.
 * Only active (isArchived = false) customers should be sent for matching.
 */
@Serializable
data class CustomerRef(
    val id: String,
    val name: String
)

/**
 * Request body for POST /api/v1/voice/parse-text
 */
@Serializable
data class ParseTextRequest(
    val text: String,
    val customers: List<CustomerRef> = emptyList(),
    val dialect: String = "palestinian"
)

/**
 * Suggested customer match when a spoken name is ambiguous or slightly misspelled.
 */
@Serializable
data class SuggestedCustomer(
    val id: String,
    val name: String,
    val confidence: Double
)

/**
 * Parsed transaction mapped 1-to-1 to Fatora's Room Transaction entity:
 * - [type]            -> Transaction.type (DEBT | PAYMENT | PAID)
 * - [amount]          -> Transaction.amount (Long, in Agorot)
 * - [amountInShekels] -> Human-readable decimal string compatible with ShekelConverter & UseCases
 * - [currency]        -> Transaction.currency (default "ILS")
 * - [product]         -> Transaction.product (nullable)
 * - [matchedCustomerId] -> Transaction.customerId (when matched to an existing active customer)
 */
@Serializable
data class ParsedTransactionDto(
    val type: TransactionType? = null,
    val typeLabelAr: String? = null,
    val amount: Long? = null,
    val amountInShekels: String? = null,
    val currency: String = "ILS",
    val product: String? = null,
    val customerName: String? = null,
    val matchedCustomerId: String? = null,
    val matchedCustomerName: String? = null,
    val customerMatchConfidence: Double? = null,
    val isNewCustomer: Boolean = false,
    val suggestedCustomers: List<SuggestedCustomer> = emptyList()
)

/**
 * Unified response returned by both /parse-audio and /parse-text.
 */
@Serializable
data class VoiceParseResponse(
    val success: Boolean,
    val provider: String,
    val transcript: String,
    val transaction: ParsedTransactionDto,
    val confidence: Double,
    val needsConfirmation: Boolean,
    val missingFields: List<String> = emptyList(),
    val messageAr: String
)

/**
 * Internal raw extraction result returned by any [VoiceTransactionParser] provider
 * before validation, Agorot conversion, and customer matching.
 */
data class RawParsedTransaction(
    val transcript: String,
    val type: TransactionType?,
    val amountInShekels: String?,
    val customerName: String?,
    val product: String?,
    val currency: String = "ILS",
    val confidence: Double,
    val provider: String
)

@Serializable
data class HealthResponse(
    val status: String,
    val service: String,
    val version: String,
    val geminiConfigured: Boolean,
    val geminiModel: String,
    val ruleBasedFallbackEnabled: Boolean
)
