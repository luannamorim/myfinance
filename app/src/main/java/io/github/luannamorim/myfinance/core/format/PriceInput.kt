package io.github.luannamorim.myfinance.core.format

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Cash-register entry for a price per share or coin, like AmountInput: the digits fill in from the last decimal
 * place ("12128" → 121,28), so there is no separator to type. The places follow the quote: 2 from 1 up (or with no
 * quote yet); below 1, enough for 4 significant digits, up to 8 ("1534" → 0,1534 · "1234" → 0,00001234).
 */
object PriceInput {
    const val MIN_DECIMALS = 2
    const val MAX_DECIMALS = 8
    private const val SIGNIFICANT = 4

    /** Decimal places for a price near [quote]. */
    fun decimalsFor(quote: BigDecimal?): Int {
        if (quote == null || quote.signum() <= 0 || quote >= BigDecimal.ONE) return MIN_DECIMALS
        val q = quote.stripTrailingZeros()
        // Zeros between the point and the first significant digit: 0.00001234 → 4.
        val leadingZeros = q.scale() - q.precision()
        return (leadingZeros + SIGNIFICANT).coerceIn(MIN_DECIMALS, MAX_DECIMALS)
    }

    /** The price [digits] stand for with [decimals] places; empty is null, as is anything but digits or too many. */
    fun valueOf(digits: String, decimals: Int): BigDecimal? {
        if (digits.isEmpty()) return null
        val minor = AmountInput.minorOf(digits) ?: return null
        return BigDecimal.valueOf(minor, decimals)
    }

    /** The digit string for [value] with [decimals] places (extra places are cut); null or zero is empty. */
    fun digitsOf(value: BigDecimal?, decimals: Int): String {
        if (value == null || value.signum() <= 0) return ""
        return AmountInput.sanitize(value.setScale(decimals, RoundingMode.DOWN).unscaledValue().toString())
    }

    /** [value] with [decimals] places, as shown in the field (extra places are cut). */
    fun shown(value: BigDecimal?, decimals: Int): BigDecimal? = value?.setScale(decimals, RoundingMode.DOWN)
}
