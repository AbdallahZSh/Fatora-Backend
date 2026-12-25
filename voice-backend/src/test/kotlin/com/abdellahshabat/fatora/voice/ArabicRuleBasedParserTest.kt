package com.abdellahshabat.fatora.voice

import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.model.TransactionType
import com.abdellahshabat.fatora.voice.service.ArabicRuleBasedParser
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ArabicRuleBasedParserTest {

    private val parser = ArabicRuleBasedParser()
    private val customers = listOf(
        CustomerRef(id = "c1", name = "أبو أحمد"),
        CustomerRef(id = "c2", name = "أم محمد")
    )

    @Test
    fun `parses Palestinian debt with digits and product`() = runBlocking {
        val result = parser.parseText("سجل دين على أبو أحمد 35 شيكل سكر وشاي", customers, "palestinian")
        assertEquals(TransactionType.DEBT, result.type)
        assertEquals("35.00", result.amountInShekels)
        assertEquals("أبو أحمد", result.customerName)
        assertEquals("سكر وشاي", result.product)
    }

    @Test
    fun `parses debt with spoken Arabic number words`() = runBlocking {
        val result = parser.parseText("حط دين على ابو احمد خمسة وثلاثين شيكل ونص", customers, "palestinian")
        assertEquals(TransactionType.DEBT, result.type)
        assertEquals("35.50", result.amountInShekels)
        assertEquals("أبو أحمد", result.customerName)
    }

    @Test
    fun `parses payment transaction`() = runBlocking {
        val result = parser.parseText("أم محمد سددت 50 شيكل", customers, "palestinian")
        assertEquals(TransactionType.PAYMENT, result.type)
        assertEquals("50.00", result.amountInShekels)
        assertEquals("أم محمد", result.customerName)
    }

    @Test
    fun `parses anonymous cash sale PAID`() = runBlocking {
        val result = parser.parseText("بيع نقدي 20 شيكل", customers, "palestinian")
        assertEquals(TransactionType.PAID, result.type)
        assertEquals("20.00", result.amountInShekels)
        assertNull(result.customerName)
    }

    @Test
    fun `parses agorot amount`() = runBlocking {
        val result = parser.parseText("بيع نقدي 50 أغورة", customers, "palestinian")
        assertEquals(TransactionType.PAID, result.type)
        assertEquals("0.50", result.amountInShekels)
    }

    @Test
    fun `parses spoken hundreds`() = runBlocking<Unit> {
        val result = parser.parseText("دين على خالد مية وعشرين شيكل", customers, "palestinian")
        assertEquals(TransactionType.DEBT, result.type)
        assertEquals("120.00", result.amountInShekels)
        assertNotNull(result.customerName)
    }
}
