package com.abdellahshabat.fatora.voice

import com.abdellahshabat.fatora.voice.util.ShekelConverter
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShekelConverterTest {

    @Test
    fun `converts valid shekel amounts to agorot`() {
        assertEquals(3500L, ShekelConverter.toAgorot("35"))
        assertEquals(3500L, ShekelConverter.toAgorot("35.00"))
        assertEquals(1250L, ShekelConverter.toAgorot("12.5"))
        assertEquals(1255L, ShekelConverter.toAgorot("12.55"))
        assertEquals(50L, ShekelConverter.toAgorot("0.50"))
        assertEquals(3500L, ShekelConverter.toAgorot("٣٥"))
        assertEquals(2050L, ShekelConverter.toAgorot("٢٠,٥"))
    }

    @Test
    fun `converts agorot back to shekel string`() {
        assertEquals("35.00", ShekelConverter.toShekels(3500L))
        assertEquals("20.50", ShekelConverter.toShekels(2050L))
        assertEquals("0.50", ShekelConverter.toShekels(50L))
    }

    @Test
    fun `rejects invalid amounts`() {
        assertThrows<IllegalArgumentException> { ShekelConverter.toAgorot("") }
        assertThrows<IllegalArgumentException> { ShekelConverter.toAgorot("0") }
        assertThrows<IllegalArgumentException> { ShekelConverter.toAgorot("-5") }
        assertThrows<IllegalArgumentException> { ShekelConverter.toAgorot("10.123") }
        assertNull(ShekelConverter.toAgorotOrNull("abc"))
    }
}
