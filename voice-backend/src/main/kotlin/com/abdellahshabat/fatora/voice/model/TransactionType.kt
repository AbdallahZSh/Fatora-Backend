package com.abdellahshabat.fatora.voice.model

import kotlinx.serialization.Serializable

/**
 * Exact mirror of com.abdellahshabat.fatora.data.database.entity.TransactionType
 *
 * - DEBT    : دين      (Customer owes the shop)
 * - PAYMENT : تسديد دين (Customer paid off debt to the shop)
 * - PAID    : بيع نقدي  (Fully paid cash transaction)
 */
@Serializable
enum class TransactionType(val labelAr: String) {
    DEBT("دين"),
    PAYMENT("تسديد دين"),
    PAID("بيع نقدي")
}
