package cu.chavito.ui

/** Local input checks; account type and server-side limits must still be verified with the provider. */
internal object NautaRechargeInput {
    fun validUsername(value: String): Boolean {
        val text = value.trim()
        return text.isNotEmpty() && text.length <= 80 && text.none { it.isWhitespace() || it.isISOControl() || it == '*' || it == '#' } && text.count { it == '@' } <= 1 && !text.startsWith('@') && !text.endsWith('@')
    }
    fun validConfirmationPhone(value: String): Boolean = value.isEmpty() || MobileRechargeInput.validPhone(value)
}
