package com.abdellahshabat.fatora.voice

import com.abdellahshabat.fatora.voice.model.CustomerRef
import com.abdellahshabat.fatora.voice.util.CustomerMatcher
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomerMatcherTest {

    private val customers = listOf(
        CustomerRef(id = "c1", name = "أبو أحمد"),
        CustomerRef(id = "c2", name = "أم محمد"),
        CustomerRef(id = "c3", name = "خالد النجار")
    )

    @Test
    fun `matches exact and normalized Arabic names`() {
        val exact = CustomerMatcher.match("أبو أحمد", customers)
        assertEquals("c1", exact.matchedCustomerId)
        assertEquals(1.0, exact.confidence)
        assertFalse(exact.isNewCustomer)

        val normalized = CustomerMatcher.match("ابو احمد", customers)
        assertEquals("c1", normalized.matchedCustomerId)
        assertFalse(normalized.isNewCustomer)

        val um = CustomerMatcher.match("ام محمد", customers)
        assertEquals("c2", um.matchedCustomerId)
        assertFalse(um.isNewCustomer)
    }

    @Test
    fun `fuzzy matches minor spelling variations`() {
        val fuzzy = CustomerMatcher.match("خالد نجار", customers)
        assertEquals("c3", fuzzy.matchedCustomerId)
        assertNotNull(fuzzy.confidence)
        assertFalse(fuzzy.isNewCustomer)
    }

    @Test
    fun `flags completely unknown customer as new`() {
        val result = CustomerMatcher.match("رامي العطار", customers)
        assertNull(result.matchedCustomerId)
        assertTrue(result.isNewCustomer)
    }

    @Test
    fun `returns suggestions when two customers are ambiguous`() {
        val similar = listOf(
            CustomerRef(id = "a1", name = "أحمد علي"),
            CustomerRef(id = "a2", name = "أحمد حسن")
        )
        val result = CustomerMatcher.match("أحمد", similar)
        assertNull(result.matchedCustomerId)
        assertEquals(2, result.suggestedCustomers.size)
    }

    @Test
    fun `handles null customer name cleanly`() {
        val result = CustomerMatcher.match(null, customers)
        assertNull(result.matchedCustomerId)
        assertFalse(result.isNewCustomer)
        assertTrue(result.suggestedCustomers.isEmpty())
    }
}
