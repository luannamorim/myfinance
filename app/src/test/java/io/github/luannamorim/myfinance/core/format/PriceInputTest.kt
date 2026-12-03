package io.github.luannamorim.myfinance.core.format

import io.github.luannamorim.myfinance.domain.model.NumberFormatStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class PriceInputTest {

    @Test
    fun decimals_twoFromOneUp_orWithoutQuote() {
        assertEquals(2, PriceInput.decimalsFor(null))
        assertEquals(2, PriceInput.decimalsFor(BigDecimal.ZERO))
        assertEquals(2, PriceInput.decimalsFor(BigDecimal("1")))
        assertEquals(2, PriceInput.decimalsFor(BigDecimal("121.79")))
        assertEquals(2, PriceInput.decimalsFor(BigDecimal("63336.84")))
    }

    @Test
    fun decimals_belowOne_keepFourSignificantDigits_upToEight() {
        assertEquals(4, PriceInput.decimalsFor(BigDecimal("0.1534")))
        assertEquals(4, PriceInput.decimalsFor(BigDecimal("0.5")))
        assertEquals(5, PriceInput.decimalsFor(BigDecimal("0.0812")))
        assertEquals(8, PriceInput.decimalsFor(BigDecimal("0.00001234")))
        assertEquals(8, PriceInput.decimalsFor(BigDecimal("0.00000379")))
    }

    @Test
    fun valueOf_fillsFromTheLastPlace() {
        assertNull(PriceInput.valueOf("", 2))
        assertEquals(BigDecimal("121.28"), PriceInput.valueOf("12128", 2))
        assertEquals(BigDecimal("0.03"), PriceInput.valueOf("3", 2))
        assertEquals(BigDecimal("0.1534"), PriceInput.valueOf("1534", 4))
        assertEquals(BigDecimal("0.00001234"), PriceInput.valueOf("1234", 8))
        assertNull(PriceInput.valueOf("12,28", 2))
        assertNull(PriceInput.valueOf("12345678901234", 2))
    }

    @Test
    fun digitsOf_roundTrips_andCutsExtraPlaces() {
        assertEquals("", PriceInput.digitsOf(null, 2))
        assertEquals("", PriceInput.digitsOf(BigDecimal.ZERO, 2))
        assertEquals("12128", PriceInput.digitsOf(BigDecimal("121.28"), 2))
        assertEquals("115000", PriceInput.digitsOf(BigDecimal("1150"), 2))
        assertEquals("1500", PriceInput.digitsOf(BigDecimal("0.15"), 4))
        assertEquals("15", PriceInput.digitsOf(BigDecimal("0.1534"), 2))
        assertEquals(BigDecimal("0.15"), PriceInput.shown(BigDecimal("0.1534"), 2))
    }

    @Test
    fun shownWithFixedPlaces_inEitherFormat() {
        val comma = MoneyFormatter(NumberFormatStyle.COMMA_DECIMAL)
        val dot = MoneyFormatter(NumberFormatStyle.DOT_DECIMAL)
        assertEquals("0,00", comma.formatFixed(BigDecimal.ZERO, 2))
        assertEquals("63.336,84", comma.formatFixed(BigDecimal("63336.84"), 2))
        assertEquals("63,336.84", dot.formatFixed(BigDecimal("63336.84"), 2))
        assertEquals("0,00001234", comma.formatFixed(BigDecimal("0.00001234"), 8))
        assertEquals("0,1500", comma.formatFixed(BigDecimal("0.15"), 4))
    }
}
