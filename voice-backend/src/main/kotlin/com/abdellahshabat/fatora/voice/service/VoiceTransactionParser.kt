package com.abdellahshabat.fatora.voice.service

import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.RawParsedTransaction

/**
 * Pluggable interface for voice and text transaction extraction providers.
 * Implement this interface to add alternative free/self-hosted providers (e.g., Groq Whisper, whisper.cpp).
 */
interface VoiceTransactionParser {
    val providerName: String

    suspend fun parseAudio(
        audioBytes: ByteArray,
        mimeType: String,
        customers: List<CustomerRef>,
        dialect: String
    ): RawParsedTransaction

    suspend fun parseText(
        text: String,
        customers: List<CustomerRef>,
        dialect: String
    ): RawParsedTransaction
}

/**
 * Structured domain exception for voice/text parsing failures mapped to clean HTTP status codes.
 */
class VoiceParsingException(
    val code: String,
    val httpStatus: Int,
    override val message: String,
    val messageAr: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
