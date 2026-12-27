package cu.chavito.ui

import java.math.BigDecimal

/** Validates local input only; network limits and account ownership remain bank decisions. */
internal object MobileRechargeInput {
    fun contactPhone(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.any { !it.isDigit() && it !in "+-(). " }) return null
        val digits = trimmed.filter { it in '0'..'9' }
        val local = when {
            digits.length == 8 -> digits
            digits.length == 10 && digits.startsWith("53") -> digits.substring(2)
            else -> return null
        }
        return local.takeIf { it.matches(Regex("[56][0-9]{7}")) }
    }
    fun validPhone(number: String): Boolean = number.matches(Regex("(?:53)?[56][0-9]{7}"))

    fun parseAmount(input: String): BigDecimal? {
        val value = input.trim().replace(',', '.')
        if (!value.matches(Regex("[0-9]{1,9}(?:\\.[0-9]{1,2})?"))) return null
        return value.toBigDecimalOrNull()?.takeIf { it >= BigDecimal.ONE && it <= BigDecimal(360) && it.stripTrailingZeros().scale() <= 0 }
    }
}
