package cu.chavito.ussd

import java.util.Random
import java.security.SecureRandom

/** Experimental compatibility encoder for the APK 1.260416 numeric authentication flow.
 * No PIN or output should be logged or persisted. Network compatibility is unverified.
 */
internal object TransfermovilEncoder {
    private val table = intArrayOf(53, 36, 12, 3, 76, 82, 47, 65, 21, 1, 84, 11, 24, 23, 80, 6, 20, 52, 16, 70, 92, 60, 48, 64, 28, 46, 31, 96, 15, 63, 98, 50, 71, 43, 95, 58, 94, 25, 51, 19, 67, 83, 29, 42, 10, 34, 86, 93, 77, 79, 8, 69, 81, 97, 40, 2, 4, 91, 99, 75, 13, 33, 90, 88, 30, 49, 85, 87, 66, 38, 72, 56, 45, 78, 54, 37, 26, 61, 14, 73, 68, 7, 59, 5, 17, 62, 18, 55, 44, 89, 9, 0, 39, 22, 32, 74, 35, 27, 57, 41)

    fun buildMobileRecharge(number: String, amount: Int, version: String, random: Random = SecureRandom()): String {
        require(number.matches(Regex("[56][0-9]{7}")) && amount in 1..360 && version.matches(Regex("[0-9]+")))
        return "*444*54*${encodeRechargeFields(number, amount.toString(), random.nextInt(100))}*$version#"
    }

    internal fun encodeRechargeFields(number: String, amount: String, nonce: Int): String {
        val parsedAmount = amount.toIntOrNull()
        require(number.matches(Regex("[56][0-9]{7}")) && parsedAmount != null && parsedAmount in 1..360 && amount == parsedAmount.toString() && nonce in 0..99)
        val singleDigits = table.filter { it < 10 }
        fun field(value: String): String {
            val transformed = buildString {
                value.chunked(2).forEach { part ->
                    if (part.length == 2) append(table[part.toInt()].toString().padStart(2, '0'))
                    else append(singleDigits[part[0].digitToInt()])
                }
            }
            val mask = buildString {
                var i = nonce
                repeat(value.length) { if (i == table.lastIndex) i = 0; append(table[i++]) }
            }.take(value.length)
            return value.length.toString().padStart(2, '0') + (transformed.toLong() xor mask.toLong()).toString()
        }
        return nonce.toString().padStart(2, '0') + listOf(number, amount, "1").joinToString("*") { field(it) }
    }

    internal fun encodeNautaFields(fields: List<String>, nonce: Int): String {
        require(fields.size == 7 && nonce in 0..99 && fields.all { it.isNotEmpty() })
        val singleDigits = table.filter { it < 10 }
        fun numeric(value: String): String {
            require(value.length <= 18)
            val transformed = value.chunked(2).joinToString("") { part ->
                if (part.length == 2) table[part.toInt()].toString().padStart(2, '0')
                else singleDigits[part[0].digitToInt()].toString()
            }
            val mask = buildString {
                var index = nonce
                repeat(value.length) { if (index == table.lastIndex) index = 0; append(table[index++]) }
            }.take(value.length)
            return (transformed.toLong() xor mask.toLong()).toString()
        }
        return nonce.toString().padStart(2, '0') + fields.joinToString("*") { field ->
            val isNumber = field.all { it in '0'..'9' }
            val encoded = if (isNumber) numeric(field) else requireNotNull(NautaTextEncoding.encode(field))
            (if (isNumber) field.length else 0).toString().padStart(2, '0') + encoded
        }
    }

    fun buildNautaRecharge(user: String, type: Int, amount: String, phone: String, account: String, version: String, random: Random = SecureRandom()): String {
        require(user.isNotEmpty() && user.length <= 20 && type in 1..2)
        require(phone.matches(Regex("(?:0000000|[56][0-9]{7})")) && account.matches(Regex("[0-9]{16}")))
        require(version.matches(Regex("[0-9]+")))
        val fields = listOf(user, type.toString(), amount, "0", phone, account, "1")
        return "*444*59*${encodeNautaFields(fields, random.nextInt(100))}*$version#"
    }

    fun encodeMetropolitano(pin: String, random: Random = Random()): String {
        require(pin.length == 4 && pin.all { it in '0'..'9' })
        val nonce = random.nextInt(100)
        return encodeWithNonce(pin, nonce)
    }

    /** Builds a request only; the caller chooses how to send it and handle the response. */
    fun buildMetropolitanoRequest(pin: String, access: String, version: String, random: Random = Random()): String {
        require(access.matches(Regex("[0-9]{3}")))
        require(version.matches(Regex("[0-9]+")))
        return "*$access*40*${encodeMetropolitano(pin, random)}*$version#"
    }

    /** Encodes the currency choice used by the quick balance query. */
    fun buildCurrencyBalanceRequest(currency: Int, access: String, version: String, random: Random = Random()): String {
        require(currency in 1..3)
        require(access.matches(Regex("[0-9]{3}")))
        require(version.matches(Regex("[0-9]+")))
        return "*$access*46*${encodeCurrencyWithNonce(currency, random.nextInt(100))}*$version#"
    }

    internal fun encodeCurrencyWithNonce(currency: Int, nonce: Int): String {
        require(currency in 1..3 && nonce in 0..99)
        val substituted = table.filter { it < 10 }[currency]
        val maskIndex = if (nonce == table.lastIndex) 0 else nonce
        val mask = table[maskIndex].toString().first().digitToInt()
        return "${nonce.toString().padStart(2, '0')}01${substituted xor mask}"
    }

    internal fun encodeWithNonce(pin: String, nonce: Int): String {
        require(pin.length == 4 && pin.all { it in '0'..'9' })
        require(nonce in 0..99)
        return "${nonce.toString().padStart(2, '0')}02${transform("03", nonce)}*04${transform(pin, nonce)}"
    }

    private fun transform(input: String, nonce: Int): String {
        val substituted = input.chunked(2).joinToString("") {
            table[it.toInt()].toString().padStart(2, '0')
        }
        // The original wraps before index 99, returning to index 0 at that boundary.
        var index = nonce
        val mask = buildString {
            repeat(input.length) {
                if (index == table.lastIndex) {
                    append(table[0])
                    index = 1
                } else {
                    append(table[index++])
                }
            }
        }.take(substituted.length)
        return (mask.toLong() xor substituted.toLong()).toString()
    }
}
