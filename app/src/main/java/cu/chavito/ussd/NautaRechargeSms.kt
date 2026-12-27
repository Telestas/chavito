package cu.chavito.ussd

import java.math.BigDecimal
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

internal data class NautaBankReceipt(val account: String, val credited: BigDecimal, val paid: BigDecimal, val transaction: String)

/** Recognizes the observed bank receipt; other messages remain unclassified. */
internal object NautaRechargeSms {
    private fun normalize(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

    fun fingerprint(account: String, attemptId: String): String = MessageDigest.getInstance("SHA-256")
        .digest("$attemptId:${account.trim().lowercase(Locale.ROOT)}".toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    fun parseBank(sender: String?, body: String): NautaBankReceipt? {
        if (!AuthenticationSms.isKnownSender(sender) || body.length > 4096) return null
        val text = normalize(body)
        val header = Regex("^\\s*banco metropolitano\\s*:\\s*la cuenta\\s*:\\s*([^\\s]+@nauta\\.(?:com|co)\\.cu)\\s+ha sido recargada con\\s+([0-9]+(?:[.,][0-9]{1,2})?)\\s+cup\\b")
            .find(text) ?: return null
        fun one(pattern: String) = Regex(pattern).findAll(text).toList().singleOrNull()?.groupValues?.get(1)
        val paid = one("\\bimporte pagado\\s*:\\s*([0-9]+(?:[.,][0-9]{1,2})?)(?:\\s+cup)?\\s*(?=[.\\n]|$)")?.replace(',', '.')?.toBigDecimalOrNull() ?: return null
        val credited = header.groupValues[2].replace(',', '.').toBigDecimalOrNull() ?: return null
        val transaction = one("\\bid transaccion\\s*:\\s*([a-z0-9]+)\\b") ?: return null
        if (credited <= BigDecimal.ZERO || paid < BigDecimal.ZERO) return null
        return NautaBankReceipt(header.groupValues[1], credited, paid, transaction.uppercase(Locale.ROOT))
    }

    fun matches(receipt: NautaBankReceipt, amount: String?, attemptId: String?, accountHash: String?): Boolean {
        if (attemptId.isNullOrBlank() || accountHash.isNullOrBlank()) return false
        val expected = amount?.toBigDecimalOrNull() ?: return false
        return receipt.credited.compareTo(expected) == 0 && fingerprint(receipt.account, attemptId) == accountHash
    }
}
