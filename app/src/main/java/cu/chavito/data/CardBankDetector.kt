package cu.chavito.data

/** Classification observed in Transfermóvil 1.260416; it does not validate a card. */
internal object CardBankDetector {
    enum class Type { BPA, BANDEC, METROPOLITANO, BFI, MI_TRANSFER, CLASICA_EMP }

    fun detect(number: String): Type? {
        if (number.length < 2 || number.any { it !in '0'..'9' }) return null
        if (number.startsWith("92")) {
            if (number.length < 6) return null
            return when (number.substring(4, 6)) {
                "12" -> Type.BPA
                "06" -> Type.BANDEC
                "95" -> Type.METROPOLITANO
                else -> null
            }
        }
        if (number.startsWith("03")) return Type.BFI
        if (number.startsWith("976003")) return Type.MI_TRANSFER
        if (number.startsWith("976004")) return Type.CLASICA_EMP
        return when (number.substring(0, 2)) {
            "12" -> Type.BPA
            "06" -> Type.BANDEC
            "05" -> Type.METROPOLITANO
            else -> null
        }
    }
}
