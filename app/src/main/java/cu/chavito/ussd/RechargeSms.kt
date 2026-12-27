package cu.chavito.ussd

import java.math.BigDecimal
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

internal data class RechargeReceipt(val phone: String, val credited: BigDecimal, val paid: BigDecimal, val transaction: String)
internal data class RechargeLimitFailure(val phone: String, val limit: BigDecimal, val afterDate: String)

/** Recognizes only the observed Metropolitano receipt; unfamiliar messages stay unclassified. */
internal object RechargeSms {
    fun fingerprint(phone: String, attemptId: String): String = MessageDigest.getInstance("SHA-256")
        .digest("$attemptId:$phone".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun parse(sender: String?, body: String): RechargeReceipt? {
        if (!AuthenticationSms.isKnownSender(sender) || body.length > 4096) return null
        val normalized = Normalizer.normalize(body, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        if (!Regex("^\\s*banco metropolitano\\s*:\\s*la recarga se realizo con exito\\b").containsMatchIn(normalized)) return null
        fun single(pattern: String): String? = Regex(pattern).findAll(normalized).toList().singleOrNull()?.groupValues?.get(1)
        val credited = single("saldo acreditado\\s*:\\s*([0-9]+(?:[.,][0-9]{1,2})?)\\s*cup\\b")?.replace(',', '.')?.toBigDecimalOrNull() ?: return null
        val requested = single("saldo a acreditar\\s*:\\s*([0-9]+(?:[.,][0-9]{1,2})?)\\s*cup\\b")?.replace(',', '.')?.toBigDecimalOrNull() ?: return null
        val paid = single("monto pagado\\s*:\\s*([0-9]+(?:[.,][0-9]{1,2})?)\\s*cup\\b")?.replace(',', '.')?.toBigDecimalOrNull() ?: return null
        val phone = single("telefono\\s*:\\s*((?:53)?[56][0-9]{7})\\b") ?: return null
        val id = single("id transaccion\\s*:\\s*([a-z0-9]+)\\b") ?: return null
        if (credited <= BigDecimal.ZERO || paid < BigDecimal.ZERO || credited.compareTo(requested) != 0) return null
        return RechargeReceipt(phone.takeLast(8), credited, paid, id.uppercase(Locale.ROOT))
    }

    fun matches(receipt: RechargeReceipt, amount: String?, attemptId: String?, phoneHash: String?): Boolean {
        if (attemptId.isNullOrBlank() || phoneHash.isNullOrBlank()) return false
        val expected = amount?.toBigDecimalOrNull() ?: return false
        return receipt.credited.compareTo(expected) == 0 && fingerprint(receipt.phone, attemptId) == phoneHash
    }

    fun parseLimitFailure(sender: String?, body: String): RechargeLimitFailure? {
        if (!AuthenticationSms.isKnownSender(sender) || body.length > 4096) return null
        val text = Normalizer.normalize(body, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).trim()
        val match = Regex("^fallo la recarga del movil\\s+((?:53)?[56][0-9]{7})\\s+alcanzo el monto limite de recarga permitido en 30 dias\\s*\\(([0-9]+(?:[.,][0-9]{1,2})?)\\s*cup\\),?\\s*puede recargar posterior al dia\\s+([0-9]{1,2}[-/][0-9]{1,2}[-/][0-9]{4})\\.?$").matchEntire(text) ?: return null
        val limit = match.groupValues[2].replace(',', '.').toBigDecimalOrNull() ?: return null
        if (limit <= BigDecimal.ZERO) return null
        return RechargeLimitFailure(match.groupValues[1].takeLast(8), limit, match.groupValues[3])
    }

    fun matchesPhone(phone: String, attemptId: String?, phoneHash: String?): Boolean =
        !attemptId.isNullOrBlank() && !phoneHash.isNullOrBlank() && fingerprint(phone, attemptId) == phoneHash
}
