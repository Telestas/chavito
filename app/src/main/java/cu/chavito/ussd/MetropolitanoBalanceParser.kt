package cu.chavito.ussd

import java.text.Normalizer
import java.util.Locale

internal sealed interface MetropolitanoBalance {
    data class Single(val accounting: String, val available: String) : MetropolitanoBalance
    data class Account(val name: String?, val last4: String, val available: String, val currency: String)
    data class Accounts(val accounts: List<Account>) : MetropolitanoBalance
}

/** Parses only the observed message shapes. Unknown or incomplete messages remain unparsed. */
internal object MetropolitanoBalanceParser {
    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ")
        .trim()

    private val money = Regex("^(?:(?:CR|DR)\\s+)?[+-]?[0-9][0-9.,]*\\s+[A-Z]{3}$", RegexOption.IGNORE_CASE)
    private val numericAmount = Regex("^[+-]?[0-9][0-9.,]*$")
    private val currency = Regex("^[A-Za-z]{3}$")

    /** Extracts account rows and the known daily-limit notice, rejecting other trailing text. */
    fun accountRows(body: String): List<String>? {
        val lines = body.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val headerIndex = lines.indexOfFirst { line ->
            line.split(';').map(::normalize) == listOf("nombre cuenta", "nro cuenta", "saldo disponible", "moneda")
        }
        if (headerIndex < 0) return null
        val rows = lines.drop(headerIndex + 1)
        val notice = Regex("^\\.?\\s*esta es su ultima consulta en el dia\\.\\s*solo se permiten [0-9]+ consultas diarias\\.?$")
        return if (rows.lastOrNull()?.let { notice.matches(normalize(it)) } == true) rows.dropLast(1) else rows
    }

    fun parse(sender: String?, body: String): MetropolitanoBalance? {
        if (!AuthenticationSms.isKnownSender(sender)) return null
        val normalized = normalize(body)
        if (!normalized.startsWith("banco metropolitano") || !normalized.contains("la consulta de saldo fue completada")) return null
        val lines = body.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val rows = accountRows(body)
        if (rows != null) {
            if (rows.isEmpty()) return null
            val accounts = mutableListOf<MetropolitanoBalance.Account>()
            for (row in rows) {
                val fields = row.split(';').map { it.trim() }
                if (fields.size != 4) return null
                val (name, rawNumber, amount, unit) = fields
                if (rawNumber.any { !it.isDigit() && it != 'X' && it != 'x' && it != '-' && !it.isWhitespace() }) return null
                val number = rawNumber.filter { it.isDigit() || it == 'X' || it == 'x' }
                val last4 = number.takeLast(4)
                if (number.length < 4 || !last4.matches(Regex("[0-9]{4}")) || !numericAmount.matches(amount) || !currency.matches(unit)) return null
                accounts.add(MetropolitanoBalance.Account(name.ifEmpty { null }, last4, amount, unit.uppercase(Locale.ROOT)))
            }
            return MetropolitanoBalance.Accounts(accounts)
        }
        fun balanceLine(label: String): String? {
            val line = lines.singleOrNull { normalize(it.substringBefore(':')) == label && ':' in it } ?: return null
            val value = line.substringAfter(':').trim().replace(Regex("\\s+"), " ")
            return value.takeIf { money.matches(it) }
        }
        val accounting = balanceLine("saldo contable") ?: return null
        val available = balanceLine("saldo disponible") ?: return null
        return MetropolitanoBalance.Single(accounting, available)
    }
}
