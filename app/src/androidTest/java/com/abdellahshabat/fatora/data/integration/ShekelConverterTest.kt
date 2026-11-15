package com.abdellahshabat.fatora.data.integration

import com.abdellahshabat.fatora.domain.util.ShekelConverter
import org.junit.Assert
import org.junit.Test

class ShekelConverterTest {

    @Test
    fun validAmount_shouldConvertShekelsToAgorot() {
        val result = ShekelConverter.toAgorot("10.50")

        Assert.assertEquals(1050L, result)
    }

    @Test
    fun emptyAmount_shouldBeRejected() {
        Assert.assertThrows(IllegalArgumentException::class.java) {
            ShekelConverter.toAgorot("")
        }
    }

    @Test
    fun zeroAmount_shouldBeRejected() {
        Assert.assertThrows(IllegalArgumentException::class.java) {
            ShekelConverter.toAgorot("0")
        }
    }

    @Test
    fun negativeAmount_shouldBeRejected() {
        Assert.assertThrows(IllegalArgumentException::class.java) {
            ShekelConverter.toAgorot("-5")
        }
    }

    @Test
    fun moreThanTwoDecimalPlaces_shouldBeRejected() {
        Assert.assertThrows(IllegalArgumentException::class.java) {
            ShekelConverter.toAgorot("10.555")
        }
    }
}