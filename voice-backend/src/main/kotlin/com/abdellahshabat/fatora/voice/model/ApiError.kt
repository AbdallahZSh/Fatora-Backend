package com.abdellahshabat.fatora.voice.model

import kotlinx.serialization.Serializable

/**
 * Unified error payload returned on 4xx / 5xx responses.
 */
@Serializable
data class ApiError(
    val success: Boolean = false,
    val code: String,
    val message: String,
    val messageAr: String
)
