package cu.chavito.ussd

import cu.chavito.data.Card
import java.security.MessageDigest
import java.util.Locale

internal data class AvailableBalance(val amount: String, val currency: String, val updatedAt: Long)

/** Matches a complete or masked account number only when both sides are unambiguous. */
internal object AccountBalanceMatcher {
    fun cardSetFingerprint(cards: List<Card>): String {
        val input = cards.filter { it.bank.equals("Metropolitano", true) || it.bank.equals("Banco Metropolitano", true) }
            .sortedBy { it.id }.joinToString("|") { "${it.id}:${it.bank.lowercase(Locale.ROOT)}:${it.cardNumber.orEmpty()}" }
        return MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun match(cards: List<Card>, sender: String?, body: String, timestamp: Long): Map<Long, AvailableBalance>? {
        val parsed = MetropolitanoBalanceParser.parse(sender, body) as? MetropolitanoBalance.Accounts ?: return null
        val rows = MetropolitanoBalanceParser.accountRows(body) ?: return null
        if (rows.size != parsed.accounts.size) return null
        val accountPatterns = rows.map { row ->
            val raw = row.split(';').getOrNull(1)?.trim().orEmpty()
            if (raw.any { it !in '0'..'9' && it != 'X' && it != 'x' && it != '-' && !it.isWhitespace() }) null
            else raw.filter { it in '0'..'9' || it == 'X' || it == 'x' }.uppercase()
                .takeIf { it.length in 12..19 && it.count { c -> c in '0'..'9' } >= 8 }
        }
        val eligibleCards = cards.filter {
            it.id != 0L && (it.bank.equals("Metropolitano", true) || it.bank.equals("Banco Metropolitano", true)) &&
                it.cardNumber?.matches(Regex("[0-9]{12,19}")) == true
        }
        fun matches(pattern: String?, number: String): Boolean = pattern != null && pattern.length == number.length &&
            pattern.indices.all { pattern[it] == 'X' || pattern[it] == number[it] }
        val result = mutableMapOf<Long, AvailableBalance>()
        for (card in eligibleCards) {
            val number = card.cardNumber ?: continue
            val matchingRows = accountPatterns.indices.filter { matches(accountPatterns[it], number) }
            if (matchingRows.size != 1) continue
            val index = matchingRows.single()
            if (eligibleCards.mapNotNull { it.cardNumber }.distinct().count { matches(accountPatterns[index], it) } != 1) continue
            val account = parsed.accounts[index]
            result[card.id] = AvailableBalance(account.available, account.currency, timestamp)
        }
        return result
    }
}
