package cu.chavito.ui

import java.math.BigDecimal
import java.math.RoundingMode

internal data class MobileLineBalance(
    val balance: String?, val internet: String?, val voice: String?, val messages: String?
)
internal data class MobileLineBonus(val count: Int, val expiry: String?)

/** Reads only the observed *222# fields; other network text remains available verbatim. */
internal object MobileLineBalanceParser {
    private fun field(text: String, pattern: String): MatchResult? =
        Regex(pattern, RegexOption.IGNORE_CASE).find(text)

    fun bonus(text: String): MobileLineBonus? {
        if (Regex("error|no disponible|solicitud|oferta|promo|intente", RegexOption.IGNORE_CASE).containsMatchIn(text)) return null
        val quantities = Regex("\\b[0-9]+(?:[.,][0-9]+)?\\s*(?:GB|MB|KB)\\b|\\bilimitad[oa]\\b", RegexOption.IGNORE_CASE).findAll(text).toList()
        // Only one named resource can be assigned without guessing how the carrier groups multiple quantities.
        if (quantities.size != 1 || !Regex("datos|internet|\\.cu|whatsapp|facebook|lte|4g|nocturn|nauta", RegexOption.IGNORE_CASE).containsMatchIn(text)) return null
        val date = field(text, "(?:vence|vencimiento|vigente hasta|v[aá]lido hasta)\\s*:?\\s*([0-9]{1,4}[-/][0-9]{1,2}[-/][0-9]{2,4})")?.groupValues?.get(1)
        return MobileLineBonus(1, date)
    }

    fun parse(text: String): MobileLineBalance {
        val amount = field(text, "\\bSaldo:\\s*([0-9]+(?:[.,][0-9]+)?)\\s*(CUP)\\b")
            ?.let { "${it.groupValues[1]} ${it.groupValues[2].uppercase()}" }
        val data = field(text, "\\bDatos:\\s*([0-9]+(?:[.,][0-9]+)?)\\s*(MB|GB)\\b")
        val internet = data?.let {
            val number = it.groupValues[1].replace(',', '.').toBigDecimalOrNull()
            if (number == null) null
            else if (it.groupValues[2].equals("MB", true))
                "${number.divide(BigDecimal(1000), 2, RoundingMode.HALF_UP).toPlainString()} GB"
            else "${it.groupValues[1]} GB"
        }
        val voice = field(text, "\\bVoz:\\s*([0-9]{1,3}:[0-9]{2}:[0-9]{2})\\b")?.groupValues?.get(1)
        val messages = field(text, "\\bSMS:\\s*([0-9]+)\\b")?.groupValues?.get(1)
        return MobileLineBalance(amount, internet, voice, messages)
    }
}
