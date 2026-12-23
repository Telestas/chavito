package cu.chavito.ui

import java.math.BigDecimal

/** Validates local input only; network limits and account ownership remain bank decisions. */
internal object MobileRechargeInput {
    fun validPhone(number: String): Boolean = number.matches(Regex("(?:[0-9]{8}|[0-9]{10})"))

    fun parseAmount(input: String): BigDecimal? {
        val value = input.trim().replace(',', '.')
        if (!value.matches(Regex("[0-9]{1,9}(?:\\.[0-9]{1,2})?"))) return null
        return value.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
    }
}
