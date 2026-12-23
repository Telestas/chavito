package cu.chavito.ussd

import java.util.Random

/** Experimental compatibility encoder for the APK 1.260416 numeric authentication flow.
 * No PIN or output should be logged or persisted. Network compatibility is unverified.
 */
internal object TransfermovilEncoder {
    private val table = intArrayOf(53, 36, 12, 3, 76, 82, 47, 65, 21, 1, 84, 11, 24, 23, 80, 6, 20, 52, 16, 70, 92, 60, 48, 64, 28, 46, 31, 96, 15, 63, 98, 50, 71, 43, 95, 58, 94, 25, 51, 19, 67, 83, 29, 42, 10, 34, 86, 93, 77, 79, 8, 69, 81, 97, 40, 2, 4, 91, 99, 75, 13, 33, 90, 88, 30, 49, 85, 87, 66, 38, 72, 56, 45, 78, 54, 37, 26, 61, 14, 73, 68, 7, 59, 5, 17, 62, 18, 55, 44, 89, 9, 0, 39, 22, 32, 74, 35, 27, 57, 41)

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
