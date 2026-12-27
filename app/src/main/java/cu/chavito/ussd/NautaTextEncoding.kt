package cu.chavito.ussd

/** Character encoding used by Transfermóvil 1.260416 for nonnumeric USSD fields. */
internal object NautaTextEncoding {
    private val alphabet = ".-_0/,%&abc1ABCá@deh2DEFé#gfi3GHIí;jkl4JKLómnoñ5MNOÑpqr6PQRústu7STUvwx8VWXyz 9YZÁÉÍÓÚüÜ"
    private val codes = listOf(
        "15", "85", "58", "37", "11", "29", "67", "20", "59", "00", "82", "89", "05", "54", "60", "88",
        "64", "51", "93", "50", "41", "57", "65", "61", "91", "08", "30", "46", "97", "80", "83", "13",
        "55", "53", "56", "76", "25", "42", "66", "73", "17", "38", "32", "27", "92", "12", "03", "01",
        "06", "49", "18", "33", "98", "23", "31", "94", "44", "35", "34", "87", "19", "45", "81", "62",
        "22", "40", "10", "96", "69", "75", "24", "14", "70", "74", "09", "90", "78", "72", "71", "07",
        "99", "86", "47", "36", "39", "77", "95"
    )
    private val dictionary = alphabet.toList().zip(codes).toMap().also { require(it.size == codes.size && alphabet.length == codes.size) }

    fun encode(value: String): String? = buildString {
        for (character in value) append(dictionary[character] ?: return null)
    }
}
